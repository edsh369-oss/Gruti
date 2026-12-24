package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserRole
import com.example.data.Workspace
import com.example.ui.components.LiquidGlassIconBox
import com.example.ui.theme.appCardColor

@Composable
fun TeamScreen(
    workspace: Workspace,
    currentUserId: String,
    activeRole: UserRole,
    isBusy: Boolean,
    onSwitchRole: (UserRole) -> Unit,
    onRequestBossAuth: () -> Unit,
    onCopyInviteCode: (String) -> Unit,
    onShareInviteCode: (Workspace) -> Unit,
    onJoinWorkspace: (code: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var joinCode by remember { mutableStateOf("") }
    val isSoloOwner = workspace.isSoloOwner(currentUserId)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Active role switcher card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = appCardColor(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Rol activo",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (isSoloOwner) {
                            Text(
                                text = "Para cambiar de Empleado a Jefe se solicitará iniciar sesión con Google.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = activeRole == UserRole.EMPLOYEE,
                                    onClick = { onSwitchRole(UserRole.EMPLOYEE) },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                                    icon = { Icon(Icons.Outlined.Badge, null, Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("switch_role_employee"),
                                ) {
                                    Text("Empleado")
                                }
                                SegmentedButton(
                                    selected = activeRole == UserRole.BOSS,
                                    onClick = {
                                        if (activeRole != UserRole.BOSS) {
                                            onRequestBossAuth()
                                        }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                                    icon = { Icon(Icons.Outlined.SupervisorAccount, null, Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("switch_role_boss"),
                                ) {
                                    Text("Jefe")
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LiquidGlassIconBox(
                                        size = 40.dp,
                                        isAccent = true,
                                        elevation = 0.dp,
                                    ) {
                                        Icon(
                                            imageVector = if (activeRole == UserRole.BOSS) Icons.Outlined.SupervisorAccount
                                            else Icons.Outlined.Badge,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Conectado como ${activeRole.label}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            text = "Empleado: ${workspace.employeeName.ifBlank { "Pendiente" }} · Jefe: ${workspace.bossName.ifBlank { "Pendiente" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                            }
                            if (activeRole == UserRole.EMPLOYEE) {
                                OutlinedButton(
                                    onClick = onRequestBossAuth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("team_switch_to_boss_auth_button"),
                                ) {
                                    Icon(Icons.Outlined.SupervisorAccount, null, Modifier.size(18.dp))
                                    Text("  Iniciar sesión como Jefe")
                                }
                            }
                        }
                    }
                }
            }

            // Invite code sharing card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = appCardColor(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Código para vincular equipo",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Comparte este código con tu ${if (workspace.bossUid.isBlank()) "jefe" else "empleado"} para que ambos trabajen sobre la misma lista sincronizada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = workspace.inviteCode,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    letterSpacing = 6.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onCopyInviteCode(workspace.inviteCode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_invite_code_button"),
                            ) {
                                Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp))
                                Text("  Copiar")
                            }
                            Button(
                                onClick = { onShareInviteCode(workspace) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("share_invite_code_button"),
                            ) {
                                Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                                Text("  Invitar")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Empleado: ${workspace.employeeName.ifBlank { "Sin vincular" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Jefe: ${workspace.bossName.ifBlank { "Sin vincular" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Join another workspace card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = appCardColor(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Unirme a otro equipo",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = joinCode,
                            onValueChange = {
                                joinCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12)
                            },
                            label = { Text("Código de invitación") },
                            placeholder = { Text("Ej. K7M2P9") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(
                            onClick = {
                                if (joinCode.length >= 6) {
                                    onJoinWorkspace(joinCode)
                                    joinCode = ""
                                }
                            },
                            enabled = !isBusy && joinCode.length >= 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.GroupAdd, null, Modifier.size(18.dp))
                            Text("  Vincular código")
                        }
                    }
                }
            }
        }
    }
}
