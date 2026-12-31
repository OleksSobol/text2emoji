package com.osobol.text2emoji

import android.content.Intent
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.osobol.text2emoji.translator.CldrDictionaryLoader
import com.osobol.text2emoji.translator.DictionaryTranslator
import com.osobol.text2emoji.translator.TranslationMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppIntegrationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun loadsAssetsWithPopularPhrasesPriority() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dict = CldrDictionaryLoader.load(context)
        val translator = DictionaryTranslator(dict)

        assertTrue(dict.words.size > 3000)
        assertTrue(dict.phrases.size > 2000)

        val longPhrase = translator.translate(
            "let me know when you get home",
            TranslationMode.EMOJI_ONLY
        )
        assertEquals("🏡💬", longPhrase.toDisplayString())

        val everyday = translator.translate(
            "your dad is mad about too much laundry",
            TranslationMode.EMOJI_ONLY
        )
        assertEquals("👨😠🧺🧺🧺", everyday.toDisplayString())
    }

    @Test
    fun appPreferencesClampsBubbleSettings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = AppPreferences(context)
        val prevSize = prefs.loadBubbleSizeDp()
        val prevOpacity = prefs.loadBubbleOpacity()

        try {
            prefs.saveBubbleSizeDp(120f)
            assertEquals(AppPreferences.MAX_BUBBLE_SIZE_DP, prefs.loadBubbleSizeDp(), 0.01f)

            prefs.saveBubbleSizeDp(10f)
            assertEquals(AppPreferences.MIN_BUBBLE_SIZE_DP, prefs.loadBubbleSizeDp(), 0.01f)

            prefs.saveBubbleOpacity(2.0f)
            assertEquals(AppPreferences.MAX_BUBBLE_OPACITY, prefs.loadBubbleOpacity(), 0.01f)

            prefs.saveBubbleOpacity(0.1f)
            assertEquals(AppPreferences.MIN_BUBBLE_OPACITY, prefs.loadBubbleOpacity(), 0.01f)
        } finally {
            prefs.saveBubbleSizeDp(prevSize)
            prefs.saveBubbleOpacity(prevOpacity)
        }
    }

    @Test
    fun sampleChipsTranslateSwitchModesAndClear() {
        // Ensure Emoji only mode and clean input before testing
        composeRule.onNodeWithText("Emoji only").performClick()

        // Tap sample chip to populate input
        composeRule.onNodeWithText("on my way").performClick()

        composeRule.onNodeWithText("🏃💨").assertExists()
        composeRule.onNodeWithText("Copy").assertIsEnabled()

        // Switch to Text + Emoji mode
        composeRule.onNodeWithText("Text + Emoji").performClick()
        composeRule.onNodeWithText("on my way 🏃💨").assertExists()

        // Clear input and verify empty state returns
        composeRule.onNodeWithContentDescription("Clear input text").performClick()
        composeRule.onNodeWithText("Type a message or try an example:").assertExists()
        composeRule.onNodeWithText("Copy").assertIsNotEnabled()
    }

    @Test
    fun settingsSheetDisplaysBubbleSizeAndOpacityControls() {
        composeRule.onNodeWithContentDescription("Settings").performClick()

        composeRule.onNodeWithText("Bubble size").performScrollTo().assertExists()
        composeRule.onNodeWithText("Bubble opacity").performScrollTo().assertExists()
        composeRule.onNodeWithContentDescription("Bubble size").assertExists()
        composeRule.onNodeWithContentDescription("Bubble opacity").assertExists()
    }

    @Test
    fun extractSharedTextHandlesSendAndProcessTextIntents() {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "  on my way  ")
        }
        assertEquals("on my way", extractSharedText(sendIntent))

        val processTextIntent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_PROCESS_TEXT, "stuck in traffic")
        }
        assertEquals("stuck in traffic", extractSharedText(processTextIntent))

        val blankIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "   ")
        }
        assertEquals(null, extractSharedText(blankIntent))
    }
}
