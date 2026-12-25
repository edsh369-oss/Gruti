package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CommissionMath
import com.example.data.JobRecord
import com.example.data.JobStatus
import com.example.ui.theme.appCardColor
import java.util.Calendar
import java.util.TimeZone

private const val DAY_MS = 86_400_000L
private val WEEKDAY_LABELS = listOf("L", "M", "X", "J", "V", "S", "D")

data class DayBucketSummary(
    val dayUtcMillis: Long,
    val dayOfMonth: Int,
    val weekdayIndex: Int, // 0 = Monday .. 6 = Sunday
    val jobs: List<JobRecord>,
    val totalCharged: Double,
    val totalPartCost: Double,
    val totalCommission: Double,
    val hasPending: Boolean,
    val hasReviewed: Boolean,
) {
    val label: String
        get() = CommissionMath.formatShortDate(dayUtcMillis)
}

fun buildDayBucketsMap(jobs: List<JobRecord>): Map<Long, DayBucketSummary> {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    return jobs.groupBy { CommissionMath.normalizeToUtcMidnight(it.jobDateMillis) }
        .mapValues { (dayMillis, list) ->
            cal.timeInMillis = dayMillis
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val mondayIdx = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
            DayBucketSummary(
                dayUtcMillis = dayMillis,
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                weekdayIndex = mondayIdx,
                jobs = list,
                totalCharged = CommissionMath.roundMoney(list.sumOf { it.totalCharged }),
                totalPartCost = CommissionMath.roundMoney(list.sumOf { it.partCost.coerceAtLeast(0.0) }),
                totalCommission = CommissionMath.roundMoney(list.sumOf { it.commissionEarned }),
                hasPending = list.any { it.statusEnum == JobStatus.PENDING },
                hasReviewed = list.any { it.statusEnum == JobStatus.REVIEWED },
            )
        }
}

/**
 * Compressed 7-day liquid-glass strip (Lun–Dom) matching the floating icon aesthetic.
 */
