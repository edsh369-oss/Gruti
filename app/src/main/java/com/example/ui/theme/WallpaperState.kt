package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class AppWallpaper(
    val id: String,
    val label: String,
    val subtitle: String,
) {
    DEFAULT("default", "Tema", "Color del equipo"),
    AURORA("aurora", "Aurora", "Degradado dinámico"),
    GRID("grid", "Malla", "Puntos suaves"),
    EMERALD("emerald", "Seda verde", "Ondas esmeralda"),
    SAND("sand", "Arena", "Curvas cálidas"),
    NIGHT("night", "Noche", "Auroras oscuras"),
    CUSTOM("custom", "Mi foto", "Desde galería");

    companion object {
        fun fromId(id: String?): AppWallpaper = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

data class WallpaperConfig(
    val wallpaper: AppWallpaper = AppWallpaper.DEFAULT,
    val customImagePath: String? = null,
    val intensity: Float = 0.75f,
) {
    val isCustomActive: Boolean
        get() = wallpaper != AppWallpaper.DEFAULT
}

val LocalWallpaperActive = compositionLocalOf { false }

@Composable
fun appCardColor(): Color {
    return if (LocalWallpaperActive.current) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surface
    }
}

class WallpaperPreferences(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): WallpaperConfig {
        val wallpaper = AppWallpaper.fromId(prefs.getString(KEY_WALLPAPER_ID, AppWallpaper.DEFAULT.id))
        val customPath = prefs.getString(KEY_CUSTOM_PATH, null)?.takeIf { File(it).exists() }
        val resolvedWallpaper = if (wallpaper == AppWallpaper.CUSTOM && customPath == null) {
            AppWallpaper.DEFAULT
        } else {
            wallpaper
        }
        val intensity = prefs.getFloat(KEY_INTENSITY, 0.75f).coerceIn(0.25f, 1f)
        return WallpaperConfig(
            wallpaper = resolvedWallpaper,
            customImagePath = customPath,
            intensity = intensity,
        )
    }

    fun save(config: WallpaperConfig) {
        prefs.edit()
            .putString(KEY_WALLPAPER_ID, config.wallpaper.id)
            .putString(KEY_CUSTOM_PATH, config.customImagePath)
            .putFloat(KEY_INTENSITY, config.intensity.coerceIn(0.25f, 1f))
            .apply()
    }

    suspend fun saveCustomPhoto(uri: Uri, previousPath: String?): String? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxDim = 1440
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val outFile = File(appContext.filesDir, "custom_wallpaper_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            bitmap.recycle()

            if (!previousPath.isNullOrBlank() && previousPath != outFile.absolutePath) {
                runCatching { File(previousPath).delete() }
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "wallpaper_prefs"
        private const val KEY_WALLPAPER_ID = "wallpaper_id"
        private const val KEY_CUSTOM_PATH = "custom_path"
        private const val KEY_INTENSITY = "intensity"
    }
}
