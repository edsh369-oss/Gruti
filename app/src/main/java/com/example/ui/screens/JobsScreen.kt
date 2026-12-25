package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CommissionMath
import com.example.data.CommissionType
import com.example.data.JobRecord
import com.example.data.JobStatus
import com.example.data.PeriodFilter
import com.example.data.PeriodSummary
import com.example.data.UserRole
import com.example.ui.components.JobPhotoThumbnailsRow
import com.example.ui.components.LiquidGlassIconBox
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.theme.appCardColor

@Composable
fun JobsScreen(
    summary: PeriodSummary,
    periodFilter: PeriodFilter,
    activeRole: UserRole,
    canReview: Boolean,
    defaultCommissionPct: Double,
    isBusy: Boolean,
    onFilterChange: (PeriodFilter) -> Unit,
    onAddJob: () -> Unit,
    onEditJob: (JobRecord) -> Unit,
    onDeleteJob: (JobRecord) -> Unit,
    onApproveJob: (job: JobRecord, type: CommissionType, rate: Double, fixed: Double, notes: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var statusFilter by remember { mutableStateOf<JobStatus?>(null) }
    var jobPendingDelete by remember { mutableStateOf<JobRecord?>(null) }

    val filteredJobs = remember(summary.jobs, statusFilter) {
        if (statusFilter == null) summary.jobs
        else summary.jobs.filter { it.statusEnum == statusFilter }
    }

    val isBossPanel = activeRole == UserRole.BOSS && canReview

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
                bottom = if (isBossPanel) 116.dp else 172.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Compact running period bar
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Total cobrado (${summary.periodLabel})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                            Text(
                                text = CommissionMath.formatCurrency(summary.totalCharged),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            if (summary.totalPartCost > 0.0) {
                                Text(
                                    text = "Piezas: ${CommissionMath.formatCurrency(summary.totalPartCost)} · Neto: ${CommissionMath.formatCurrency(summary.totalNet)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Comisiones",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                            Text(
                                text = CommissionMath.formatCurrency(summary.totalCommission),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (isBossPanel) {
                item {
                    DailyResetBanner(
                        dateLabel = summary.periodLabel,
                        subtitle = "Reinicio diario · Solo ves los trabajos de hoy",
                    )
                }
            } else {
                // Period filter quick row (Employee only)
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        PeriodFilter.entries.forEachIndexed { index, filter ->
                            SegmentedButton(
                                selected = periodFilter == filter,
                                onClick = { onFilterChange(filter) },
                                shape = SegmentedButtonDefaults.itemShape(index, PeriodFilter.entries.size),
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
            }

            // Status filter chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("Todos (${summary.jobs.size})") },
                    )
                    FilterChip(
                        selected = statusFilter == JobStatus.PENDING,
                        onClick = { statusFilter = JobStatus.PENDING },
                        label = { Text("Pendientes (${summary.pendingCount})") },
                    )
                    FilterChip(
                        selected = statusFilter == JobStatus.REVIEWED,
                        onClick = { statusFilter = JobStatus.REVIEWED },
                        label = { Text("Revisados (${summary.reviewedCount})") },
                    )
                }
            }

            // Section subtitle
            item {
                Text(
                    text = if (isBossPanel) {
                        "Panel de revisión: asigna % o monto fijo y aprueba cada trabajo"
                    } else {
                        "Tus trabajos registrados en este periodo"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }

            if (filteredJobs.isEmpty()) {
                item {
                    EmptyJobsCard(
                        isBossPanel = isBossPanel,
                        onAddJob = onAddJob,
                    )
                }
            } else {
                items(
                    items = filteredJobs,
                    key = { it.id },
                    contentType = { if (isBossPanel) "boss_job" else "employee_job" },
                ) { job ->
                    if (isBossPanel) {
                        BossReviewJobCard(
                            job = job,
                            defaultCommissionPct = defaultCommissionPct,
                            isBusy = isBusy,
                            onApprove = { type, rate, fixed, notes ->
                                onApproveJob(job, type, rate, fixed, notes)
                            },
                        )
                    } else {
                        EmployeeJobCard(
                            job = job,
                            onEdit = { onEditJob(job) },
                            onDelete = { jobPendingDelete = job },
                        )
                    }
                }
            }
        }
    }

    jobPendingDelete?.let { job ->
        AlertDialog(
            onDismissRequest = { jobPendingDelete = null },
            title = { Text("¿Eliminar trabajo?") },
            text = { Text("Se eliminará '${job.description}' por ${CommissionMath.formatCurrency(job.totalCharged)}.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteJob(job)
                        jobPendingDelete = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { jobPendingDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@Composable
private fun EmployeeJobCard(
    job: JobRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isPending = job.statusEnum == JobStatus.PENDING
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = appCardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("employee_job_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = job.description,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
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
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Cobrado al cliente",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CommissionMath.formatCurrency(job.totalCharged),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val commLabel = when (job.commissionTypeEnum) {
                        CommissionType.PERCENTAGE -> "Comisión ${CommissionMath.formatPercent(job.commissionRate)}"
                        CommissionType.FIXED -> "Comisión fija"
                        CommissionType.NONE -> "Por definir"
                    }
                    Text(
                        text = commLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (isPending) "—" else CommissionMath.formatCurrency(job.commissionEarned),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = if (isPending) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.primary,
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
                    thumbSize = 60.dp,
                )
            }

            if (job.bossNotes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Nota del jefe: ${job.bossNotes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }

            if (isPending) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassIconButton(
                        onClick = onEdit,
                        contentDescription = "Editar trabajo",
                        isAccent = true,
                        modifier = Modifier.testTag("edit_job_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    LiquidGlassIconButton(
                        onClick = onDelete,
                        contentDescription = "Eliminar trabajo",
                        tintColor = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.testTag("delete_job_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BossReviewJobCard(
    job: JobRecord,
    defaultCommissionPct: Double,
    isBusy: Boolean,
    onApprove: (CommissionType, Double, Double, String) -> Unit,
) {
    val isPending = job.statusEnum == JobStatus.PENDING
    var expanded by remember(job.id) { mutableStateOf(isPending) }
    LaunchedEffect(job.id, job.status) {
        if (job.statusEnum == JobStatus.REVIEWED) {
            expanded = false
        }
    }
    var commissionType by remember(job.id, job.commissionType) {
        mutableStateOf(
            if (job.commissionTypeEnum == CommissionType.NONE) CommissionType.PERCENTAGE
            else job.commissionTypeEnum
        )
    }
    var rateText by remember(job.id, job.commissionRate) {
        val initial = if (job.commissionRate > 0.0) job.commissionRate else defaultCommissionPct
        mutableStateOf(if (initial % 1.0 == 0.0) initial.toInt().toString() else initial.toString())
    }
    var fixedText by remember(job.id, job.commissionFixedAmount) {
        mutableStateOf(
            if (job.commissionFixedAmount > 0.0) {
                if (job.commissionFixedAmount % 1.0 == 0.0) job.commissionFixedAmount.toLong().toString()
                else job.commissionFixedAmount.toString()
            } else ""
        )
    }
    var bossNotes by remember(job.id, job.bossNotes) { mutableStateOf(job.bossNotes) }
    var localError by remember { mutableStateOf<String?>(null) }

    val liveCommission = remember(job.totalCharged, job.partCost, commissionType, rateText, fixedText) {
        val parsedRate = (CommissionMath.parsePositiveDouble(rateText) ?: 0.0).coerceIn(0.0, 100.0)
        val parsedFixed = CommissionMath.parsePositiveDouble(fixedText) ?: 0.0
        CommissionMath.calculateCommission(
            totalCharged = job.totalCharged,
            type = commissionType,
            ratePct = parsedRate,
            fixedAmount = parsedFixed,
            partCost = job.partCost,
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = appCardColor(),
        border = BorderStroke(
            width = if (isPending) 1.5.dp else 1.dp,
            color = if (isPending) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("boss_review_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = job.description,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${CommissionMath.formatShortDate(job.jobDateMillis)} · Cobrado: ${CommissionMath.formatCurrency(job.totalCharged)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (job.partCost > 0.0) {
                        Text(
                            text = "Gasto pieza: ${CommissionMath.formatCurrency(job.partCost)} · Neto: ${CommissionMath.formatCurrency(job.netAmount)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                StatusChip(status = job.statusEnum)
            }

            if (job.photoBase64s.isNotEmpty()) {
                JobPhotoThumbnailsRow(
                    photosBase64 = job.photoBase64s,
                    thumbSize = 60.dp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val commSummary = if (job.statusEnum == JobStatus.REVIEWED) {
                    val detail = if (job.commissionTypeEnum == CommissionType.PERCENTAGE) {
                        CommissionMath.formatPercent(job.commissionRate)
                    } else "Fijo"
                    "Comisión actual ($detail): ${CommissionMath.formatCurrency(job.commissionEarned)}"
                } else {
                    "Sin comisión aprobada"
                }
                Text(
                    text = commSummary,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = if (job.statusEnum == JobStatus.REVIEWED) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassIconButton(
                    onClick = { expanded = !expanded },
                    contentDescription = if (expanded) "Ocultar formulario" else "Editar comisión",
                    isAccent = expanded,
                    modifier = Modifier.testTag("toggle_review_expand"),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = commissionType == CommissionType.PERCENTAGE,
                            onClick = { commissionType = CommissionType.PERCENTAGE; localError = null },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                        ) {
                            Text("Porcentaje (%)")
                        }
                        SegmentedButton(
                            selected = commissionType == CommissionType.FIXED,
                            onClick = { commissionType = CommissionType.FIXED; localError = null },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                        ) {
                            Text("Monto fijo ($)")
                        }
                    }

                    if (commissionType == CommissionType.PERCENTAGE) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it.take(6); localError = null },
                            label = { Text("Porcentaje de comisión") },
                            suffix = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("boss_rate_input"),
                        )
                    } else {
                        OutlinedTextField(
                            value = fixedText,
                            onValueChange = { fixedText = it.take(12); localError = null },
                            label = { Text("Monto fijo de comisión") },
                            prefix = { Text("$") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("boss_fixed_input"),
                        )
                    }

                    OutlinedTextField(
                        value = bossNotes,
                        onValueChange = { bossNotes = it.take(300) },
                        label = { Text("Nota opcional") },
                        placeholder = { Text("Ej. Excelente entrega / bono incluido") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Comisión a pagar:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                if (commissionType == CommissionType.PERCENTAGE && job.partCost > 0.0) {
                                    Text(
                                        text = "Base neta: ${CommissionMath.formatCurrency(job.netAmount)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                            }
                            Text(
                                text = CommissionMath.formatCurrency(liveCommission),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    if (!localError.isNullOrBlank()) {
                        Text(
                            text = localError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Button(
                        onClick = {
                            if (commissionType == CommissionType.PERCENTAGE) {
                                val rate = CommissionMath.parsePositiveDouble(rateText)
                                if (rate == null || rate > 100.0) {
                                    localError = "Ingresa un porcentaje válido entre 0 y 100."
                                } else {
                                    onApprove(CommissionType.PERCENTAGE, rate, 0.0, bossNotes)
                                }
                            } else {
                                val fixed = CommissionMath.parsePositiveDouble(fixedText)
                                if (fixed == null || fixed > 100_000_000.0) {
                                    localError = "Ingresa un monto fijo válido."
                                } else {
                                    onApprove(CommissionType.FIXED, 0.0, fixed, bossNotes)
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("approve_and_save_button"),
                    ) {
                        Icon(Icons.Outlined.Check, null, Modifier.size(18.dp))
                        Text("  Aprobar y guardar")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyJobsCard(
    isBossPanel: Boolean,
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
                    imageVector = Icons.Outlined.WorkOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = if (isBossPanel) "Sin trabajos hoy" else "Aún no hay trabajos",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (isBossPanel) {
                    "Tu panel se reinicia cada día. Los trabajos registrados hoy aparecerán aquí listos para asignar comisión."
                } else {
                    "Pulsa el botón para registrar tu primer trabajo o servicio realizado."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!isBossPanel) {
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