@Composable
fun LiquidGlassWeekStrip(
    weekStartUtcMillis: Long,
    jobs: List<JobRecord>,
    selectedDayUtcMillis: Long?,
    onSelectDay: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    precomputedBuckets: Map<Long, DayBucketSummary>? = null,
) {
    val todayMillis = remember(weekStartUtcMillis) { CommissionMath.todayUtcMidnightMillis() }
    val safeStart = remember(weekStartUtcMillis) {
        if (weekStartUtcMillis > 0L) CommissionMath.normalizeToUtcMidnight(weekStartUtcMillis)
        else CommissionMath.periodBounds(com.example.data.PeriodFilter.WEEK, 0).first
    }
    val buckets = remember(jobs, precomputedBuckets) {
        precomputedBuckets ?: buildDayBucketsMap(jobs)
    }
    val days = remember(safeStart) {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        (0 until 7).map { offset ->
            val dayMs = safeStart + (offset * DAY_MS)
            cal.timeInMillis = dayMs
            Triple(offset, dayMs, cal.get(Calendar.DAY_OF_MONTH))
        }
    }

    val containerShape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = containerShape,
                isAccent = false,
                elevation = 2.dp,
            )
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag("liquid_glass_week_strip"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            days.forEach { (idx, dayMs, dayNum) ->
                val bucket = buckets[dayMs]
                val isToday = dayMs == todayMillis
                val isSelected = selectedDayUtcMillis == dayMs
                val hasJobs = bucket != null

                WeekDayGlassCell(
                    weekday = WEEKDAY_LABELS[idx],
                    dayNumber = dayNum,
                    commissionLabel = if (hasJobs && bucket.totalCommission > 0.0) {
                        CommissionMath.formatCompactCurrency(bucket.totalCommission)
                    } else null,
                    hasJobs = hasJobs,
                    hasPending = bucket?.hasPending == true,
                    hasReviewed = bucket?.hasReviewed == true,
                    isToday = isToday,
                    isSelected = isSelected,
                    onClick = { onSelectDay(if (isSelected) null else dayMs) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun WeekDayGlassCell(
    weekday: String,
    dayNumber: Int,
    commissionLabel: String?,
    hasJobs: Boolean,
    hasPending: Boolean,
    hasReviewed: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val baseModifier = modifier
        .heightIn(min = 64.dp)
        .then(
            if (isSelected) {
                Modifier.liquidGlass(
                    shape = shape,
                    isAccent = true,
                    elevation = 0.dp,
                    tintColor = scheme.primary,
                )
            } else if (hasJobs) {
                Modifier.liquidGlass(
                    shape = shape,
                    isAccent = true,
                    elevation = 0.dp,
                )
            } else {
                Modifier
                    .clip(shape)
                    .background(Color.Transparent)
            }
        )
        .then(
            if (isToday && !isSelected) {
                Modifier.border(BorderStroke(1.25.dp, scheme.primary.copy(alpha = 0.7f)), shape)
            } else {
                Modifier
            }
        )
        .clickable(role = Role.Button, onClick = onClick)
        .semantics {
            selected = isSelected
            contentDescription = "Día $dayNumber"
        }
        .padding(vertical = 6.dp, horizontal = 2.dp)

    Column(
        modifier = baseModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = weekday,
            style = MaterialTheme.typography.labelSmall,
            color = when {
                isSelected -> scheme.onPrimary.copy(alpha = 0.85f)
                isToday -> scheme.primary
                else -> scheme.onSurfaceVariant
            },
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Text(
            text = dayNumber.toString(),
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = when {
                isSelected -> scheme.onPrimary
                isToday -> scheme.primary
                else -> scheme.onSurface
            },
            fontWeight = if (isSelected || isToday || hasJobs) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
        if (commissionLabel != null) {
            Text(
                text = commissionLabel,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isSelected) scheme.onPrimary else scheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(10.dp),
            ) {
                if (hasReviewed) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(
                                if (isSelected) scheme.onPrimary else scheme.primary,
                                CircleShape,
                            )
                    )
                }
                if (hasPending) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(
                                if (isSelected) scheme.onPrimary.copy(alpha = 0.8f) else scheme.secondary,
                                CircleShape,
                            )
                    )
                }
            }
        }
    }
}

/**
 * Compact monthly calendar grid styled with liquid-glass translucency matching the app icons.
 */
