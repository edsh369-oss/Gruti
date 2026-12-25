package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CommissionMath
import com.example.data.CommissionRepository
import com.example.data.CommissionType
import com.example.data.DailyBreakdown
import com.example.data.JobRecord
import com.example.data.JobStatus
import com.example.data.PeriodFilter
import com.example.data.PeriodSummary
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.Workspace
import com.example.data.friendlyFirestoreMessage
import com.example.notifications.JobNotificationEvent
import com.example.notifications.NotificationPreferences
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: CommissionRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String,
    private val notificationPrefs: NotificationPreferences? = null,
) : ViewModel() {

    private val _periodFilter = MutableStateFlow(PeriodFilter.DAY)
    val periodFilter: StateFlow<PeriodFilter> = _periodFilter.asStateFlow()

    private val _periodOffset = MutableStateFlow(0)
    val periodOffset: StateFlow<Int> = _periodOffset.asStateFlow()

    private val _todayUtcMillis = MutableStateFlow(CommissionMath.todayUtcMidnightMillis())

    private val _activeRoleOverride = MutableStateFlow<UserRole?>(null)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _notificationEvents = MutableSharedFlow<JobNotificationEvent>(extraBufferCapacity = 8)
    val notificationEvents: SharedFlow<JobNotificationEvent> = _notificationEvents.asSharedFlow()

    val profileState: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            if (isPureCancellation(error)) throw error
            Log.w(TAG, "Error observing profile", unwrapFirestoreError(error))
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val workspacesState: StateFlow<UiState<List<Workspace>>> = repository.observeWorkspaces(currentUserId)
        .map<List<Workspace>, UiState<List<Workspace>>> { UiState.Success(it) }
        .catch { error ->
            if (isPureCancellation(error)) throw error
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing workspaces", root)
            emit(UiState.Error(friendlyFirestoreMessage(root)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeWorkspace: StateFlow<Workspace?> = combine(workspacesState, profileState) { wsState, profile ->
        val list = (wsState as? UiState.Success)?.data.orEmpty()
        if (list.isEmpty()) return@combine null
        val preferred = profile?.activeWorkspaceId.orEmpty()
        list.firstOrNull { it.id == preferred } ?: list.first()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val activeRole: StateFlow<UserRole> = combine(activeWorkspace, profileState, _activeRoleOverride) { ws, profile, override ->
        if (ws == null) return@combine override ?: profile?.roleEnum ?: UserRole.EMPLOYEE
        if (ws.isSoloOwner(currentUserId)) {
            override ?: profile?.roleEnum ?: UserRole.EMPLOYEE
        } else if (ws.bossUid == currentUserId) {
            UserRole.BOSS
        } else {
            UserRole.EMPLOYEE
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserRole.EMPLOYEE)

    val jobsState: StateFlow<UiState<List<JobRecord>>> = activeWorkspace
        .flatMapLatest { ws ->
            if (ws == null) {
                flowOf<UiState<List<JobRecord>>>(UiState.Success(emptyList()))
            } else {
                repository.observeJobs(ws.id, currentUserId)
                    .map<List<JobRecord>, UiState<List<JobRecord>>> { UiState.Success(it) }
                    .catch { error ->
                        if (isPureCancellation(error)) throw error
                        val root = unwrapFirestoreError(error)
                        Log.w(TAG, "Error observing jobs", root)
                        emit(UiState.Error(friendlyFirestoreMessage(root)))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // For BOSS: strictly lock view to TODAY (daily reset to $0 every day).
    // For EMPLOYEE: full access to Day / Week / Month / All and past days' history.
    val periodSummary: StateFlow<PeriodSummary> = combine(
        jobsState,
        activeRole,
        _periodFilter,
        _periodOffset,
        _todayUtcMillis,
    ) { state, role, filter, offset, todayMs ->
        val jobs = (state as? UiState.Success)?.data.orEmpty()
        val effectiveFilter = if (role == UserRole.BOSS) PeriodFilter.DAY else filter
        val effectiveOffset = if (role == UserRole.BOSS) 0 else offset
        CommissionMath.computeSummary(
            allJobs = jobs,
            filter = effectiveFilter,
            offset = effectiveOffset,
            todayUtcMillis = todayMs,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PeriodSummary())

    // Daily history strictly exposed only for the Employee role.
    val employeeDailyHistory: StateFlow<List<DailyBreakdown>> = combine(
        jobsState,
        activeRole,
        _todayUtcMillis,
    ) { state, role, todayMs ->
        if (role != UserRole.EMPLOYEE) {
            emptyList()
        } else {
            val jobs = (state as? UiState.Success)?.data.orEmpty()
            CommissionMath.computeDailyHistory(jobs, todayMs)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        // Automatically propagate newly joined memberUids onto existing jobs created by owner
        viewModelScope.launch {
            var lastSyncKey: String? = null
            combine(activeWorkspace, jobsState) { ws, jState ->
                ws to (jState as? UiState.Success)?.data.orEmpty()
            }.collect { (ws, jobs) ->
                if (ws != null && jobs.isNotEmpty() && (ws.ownerUid == currentUserId || jobs.any { it.userId == currentUserId })) {
                    val expected = ws.memberUids.toSet()
                    val needsSync = jobs.any { it.memberUids.toSet() != expected || it.bossUid != ws.bossUid }
                    val syncKey = "${ws.id}|${ws.bossUid}|${expected.sorted().joinToString(",")}|${jobs.size}"
                    if (needsSync && syncKey != lastSyncKey) {
                        lastSyncKey = syncKey
                        repository.syncJobMembership(ws, jobs)
                    }
                }
            }
        }

        // Observe real-time job updates and notify Boss on new pending uploads for today
        // and Employee on reviewed/approved jobs without duplicate alerts.
        if (notificationPrefs != null) {
            viewModelScope.launch {
                combine(activeWorkspace, jobsState, activeRole, _todayUtcMillis) { ws, jState, role, todayMs ->
                    listOf(ws, jState, role, todayMs)
                }.collect { values ->
                    val ws = values[0] as? Workspace ?: return@collect
                    @Suppress("UNCHECKED_CAST")
                    val jState = values[1] as? UiState<List<JobRecord>> ?: return@collect
                    val role = values[2] as? UserRole ?: return@collect
                    val todayMs = values[3] as? Long ?: return@collect
                    if (jState !is UiState.Success) return@collect
                    val jobs = jState.data
                    if (jobs.isEmpty()) return@collect

                    when (role) {
                        UserRole.BOSS -> {
                            val normalizedToday = CommissionMath.normalizeToUtcMidnight(todayMs)
                            val pendingJobs = jobs.filter {
                                it.statusEnum == JobStatus.PENDING &&
                                    it.id.isNotBlank() &&
                                    CommissionMath.normalizeToUtcMidnight(it.jobDateMillis) == normalizedToday
                            }
                            if (pendingJobs.isEmpty()) return@collect
                            val pendingIds = pendingJobs.map { it.id }.toSet()
                            val seen = notificationPrefs.getSeenBossPendingIds()
                            val newPending = pendingJobs.filter { it.id !in seen }
                            if (newPending.isNotEmpty()) {
                                if (notificationPrefs.isEnabled()) {
                                    if (newPending.size <= 3) {
                                        newPending.forEach { job ->
                                            val body = "${job.description} · Cobrado ${CommissionMath.formatCurrency(job.totalCharged)}"
                                            _notificationEvents.tryEmit(
                                                JobNotificationEvent.NewJobForBoss(
                                                    jobId = job.id,
                                                    title = "Nuevo trabajo por revisar",
                                                    body = body,
                                                )
                                            )
                                        }
                                    } else {
                                        _notificationEvents.tryEmit(
                                            JobNotificationEvent.NewJobForBoss(
                                                jobId = "batch_${ws.id}_${pendingIds.hashCode()}",
                                                title = "${newPending.size} trabajos nuevos por revisar",
                                                body = "Tienes ${newPending.size} registros pendientes de revisión hoy.",
                                            )
                                        )
                                    }
                                }
                                notificationPrefs.saveSeenBossPendingIds(seen + pendingIds)
                            }
                        }

                        UserRole.EMPLOYEE -> {
                            val reviewedJobs = jobs.filter {
                                it.statusEnum == JobStatus.REVIEWED && it.id.isNotBlank()
                            }
                            if (reviewedJobs.isEmpty()) return@collect
                            val keyOf: (JobRecord) -> String = { job ->
                                "${job.id}_${job.commissionType}_${job.commissionEarned}_${job.bossNotes.hashCode()}"
                            }
                            val currentKeys = reviewedJobs.map(keyOf).toSet()
                            val seen = notificationPrefs.getSeenEmployeeReviewedKeys()
                            val newlyReviewed = reviewedJobs.filter { keyOf(it) !in seen }
                            if (newlyReviewed.isNotEmpty()) {
                                if (notificationPrefs.isEnabled()) {
                                    if (newlyReviewed.size <= 3) {
                                        newlyReviewed.forEach { job ->
                                            val body = "${job.description} · Comisión ${CommissionMath.formatCurrency(job.commissionEarned)}"
                                            _notificationEvents.tryEmit(
                                                JobNotificationEvent.JobReviewedForEmployee(
                                                    jobId = job.id,
                                                    title = "Trabajo revisado y aprobado",
                                                    body = body,
                                                )
                                            )
                                        }
                                    } else {
                                        _notificationEvents.tryEmit(
                                            JobNotificationEvent.JobReviewedForEmployee(
                                                jobId = "batch_${ws.id}_${currentKeys.hashCode()}",
                                                title = "${newlyReviewed.size} trabajos revisados",
                                                body = "El jefe aprobó ${newlyReviewed.size} trabajos y asignó tus comisiones.",
                                            )
                                        )
                                    }
                                }
                                notificationPrefs.saveSeenEmployeeReviewedKeys(seen + currentKeys)
                            }
                        }
                    }
                }
            }
        }

        // Automatically roll over at local midnight so the Boss view resets daily without restarting the app
        viewModelScope.launch {
            while (true) {
                delay(CommissionMath.millisUntilNextLocalMidnight())
                refreshToday()
            }
        }
    }

    fun refreshToday() {
        val current = CommissionMath.todayUtcMidnightMillis()
        if (_todayUtcMillis.value != current) {
            _todayUtcMillis.value = current
        }
    }

    fun setPeriodFilter(filter: PeriodFilter) {
        if (activeRole.value == UserRole.BOSS) return
        _periodFilter.value = filter
        _periodOffset.value = 0
    }

    fun shiftPeriod(delta: Int) {
        if (activeRole.value == UserRole.BOSS) return
        _periodOffset.value += delta
    }

    fun jumpToDay(dayUtcMillis: Long) {
        if (activeRole.value == UserRole.BOSS) return
        val today = CommissionMath.normalizeToUtcMidnight(_todayUtcMillis.value)
        val target = CommissionMath.normalizeToUtcMidnight(dayUtcMillis)
        val diffDays = ((target - today) / 86_400_000L).toInt()
        _periodFilter.value = PeriodFilter.DAY
        _periodOffset.value = diffDays
    }

    fun switchRole(role: UserRole) {
        val ws = activeWorkspace.value
        if (ws != null && !ws.isSoloOwner(currentUserId)) {
            _events.tryEmit("Tu rol en este espacio está fijo como ${activeRole.value.label}.")
            return
        }
        if (role == UserRole.BOSS) {
            // Switching to Boss must go through BossAuthDialog + confirmBossAccessAfterSignIn()
            return
        }
        _activeRoleOverride.value = UserRole.EMPLOYEE
        _events.tryEmit("Vista Empleado · Incluye historial")
    }

    fun confirmBossAccessAfterSignIn() {
        val ws = activeWorkspace.value
        if (ws != null && !ws.canUserReview(currentUserId)) {
            _events.tryEmit("Esta cuenta no tiene permisos de Jefe en este espacio.")
            return
        }
        _activeRoleOverride.value = UserRole.BOSS
        refreshToday()
        _events.tryEmit("Acceso de Jefe verificado · Solo hoy")
    }

    fun createWorkspace(name: String, role: UserRole, defaultPct: Double) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _activeRoleOverride.value = role
            val result = repository.createWorkspace(
                name = name,
                creatorName = currentUserName,
                creatorEmail = currentUserEmail,
                creatorRole = role,
                defaultCommissionPct = defaultPct,
            )
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Espacio '${it.name}' creado. Código: ${it.inviteCode}")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun joinWorkspace(code: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinWorkspaceByCode(
                rawCode = code,
                joinerName = currentUserName,
                joinerEmail = currentUserEmail,
            )
            _isBusy.value = false
            result.onSuccess {
                _activeRoleOverride.value = null
                _events.tryEmit("Te uniste al espacio correctamente.")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun updateWorkspaceSettings(name: String, defaultPct: Double) {
        val ws = activeWorkspace.value ?: return
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateWorkspaceSettings(ws.id, name, defaultPct)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Configuración guardada.")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun saveJob(
        existingJob: JobRecord?,
        jobDateMillis: Long,
        description: String,
        totalCharged: Double,
        partCost: Double = 0.0,
        photoBase64s: List<String> = emptyList(),
        onSuccess: () -> Unit,
    ) {
        val ws = activeWorkspace.value ?: run {
            _events.tryEmit("Primero crea o únete a un espacio de trabajo.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (existingJob == null) {
                repository.addJob(ws, jobDateMillis, description, totalCharged, partCost, photoBase64s)
            } else {
                repository.updatePendingJob(ws.id, existingJob.id, jobDateMillis, description, totalCharged, partCost, photoBase64s)
            }
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit(if (existingJob == null) "Trabajo registrado." else "Trabajo actualizado.")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun approveJob(
        job: JobRecord,
        commissionType: CommissionType,
        ratePct: Double,
        fixedAmount: Double,
        bossNotes: String,
    ) {
        val ws = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.approveJob(
                workspaceId = ws.id,
                job = job,
                commissionType = commissionType,
                ratePct = ratePct,
                fixedAmount = fixedAmount,
                bossNotes = bossNotes,
            )
            _isBusy.value = false
            result.onSuccess {
                val earned = CommissionMath.calculateCommission(
                    totalCharged = job.totalCharged,
                    type = commissionType,
                    ratePct = ratePct,
                    fixedAmount = fixedAmount,
                    partCost = job.partCost,
                )
                _events.tryEmit("Aprobado: comisión de ${CommissionMath.formatCurrency(earned)}")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun deleteJob(job: JobRecord) {
        val ws = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteJob(ws.id, job.id)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Trabajo eliminado.")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    private fun unwrapFirestoreError(error: Throwable): Throwable =
        generateSequence(error) { it.cause }
            .firstOrNull { it is FirebaseFirestoreException }
            ?: error

    private fun isPureCancellation(error: Throwable): Boolean {
        val hasFirestoreCause = generateSequence(error) { it.cause }
            .any { it is FirebaseFirestoreException }
        return !hasFirestoreCause && error is CancellationException
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
