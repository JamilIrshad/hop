package com.forwarder.smswa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs the shared cases in rules-cases.tsv. The website's demo (site/assets/rules.js) runs the
 * same file in tools/rules-parity.mjs, so the two can't drift apart.
 */
class RulesCasesTest {

    private fun list(s: String) = if (s.isEmpty()) emptyList() else s.split("|")
    private fun text(s: String) = s.replace("\\n", "\n")

    @Test fun sharedCases() {
        val lines = javaClass.classLoader!!.getResourceAsStream("rules-cases.tsv")!!
            .bufferedReader(Charsets.UTF_8).readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
        val failures = mutableListOf<String>()
        for (line in lines) {
            val f = line.split("\t")
            val (got, want) = when (f[0]) {
                "code" -> (Rules.findCode(f[1]) ?: "-") to f[2]
                "match" -> Rules.senderMatches(f[1], list(f[2])).toString() to f[3]
                "allows" -> Rules.allows(
                    FilterMode.valueOf(f[1]), list(f[2]), list(f[3]), f[4], f[5], f[6].toBoolean(),
                ).toString() to f[7]
                "compose" -> Rules.compose(f[1], f[2], f[3].takeIf { it != "-" }) to text(f[4])
                else -> error("Unknown case kind: ${f[0]}")
            }
            if (got != want) failures += "$line\n    got: $got"
        }
        assertTrue("${lines.size} cases loaded", lines.size > 40)
        assertEquals("Failing cases:\n" + failures.joinToString("\n"), 0, failures.size)
    }
}
