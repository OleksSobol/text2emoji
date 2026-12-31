package com.osobol.text2emoji.translator

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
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

    fun download(): Flow<DownloadStatus>? {
        return try {
            getOrCreateModel()?.download()
        } catch (_: Exception) {
            null
        }
    }

    suspend fun warmupIfAvailable() = withContext(Dispatchers.IO) {
        try {
            val client = getOrCreateModel() ?: return@withContext
            if (client.checkStatus() == FeatureStatus.AVAILABLE) {
                client.warmup()
            }
        } catch (_: Exception) {
            // Safe to ignore warmup failures.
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
                        """
                        Convert the message into ONLY emojis that express the full meaning and emotion. No words, no quotes, no explanation.
                        "your dad is mad about too much laundry" -> 👨😠😫🧺
                        "stuck in traffic running late" -> 🚗🚦🏃⏰
                        "let me know when you get home" -> 🏡💬🔑
                        "$text" ->
                        """.trimIndent()

                    TranslationMode.TEXT_AND_EMOJI ->
                        """
                        Add fitting emojis next to key words and feelings in the message. Output only the rewritten message with no quotes or explanation.
                        "your dad is mad about too much laundry" -> your dad 👨 is mad 😠 about too much 😫 laundry 🧺
                        "stuck in traffic running late" -> stuck in traffic 🚗🚦 running late 🏃⏰
                        "$text" ->
                        """.trimIndent()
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
