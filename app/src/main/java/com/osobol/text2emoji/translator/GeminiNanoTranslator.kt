package com.osobol.text2emoji.translator

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Tier 1 on-device AI translator powered by Gemini Nano (ML Kit GenAI Prompt API).
 *
 * Works 100% offline with zero APK bloat on supported devices.
 * Returns null if the device doesn't support Gemini Nano or if generation fails,
 * so the caller can seamlessly fall back to [DictionaryTranslator].
 */
class GeminiNanoTranslator {

    private var model: GenerativeModel? = null

    private fun getOrCreateModel(): GenerativeModel? {
        return try {
            model ?: Generation.getClient().also { model = it }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun checkAvailability(): Int = withContext(Dispatchers.IO) {
        try {
            val client = getOrCreateModel() ?: return@withContext FeatureStatus.UNAVAILABLE
            client.checkStatus()
        } catch (_: Exception) {
            FeatureStatus.UNAVAILABLE
        }
    }

    suspend fun statusDebugLabel(): String = withContext(Dispatchers.IO) {
        try {
            val client = getOrCreateModel() ?: return@withContext "Client init failed"
            when (val status = client.checkStatus()) {
                FeatureStatus.AVAILABLE -> "AVAILABLE"
                FeatureStatus.DOWNLOADABLE -> "DOWNLOADABLE (needs download)"
                FeatureStatus.DOWNLOADING -> "DOWNLOADING"
                FeatureStatus.UNAVAILABLE -> "UNAVAILABLE (not supported on device)"
                else -> "UNKNOWN ($status)"
            }
        } catch (e: Exception) {
            "Error: ${e.message}"
        }
    }

    suspend fun translate(text: String, mode: TranslationMode): String? =
        withContext(Dispatchers.IO) {
            if (text.isBlank()) return@withContext null

            try {
                val client = getOrCreateModel() ?: return@withContext null
                if (client.checkStatus() != FeatureStatus.AVAILABLE) {
                    return@withContext null
                }

                val prompt = when (mode) {
                    TranslationMode.EMOJI_ONLY ->
                        "Translate the following sentence into ONLY emojis that clearly convey its meaning, people, and emotion. Output only emojis with no words or explanation.\n\n$text"

                    TranslationMode.TEXT_AND_EMOJI ->
                        "Rewrite the following sentence adding fitting emojis next to key words and feelings. Output only the rewritten sentence with no explanation.\n\n$text"
                }

                val request = generateContentRequest(TextPart(prompt)) {
                    temperature = 0.2f
                    maxOutputTokens = 64
                }

                val response = client.generateContent(request)
                val output = response.candidates.firstOrNull()?.text?.trim().orEmpty()
                output.ifBlank { null }
            } catch (_: Exception) {
                null
            }
        }

    fun close() {
        try {
            model?.close()
        } catch (_: Exception) {
            // Safe to ignore on teardown.
        }
        model = null
    }
}
