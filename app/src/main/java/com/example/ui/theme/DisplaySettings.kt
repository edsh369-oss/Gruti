package com.example.ui.theme

import android.content.Context
import android.os.Build

enum class ThemeMode(
    val id: String,
    val label: String,
) {
    SYSTEM("system", "Sistema"),
    LIGHT("light", "Claro"),
    DARK("dark", "Oscuro");

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

data class DisplaySettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
) {
    val supportsDynamicColor: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}

class DisplayPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): DisplaySettings {
        val themeMode = ThemeMode.fromId(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.id))
        val dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
        return DisplaySettings(
            themeMode = themeMode,
            dynamicColor = dynamicColor,
        )
    }

    fun save(settings: DisplaySettings) {
        prefs.edit()
            .putString(KEY_THEME_MODE, settings.themeMode.id)
            .putBoolean(KEY_DYNAMIC_COLOR, settings.dynamicColor)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "display_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
    }
}
