package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CommissionMath
import com.example.data.CommissionRepository
import com.example.data.JobRecord
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobFormSheet(
    existingJob: JobRecord?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        jobDateMillis: Long,
        description: String,
        totalCharged: Double,
        partCost: Double,
        photoBase64s: List<String>,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedDateMillis by remember(existingJob) {
        mutableLongStateOf(
            existingJob?.jobDateMillis?.takeIf { it > 0L }
                ?: CommissionMath.todayUtcMidnightMillis()
        )
    }
    var description by remember(existingJob) {
        mutableStateOf(existingJob?.description.orEmpty())
    }
    var amountText by remember(existingJob) {
        mutableStateOf(
            existingJob?.totalCharged?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var partCostText by remember(existingJob) {
        mutableStateOf(
            existingJob?.partCost?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var photos by remember(existingJob) {
        mutableStateOf(existingJob?.photoBase64s.orEmpty().take(CommissionRepository.MAX_JOB_PHOTOS))
    }
    var isProcessingPhotos by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val remainingSlots = (CommissionRepository.MAX_JOB_PHOTOS - photos.size).coerceAtLeast(0)

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = CommissionRepository.MAX_JOB_PHOTOS),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isProcessingPhotos = true
                errorText = null
                val slotsLeft = (CommissionRepository.MAX_JOB_PHOTOS - photos.size).coerceAtLeast(0)
                val encoded = uris.take(slotsLeft).mapNotNull { uri ->
                    JobPhotoUtils.encodeUriToBase64(context, uri)
                }
                if (encoded.isEmpty()) {
                    errorText = "No se pudo procesar la foto seleccionada."
                } else {
                    photos = (photos + encoded).take(CommissionRepository.MAX_JOB_PHOTOS)
                }
                isProcessingPhotos = false
            }
        }
    }

    val singlePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhotos = true
                errorText = null
                val encoded = JobPhotoUtils.encodeUriToBase64(context, uri)
                if (encoded == null) {
                    errorText = "No se pudo procesar la foto seleccionada."
                } else if (photos.size < CommissionRepository.MAX_JOB_PHOTOS) {
                    photos = photos + encoded
                }
                isProcessingPhotos = false
            }
        }
    }

    val parsedAmountPreview = CommissionMath.parsePositiveDouble(amountText) ?: 0.0
    val parsedPartPreview = CommissionMath.parsePositiveDouble(partCostText) ?: 0.0
    val netPreview = CommissionMath.roundMoney((parsedAmountPreview - parsedPartPreview).coerceAtLeast(0.0))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (existingJob == null) "Registrar trabajo" else "Editar trabajo",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("job_date_picker_button"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("Fecha del trabajo")
                    }
                    Text(
                        text = CommissionMath.formatShortDate(selectedDateMillis),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(300); errorText = null },
                label = { Text("Descripción del trabajo o servicio") },
                placeholder = { Text("Ej. Cambio de pantalla o instalación eléctrica") },
                minLines = 2,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("job_description_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.take(14); errorText = null },
                    label = { Text("Cobrado") },
                    placeholder = { Text("0.00") },
                    prefix = { Text("$") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("job_amount_input"),
                )
                OutlinedTextField(
                    value = partCostText,
                    onValueChange = { partCostText = it.take(14); errorText = null },
                    label = { Text("Gasto pieza") },
                    placeholder = { Text("0.00") },
                    prefix = { Text("$") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Build,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("job_part_cost_input"),
                )
            }

            if (parsedPartPreview > 0.0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Neto (cobrado − pieza):",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = CommissionMath.formatCurrency(netPreview),
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Evidence photos section (max 2, zero-permission Android Photo Picker)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fotos del trabajo (opcional)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${photos.size} de ${CommissionRepository.MAX_JOB_PHOTOS} fotos adjuntas",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (remainingSlots > 0) {
                            OutlinedButton(
                                onClick = {
                                    val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    if (remainingSlots >= 2) {
                                        multiPhotoPicker.launch(req)
                                    } else {
                                        singlePhotoPicker.launch(req)
                                    }
                                },
                                enabled = !isBusy && !isProcessingPhotos,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("job_add_photo_button"),
                            ) {
                                if (isProcessingPhotos) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.AddPhotoAlternate,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text("  Subir")
                            }
                        }
                    }

                    if (photos.isNotEmpty()) {
                        JobPhotoThumbnailsRow(
                            photosBase64 = photos,
                            thumbSize = 72.dp,
                            onRemoveIndex = { idx ->
                                photos = photos.filterIndexed { i, _ -> i != idx }
                            },
                        )
                    }
                }
            }

            // Status pill indicator (new jobs start as Pendiente until Boss approves)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.HourglassTop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Estado: Pendiente",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = "Pasará a Revisado cuando el jefe asigne y apruebe la comisión.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            if (!errorText.isNullOrBlank()) {
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isBusy && !isProcessingPhotos,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp),
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        val trimmed = description.trim()
                        val amount = CommissionMath.parsePositiveDouble(amountText)
                        val partCost = if (partCostText.trim().isEmpty()) 0.0
                        else CommissionMath.parsePositiveDouble(partCostText)
                        when {
                            trimmed.length < 2 ->
                                errorText = "Describe el trabajo realizado (mínimo 2 caracteres)."
                            amount == null || amount <= 0.0 ->
                                errorText = "Ingresa un monto cobrado mayor a 0."
                            amount > 100_000_000.0 ->
                                errorText = "El monto ingresado excede el límite permitido."
                            partCost == null || partCost < 0.0 ->
                                errorText = "Ingresa un gasto de pieza válido (0 o más)."
                            partCost > 100_000_000.0 ->
                                errorText = "El gasto de pieza excede el límite permitido."
                            else -> onSave(selectedDateMillis, trimmed, amount, partCost, photos)
                        }
                    },
                    enabled = !isBusy && !isProcessingPhotos,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 50.dp)
                        .testTag("save_job_button"),
                ) {
                    Text(if (existingJob == null) "Guardar trabajo" else "Guardar cambios")
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedDateMillis = it }
                        showDatePicker = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancelar")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