@Composable
fun LiquidGlassMonthCalendar(
    monthStartUtcMillis: Long,
    jobs: List<JobRecord>,
    selectedDayUtcMillis: Long?,
    onSelectDay: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    precomputedBuckets: Map<Long, DayBucketSummary>? = null,
) {
    val todayMillis = remember(monthStartUtcMillis) { CommissionMath.todayUtcMidnightMillis() }
    val safeMonthStart = remember(monthStartUtcMillis) {
        if (monthStartUtcMillis > 0L) CommissionMath.normalizeToUtcMidnight(monthStartUtcMillis)
        else CommissionMath.periodBounds(com.example.data.PeriodFilter.MONTH, 0).first
    }
    val buckets = remember(jobs, precomputedBuckets) {
        precomputedBuckets ?: buildDayBucketsMap(jobs)
    }

    val calendarCells = remember(safeMonthStart) {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = safeMonthStart
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDow = cal.get(Calendar.DAY_OF_WEEK)
        val leadingBlanks = if (firstDow == Calendar.SUNDAY) 6 else firstDow - Calendar.MONDAY
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val list = mutableListOf<Pair<Int, Long>?>()
        repeat(leadingBlanks) { list.add(null) }
        for (d in 1..daysInMonth) {
            cal.set(Calendar.DAY_OF_MONTH, d)
            list.add(d to cal.timeInMillis)
        }
        while (list.size % 7 != 0) list.add(null)
        list.chunked(7)
    }

    val containerShape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = containerShape,
                isAccent = false,
                elevation = 2.dp,
            )
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .testTag("liquid_glass_month_calendar"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Weekday header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WEEKDAY_LABELS.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Calendar weeks
        calendarCells.forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                week.forEach { cell ->
                    if (cell == null) {
                        Spacer(modifier = Modifier.weight(1f).height(48.dp))
                    } else {
                        val (dayNum, dayMs) = cell
                        val bucket = buckets[dayMs]
                        val isToday = dayMs == todayMillis
                        val isSelected = selectedDayUtcMillis == dayMs
                        val hasJobs = bucket != null

                        MonthDayGlassCell(
                            dayNumber = dayNum,
                            hasJobs = hasJobs,
                            hasPending = bucket?.hasPending == true,
                            hasReviewed = bucket?.hasReviewed == true,
                            isToday = isToday,
                            isSelected = isSelected,
                            onClick = { onSelectDay(if (isSelected) null else dayMs) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Subtle legend
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot(color = MaterialTheme.colorScheme.primary, label = "Revisado")
            LegendDot(color = MaterialTheme.colorScheme.secondary, label = "Pendiente")
        }
    }
}

@Composable
private fun MonthDayGlassCell(
    dayNumber: Int,
    hasJobs: Boolean,
    hasPending: Boolean,
    hasReviewed: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .then(
                if (isSelected) {
                    Modifier.liquidGlass(
                        shape = shape,
                        isAccent = true,
                        elevation = 0.dp,
                        tintColor = scheme.primary,
                    )
                } else if (hasJobs) {
                    Modifier.liquidGlass(
                        shape = shape,
                        isAccent = true,
                        elevation = 0.dp,
                    )
                } else {
                    Modifier.clip(shape)
                }
            )
            .then(
                if (isToday && !isSelected) {
                    Modifier.border(BorderStroke(1.25.dp, scheme.primary.copy(alpha = 0.7f)), shape)
                } else {
                    Modifier
                }
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                selected = isSelected
                contentDescription = "Día $dayNumber"
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = dayNumber.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = when {
                    isSelected -> scheme.onPrimary
                    isToday -> scheme.primary
                    hasJobs -> scheme.onPrimaryContainer
                    else -> scheme.onSurface.copy(alpha = 0.85f)
                },
                fontWeight = if (isSelected || isToday || hasJobs) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.height(5.dp),
            ) {
                if (hasReviewed) {
                    Box(
                        modifier = Modifier
                            .size(4.5.dp)
                            .background(
                                if (isSelected) scheme.onPrimary else scheme.primary,
                                CircleShape,
                            )
                    )
                }
                if (hasPending) {
                    Box(
                        modifier = Modifier
                            .size(4.5.dp)
                            .background(
                                if (isSelected) scheme.onPrimary.copy(alpha = 0.8f) else scheme.secondary,
                                CircleShape,
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Compressed per-day accordion header used in Semana and Mes views so jobs remain
 * cleanly grouped by day without cluttering the screen.
 */
@Composable
fun CompactDayGroupCard(
    bucket: DayBucketSummary,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = appCardColor(),
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant,
        ),
        onClick = onToggleExpand,
        modifier = modifier
            .fillMaxWidth()
            .testTag("compact_day_group_${bucket.dayUtcMillis}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                val partNote = if (bucket.totalPartCost > 0.0) {
                    " · Piezas ${CommissionMath.formatCompactCurrency(bucket.totalPartCost)}"
                } else ""
                Text(
                    text = "${bucket.jobs.size} trabajo(s) · Cobrado ${CommissionMath.formatCurrency(bucket.totalCharged)}$partNote",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = CommissionMath.formatCurrency(bucket.totalCommission),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (isExpanded) "Contraer día" else "Expandir día",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun OpenFullDayChip(
    dateLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Ver solo $dateLabel",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
