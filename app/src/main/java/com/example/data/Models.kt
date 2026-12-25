package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

enum class UserRole(val label: String) {
    EMPLOYEE("Empleado"),
    BOSS("Jefe");

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name == raw } ?: EMPLOYEE
    }
}

enum class JobStatus(val label: String) {
    PENDING("Pendiente"),
    REVIEWED("Revisado");

    companion object {
        fun fromRaw(raw: String): JobStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class CommissionType(val label: String) {
    NONE("Sin asignar"),
    PERCENTAGE("Porcentaje (%)"),
    FIXED("Monto fijo");

    companion object {
        fun fromRaw(raw: String): CommissionType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class PeriodFilter(val label: String) {
    DAY("Día"),
    WEEK("Semana"),
    MONTH("Mes"),
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val defaultRole: String = UserRole.EMPLOYEE.name,
    val activeWorkspaceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val roleEnum: UserRole get() = UserRole.fromRaw(defaultRole)
}

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    val employeeUid: String = "",
    val employeeName: String = "",
    val bossUid: String = "",
    val bossName: String = "",
    val defaultCommissionPct: Double = 15.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun canUserReview(uid: String): Boolean =
        uid in memberUids && (bossUid == uid || (ownerUid == uid && bossUid.isBlank()))

    fun hasBothMembers(): Boolean =
        employeeUid.isNotBlank() && bossUid.isNotBlank() && employeeUid != bossUid

    fun isSoloOwner(uid: String): Boolean =
        ownerUid == uid && bossUid.isBlank()
}

@Keep
@IgnoreExtraProperties
data class Invite(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val workspaceName: String = "",
    val creatorUid: String = "",
    val creatorRole: String = UserRole.EMPLOYEE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class JobRecord(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val bossUid: String = "",
    val memberUids: List<String> = emptyList(),
    val jobDateMillis: Long = 0L,
    val description: String = "",
    val totalCharged: Double = 0.0,
    val partCost: Double = 0.0,
    val photoBase64s: List<String> = emptyList(),
    val status: String = JobStatus.PENDING.name,
    val commissionType: String = CommissionType.NONE.name,
    val commissionRate: Double = 0.0,
    val commissionFixedAmount: Double = 0.0,
    val commissionEarned: Double = 0.0,
    val bossNotes: String = "",
    val reviewedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val reviewedAt: Timestamp? = null,
) {
    val statusEnum: JobStatus get() = JobStatus.fromRaw(status)
    val commissionTypeEnum: CommissionType get() = CommissionType.fromRaw(commissionType)
    val netAmount: Double get() = CommissionMath.roundMoney((totalCharged - partCost).coerceAtLeast(0.0))
    val displayTimestamp: Timestamp get() = updatedAt ?: createdAt ?: Timestamp(0, 0)
}

data class DailyBreakdown(
    val dayUtcMillis: Long,
    val dateLabel: String,
    val totalCharged: Double,
    val totalCommission: Double,
    val jobCount: Int,
    val reviewedCount: Int,
    val pendingCount: Int,
)

data class PeriodSummary(
    val totalCharged: Double = 0.0,
    val totalPartCost: Double = 0.0,
    val totalNet: Double = 0.0,
    val totalCommission: Double = 0.0,
    val reviewedCount: Int = 0,
    val pendingCount: Int = 0,
    val effectiveRatePct: Double = 0.0,
    val periodLabel: String = "",
    val startUtcMillis: Long = 0L,
    val endUtcMillis: Long = 0L,
    val jobs: List<JobRecord> = emptyList(),
)

object CommissionMath {
    private val spanishLocale = Locale.forLanguageTag("es-MX")
    private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")
    private const val DAY_MS = 86_400_000L

    private val currencyFormatter = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat = NumberFormat.getCurrencyInstance(spanishLocale)
    }
    private val shortDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd MMM yyyy", spanishLocale).apply {
            timeZone = utcTimeZone
        }
    }
    private val dayMonthFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMM", spanishLocale).apply {
            timeZone = utcTimeZone
        }
    }
    private val monthYearFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMMM yyyy", spanishLocale).apply {
            timeZone = utcTimeZone
        }
    }

    fun roundMoney(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun calculateCommission(
        totalCharged: Double,
        type: CommissionType,
        ratePct: Double,
        fixedAmount: Double,
        partCost: Double = 0.0,
    ): Double = when (type) {
        CommissionType.NONE -> 0.0
        CommissionType.PERCENTAGE -> {
            val base = (totalCharged - partCost.coerceAtLeast(0.0)).coerceAtLeast(0.0)
            roundMoney(base * ratePct.coerceIn(0.0, 100.0) / 100.0)
        }
        CommissionType.FIXED -> roundMoney(fixedAmount.coerceIn(0.0, 100_000_000.0))
    }

    fun formatCurrency(amount: Double): String =
        currencyFormatter.get()?.format(amount) ?: NumberFormat.getCurrencyInstance(spanishLocale).format(amount)

    fun formatCompactCurrency(amount: Double): String {
        return when {
            amount >= 10_000.0 -> String.format(spanishLocale, "$%.0fk", amount / 1000.0)
            amount >= 1_000.0 -> String.format(spanishLocale, "$%.1fk", amount / 1000.0)
            amount % 1.0 == 0.0 -> "$${amount.toLong()}"
            else -> String.format(spanishLocale, "$%.0f", amount)
        }
    }

    fun formatPercent(pct: Double): String {
        return if (pct % 1.0 == 0.0) "${pct.toInt()}%" else String.format(spanishLocale, "%.1f%%", pct)
    }

    fun formatShortDate(millis: Long): String {
        if (millis <= 0L) return "Sin fecha"
        return shortDateFormatter.get()?.format(Date(millis)) ?: ""
    }

    fun formatDayMonth(millis: Long): String {
        if (millis <= 0L) return ""
        return dayMonthFormatter.get()?.format(Date(millis)) ?: ""
    }

    fun normalizeToUtcMidnight(millis: Long): Long =
        Math.floorDiv(millis, DAY_MS) * DAY_MS

    fun todayUtcMidnightMillis(): Long {
        val local = Calendar.getInstance()
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }
        return utc.timeInMillis
    }

    fun millisUntilNextLocalMidnight(): Long {
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, 1)
        }
        return (next.timeInMillis - now.timeInMillis).coerceAtLeast(1000L)
    }

    fun periodBounds(
        filter: PeriodFilter,
        offset: Int,
        todayUtcMillis: Long = todayUtcMidnightMillis(),
    ): Pair<Long, Long> {
        val cal = Calendar.getInstance(utcTimeZone).apply {
            timeInMillis = normalizeToUtcMidnight(todayUtcMillis)
            firstDayOfWeek = Calendar.MONDAY
        }
        return when (filter) {
            PeriodFilter.DAY -> {
                cal.add(Calendar.DAY_OF_MONTH, offset)
                val start = cal.timeInMillis
                start to (start + DAY_MS - 1L)
            }
            PeriodFilter.WEEK -> {
                val dow = cal.get(Calendar.DAY_OF_WEEK)
                val diffToMonday = if (dow == Calendar.SUNDAY) -6 else Calendar.MONDAY - dow
                cal.add(Calendar.DAY_OF_MONTH, diffToMonday + (offset * 7))
                val start = cal.timeInMillis
                cal.add(Calendar.DAY_OF_MONTH, 7)
                start to (cal.timeInMillis - 1L)
            }
            PeriodFilter.MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, offset)
                val start = cal.timeInMillis
                cal.add(Calendar.MONTH, 1)
                start to (cal.timeInMillis - 1L)
            }
        }
    }

    fun periodLabel(
        filter: PeriodFilter,
        offset: Int,
        todayUtcMillis: Long = todayUtcMidnightMillis(),
    ): String {
        val bounds = periodBounds(filter, offset, todayUtcMillis)
        return when (filter) {
            PeriodFilter.DAY -> when (offset) {
                0 -> "Hoy · ${formatShortDate(bounds.first)}"
                -1 -> "Ayer · ${formatShortDate(bounds.first)}"
                1 -> "Mañana · ${formatShortDate(bounds.first)}"
                else -> formatShortDate(bounds.first)
            }
            PeriodFilter.WEEK -> "${formatDayMonth(bounds.first)} – ${formatDayMonth(bounds.second)}"
            PeriodFilter.MONTH -> {
                (monthYearFormatter.get()?.format(Date(bounds.first)) ?: "")
                    .replaceFirstChar { it.titlecase(spanishLocale) }
            }
        }
    }

    fun computeDailyHistory(
        allJobs: List<JobRecord>,
        todayUtcMillis: Long = todayUtcMidnightMillis(),
    ): List<DailyBreakdown> {
        val normalizedToday = normalizeToUtcMidnight(todayUtcMillis)
        return allJobs
            .groupBy { normalizeToUtcMidnight(it.jobDateMillis) }
            .entries
            .sortedByDescending { it.key }
            .map { (dayMillis, jobs) ->
                val reviewed = jobs.count { it.statusEnum == JobStatus.REVIEWED }
                val label = when (dayMillis) {
                    normalizedToday -> "Hoy · ${formatShortDate(dayMillis)}"
                    normalizedToday - DAY_MS -> "Ayer · ${formatShortDate(dayMillis)}"
                    else -> formatShortDate(dayMillis)
                }
                DailyBreakdown(
                    dayUtcMillis = dayMillis,
                    dateLabel = label,
                    totalCharged = roundMoney(jobs.sumOf { it.totalCharged }),
                    totalCommission = roundMoney(jobs.sumOf { it.commissionEarned }),
                    jobCount = jobs.size,
                    reviewedCount = reviewed,
                    pendingCount = jobs.size - reviewed,
                )
            }
    }

    fun computeSummary(
        allJobs: List<JobRecord>,
        filter: PeriodFilter,
        offset: Int,
        todayUtcMillis: Long = todayUtcMidnightMillis(),
    ): PeriodSummary {
        val bounds = periodBounds(filter, offset, todayUtcMillis)
        val filtered = allJobs.filter { it.jobDateMillis in bounds.first..bounds.second }
            .sortedWith(
                compareByDescending<JobRecord> { it.jobDateMillis }
                    .thenByDescending { it.displayTimestamp }
            )
        val totalCharged = filtered.sumOf { it.totalCharged }
        val totalPartCost = filtered.sumOf { it.partCost.coerceAtLeast(0.0) }
        val totalNet = (totalCharged - totalPartCost).coerceAtLeast(0.0)
        val totalCommission = filtered.sumOf { it.commissionEarned }
        val reviewed = filtered.count { it.statusEnum == JobStatus.REVIEWED }
        val pending = filtered.size - reviewed
        val effectivePct = if (totalNet > 0.0) (totalCommission / totalNet) * 100.0
        else if (totalCharged > 0.0) (totalCommission / totalCharged) * 100.0 else 0.0
        return PeriodSummary(
            totalCharged = roundMoney(totalCharged),
            totalPartCost = roundMoney(totalPartCost),
            totalNet = roundMoney(totalNet),
            totalCommission = roundMoney(totalCommission),
            reviewedCount = reviewed,
            pendingCount = pending,
            effectiveRatePct = effectivePct,
            periodLabel = periodLabel(filter, offset, todayUtcMillis),
            startUtcMillis = bounds.first,
            endUtcMillis = bounds.second,
            jobs = filtered,
        )
    }

    fun buildShareSummaryText(
        workspaceName: String,
        summary: PeriodSummary,
        isBossDailyOnly: Boolean = false,
    ): String = buildString {
        appendLine("Control de Comisiones — $workspaceName")
        if (isBossDailyOnly) {
            appendLine("Corte diario: ${summary.periodLabel}")
        } else {
            appendLine("Periodo: ${summary.periodLabel}")
        }
        appendLine("────────────────────────")
        appendLine("Total cobrado: ${formatCurrency(summary.totalCharged)}")
        if (summary.totalPartCost > 0.0) {
            appendLine("Gasto de piezas: ${formatCurrency(summary.totalPartCost)}")
            appendLine("Neto: ${formatCurrency(summary.totalNet)}")
        }
        appendLine("Comisiones ganadas: ${formatCurrency(summary.totalCommission)}")
        appendLine("Tasa efectiva: ${formatPercent(summary.effectiveRatePct)}")
        appendLine("Trabajos: ${summary.jobs.size} (${summary.reviewedCount} revisados, ${summary.pendingCount} pendientes)")
        if (summary.jobs.isNotEmpty()) {
            appendLine()
            appendLine("Desglose por trabajo:")
            summary.jobs.forEach { job ->
                val detail = when (job.commissionTypeEnum) {
                    CommissionType.PERCENTAGE -> "${formatPercent(job.commissionRate)}"
                    CommissionType.FIXED -> "Fijo"
                    CommissionType.NONE -> "Pendiente"
                }
                appendLine("• ${formatShortDate(job.jobDateMillis)} | ${job.description}")
                val expensePart = if (job.partCost > 0.0) " | Pieza: ${formatCurrency(job.partCost)} | Neto: ${formatCurrency(job.netAmount)}" else ""
                appendLine("  Cobrado: ${formatCurrency(job.totalCharged)}$expensePart | Comisión ($detail): ${formatCurrency(job.commissionEarned)} [${job.statusEnum.label}]")
            }
        }
    }.trim()

    fun buildCsvContent(summary: PeriodSummary): String = buildString {
        appendLine("Fecha,Descripcion,Estado,Monto Cobrado,Gasto Pieza,Neto,Tipo Comision,Porcentaje,Comision Ganada,Nota")
        summary.jobs.forEach { job ->
            val desc = job.description.replace("\"", "\"\"")
            val note = job.bossNotes.replace("\"", "\"\"")
            val rateStr = if (job.commissionTypeEnum == CommissionType.PERCENTAGE) job.commissionRate.toString() else ""
            appendLine(
                "\"${formatShortDate(job.jobDateMillis)}\",\"$desc\",\"${job.statusEnum.label}\"," +
                    "${job.totalCharged},${job.partCost},${job.netAmount},\"${job.commissionTypeEnum.label}\",$rateStr,${job.commissionEarned},\"$note\""
            )
        }
        appendLine()
        appendLine("\"TOTAL\",\"\",\"\",${summary.totalCharged},${summary.totalPartCost},${summary.totalNet},\"\",\"\",${summary.totalCommission},\"\"")
    }

    fun parsePositiveDouble(raw: String): Double? {
        val cleaned = raw.trim().replace(",", ".").replace("$", "").replace("%", "")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        return if (parsed.isFinite() && parsed >= 0.0) parsed else null
    }
}
