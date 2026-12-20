package com.example.data

data class AbuseDetectionResult(
    val isAbusive: Boolean,
    val matchedTerms: List<String> = emptyList(),
    val summary: String = ""
)

/**
 * Instant on-device abusive language & harassment detector covering English and
 * common Hindi/Hinglish slurs, threats, and scam abuse with obfuscation normalization.
 */
object AbusiveLanguageDetector {
    private val singleWordPatterns: List<String> = listOf(
        // English profanity & slurs
        "fuck", "fucking", "fucker", "fck", "fuk", "mf", "motherfucker",
        "shit", "bullshit", "bitch", "bastard", "asshole", "dick", "cunt",
        "whore", "slut", "moron", "idiot", "stupid", "loser", "scammer",
        "fraudster", "cheat", "cheater", "thief", "bloody",
        // Hindi / Hinglish common abusive words
        "bc", "mc", "bkl", "bsdk", "bhosdike", "bhosdi", "madarchod",
        "behenchod", "bhenchod", "chutiya", "chutiye", "chut", "harami",
        "haramkhor", "kamina", "kamine", "kutta", "kutte", "kutti",
        "saala", "sala", "saale", "gandu", "gaandu", "lodu", "lauda",
        "lavde", "randi", "ullu", "bewakoof", "ghatiya", "chor", "dhokebaaz"
    )

    private val phrasePatterns: List<String> = listOf(
        "kill you",
        "kill yourself",
        "go die",
        "beat you",
        "break your",
        "shut up",
        "fuck off",
        "screw you",
        "get lost",
        "you are a fraud",
        "scam you",
        "maar dunga",
        "maar dalunga",
        "jaake mar",
        "teri maa",
        "teri behan",
        "bakwas band",
        "send otp",
        "share your pin",
        "upi pin"
    )

    private val wordRegexes: List<Pair<String, Regex>> = singleWordPatterns.map { term ->
        term to Regex("\\b${Regex.escape(term)}\\b", RegexOption.IGNORE_CASE)
    }

    fun analyze(text: String): AbuseDetectionResult {
        if (text.isBlank()) return AbuseDetectionResult(isAbusive = false)
        val normalized = normalizeText(text)
        val matched = linkedSetOf<String>()

        for ((term, regex) in wordRegexes) {
            if (regex.containsMatchIn(normalized)) {
                matched.add(term)
            }
        }
        for (phrase in phrasePatterns) {
            if (normalized.contains(phrase, ignoreCase = true)) {
                matched.add(phrase)
            }
        }

        if (matched.isEmpty()) return AbuseDetectionResult(isAbusive = false)

        return AbuseDetectionResult(
            isAbusive = true,
            matchedTerms = matched.toList(),
            summary = "Automated filter flagged abusive/harmful language (${matched.size} match${if (matched.size > 1) "es" else ""})."
        )
    }

    private fun normalizeText(input: String): String {
        val leetMapped = buildString(input.length) {
            for (ch in input.lowercase()) {
                when (ch) {
                    '@', '4' -> append('a')
                    '3' -> append('e')
                    '1', '!' -> append('i')
                    '0' -> append('o')
                    '$', '5' -> append('s')
                    '*', '_', '-', '.' -> append(' ')
                    else -> append(ch)
                }
            }
        }
        // Collapse 3+ repeated characters (e.g., "fuuuuck" -> "fuck", "idiiiioot" -> "idiot")
        val collapsed = leetMapped.replace(Regex("(.)\\1{2,}"), "$1")
        return collapsed.replace(Regex("\\s+"), " ").trim()
    }
}
