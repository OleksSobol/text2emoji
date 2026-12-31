package com.osobol.text2emoji.translator

/**
 * Pure-Kotlin offline translator backed by an [EmojiDictionary].
 *
 * Pipeline:
 * 1. Normalize input (lowercase, unify curly apostrophes, expand contractions).
 * 2. Tokenize into words and supported punctuation marks.
 * 3. Match longest phrase first (up to [maxPhraseWords] words).
 * 4. Fall back to single-word lookup (direct -> synonym -> simple stem -> punctuation).
 */
class DictionaryTranslator(
    private val dictionary: EmojiDictionary = SeedEmojiDictionary.default,
    private val maxPhraseWords: Int = maxOf(
        8,
        dictionary.phrases.keys.maxOfOrNull { it.count { ch -> ch == ' ' } + 1 } ?: 8
    )
) : EmojiTranslator {

    override fun translate(text: String, mode: TranslationMode): TranslationResult {
        if (text.isBlank()) {
            return TranslationResult(originalText = text, mode = mode, tokens = emptyList())
        }

        val rawTokens = tokenize(normalize(text))
        val resultTokens = mutableListOf<TranslatedToken>()
        var index = 0

        while (index < rawTokens.size) {
            // Tier 2 smart rule: "too much laundry" -> 🧺🧺🧺 (with 🧺 as an alternative)
            val intensifierMatch = matchIntensifierPhrase(rawTokens, index)
            if (intensifierMatch != null) {
                val (phraseText, consumedCount, token) = intensifierMatch
                resultTokens += token.copy(original = phraseText)
                index += consumedCount
                continue
            }

            val phraseMatch = matchLongestPhrase(rawTokens, index)
            if (phraseMatch != null) {
                val (phraseText, consumedCount, emojis) = phraseMatch
                resultTokens += TranslatedToken(
                    original = phraseText,
                    emoji = emojis.firstOrNull(),
                    alternatives = emojis.drop(1)
                )
                index += consumedCount
                continue
            }

            val token = rawTokens[index]
            resultTokens += translateSingleToken(token, mode)
            index += 1
        }

        return TranslationResult(
            originalText = text,
            mode = mode,
            tokens = resultTokens
        )
    }

    private fun normalize(text: String): String {
        val unified = text
            .lowercase()
            .replace('\u2019', '\'')
            .replace('\u2018', '\'')
            .trim()

        val words = unified.split(WHITESPACE_REGEX)
        return words.joinToString(" ") { word ->
            dictionary.contractions[word] ?: word
        }
    }

    private fun tokenize(normalized: String): List<String> {
        return TOKEN_REGEX.findAll(normalized)
            .map { it.value }
            .toList()
    }

    private fun matchIntensifierPhrase(
        tokens: List<String>,
        startIndex: Int
    ): Triple<String, Int, TranslatedToken>? {
        if (startIndex + 2 >= tokens.size) return null
        val first = tokens[startIndex]
        val second = tokens[startIndex + 1]
        val third = tokens[startIndex + 2]

        val isIntensifier = (first == "too" && second == "much") ||
            (first == "too" && second == "many") ||
            (first == "so" && second == "much") ||
            (first == "so" && second == "many") ||
            (first == "lots" && second == "of") ||
            (first == "a" && second == "lot")
        if (!isIntensifier) return null

        val targetEmojis = lookupWordOrStem(third) ?: return null
        val primary = targetEmojis.first()
        val repeated = primary.repeat(3)
        val alternatives = (listOf(primary) + targetEmojis.drop(1)).distinct()

        return Triple(
            "$first $second $third",
            3,
            TranslatedToken(
                original = "$first $second $third",
                emoji = repeated,
                alternatives = alternatives
            )
        )
    }

    private fun matchLongestPhrase(
        tokens: List<String>,
        startIndex: Int
    ): Triple<String, Int, List<String>>? {
        val maxLen = minOf(maxPhraseWords, tokens.size - startIndex)
        for (length in maxLen downTo 2) {
            val slice = tokens.subList(startIndex, startIndex + length)
            // Phrases only span word tokens, not punctuation.
            if (slice.any { !it.first().isLetterOrDigit() }) continue

            val candidate = slice.joinToString(" ")
            val emojis = dictionary.phrases[candidate]
            if (emojis != null) {
                return Triple(candidate, length, emojis)
            }
        }
        return null
    }

    private fun translateSingleToken(token: String, mode: TranslationMode): TranslatedToken {
        // 1. Punctuation match (e.g. "?", "!", "...")
        dictionary.punctuation[token]?.let { emojis ->
            return TranslatedToken(
                original = token,
                emoji = emojis.firstOrNull(),
                alternatives = emojis.drop(1)
            )
        }

        // 2. Ignore stopwords in EMOJI_ONLY mode so filler words don't clutter output.
        if (mode == TranslationMode.EMOJI_ONLY && token in dictionary.stopwords) {
            return TranslatedToken(original = token, emoji = null)
        }

        // 3. Synonym can expand to a phrase (e.g. "omw" -> "on my way") or another word.
        val synonym = dictionary.synonyms[token]
        if (synonym != null) {
            val phraseEmojis = dictionary.phrases[synonym]
            if (phraseEmojis != null) {
                return TranslatedToken(
                    original = token,
                    emoji = phraseEmojis.firstOrNull(),
                    alternatives = phraseEmojis.drop(1)
                )
            }
            lookupWordOrStem(synonym)?.let { emojis ->
                return TranslatedToken(
                    original = token,
                    emoji = emojis.firstOrNull(),
                    alternatives = emojis.drop(1)
                )
            }
        }

        // 4. Direct word or simple stem lookup.
        lookupWordOrStem(token)?.let { emojis ->
            return TranslatedToken(
                original = token,
                emoji = emojis.firstOrNull(),
                alternatives = emojis.drop(1)
            )
        }

        return TranslatedToken(original = token, emoji = null)
    }

    private fun lookupWordOrStem(word: String): List<String>? {
        dictionary.words[word]?.let { return it }

        for (stem in simpleStems(word)) {
            dictionary.words[stem]?.let { return it }
        }
        return null
    }

    private fun simpleStems(word: String): List<String> = buildList {
        if (word.length > 4 && word.endsWith("ing")) {
            val base = word.removeSuffix("ing")
            add(base)
            // e.g. "running" -> "run" (double consonant), "loving" -> "love"
            if (base.length > 2 && base.last() == base[base.lastIndex - 1]) {
                add(base.dropLast(1))
            }
            add("${base}e")
        }
        if (word.length > 4 && word.endsWith("ies")) {
            add("${word.removeSuffix("ies")}y")
        }
        if (word.length > 4 && word.endsWith("ied")) {
            add("${word.removeSuffix("ied")}y")
        }
        if (word.length > 4 && word.endsWith("ly")) {
            val base = word.removeSuffix("ly")
            add(base)
            if (base.endsWith("i")) {
                add("${base.dropLast(1)}y")
            }
        }
        if (word.length > 4 && word.endsWith("er")) {
            add(word.removeSuffix("er"))
            add("${word.removeSuffix("er")}e")
        }
        if (word.length > 5 && word.endsWith("est")) {
            add(word.removeSuffix("est"))
            add("${word.removeSuffix("est")}e")
        }
        if (word.length > 3 && word.endsWith("ed")) {
            val base = word.removeSuffix("ed")
            add(base)
            add("${base}e")
        }
        if (word.length > 3 && word.endsWith("es")) {
            add(word.removeSuffix("es"))
        }
        if (word.length > 2 && word.endsWith("s")) {
            add(word.removeSuffix("s"))
        }
    }

    private companion object {
        val WHITESPACE_REGEX = Regex("\\s+")
        val TOKEN_REGEX = Regex("[a-z0-9']+|\\.\\.\\.|[?!]")
    }
}
