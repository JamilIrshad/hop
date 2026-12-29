package com.forwarder.smswa

/**
 * Plain logic with no Android dependencies, so it can be unit tested: spotting one-time
 * codes, deciding whether a text passes the user's filter, and laying out the message.
 */
object Rules {

    /** Words that show a number in the text is a one-time code. */
    private val CODE_WORDS = Regex(
        "(?i)(\\bcode\\b|\\bcodes\\b|\\botp\\b|\\bpin\\b|passcode|password|verif|one[- ]?time|\\b2fa\\b|" +
            "\\btoken\\b|\\btan\\b|کوڈ|رمز|الرمز|كود|codigo|código|\\bcodice\\b|\\bkod\\b)"
    )

    /**
     * 4 to 8 digits, possibly split in two by a space or dash ("123 456", "123-456"). Digits in any
     * script count (Urdu "۷۷۳۱", Arabic "٦٥٠٩١٢"), spelled \p{Nd} so the JVM tests and Android agree.
     * A match can't continue a longer dashed or dotted number, such as the helpline "111-111-425".
     */
    private val CODE = Regex(
        "(?<!\\p{Nd})(?<!\\p{Nd}[-.,:/])(\\p{Nd}{3,4}[- ]\\p{Nd}{3,4}|\\p{Nd}{4,8})(?!\\p{Nd})(?![-.,:/]\\p{Nd})"
    )

    /** Amounts and dates look like codes; skip numbers right after these. */
    private val NOT_CODE_BEFORE = Regex("(?i)(rs\\.?|pkr|usd|eur|inr|aed|sar|\\$|€|£|¥|₹|amount|bal(ance)?|a/c|acct|account|ending|no\\.?|#)\\s*$")

    /** Phone numbers: "call 0800 1234", "Helpline: 111-225", "UAN 111 425 425". */
    private val PHONE_BEFORE = Regex("(?i)\\b(call|helpline|uan|tel|phone|contact|dial)\\b[^\\p{Nd}]{0,12}$")

    /**
     * The one-time code in [text], or null. Only texts that mention a code word count, and of
     * several candidates the one nearest a code word wins.
     */
    fun findCode(text: String): String? {
        val words = CODE_WORDS.findAll(text).map { it.range.first }.toList()
        if (words.isEmpty()) return null
        val candidates = CODE.findAll(text).filter { m ->
            val before = text.substring(maxOf(0, m.range.first - 12), m.range.first)
            val wider = text.substring(maxOf(0, m.range.first - 24), m.range.first)
            !NOT_CODE_BEFORE.containsMatchIn(before) && !PHONE_BEFORE.containsMatchIn(wider) &&
                !looksLikeYear(asciiDigits(m.value))
        }.toList()
        val best = candidates.minByOrNull { m -> words.minOf { w -> kotlin.math.abs(m.range.first - w) } }
            ?: return null
        // Western digits, so the code pastes into any app's code field.
        return asciiDigits(best.value.replace(" ", "").replace("-", ""))
    }

    /** "۷۷۳۱" → "7731"; other characters are kept. */
    private fun asciiDigits(s: String) = buildString {
        for (c in s) { val d = Character.digit(c, 10); append(if (d >= 0) ('0' + d) else c) }
    }

    private fun looksLikeYear(s: String) = s.length == 4 && s.all { it in '0'..'9' } && s.toInt() in 1990..2099

    /** Lower case, without spaces, dashes or a leading +, for comparing sender names. */
    private fun normalSender(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** True if [from] matches any of [senders] (case-insensitive, ignoring spaces and +). */
    fun senderMatches(from: String, senders: List<String>): Boolean {
        val f = normalSender(from)
        if (f.isEmpty()) return false
        return senders.map(::normalSender).filter { it.isNotEmpty() }.any { s ->
            // Numbers: match on the trailing digits so "03001234567" matches "+923001234567".
            if (s.all { it.isDigit() } && f.all { it.isDigit() } && s.length >= 7 && f.length >= 7) {
                f.takeLast(9) == s.takeLast(9)
            } else {
                f.contains(s)
            }
        }
    }

    /** Whether a text from [from] passes the filter. App notifications ignore the sender rules. */
    fun allows(
        mode: FilterMode,
        senders: List<String>,
        keywords: List<String>,
        from: String,
        body: String,
        isApp: Boolean = false,
    ): Boolean {
        val modeOk = when (mode) {
            FilterMode.ALL -> true
            FilterMode.CODES -> findCode(body) != null
            FilterMode.ONLY -> isApp || senderMatches(from, senders)
            FilterMode.EXCEPT -> isApp || !senderMatches(from, senders)
        }
        if (!modeOk) return false
        val words = keywords.map { it.trim() }.filter { it.isNotEmpty() }
        return words.isEmpty() || words.any { body.contains(it, ignoreCase = true) }
    }

    /**
     * The message as it goes to WhatsApp: an optional code line, a header saying where it came
     * from, then the original text.
     */
    fun compose(header: String, body: String, code: String?): String = buildString {
        if (code != null) append("🔑 ").append(code).append('\n')
        append(header)
        if (body.isNotEmpty()) append('\n').append(body)
    }
}
