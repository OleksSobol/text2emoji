package com.osobol.text2emoji.translator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DictionaryTranslatorTest {

    private val translator: EmojiTranslator = DictionaryTranslator()

    @Test
    fun translatesKnownPhraseAndPunctuation() {
        val result = translator.translate("What do you want?", TranslationMode.EMOJI_ONLY)
        assertEquals("🫵🙏❓", result.toDisplayString())
    }

    @Test
    fun handlesSlangPhraseShortcut() {
        val result = translator.translate("omw!", TranslationMode.EMOJI_ONLY)
        assertEquals("🏃💨❗", result.toDisplayString())
    }

    @Test
    fun handlesSingleWordSynonymsAndStemming() {
        val result = translator.translate("I'm running for coffee", TranslationMode.EMOJI_ONLY)
        assertEquals("🙋🏃☕", result.toDisplayString())
    }

    @Test
    fun textAndEmojiModeKeepsOriginalWords() {
        val result = translator.translate("love coffee!", TranslationMode.TEXT_AND_EMOJI)
        assertEquals("love ❤️ coffee ☕ ❗", result.toDisplayString())
    }

    @Test
    fun providesAlternativeEmojisForSwapping() {
        val result = translator.translate("happy", TranslationMode.EMOJI_ONLY)
        val token = result.tokens.single()
        assertEquals("😊", token.emoji)
        assertTrue(token.alternatives.contains("😄"))
        assertTrue(token.alternatives.contains("🥳"))
    }

    @Test
    fun blankInputReturnsEmptyString() {
        val result = translator.translate("   ", TranslationMode.EMOJI_ONLY)
        assertEquals("", result.toDisplayString())
    }

    @Test
    fun repeatsEmojiForTooMuchIntensifier() {
        val result = translator.translate("your dad is mad about too much coffee", TranslationMode.EMOJI_ONLY)
        assertEquals("👨😠☕☕☕", result.toDisplayString())
    }

    @Test
    fun handlesNegationPhrases() {
        val result = translator.translate("I'm not happy", TranslationMode.EMOJI_ONLY)
        assertEquals("🙋😔", result.toDisplayString())
    }

    @Test
    fun handlesExtendedStemmingSuffixes() {
        val result = translator.translate("happily babies", TranslationMode.EMOJI_ONLY)
        assertEquals("😊👶", result.toDisplayString())
    }

    @Test
    fun matchesPhrasesLongerThanFourWords() {
        val customDict = SeedEmojiDictionary.default.copy(
            phrases = SeedEmojiDictionary.default.phrases +
                ("let me know when you get home" to listOf("🏡💬"))
        )
        val longTranslator = DictionaryTranslator(customDict)
        val result = longTranslator.translate(
            "please let me know when you get home!",
            TranslationMode.EMOJI_ONLY
        )
        assertEquals("🙏🏡💬❗", result.toDisplayString())
    }

    @Test
    fun translatesExpletiveAndExpressiveSlang() {
        assertEquals("🤬❓", translator.translate("wtf", TranslationMode.EMOJI_ONLY).toDisplayString())
        assertEquals("🤬😈", translator.translate("fucking hell", TranslationMode.EMOJI_ONLY).toDisplayString())
        assertEquals("🐂💩👎", translator.translate("this bullshit sucks", TranslationMode.EMOJI_ONLY).toDisplayString())
    }
}
