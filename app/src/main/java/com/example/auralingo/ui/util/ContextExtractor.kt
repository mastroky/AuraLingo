package com.example.auralingo.ui.util

/**
 * Utility per la sanificazione dei token di testo, pulizia traduzioni, normalizzazione linguistica ed estrazione del contesto.
 */
object ContextExtractor {

    /**
     * Rimuove i simboli e la punteggiatura iniziale e finale da una parola,
     * conservando apostrofi o trattini interni (es. "l'uomo", "don't", "well-known").
     */
    fun sanitizeToken(rawWord: String): String {
        val trimmed = rawWord.trim()
        if (trimmed.isEmpty()) return ""

        var start = 0
        while (start < trimmed.length && !trimmed[start].isLetterOrDigit()) {
            start++
        }

        var end = trimmed.length - 1
        while (end >= start && !trimmed[end].isLetterOrDigit()) {
            end--
        }

        return if (start <= end) trimmed.substring(start, end + 1) else ""
    }

    /**
     * Normalizza qualsiasi codice lingua (es. ISO "fr", BCP-47 "fr-FR" o nomi localizzati "Français", "French")
     * nel codice canonico a 2 lettere minuscole ("en", "es", "it", "fr", "de").
     */
    fun normalizeLanguageCode(code: String?): String {
        if (code.isNullOrBlank()) return "en"
        val trimmed = code.trim().lowercase()
        val iso = trimmed.substringBefore("-").substringBefore("_").trim()

        return when (iso) {
            "en", "english" -> "en"
            "es", "spanish", "español" -> "es"
            "it", "italian", "italiano" -> "it"
            "fr", "french", "français" -> "fr"
            "de", "german", "deutsch" -> "de"
            else -> {
                when {
                    trimmed.contains("eng") -> "en"
                    trimmed.contains("spa") || trimmed.contains("esp") -> "es"
                    trimmed.contains("ita") -> "it"
                    trimmed.contains("fre") || trimmed.contains("fra") -> "fr"
                    trimmed.contains("ger") || trimmed.contains("deu") -> "de"
                    else -> "en"
                }
            }
        }
    }

    /**
     * Pulizia centralizzata del testo della traduzione.
     * Rimuove i prefissi "Translation:" o "(Translation:" e rimuove la parentesi di chiusura
     * finale SOLO se l'input originale iniziava effettivamente con una parentesi aperta "(Translation:".
     */
    fun cleanTranslationText(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""

        val lower = trimmed.lowercase()
        val startsWithParenthesis = lower.startsWith("(translation:") || lower.startsWith("(traduzione:")

        var cleaned = trimmed
            .removePrefix("Translation: ")
            .removePrefix("translation: ")
            .removePrefix("Translation:")
            .removePrefix("translation:")
            .removePrefix("Traduzione: ")
            .removePrefix("traduzione: ")
            .removePrefix("Traduzione:")
            .removePrefix("traduzione:")
            .removePrefix("(Translation: ")
            .removePrefix("(translation: ")
            .removePrefix("(Translation:")
            .removePrefix("(translation:")
            .removePrefix("(Traduzione: ")
            .removePrefix("(traduzione: ")
            .removePrefix("(Traduzione:")
            .removePrefix("(traduzione:")
            .trim()

        if (startsWithParenthesis && cleaned.endsWith(")")) {
            cleaned = cleaned.removeSuffix(")").trim()
        }

        return cleaned
    }

    /**
     * Estrae la singola frase o finestra di contesto delimitata (massimo ±8 parole in assenza di punteggiatura finale)
     * contenente la parola selezionata dal testo della trascrizione.
     */
    fun extractBoundedContext(
        fullText: String,
        targetWord: String,
        wordIndexHint: Int? = null,
        maxWindowRadius: Int = 8,
    ): String {
        val cleanTarget = sanitizeToken(targetWord)
        if (fullText.isBlank() || cleanTarget.isBlank()) return fullText.trim()

        // Divide il testo in frasi mantenendo la punteggiatura di fine frase (. ! ?) o ritorni a capo
        val sentenceRegex = Regex("(?<=[.!?])|[\r\n]+")
        val rawSentences = fullText.split(sentenceRegex).map { it.trim() }.filter { it.isNotEmpty() }

        if (rawSentences.isEmpty()) return fullText.trim()

        var selectedSentence: String? = null
        var targetTokenIndexInSentence: Int = -1

        // 1. Tenta di usare wordIndexHint per isolare l'esatta frase toccata dall'utente
        if (wordIndexHint != null && wordIndexHint >= 0) {
            var cumulativeTokenCount = 0
            for (sentence in rawSentences) {
                val tokens = sentence.split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (wordIndexHint in cumulativeTokenCount until (cumulativeTokenCount + tokens.size)) {
                    selectedSentence = sentence
                    targetTokenIndexInSentence = wordIndexHint - cumulativeTokenCount
                    break
                }
                cumulativeTokenCount += tokens.size
            }
        }

        // 2. Ricerca fallback della frase contenente cleanTarget
        if (selectedSentence == null) {
            selectedSentence = rawSentences.find { sentence ->
                sentence.split(Regex("\\s+")).any { sanitizeToken(it).equals(cleanTarget, ignoreCase = true) }
            } ?: rawSentences.find { it.contains(cleanTarget, ignoreCase = true) } ?: rawSentences.first()
        }

        val tokens = selectedSentence.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return selectedSentence.trim()

        if (targetTokenIndexInSentence < 0 || targetTokenIndexInSentence >= tokens.size) {
            targetTokenIndexInSentence = tokens.indexOfFirst { sanitizeToken(it).equals(cleanTarget, ignoreCase = true) }
                .takeIf { it >= 0 } ?: 0
        }

        // 3. Se la frase non ha punteggiatura finale e supera il raggio massimo (±maxWindowRadius)
        val hasTerminalPunctuation = selectedSentence.endsWith(".") || selectedSentence.endsWith("!") || selectedSentence.endsWith("?")
        val maxAllowedTokens = maxWindowRadius * 2 + 1

        if (!hasTerminalPunctuation && tokens.size > maxAllowedTokens) {
            val startIndex = (targetTokenIndexInSentence - maxWindowRadius).coerceAtLeast(0)
            val endIndex = (targetTokenIndexInSentence + maxWindowRadius).coerceAtMost(tokens.size - 1)

            val windowTokens = tokens.subList(startIndex, endIndex + 1)
            var result = windowTokens.joinToString(" ")

            if (startIndex > 0) {
                result = "... $result"
            }
            if (endIndex < tokens.size - 1) {
                result = "$result ..."
            }
            return result
        }

        return selectedSentence.trim()
    }
}
