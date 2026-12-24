package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.ui.theme.AppWallpaper
import com.example.ui.theme.WallpaperConfig
import java.io.File

@Composable
fun AppWallpaperBackground(
    config: WallpaperConfig,
    modifier: Modifier = Modifier,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val dotColor = MaterialTheme.colorScheme.primary
    val intensity = config.intensity.coerceIn(0.25f, 1f)

    Box(modifier = modifier.background(bgColor)) {
        when (config.wallpaper) {
            AppWallpaper.DEFAULT -> {
                // Background color already drawn by parent Box
            }

            AppWallpaper.AURORA -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width.coerceAtLeast(1f)
                    val h = size.height.coerceAtLeast(1f)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                primaryContainer.copy(alpha = 0.72f * intensity),
                                bgColor,
                                tertiaryContainer.copy(alpha = 0.65f * intensity),
                            ),
                            start = Offset.Zero,
                            end = Offset(w, h),
                        ),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryContainer.copy(alpha = 0.6f * intensity),
                                bgColor.copy(alpha = 0f),
                            ),
                            center = Offset(w * 0.15f, h * 0.18f),
                            radius = maxOf(w, h) * 0.55f,
                        ),
                        radius = maxOf(w, h) * 0.55f,
                        center = Offset(w * 0.15f, h * 0.18f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                secondaryContainer.copy(alpha = 0.55f * intensity),
                                bgColor.copy(alpha = 0f),
                            ),
                            center = Offset(w * 0.88f, h * 0.78f),
                            radius = maxOf(w, h) * 0.5f,
                        ),
                        radius = maxOf(w, h) * 0.5f,
                        center = Offset(w * 0.88f, h * 0.78f),
                    )
                }
            }

            AppWallpaper.GRID -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryContainer.copy(alpha = 0.35f * intensity),
                                bgColor,
                                tertiaryContainer.copy(alpha = 0.25f * intensity),
                            ),
                        ),
                    )
                    val spacingPx = 22.dp.toPx()
                    val dotRadius = 1.6.dp.toPx()
                    val dotAlpha = (0.14f + 0.22f * intensity).coerceIn(0f, 0.4f)
                    val tint = dotColor.copy(alpha = dotAlpha)
                    var y = spacingPx / 2f
                    while (y < size.height) {
                        var x = spacingPx / 2f
                        while (x < size.width) {
                            drawCircle(
                                color = tint,
                                radius = dotRadius,
                                center = Offset(x, y),
                            )
                            x += spacingPx
                        }
                        y += spacingPx
                    }
                }
            }

            AppWallpaper.EMERALD -> {
                ImageWallpaperLayer(
                    model = R.drawable.img_wallpaper_emerald_1798136137679,
                    previewDrawableRes = R.drawable.img_wallpaper_emerald_1798136137679,
                    intensity = intensity,
                )
            }

            AppWallpaper.SAND -> {
                ImageWallpaperLayer(
                    model = R.drawable.img_wallpaper_sand_1798136138384,
                    previewDrawableRes = R.drawable.img_wallpaper_sand_1798136138384,
                    intensity = intensity,
                )
            }

            AppWallpaper.NIGHT -> {
                ImageWallpaperLayer(
                    model = R.drawable.img_wallpaper_night_1798136137950,
                    previewDrawableRes = R.drawable.img_wallpaper_night_1798136137950,
                    intensity = intensity,
                )
            }

            AppWallpaper.CUSTOM -> {
                val customFile = remember(config.customImagePath) {
                    config.customImagePath?.let(::File)?.takeIf { it.exists() }
                }
                if (customFile != null) {
                    ImageWallpaperLayer(
                        model = customFile,
                        previewDrawableRes = null,
                        intensity = intensity,
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageWallpaperLayer(
    model: Any,
    previewDrawableRes: Int?,
    intensity: Float,
) {
    val context = LocalContext.current
    val bgColor = MaterialTheme.colorScheme.background
    val previewPainter = if (LocalInspectionMode.current && previewDrawableRes != null) {
        painterResource(previewDrawableRes)
    } else {
        null
    }
    val imageRequest = remember(context, model) {
        ImageRequest.Builder(context)
            .data(model)
            .size(720, 1280)
            .precision(Precision.INEXACT)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .crossfade(200)
            .build()
    }
    // Veil keeps foreground titles and cards legible in both light & dark modes
    val veilAlpha = (0.82f - 0.58f * intensity).coerceIn(0.20f, 0.72f)

    Box(modifier = Modifier.fillMaxSize()) {
        AsyncImage(
            model = imageRequest,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor.copy(alpha = veilAlpha)),
        )
    }
}
