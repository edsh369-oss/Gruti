package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CommissionMath
import com.example.data.UserRole

@Composable
fun WorkspaceSetupScreen(
    userName: String,
    isBusy: Boolean,
    onCreateWorkspace: (name: String, role: UserRole, defaultPct: Double) -> Unit,
    onJoinWorkspace: (code: String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var modeIndex by remember { mutableStateOf(0) } // 0 = Crear, 1 = Unirse
    var selectedRole by remember { mutableStateOf(UserRole.EMPLOYEE) }
    var workspaceName by remember { mutableStateOf("") }
    var defaultPctText by remember { mutableStateOf("15") }
    var inviteCode by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hola, ${userName.substringBefore(' ').ifBlank { "bienvenido" }}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Configura tu espacio de trabajo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("setup_sign_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Cerrar sesión",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = modeIndex == 0,
                    onClick = { modeIndex = 0; validationError = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Outlined.WorkOutline, null, Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("setup_mode_create"),
                ) {
                    Text("Crear espacio")
                }
                SegmentedButton(
                    selected = modeIndex == 1,
                    onClick = { modeIndex = 1; validationError = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Outlined.GroupAdd, null, Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("setup_mode_join"),
                ) {
                    Text("Tengo un código")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (modeIndex == 0) {
                        Text(
                            text = "Elige tu rol principal",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RoleOptionCard(
                                icon = Icons.Outlined.Badge,
                                title = "Empleado",
                                subtitle = "Registro trabajos y veo mis comisiones",
                                selected = selectedRole == UserRole.EMPLOYEE,
                                onClick = { selectedRole = UserRole.EMPLOYEE },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("setup_role_employee"),
                            )
                            RoleOptionCard(
                                icon = Icons.Outlined.SupervisorAccount,
                                title = "Jefe",
                                subtitle = "Reviso trabajos y apruebo comisiones",
                                selected = selectedRole == UserRole.BOSS,
                                onClick = { selectedRole = UserRole.BOSS },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("setup_role_boss"),
                            )
                        }

                        OutlinedTextField(
                            value = workspaceName,
                            onValueChange = { workspaceName = it.take(80); validationError = null },
                            label = { Text("Nombre del negocio o equipo") },
                            placeholder = { Text("Ej. Servicios Eléctricos López") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("workspace_name_input"),
                        )

                        OutlinedTextField(
                            value = defaultPctText,
                            onValueChange = { defaultPctText = it.take(6); validationError = null },
                            label = { Text("Comisión sugerida (%)") },
                            placeholder = { Text("15") },
                            suffix = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            supportingText = { Text("Podrás cambiarla en cada trabajo al revisar.") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("workspace_default_pct_input"),
                        )

                        Text(
                            text = "Mientras trabajes solo, también podrás alternar entre Empleado y Jefe para probar ambos paneles.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "Unirse a un equipo",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Pide el código de 6 caracteres a tu empleado o jefe para compartir la lista de trabajos y comisiones en vivo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = inviteCode,
                            onValueChange = {
                                inviteCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12)
                                validationError = null
                            },
                            label = { Text("Código de invitación") },
                            placeholder = { Text("Ej. AB3K9M") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invite_code_input"),
                        )
                    }

                    if (!validationError.isNullOrBlank()) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Button(
                        onClick = {
                            if (modeIndex == 0) {
                                val trimmed = workspaceName.trim()
                                val pct = CommissionMath.parsePositiveDouble(defaultPctText)
                                if (trimmed.isEmpty()) {
                                    validationError = "Escribe un nombre para el espacio de trabajo."
                                } else if (pct == null || pct > 100.0) {
                                    validationError = "Ingresa un porcentaje válido entre 0 y 100."
                                } else {
                                    validationError = null
                                    onCreateWorkspace(trimmed, selectedRole, pct)
                                }
                            } else {
                                if (inviteCode.length < 6) {
                                    validationError = "Ingresa el código completo de al menos 6 caracteres."
                                } else {
                                    validationError = null
                                    onJoinWorkspace(inviteCode)
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("setup_submit_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(if (modeIndex == 0) "Crear y comenzar" else "Unirme ahora")
                        }
                    }

                    if (modeIndex == 1) {
                        OutlinedButton(
                            onClick = { modeIndex = 0; validationError = null },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text("Mejor crear mi propio espacio")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
