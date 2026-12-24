package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.CommissionMath
import com.example.data.UserRole
import com.example.data.Workspace
import com.example.ui.components.LiquidGlassIconBox
import com.example.ui.components.WallpaperThumbnail
import com.example.ui.theme.DisplaySettings
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.WallpaperConfig
import com.example.ui.theme.appCardColor
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    workspace: Workspace,
    currentUserName: String,
    currentUserEmail: String,
    activeRole: UserRole,
    isBusy: Boolean,
    displaySettings: DisplaySettings,
    wallpaperConfig: WallpaperConfig,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onWallpaperIntensityChange: (Float) -> Unit,
    onSaveWorkspaceSettings: (name: String, defaultPct: Double) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var wsName by remember(workspace.id, workspace.name) { mutableStateOf(workspace.name) }
    var defaultPctText by remember(workspace.id, workspace.defaultCommissionPct) {
        mutableStateOf(
            if (workspace.defaultCommissionPct % 1.0 == 0.0) workspace.defaultCommissionPct.toInt().toString()
            else workspace.defaultCommissionPct.toString()
        )
    }
    var settingsError by remember { mutableStateOf<String?>(null) }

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
            // Pantalla y apariencia card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = appCardColor(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LiquidGlassIconBox(
                                size = 40.dp,
                                isAccent = true,
                                elevation = 0.dp,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "Pantalla y apariencia",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Tema, colores dinámicos y fondo de pantalla",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Tema de la aplicación",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                ThemeMode.entries.forEachIndexed { index, mode ->
                                    val icon = when (mode) {
                                        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                                        ThemeMode.LIGHT -> Icons.Outlined.LightMode
                                        ThemeMode.DARK -> Icons.Outlined.DarkMode
                                    }
                                    SegmentedButton(
                                        selected = displaySettings.themeMode == mode,
                                        onClick = { onThemeModeChange(mode) },
                                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                                        icon = {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        modifier = Modifier.testTag("settings_theme_${mode.id}"),
                                    ) {
                                        Text(
                                            text = mode.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Colores dinámicos",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = if (displaySettings.supportsDynamicColor) {
                                        "Adapta la paleta al tema del equipo (Material You)"
                                    } else {
                                        "Disponible en Android 12 o superior"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = displaySettings.dynamicColor && displaySettings.supportsDynamicColor,
                                onCheckedChange = onDynamicColorChange,
                                enabled = displaySettings.supportsDynamicColor,
                                modifier = Modifier.testTag("settings_dynamic_color_switch"),
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            ) {
                                WallpaperThumbnail(
                                    option = wallpaperConfig.wallpaper,
                                    customImagePath = wallpaperConfig.customImagePath,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Fondo de pantalla",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "${wallpaperConfig.wallpaper.label} · ${wallpaperConfig.wallpaper.subtitle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenWallpaperPicker,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_change_wallpaper_button"),
                            ) {
                                Icon(Icons.Outlined.Wallpaper, null, Modifier.size(18.dp))
                                Text("  Cambiar")
                            }
                        }

                        if (wallpaperConfig.isCustomActive) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Intensidad del fondo",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${(wallpaperConfig.intensity * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Slider(
                                        value = wallpaperConfig.intensity,
                                        onValueChange = onWallpaperIntensityChange,
                                        valueRange = 0.25f..1f,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("settings_wallpaper_intensity_slider"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Configuración del espacio card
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LiquidGlassIconBox(
                                size = 38.dp,
                                isAccent = true,
                                elevation = 0.dp,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Text(
                                text = "Configuración del espacio",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        OutlinedTextField(
                            value = wsName,
                            onValueChange = { wsName = it.take(80); settingsError = null },
                            label = { Text("Nombre del espacio") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = defaultPctText,
                            onValueChange = { defaultPctText = it.take(6); settingsError = null },
                            label = { Text("Porcentaje de comisión sugerido") },
                            suffix = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (!settingsError.isNullOrBlank()) {
                            Text(
                                text = settingsError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Button(
                            onClick = {
                                val pct = CommissionMath.parsePositiveDouble(defaultPctText)
                                if (wsName.trim().isEmpty()) {
                                    settingsError = "El nombre no puede estar vacío."
                                } else if (pct == null || pct > 100.0) {
                                    settingsError = "Ingresa un porcentaje válido (0 a 100)."
                                } else {
                                    onSaveWorkspaceSettings(wsName.trim(), pct)
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_workspace_settings_button"),
                        ) {
                            Icon(Icons.Outlined.Save, null, Modifier.size(18.dp))
                            Text("  Guardar cambios")
                        }
                    }
                }
            }

            // Cuenta y sesión card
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
                            text = "Cuenta",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                LiquidGlassIconBox(
                                    size = 46.dp,
                                    isAccent = true,
                                    elevation = 0.dp,
                                ) {
                                    Text(
                                        text = currentUserName.firstOrNull()?.uppercase() ?: "U",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Column {
                                    Text(
                                        text = currentUserName.ifBlank { "Usuario" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = currentUserEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Rol actual: ${activeRole.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("sign_out_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, null, Modifier.size(18.dp))
                                Text("  Salir")
                            }
                        }
                    }
                }
            }

            // Info card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = appCardColor(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiquidGlassIconBox(
                            size = 40.dp,
                            isAccent = false,
                            elevation = 0.dp,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Control de Comisiones · v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "El panel del Jefe se reinicia cada día; el historial completo permanece disponible para el Empleado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 4.dp)
                        .testTag("settings_author_signature"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Por: EDSH",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}
