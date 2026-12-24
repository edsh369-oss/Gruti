package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CommissionMath
import com.example.data.CommissionType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorSheet(
    defaultRatePct: Double,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember { mutableStateOf(CommissionType.PERCENTAGE) }
    var chargedText by remember { mutableStateOf("2500") }
    var rateText by remember {
        mutableStateOf(
            if (defaultRatePct % 1.0 == 0.0) defaultRatePct.toInt().toString()
            else defaultRatePct.toString()
        )
    }
    var fixedText by remember { mutableStateOf("350") }

    val charged = CommissionMath.parsePositiveDouble(chargedText) ?: 0.0
    val rate = (CommissionMath.parsePositiveDouble(rateText) ?: 0.0).coerceIn(0.0, 100.0)
    val fixed = CommissionMath.parsePositiveDouble(fixedText) ?: 0.0
    val commission = CommissionMath.calculateCommission(charged, mode, rate, fixed)
    val businessNet = (charged - commission).coerceAtLeast(0.0)
    val commissionFraction = if (charged > 0.0) (commission / charged).toFloat().coerceIn(0f, 1f) else 0f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Calculadora rápida",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = chargedText,
                onValueChange = { chargedText = it.take(12) },
                label = { Text("Monto cobrado al cliente") },
                prefix = { Text("$") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_charged_input"),
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = mode == CommissionType.PERCENTAGE,
                    onClick = { mode = CommissionType.PERCENTAGE },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) {
                    Text("Porcentaje (%)")
                }
                SegmentedButton(
                    selected = mode == CommissionType.FIXED,
                    onClick = { mode = CommissionType.FIXED },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) {
                    Text("Monto fijo ($)")
                }
            }

            if (mode == CommissionType.PERCENTAGE) {
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it.take(6) },
                    label = { Text("Porcentaje de comisión") },
                    suffix = { Text("%") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_rate_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(10, 15, 20, 25, 30).forEach { preset ->
                        FilterChip(
                            selected = rate == preset.toDouble(),
                            onClick = { rateText = preset.toString() },
                            label = { Text("$preset%") },
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = fixedText,
                    onValueChange = { fixedText = it.take(12) },
                    label = { Text("Monto fijo de comisión") },
                    prefix = { Text("$") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_fixed_input"),
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column {
                            Text(
                                text = "Comisión empleado",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = CommissionMath.formatCurrency(commission),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Resto negocio",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = CommissionMath.formatCurrency(businessNet),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    // Proportional split bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        if (commissionFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(commissionFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    }
                    Text(
                        text = "Representa ${CommissionMath.formatPercent(commissionFraction * 100.0)} del cobro total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("Listo")
            }
        }
    }
}
