package org.andhole.android.core.filter.rules

import org.andhole.android.core.filter.normalize.DomainNormalizer
import org.andhole.android.core.filter.trie.SuffixTrie
import java.util.regex.Pattern

/**
 * Decides Allow / Block(reason) / Pass for a qname.
 *
 * Precedence (highest first):
 *  1. `exactAllow` — exact-match allowlist
 *  2. `regexAllow` — regex allowlist
 *  3. `exactDeny` — exact-match denylist (returns `Block(EXACT_DENY)`)
 *  4. `subscribedTrie` — suffix-trie deny from compiled adlists (returns `Block(SUBSCRIBED_DENY)`)
 *  5. `regexDeny` — regex denylist (returns `Block(REGEX_DENY)`)
 *  6. otherwise — `Pass`
 *
 * The frozen contract is checked by `PrecedenceSnapshotTest` in `core/filter` tests;
 * reordering or adding a rung must update that snapshot.
 */
class CompiledMatcher(
    private val exactAllow: Set<String>,
    private val exactDeny: Set<String>,
    private val subscribedTrie: SuffixTrie,
    private val regexAllow: List<Pattern>,
    private val regexDeny: List<Pattern>,
) {

    fun match(qname: String): FilterDecision {
        val fqdn = DomainNormalizer.normalizeFqdn(qname)
        if (fqdn in exactAllow) return FilterDecision.Allow
        for (p in regexAllow) {
            if (p.matcher(fqdn).matches()) return FilterDecision.Allow
        }
        if (fqdn in exactDeny) return FilterDecision.Block(RuleKind.EXACT_DENY)
        val rev = reversedLabels(fqdn)
        if (subscribedTrie.containsSuffix(rev)) {
            return FilterDecision.Block(RuleKind.SUBSCRIBED_DENY)
        }
        for (p in regexDeny) {
            if (p.matcher(fqdn).matches()) return FilterDecision.Block(RuleKind.REGEX_DENY)
        }
        return FilterDecision.Pass
    }

    private fun reversedLabels(fqdn: String): List<String> {
        val withoutDot = fqdn.removeSuffix(".")
        if (withoutDot.isEmpty()) return emptyList()
        return withoutDot.split('.').asReversed()
    }

    companion object {
        fun empty(): CompiledMatcher = CompiledMatcher(
            exactAllow = emptySet(),
            exactDeny = emptySet(),
            subscribedTrie = SuffixTrie(),
            regexAllow = emptyList(),
            regexDeny = emptyList(),
        )
    }
}
