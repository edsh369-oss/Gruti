package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class CommissionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val random = SecureRandom()
    private val codeChars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para continuar.")

    private fun generateInviteCode(): String =
        buildString(6) {
            repeat(6) { append(codeChars[random.nextInt(codeChars.length)]) }
        }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeWorkspaces(userId: String): Flow<List<Workspace>> = flow {
        val path = "workspaces"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Workspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeJobs(workspaceId: String, userId: String): Flow<List<JobRecord>> = flow {
        val path = "workspaces/$workspaceId/jobs"
        emitAll(
            db.collection("workspaces").document(workspaceId).collection("jobs")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(JobRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    suspend fun upsertUserProfile(
        displayName: String,
        email: String,
        defaultRole: UserRole,
        activeWorkspaceId: String? = null,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val safeUid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Usuario" }.take(80)
            val safeEmail = email.trim().take(120)
            val docRef = db.collection("users").document(safeUid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "defaultRole" to defaultRole.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (safeEmail.isNotEmpty()) updates["email"] = safeEmail
                if (activeWorkspaceId != null) updates["activeWorkspaceId"] = activeWorkspaceId.take(128)
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to safeUid,
                    "displayName" to safeName,
                    "defaultRole" to defaultRole.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (safeEmail.isNotEmpty()) payload["email"] = safeEmail
                if (!activeWorkspaceId.isNullOrBlank()) payload["activeWorkspaceId"] = activeWorkspaceId.take(128)
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createWorkspace(
        name: String,
        creatorName: String,
        creatorEmail: String,
        creatorRole: UserRole,
        defaultCommissionPct: Double = 15.0,
    ): Result<Workspace> {
        var path = "workspaces"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().take(80)
            require(safeName.isNotEmpty()) { "Ingresa un nombre para el espacio de trabajo." }
            val safeUserName = creatorName.trim().ifBlank { "Usuario" }.take(80)
            val safePct = defaultCommissionPct.coerceIn(0.0, 100.0)
            val inviteCode = generateInviteCode()
            val wsRef = db.collection("workspaces").document()
            path = wsRef.path

            val isEmployee = creatorRole == UserRole.EMPLOYEE
            val wsPayload = mapOf(
                "ownerUid" to uid,
                "name" to safeName,
                "inviteCode" to inviteCode,
                "memberUids" to listOf(uid),
                "employeeUid" to if (isEmployee) uid else "",
                "employeeName" to if (isEmployee) safeUserName else "",
                "bossUid" to if (!isEmployee) uid else "",
                "bossName" to if (!isEmployee) safeUserName else "",
                "defaultCommissionPct" to safePct,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            wsRef.set(wsPayload).await()

            val inviteRef = db.collection("invites").document(inviteCode)
            path = inviteRef.path
            inviteRef.set(
                mapOf(
                    "workspaceId" to wsRef.id,
                    "workspaceName" to safeName,
                    "creatorUid" to uid,
                    "creatorRole" to creatorRole.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            upsertUserProfile(
                displayName = safeUserName,
                email = creatorEmail,
                defaultRole = creatorRole,
                activeWorkspaceId = wsRef.id,
            )

            Result.success(
                Workspace(
                    id = wsRef.id,
                    ownerUid = uid,
                    name = safeName,
                    inviteCode = inviteCode,
                    memberUids = listOf(uid),
                    employeeUid = if (isEmployee) uid else "",
                    employeeName = if (isEmployee) safeUserName else "",
                    bossUid = if (!isEmployee) uid else "",
                    bossName = if (!isEmployee) safeUserName else "",
                    defaultCommissionPct = safePct,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinWorkspaceByCode(
        rawCode: String,
        joinerName: String,
        joinerEmail: String,
    ): Result<String> {
        var path = "invites"
        return try {
            val uid = requireUserId()
            val code = rawCode.trim().uppercase().replace(" ", "")
            require(code.length in 6..16 && code.all { it.isLetterOrDigit() }) {
                "Ingresa un código válido de 6 caracteres."
            }
            val safeJoinerName = joinerName.trim().ifBlank { "Usuario" }.take(80)
            val inviteRef = db.collection("invites").document(code)
            path = inviteRef.path
            val inviteSnap = inviteRef.get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("No encontramos un espacio con el código $code."))
            }
            val workspaceId = inviteSnap.getString("workspaceId").orEmpty()
            val creatorRole = UserRole.fromRaw(inviteSnap.getString("creatorRole").orEmpty())
            val creatorUid = inviteSnap.getString("creatorUid").orEmpty()
            if (workspaceId.isBlank()) {
                return Result.failure(IllegalStateException("El código de invitación no es válido."))
            }
            if (creatorUid == uid) {
                return Result.failure(IllegalStateException("Ya eres el creador de este espacio de trabajo."))
            }

            val wsRef = db.collection("workspaces").document(workspaceId)
            path = wsRef.path
            val joinAsBoss = creatorRole == UserRole.EMPLOYEE
            val updates = mutableMapOf<String, Any>(
                "memberUids" to FieldValue.arrayUnion(uid),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (joinAsBoss) {
                updates["bossUid"] = uid
                updates["bossName"] = safeJoinerName
            } else {
                updates["employeeUid"] = uid
                updates["employeeName"] = safeJoinerName
            }
            wsRef.update(updates).await()

            upsertUserProfile(
                displayName = safeJoinerName,
                email = joinerEmail,
                defaultRole = if (joinAsBoss) UserRole.BOSS else UserRole.EMPLOYEE,
                activeWorkspaceId = workspaceId,
            )

            Result.success(workspaceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceSettings(
        workspaceId: String,
        name: String,
        defaultCommissionPct: Double,
    ): Result<Unit> {
        val path = "workspaces/$workspaceId"
        return try {
            requireUserId()
            val safeName = name.trim().take(80)
            require(safeName.isNotEmpty()) { "El nombre no puede estar vacío." }
            val safePct = defaultCommissionPct.coerceIn(0.0, 100.0)
            db.collection("workspaces").document(workspaceId).update(
                mapOf(
                    "name" to safeName,
                    "defaultCommissionPct" to safePct,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addJob(
        workspace: Workspace,
        jobDateMillis: Long,
        description: String,
        totalCharged: Double,
        partCost: Double = 0.0,
        photoBase64s: List<String> = emptyList(),
    ): Result<Unit> {
        var path = "workspaces/${workspace.id}/jobs"
        return try {
            val uid = requireUserId()
            val cleanDesc = description.trim().take(300)
            require(cleanDesc.length >= 2) { "Describe brevemente el trabajo realizado." }
            require(totalCharged >= 0.0 && totalCharged <= 100_000_000.0) { "Ingresa un monto válido." }
            require(partCost >= 0.0 && partCost <= 100_000_000.0) { "Ingresa un gasto de pieza válido." }
            require(jobDateMillis > 0L) { "Selecciona una fecha válida." }
            val safePhotos = photoBase64s.filter { it.isNotBlank() && it.length <= MAX_PHOTO_BASE64_LEN }.take(MAX_JOB_PHOTOS)

            val members = (workspace.memberUids + uid).distinct().take(10)
            val docRef = db.collection("workspaces").document(workspace.id).collection("jobs").document()
            path = docRef.path

            val payload = mapOf(
                "workspaceId" to workspace.id,
                "userId" to uid,
                "bossUid" to workspace.bossUid,
                "memberUids" to members,
                "jobDateMillis" to jobDateMillis,
                "description" to cleanDesc,
                "totalCharged" to CommissionMath.roundMoney(totalCharged),
                "partCost" to CommissionMath.roundMoney(partCost),
                "photoBase64s" to safePhotos,
                "status" to JobStatus.PENDING.name,
                "commissionType" to CommissionType.NONE.name,
                "commissionRate" to 0.0,
                "commissionFixedAmount" to 0.0,
                "commissionEarned" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePendingJob(
        workspaceId: String,
        jobId: String,
        jobDateMillis: Long,
        description: String,
        totalCharged: Double,
        partCost: Double = 0.0,
        photoBase64s: List<String> = emptyList(),
    ): Result<Unit> {
        val path = "workspaces/$workspaceId/jobs/$jobId"
        return try {
            requireUserId()
            require(jobId.isNotBlank()) { "Trabajo inválido." }
            val cleanDesc = description.trim().take(300)
            require(cleanDesc.length >= 2) { "Describe brevemente el trabajo realizado." }
            require(totalCharged >= 0.0 && totalCharged <= 100_000_000.0) { "Ingresa un monto válido." }
            require(partCost >= 0.0 && partCost <= 100_000_000.0) { "Ingresa un gasto de pieza válido." }
            require(jobDateMillis > 0L) { "Selecciona una fecha válida." }
            val safePhotos = photoBase64s.filter { it.isNotBlank() && it.length <= MAX_PHOTO_BASE64_LEN }.take(MAX_JOB_PHOTOS)

            db.collection("workspaces").document(workspaceId)
                .collection("jobs").document(jobId)
                .update(
                    mapOf(
                        "jobDateMillis" to jobDateMillis,
                        "description" to cleanDesc,
                        "totalCharged" to CommissionMath.roundMoney(totalCharged),
                        "partCost" to CommissionMath.roundMoney(partCost),
                        "photoBase64s" to safePhotos,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveJob(
        workspaceId: String,
        job: JobRecord,
        commissionType: CommissionType,
        ratePct: Double,
        fixedAmount: Double,
        bossNotes: String,
    ): Result<Unit> {
        val path = "workspaces/$workspaceId/jobs/${job.id}"
        return try {
            val uid = requireUserId()
            require(job.id.isNotBlank()) { "Trabajo inválido." }
            require(commissionType != CommissionType.NONE) {
                "Elige porcentaje (%) o monto fijo para aprobar."
            }
            val safeRate = if (commissionType == CommissionType.PERCENTAGE) ratePct.coerceIn(0.0, 100.0) else 0.0
            val safeFixed = if (commissionType == CommissionType.FIXED) CommissionMath.roundMoney(fixedAmount.coerceIn(0.0, 100_000_000.0)) else 0.0
            val earned = CommissionMath.calculateCommission(
                totalCharged = job.totalCharged,
                type = commissionType,
                ratePct = safeRate,
                fixedAmount = safeFixed,
                partCost = job.partCost,
            )

            db.collection("workspaces").document(workspaceId)
                .collection("jobs").document(job.id)
                .update(
                    mapOf(
                        "status" to JobStatus.REVIEWED.name,
                        "commissionType" to commissionType.name,
                        "commissionRate" to safeRate,
                        "commissionFixedAmount" to safeFixed,
                        "commissionEarned" to earned,
                        "bossNotes" to bossNotes.trim().take(300),
                        "reviewedByUid" to uid,
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteJob(workspaceId: String, jobId: String): Result<Unit> {
        val path = "workspaces/$workspaceId/jobs/$jobId"
        return try {
            requireUserId()
            db.collection("workspaces").document(workspaceId)
                .collection("jobs").document(jobId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncJobMembership(workspace: Workspace, jobs: List<JobRecord>): Result<Unit> {
        val path = "workspaces/${workspace.id}/jobs"
        return try {
            requireUserId()
            val expectedMembers = workspace.memberUids.toSet()
            val staleJobs = jobs.filter {
                it.memberUids.toSet() != expectedMembers || it.bossUid != workspace.bossUid
            }
            if (staleJobs.isEmpty()) return Result.success(Unit)
            staleJobs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { job ->
                    val docRef = db.collection("workspaces").document(workspace.id)
                        .collection("jobs").document(job.id)
                    batch.update(
                        docRef,
                        mapOf(
                            "memberUids" to workspace.memberUids,
                            "bossUid" to workspace.bossUid,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val MAX_JOB_PHOTOS = 2
        const val MAX_PHOTO_BASE64_LEN = 160_000
    }
}
