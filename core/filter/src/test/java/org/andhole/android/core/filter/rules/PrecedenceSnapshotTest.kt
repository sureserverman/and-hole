package org.andhole.android.core.filter.rules

import org.andhole.android.core.filter.trie.SuffixTrie
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.regex.Pattern

/**
 * Documented precedence chain per docs/plans/2026-05-21-pihole-harmonization-plan.md
 * (Stage 1, Task 1.4):
 *
 *   exact-allow → regex-allow → exact-deny → suffix-trie deny → regex-deny → pass
 *
 * Each test builds a single overlap of rules and asserts the decision; the suite
 * acts as a frozen contract for the matcher. Adding a new precedence rule should
 * either extend this test or break it loudly.
 */
class PrecedenceSnapshotTest {

    private fun trieOf(vararg suffixes: List<String>): SuffixTrie {
        val t = SuffixTrie()
        for (s in suffixes) t.insertReversedLabels(s)
        return t
    }

    @Test
    fun precedence_exactAllow_winsOverEveryDeny() {
        val m = CompiledMatcher(
            exactAllow = setOf("x.example."),
            exactDeny = setOf("x.example."),
            subscribedTrie = trieOf(listOf("example", "x")),
            regexAllow = emptyList(),
            regexDeny = listOf(Pattern.compile("^x\\.example\\.$")),
        )
        assertEquals(FilterDecision.Allow, m.match("x.example."))
    }

    @Test
    fun precedence_regexAllow_winsOverExactDeny() {
        val m = CompiledMatcher(
            exactAllow = emptySet(),
            exactDeny = setOf("x.example."),
            subscribedTrie = SuffixTrie(),
            regexAllow = listOf(Pattern.compile("^x\\.example\\.$")),
            regexDeny = emptyList(),
        )
        assertEquals(FilterDecision.Allow, m.match("x.example."))
    }

    @Test
    fun precedence_regexAllow_winsOverSubscribedDeny() {
        val m = CompiledMatcher(
            exactAllow = emptySet(),
            exactDeny = emptySet(),
            subscribedTrie = trieOf(listOf("example", "x")),
            regexAllow = listOf(Pattern.compile("^x\\.example\\.$")),
            regexDeny = emptyList(),
        )
        assertEquals(FilterDecision.Allow, m.match("x.example."))
    }

    @Test
    fun precedence_regexAllow_winsOverRegexDeny() {
        val m = CompiledMatcher(
            exactAllow = emptySet(),
            exactDeny = emptySet(),
            subscribedTrie = SuffixTrie(),
            regexAllow = listOf(Pattern.compile(".*\\.example\\.$")),
            regexDeny = listOf(Pattern.compile(".*\\.example\\.$")),
        )
        assertEquals(FilterDecision.Allow, m.match("x.example."))
    }

    @Test
    fun precedence_exactDeny_winsOverSubscribedAndRegexDeny() {
        val m = CompiledMatcher(
            exactAllow = emptySet(),
            exactDeny = setOf("x.example."),
            subscribedTrie = trieOf(listOf("example", "x")),
            regexAllow = emptyList(),
            regexDeny = listOf(Pattern.compile("^x\\.example\\.$")),
        )
        val result = m.match("x.example.")
        assertEquals(FilterDecision.Block(RuleKind.EXACT_DENY), result)
    }

    @Test
    fun precedence_subscribedDeny_winsOverRegexDeny() {
        val m = CompiledMatcher(
            exactAllow = emptySet(),
            exactDeny = emptySet(),
            subscribedTrie = trieOf(listOf("example", "x")),
            regexAllow = emptyList(),
            regexDeny = listOf(Pattern.compile("^x\\.example\\.$")),
        )
        assertEquals(FilterDecision.Block(RuleKind.SUBSCRIBED_DENY), m.match("x.example."))
    }

    @Test
    fun precedence_regexDeny_winsOverPass() {
        val m = CompiledMatcher(
            exactAllow = emptySet(),
            exactDeny = emptySet(),
            subscribedTrie = SuffixTrie(),
            regexAllow = emptyList(),
            regexDeny = listOf(Pattern.compile("^x\\.example\\.$")),
        )
        assertEquals(FilterDecision.Block(RuleKind.REGEX_DENY), m.match("x.example."))
    }

    @Test
    fun precedence_nothingMatches_returnsPass() {
        val m = CompiledMatcher(
            exactAllow = emptySet(),
            exactDeny = emptySet(),
            subscribedTrie = SuffixTrie(),
            regexAllow = emptyList(),
            regexDeny = emptyList(),
        )
        assertEquals(FilterDecision.Pass, m.match("nothing.example."))
    }

    @Test
    fun snapshot_allTransitionsCoveredOnSingleDomain() {
        // Build six matchers, each ascending one rung up the precedence ladder for the
        // same qname. The expected sequence of decisions is the snapshot.
        val qname = "x.example."
        val cases = listOf(
            "pass" to CompiledMatcher(emptySet(), emptySet(), SuffixTrie(), emptyList(), emptyList()),
            "regexDeny" to CompiledMatcher(
                emptySet(), emptySet(), SuffixTrie(),
                emptyList(),
                listOf(Pattern.compile("^x\\.example\\.$")),
            ),
            "subscribedDeny" to CompiledMatcher(
                emptySet(), emptySet(),
                trieOf(listOf("example", "x")),
                emptyList(),
                listOf(Pattern.compile("^x\\.example\\.$")),
            ),
            "exactDeny" to CompiledMatcher(
                emptySet(), setOf("x.example."),
                trieOf(listOf("example", "x")),
                emptyList(),
                listOf(Pattern.compile("^x\\.example\\.$")),
            ),
            "regexAllow" to CompiledMatcher(
                emptySet(), setOf("x.example."),
                trieOf(listOf("example", "x")),
                listOf(Pattern.compile("^x\\.example\\.$")),
                listOf(Pattern.compile("^x\\.example\\.$")),
            ),
            "exactAllow" to CompiledMatcher(
                setOf("x.example."), setOf("x.example."),
                trieOf(listOf("example", "x")),
                listOf(Pattern.compile("^x\\.example\\.$")),
                listOf(Pattern.compile("^x\\.example\\.$")),
            ),
        )
        val expected = listOf(
            "pass" to FilterDecision.Pass,
            "regexDeny" to FilterDecision.Block(RuleKind.REGEX_DENY),
            "subscribedDeny" to FilterDecision.Block(RuleKind.SUBSCRIBED_DENY),
            "exactDeny" to FilterDecision.Block(RuleKind.EXACT_DENY),
            "regexAllow" to FilterDecision.Allow,
            "exactAllow" to FilterDecision.Allow,
        )
        val actual = cases.map { (label, m) -> label to m.match(qname) }
        assertEquals(expected, actual)
    }
}
