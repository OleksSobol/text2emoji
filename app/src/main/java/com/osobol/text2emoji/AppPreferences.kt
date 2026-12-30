package com.osobol.text2emoji

import android.content.Context
import com.osobol.text2emoji.translator.TranslationMode

enum class AppTheme(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

/**
 * Tiny SharedPreferences wrapper so the user's mode, theme, and recent history
 * survive closing and reopening the app.
 */
class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadMode(): TranslationMode {
        val savedName = prefs.getString(KEY_MODE, null)
        return TranslationMode.entries.firstOrNull { it.name == savedName }
            ?: TranslationMode.EMOJI_ONLY
    }

    fun saveMode(mode: TranslationMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
    }

    fun loadTheme(): AppTheme {
        val savedName = prefs.getString(KEY_THEME, null)
        return AppTheme.entries.firstOrNull { it.name == savedName }
            ?: AppTheme.SYSTEM
    }

    fun saveTheme(theme: AppTheme) {
        prefs.edit().putString(KEY_THEME, theme.name).apply()
    }

    fun loadHistory(): List<String> {
        val raw = prefs.getString(KEY_HISTORY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(HISTORY_SEPARATOR).filter { it.isNotBlank() }
    }

    fun saveHistory(items: List<String>) {
        prefs.edit().putString(KEY_HISTORY, items.joinToString(HISTORY_SEPARATOR)).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    private companion object {
        const val PREFS_NAME = "text2emoji_prefs"
        const val KEY_MODE = "default_mode"
        const val KEY_THEME = "app_theme"
        const val KEY_HISTORY = "recent_history"
        // Rare delimiter so normal spaces and emojis inside history items are never split.
        const val HISTORY_SEPARATOR = "\u001F"
    }
}
