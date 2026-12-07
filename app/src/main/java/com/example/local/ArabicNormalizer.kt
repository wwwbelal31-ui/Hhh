package com.example.local

/**
 * Normalizes Arabic & bilingual text for reliable offline wake-word and command matching
 * regardless of diacritics, Hamza variations, Ta Marbuta, or dialectal spelling.
 */
object ArabicNormalizer {

    private val DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val PUNCTUATION_REGEX = Regex("[،؛؟!.,:;\"'()\\[\\]{}\\-_/\\\\]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    private val DEFAULT_WAKE_ALIASES = listOf(
        "يا ذكي",
        "ياذكي",
        "يا زكي",
        "يازكي",
        "أهلا ذكي",
        "اهلا ذكي",
        "هاي ذكي",
        "ذكي",
        "زكي",
        "ya zaki",
        "yazki",
        "hey zaki",
        "zaki"
    )

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val noDiacritics = DIACRITICS_REGEX.replace(input.trim().lowercase(), "")
        val sb = StringBuilder(noDiacritics.length)
        for (ch in noDiacritics) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                else -> sb.append(ch)
            }
        }
        val noPunct = PUNCTUATION_REGEX.replace(sb.toString(), " ")
        return MULTI_SPACE_REGEX.replace(noPunct, " ").trim()
    }

    data class WakeParseResult(
        val wakeDetected: Boolean,
        val commandAfterWake: String
    )

    /**
     * Checks whether the spoken transcript contains the wake word ("يا ذكي" or custom wake word),
     * and returns the remaining command text after the wake phrase.
     */
    fun extractWakeAndCommand(rawText: String, customWakeWord: String = "يا ذكي"): WakeParseResult {
        val norm = normalize(rawText)
        if (norm.isBlank()) return WakeParseResult(false, "")

        val normCustom = normalize(customWakeWord)
        val candidates = buildList {
            if (normCustom.isNotBlank()) {
                add(normCustom)
                add(normCustom.replace(" ", ""))
                if (normCustom.startsWith("يا ")) {
                    add(normCustom.removePrefix("يا ").trim())
                }
            }
            addAll(DEFAULT_WAKE_ALIASES.map { normalize(it) })
        }.distinct().sortedByDescending { it.length }

        for (alias in candidates) {
            if (norm == alias) {
                return WakeParseResult(wakeDetected = true, commandAfterWake = "")
            }
            if (norm.startsWith("$alias ")) {
                val remainder = norm.removePrefix("$alias ").trim()
                return WakeParseResult(wakeDetected = true, commandAfterWake = remainder)
            }
            val idx = norm.indexOf(" $alias ")
            if (idx >= 0) {
                val remainder = norm.substring(idx + alias.length + 2).trim()
                return WakeParseResult(wakeDetected = true, commandAfterWake = remainder)
            }
            if (norm.endsWith(" $alias")) {
                return WakeParseResult(wakeDetected = true, commandAfterWake = "")
            }
        }

        return WakeParseResult(wakeDetected = false, commandAfterWake = norm)
    }

    fun stripLeadingWakeWord(rawText: String, customWakeWord: String = "يا ذكي"): String {
        val parsed = extractWakeAndCommand(rawText, customWakeWord)
        return if (parsed.wakeDetected) parsed.commandAfterWake else normalize(rawText)
    }
}
