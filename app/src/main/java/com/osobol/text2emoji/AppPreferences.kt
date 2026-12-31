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

    fun loadBubbleSizeDp(): Float {
        return prefs.getFloat(KEY_BUBBLE_SIZE_DP, DEFAULT_BUBBLE_SIZE_DP)
            .coerceIn(MIN_BUBBLE_SIZE_DP, MAX_BUBBLE_SIZE_DP)
    }

    fun saveBubbleSizeDp(sizeDp: Float) {
        prefs.edit()
            .putFloat(KEY_BUBBLE_SIZE_DP, sizeDp.coerceIn(MIN_BUBBLE_SIZE_DP, MAX_BUBBLE_SIZE_DP))
            .apply()
    }

    fun loadBubbleOpacity(): Float {
        return prefs.getFloat(KEY_BUBBLE_OPACITY, DEFAULT_BUBBLE_OPACITY)
            .coerceIn(MIN_BUBBLE_OPACITY, MAX_BUBBLE_OPACITY)
    }

    fun saveBubbleOpacity(opacity: Float) {
        prefs.edit()
            .putFloat(KEY_BUBBLE_OPACITY, opacity.coerceIn(MIN_BUBBLE_OPACITY, MAX_BUBBLE_OPACITY))
            .apply()
    }

    companion object {
        const val MIN_BUBBLE_SIZE_DP = 44f
        const val MAX_BUBBLE_SIZE_DP = 76f
        const val DEFAULT_BUBBLE_SIZE_DP = 56f

        const val MIN_BUBBLE_OPACITY = 0.4f
        const val MAX_BUBBLE_OPACITY = 1.0f
        const val DEFAULT_BUBBLE_OPACITY = 1.0f

        private const val PREFS_NAME = "text2emoji_prefs"
        private const val KEY_MODE = "default_mode"
        private const val KEY_THEME = "app_theme"
        private const val KEY_HISTORY = "recent_history"
        private const val KEY_BUBBLE_SIZE_DP = "bubble_size_dp"
        private const val KEY_BUBBLE_OPACITY = "bubble_opacity"
        // Rare delimiter so normal spaces and emojis inside history items are never split.
        private const val HISTORY_SEPARATOR = "\u001F"
    }
}
