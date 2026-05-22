package org.andhole.android.feature.rules

/**
 * Splits a free-form text blob — typically paste output from a desktop Pi-hole admin export — into
 * a normalized list of domain strings ready for `addExactRule`. Drops blank lines, strips
 * `# comment` lines, splits on whitespace within a line (so `a.com  b.com` produces two entries),
 * dedups case-insensitively, and rejects entries that lack a dot (single-label entries match the
 * matcher's "no bare tlds" invariant).
 */
internal object BulkRulesParser {

    data class Result(
        val accepted: List<String>,
        val rejected: List<RejectedEntry>,
    )

    data class RejectedEntry(val lineNumber: Int, val raw: String, val reason: String)

    fun parse(rawText: String): Result {
        val accepted = mutableListOf<String>()
        val rejected = mutableListOf<RejectedEntry>()
        val seen = HashSet<String>()
        rawText.lineSequence().forEachIndexed { i, rawLine ->
            val lineNo = i + 1
            val stripped = stripComment(rawLine).trim()
            if (stripped.isEmpty()) return@forEachIndexed
            stripped.split(Regex("\\s+")).forEach { token ->
                if (token.isEmpty()) return@forEach
                val lower = token.lowercase()
                if (!lower.contains('.')) {
                    rejected += RejectedEntry(lineNo, token, "no dot (single-label domain)")
                    return@forEach
                }
                if (lower.any { ch -> !ch.isLetterOrDigit() && ch != '.' && ch != '-' }) {
                    rejected += RejectedEntry(lineNo, token, "illegal character")
                    return@forEach
                }
                if (!seen.add(lower)) return@forEach
                accepted += lower
            }
        }
        return Result(accepted, rejected)
    }

    private fun stripComment(line: String): String {
        val hashAt = line.indexOf('#')
        return if (hashAt < 0) line else line.substring(0, hashAt)
    }
}
