package com.osobol.text2emoji.translator

import android.content.Context

/**
 * Loads the bundled Unicode CLDR emoji annotation TSV files from app/src/main/assets
 * and merges them with [SeedEmojiDictionary.default].
 *
 * Curated seed entries stay first so natural everyday phrasing always wins,
 * while CLDR fills in thousands of extra words, phrases, and alternatives.
 */
object CldrDictionaryLoader {

    private const val POPULAR_PHRASES_ASSET = "popular_phrases.tsv"
    private const val WORDS_ASSET = "cldr_words.tsv"
    private const val PHRASES_ASSET = "cldr_phrases.tsv"

    fun load(context: Context): EmojiDictionary {
        val base = SeedEmojiDictionary.default
        val popularPhrases = readTsv(context, POPULAR_PHRASES_ASSET)
        val cldrWords = readTsv(context, WORDS_ASSET)
        val cldrPhrases = readTsv(context, PHRASES_ASSET)

        val seedAndCldrPhrases = mergePreferFirst(primary = base.phrases, fallback = cldrPhrases)
        return base.copy(
            words = mergePreferFirst(primary = base.words, fallback = cldrWords),
            phrases = mergePreferFirst(primary = popularPhrases, fallback = seedAndCldrPhrases)
        )
    }

    private fun readTsv(context: Context, assetName: String): Map<String, List<String>> {
        val result = mutableMapOf<String, List<String>>()
        context.assets.open(assetName).bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                val parts = line.split('\t')
                if (parts.size != 2) continue
                val key = parts[0]
                val emojis = parts[1].split(',').filter { it.isNotBlank() }
                if (key.isNotBlank() && emojis.isNotEmpty()) {
                    result[key] = emojis
                }
            }
        }
        return result
    }

    private fun mergePreferFirst(
        primary: Map<String, List<String>>,
        fallback: Map<String, List<String>>,
        maxEmojis: Int = 5
    ): Map<String, List<String>> {
        val merged = fallback.toMutableMap()
        for ((key, seedEmojis) in primary) {
            val extraEmojis = fallback[key].orEmpty()
            merged[key] = (seedEmojis + extraEmojis).distinct().take(maxEmojis)
        }
        return merged
    }
}
