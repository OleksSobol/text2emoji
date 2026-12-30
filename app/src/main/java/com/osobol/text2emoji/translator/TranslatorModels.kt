package com.osobol.text2emoji.translator

/**
 * Controls how the translated output is displayed and copied to the clipboard.
 */
enum class TranslationMode {
    EMOJI_ONLY,
    TEXT_AND_EMOJI
}

/**
 * Represents a single matched piece of input text (a phrase, word, or punctuation mark).
 *
 * @property original The original text slice from the user's input.
 * @property emoji The currently selected emoji (null if no emoji matched).
 * @property alternatives Other candidate emojis so the user can tap to swap later.
 */
data class TranslatedToken(
    val original: String,
    val emoji: String?,
    val alternatives: List<String> = emptyList()
)

/**
 * Full result of translating a piece of text.
 */
data class TranslationResult(
    val originalText: String,
    val mode: TranslationMode,
    val tokens: List<TranslatedToken>
) {
    /**
     * Renders the result into the final string that gets previewed and copied to the clipboard.
     */
    fun toDisplayString(): String = when (mode) {
        TranslationMode.EMOJI_ONLY -> tokens
            .mapNotNull { it.emoji }
            .joinToString("")

        TranslationMode.TEXT_AND_EMOJI -> tokens
            .joinToString(" ") { token ->
                val emoji = token.emoji
                if (emoji != null) {
                    if (token.original.all { !it.isLetterOrDigit() }) emoji
                    else "${token.original} $emoji"
                } else {
                    token.original
                }
            }
            .trim()
    }
}

/**
 * Pluggable contract for any text-to-emoji engine.
 *
 * Keeping this as an interface lets us swap in an offline AI engine later
 * (Phase 5) without changing the UI or floating bubble code.
 */
interface EmojiTranslator {
    fun translate(text: String, mode: TranslationMode = TranslationMode.EMOJI_ONLY): TranslationResult
}
