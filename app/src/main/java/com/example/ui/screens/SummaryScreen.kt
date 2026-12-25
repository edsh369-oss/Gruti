package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CommissionMath
import com.example.data.CommissionType
import com.example.data.DailyBreakdown
import com.example.data.JobRecord
import com.example.data.JobStatus
import com.example.data.PeriodFilter
import com.example.data.PeriodSummary
import com.example.data.UserRole
import com.example.ui.components.CompactDayGroupCard
import com.example.ui.components.JobPhotoThumbnailsRow
import com.example.ui.components.LiquidGlassIconBox
import com.example.ui.components.LiquidGlassMonthCalendar
import com.example.ui.components.LiquidGlassWeekStrip
import com.example.ui.components.OpenFullDayChip
import com.example.ui.components.buildDayBucketsMap
import com.example.ui.components.liquidGlass
import com.example.ui.theme.appCardColor

@Composable
fun SummaryScreen(
    summary: PeriodSummary,
    periodFilter: PeriodFilter,
    activeRole: UserRole,
    employeeDailyHistory: List<DailyBreakdown>,
    onFilterChange: (PeriodFilter) -> Unit,
    onShiftPeriod: (Int) -> Unit,
    onJumpToDay: (Long) -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenExport: () -> Unit,
    onAddJob: () -> Unit,
    onGoToJobs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isBoss = activeRole == UserRole.BOSS
    var selectedDayMillis by remember(periodFilter, summary.startUtcMillis) {
        mutableStateOf<Long?>(null)
    }
    var expandedDays by remember(periodFilter, summary.startUtcMillis) {
        mutableStateOf<Set<Long>>(emptySet())
    }
    val dayBucketsMap = remember(summary.jobs) {
        buildDayBucketsMap(summary.jobs)
    }
    val dayBuckets = remember(dayBucketsMap) {
        dayBucketsMap.values.sortedByDescending { it.dayUtcMillis }
    }
    val isGroupedView = !isBoss && (periodFilter == PeriodFilter.WEEK || periodFilter == PeriodFilter.MONTH)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (isBoss) 116.dp else 172.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (isBoss) {
                // Boss daily reset banner (NO history filters or prev/next arrows)
                item {
                    DailyResetBanner(
                        dateLabel = summary.periodLabel,
                        subtitle = "Vista diaria · Se reinicia automáticamente cada día",
                    )
                }
            } else {
                // Employee: Day / Week / Month / All segmented filter
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        PeriodFilter.entries.forEachIndexed { index, filter ->
                            SegmentedButton(
                                selected = periodFilter == filter,
                                onClick = { onFilterChange(filter) },
                                shape = SegmentedButtonDefaults.itemShape(index, PeriodFilter.entries.size),
                                modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                            ) {
                                Text(
                                    text = filter.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }

                // Compact centered period pill for Employee
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    isAccent = false,
                                    elevation = 2.dp,
                                )
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { onShiftPeriod(-1) },
                                modifier = Modifier.testTag("period_prev_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Periodo anterior",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = summary.periodLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 220.dp)
                                    .padding(horizontal = 2.dp),
                            )
                            IconButton(
                                onClick = { onShiftPeriod(1) },
                                modifier = Modifier.testTag("period_next_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Periodo siguiente",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // Liquid-glass Weekly strip / Monthly calendar
                if (periodFilter == PeriodFilter.WEEK) {
                    item(contentType = "week_strip") {
                        LiquidGlassWeekStrip(
                            weekStartUtcMillis = summary.startUtcMillis,
                            jobs = summary.jobs,
                            selectedDayUtcMillis = selectedDayMillis,
                            onSelectDay = { day ->
                                selectedDayMillis = day
                                if (day != null) {
                                    expandedDays = expandedDays + day
                                }
                            },
                            precomputedBuckets = dayBucketsMap,
                        )
                    }
                } else if (periodFilter == PeriodFilter.MONTH) {
                    item(contentType = "month_calendar") {
                        LiquidGlassMonthCalendar(
                            monthStartUtcMillis = summary.startUtcMillis,
                            jobs = summary.jobs,
                            selectedDayUtcMillis = selectedDayMillis,
                            onSelectDay = { day ->
                                selectedDayMillis = day
                                if (day != null) {
                                    expandedDays = expandedDays + day
                                }
                            },
                            precomputedBuckets = dayBucketsMap,
                        )
                    }
                }
            }

            // Hero Summary Card
            item {
                val heroTitle = when {
                    isBoss -> "Comisión diaria (Hoy)"
                    periodFilter == PeriodFilter.DAY -> "Comisión del día"
                    periodFilter == PeriodFilter.WEEK -> "Comisión semanal"
                    else -> "Comisión mensual"
                }
                val chargedTitle = if (isBoss || periodFilter == PeriodFilter.DAY) "Cobrado hoy" else "Total cobrado"
                HeroTotalsCard(
                    summary = summary,
                    heroTitle = heroTitle,
                    chargedTitle = chargedTitle,
                )
            }

            // Quick Actions Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = onOpenCalculator,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_calculator_button"),
                    ) {
                        Icon(Icons.Outlined.Calculate, null, Modifier.size(18.dp))
                        Text("  Calculadora")
                    }
                    Button(
                        onClick = onOpenExport,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_export_button"),
                    ) {
                        Icon(Icons.Outlined.IosShare, null, Modifier.size(18.dp))
                        Text(if (isBoss) "  Corte del día" else "  Corte / CSV")
                    }
                }
            }

            // Breakdown header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val headerText = when {
                        isBoss -> "Trabajos de hoy (${summary.jobs.size})"
                        isGroupedView && selectedDayMillis != null ->
                            "Día ${CommissionMath.formatShortDate(selectedDayMillis ?: 0L)}"
                        isGroupedView -> "Resumen por día (${dayBuckets.size})"
                        else -> "Desglose por trabajo (${summary.jobs.size})"
                    }
                    Text(
                        text = headerText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (isGroupedView && selectedDayMillis != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = { selectedDayMillis = null },
                        ) {
                            Text(
                                text = if (periodFilter == PeriodFilter.WEEK) "Ver semana" else "Ver mes",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    } else if (summary.pendingCount > 0 && isBoss) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = onGoToJobs,
                        ) {
                            Text(
                                text = "${summary.pendingCount} por revisar",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            if (isGroupedView) {
                val visibleBuckets = if (selectedDayMillis != null) {
                    dayBuckets.filter { it.dayUtcMillis == selectedDayMillis }
                } else {
                    dayBuckets
                }
                if (visibleBuckets.isEmpty()) {
                    item(contentType = "empty_grouped") {
                        EmptySummaryCard(
                            periodLabel = selectedDayMillis?.let { CommissionMath.formatShortDate(it) } ?: summary.periodLabel,
                            isEmployee = true,
                            onAddJob = onAddJob,
                        )
                    }
                } else {
                    visibleBuckets.forEach { bucket ->
                        val isExpanded = selectedDayMillis == bucket.dayUtcMillis || bucket.dayUtcMillis in expandedDays
                        item(key = "grp_${bucket.dayUtcMillis}", contentType = "day_group") {
                            CompactDayGroupCard(
                                bucket = bucket,
                                isExpanded = isExpanded,
                                onToggleExpand = {
                                    expandedDays = if (bucket.dayUtcMillis in expandedDays) {
                                        expandedDays - bucket.dayUtcMillis
                                    } else {
                                        expandedDays + bucket.dayUtcMillis
                                    }
                                    if (selectedDayMillis == bucket.dayUtcMillis) {
                                        selectedDayMillis = null
                                    }
                                },
                            )
                        }
                        if (isExpanded) {
                            items(
                                items = bucket.jobs,
                                key = { "grp_job_${it.id}" },
                                contentType = { "job_breakdown" },
                            ) { job ->
                                BreakdownRowCard(job = job, maxCharged = summary.totalCharged.coerceAtLeast(1.0))
                            }
                            item(key = "grp_open_${bucket.dayUtcMillis}", contentType = "open_day") {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    OpenFullDayChip(
                                        dateLabel = CommissionMath.formatDayMonth(bucket.dayUtcMillis),
                                        onClick = { onJumpToDay(bucket.dayUtcMillis) },
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (summary.jobs.isEmpty()) {
                item {
                    EmptySummaryCard(
                        periodLabel = summary.periodLabel,
                        isEmployee = !isBoss,
                        onAddJob = onAddJob,
                    )
                }
            } else {
                items(
                    items = summary.jobs,
                    key = { it.id },
                    contentType = { "job_breakdown" },
                ) { job ->
                    BreakdownRowCard(job = job, maxCharged = summary.totalCharged.coerceAtLeast(1.0))
                }
            }

            // Employee-only Daily History section (shown in Day view to avoid duplicating Week/Month groups)
            if (!isBoss && periodFilter == PeriodFilter.DAY && employeeDailyHistory.isNotEmpty()) {
                item(contentType = "history_header") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        LiquidGlassIconBox(
                            size = 34.dp,
                            isAccent = true,
                            elevation = 0.dp,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = "Historial por día (solo empleado)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }

                items(
                    items = employeeDailyHistory,
                    key = { "day_${it.dayUtcMillis}" },
                    contentType = { "daily_history" },
                ) { day ->
                    DailyHistoryCard(
                        day = day,
                        onClick = { onJumpToDay(day.dayUtcMillis) },
                    )
                }
            }
        }
    }
}

@Composable
fun DailyResetBanner(
    dateLabel: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("boss_daily_reset_banner"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier
                .liquidGlass(
                    shape = CircleShape,
                    isAccent = true,
                    tintColor = MaterialTheme.colorScheme.secondaryContainer,
                    elevation = 2.dp,
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.RestartAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HeroTotalsCard(
    summary: PeriodSummary,
    heroTitle: String,
    chargedTitle: String,
) {
    val onHero = MaterialTheme.colorScheme.onPrimary
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val gradient = remember(primary, tertiary) {
        Brush.linearGradient(
            colors = listOf(
                primary,
                primary.copy(alpha = 0.92f),
                tertiary,
            )
        )
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = heroTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = onHero.copy(alpha = 0.82f),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = CommissionMath.formatCurrency(summary.totalCommission),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = onHero,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = onHero.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = CommissionMath.formatPercent(summary.effectiveRatePct),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = onHero,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(onHero.copy(alpha = 0.2f)),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HeroMetric(
                        label = chargedTitle,
                        value = CommissionMath.formatCurrency(summary.totalCharged),
                        contentColor = onHero,
                        modifier = Modifier.weight(1.4f),
                    )
                    HeroMetric(
                        label = "Revisados",
                        value = summary.reviewedCount.toString(),
                        contentColor = onHero,
                        modifier = Modifier.weight(0.8f),
                    )
                    HeroMetric(
                        label = "Pendientes",
                        value = summary.pendingCount.toString(),
                        contentColor = onHero,
                        modifier = Modifier.weight(0.8f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetric(
    label: String,
    value: String,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor.copy(alpha = 0.76f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum"
            ),
            color = contentColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DailyHistoryCard(
    day: DailyBreakdown,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = appCardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_history_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = day.dateLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${day.jobCount} trabajo(s) · Cobrado ${CommissionMath.formatCurrency(day.totalCharged)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Comisión",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = CommissionMath.formatCurrency(day.totalCommission),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun BreakdownRowCard(job: JobRecord, maxCharged: Double) {
    val isReviewed = job.statusEnum == JobStatus.REVIEWED
    val commissionBase = if (job.partCost > 0.0) job.netAmount else job.totalCharged
    val shareFraction = remember(commissionBase, job.commissionEarned) {
        if (commissionBase > 0.0) (job.commissionEarned / commissionBase).toFloat().coerceIn(0f, 1f) else 0f
    }
    val weightFraction = (job.totalCharged / maxCharged).toFloat().coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = appCardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = job.description,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = CommissionMath.formatShortDate(job.jobDateMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusChip(status = job.statusEnum)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = "Cobrado",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CommissionMath.formatCurrency(job.totalCharged),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    val commLabel = when (job.commissionTypeEnum) {
                        CommissionType.PERCENTAGE -> "Comisión (${CommissionMath.formatPercent(job.commissionRate)})"
                        CommissionType.FIXED -> "Comisión fija"
                        CommissionType.NONE -> "Sin asignar"
                    }
                    Text(
                        text = commLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CommissionMath.formatCurrency(job.commissionEarned),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isReviewed) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (job.partCost > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Gasto pieza: ${CommissionMath.formatCurrency(job.partCost)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = "Neto: ${CommissionMath.formatCurrency(job.netAmount)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (job.photoBase64s.isNotEmpty()) {
                JobPhotoThumbnailsRow(
                    photosBase64 = job.photoBase64s,
                    thumbSize = 54.dp,
                )
            }

            // Proportional visual bar (commission vs net/charged)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (weightFraction > 0f && shareFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(shareFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
    }
}

@Composable
fun StatusChip(status: JobStatus, modifier: Modifier = Modifier) {
    val isReviewed = status == JobStatus.REVIEWED
    val bgColor = if (isReviewed) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.secondaryContainer
    val fgColor = if (isReviewed) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSecondaryContainer

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (isReviewed) Icons.Outlined.CheckCircle else Icons.Outlined.HourglassTop,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun EmptySummaryCard(
    periodLabel: String,
    isEmployee: Boolean,
    onAddJob: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = appCardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidGlassIconBox(
                size = 60.dp,
                isAccent = true,
                elevation = 0.dp,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = if (isEmployee) "Sin trabajos en este periodo" else "Sin trabajos hoy",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (isEmployee) {
                    "No hay registros en $periodLabel. Registra tu primer servicio para calcular tu comisión diaria."
                } else {
                    "El panel del jefe se reinicia cada día. Cuando el empleado registre trabajos hoy ($periodLabel), aparecerán aquí."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isEmployee) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onAddJob,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                    Text("  Registrar trabajo")
                }
            }
        }
    }
}
