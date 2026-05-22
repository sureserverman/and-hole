package org.andhole.android.feature.rules

/**
 * Wraps a user-typed domain like "doubleclick.net" into a wildcard regex that the matcher's
 * full-match semantics accept on a normalized FQDN (trailing dot included).
 *
 * The matcher calls `Pattern.matcher(fqdn).matches()`, which is a *full-string* match — so the
 * Pi-hole-style `(\.|^)domain$` form (designed for substring `regexec`) does not work here.
 * We instead produce `(?:.*\.|^)$escaped\.$`: match either the start of input or any prefix
 * ending in a dot, then the escaped domain, then the FQDN-terminating dot.
 *
 * Examples for `doubleclick.net`:
 *   - matches `doubleclick.net.` (apex)
 *   - matches `ad.doubleclick.net.` (subdomain)
 *   - rejects `notdoubleclick.net.` (no preceding dot-or-start)
 *   - rejects `doubleclick.network.` (no FQDN dot after `net`)
 */
internal fun wildcardWrap(rawDomain: String): String {
    val trimmed = rawDomain.trim().trimEnd('.').lowercase()
    val escaped = trimmed.replace(".", "\\.")
    return "(?:.*\\.|^)$escaped\\.$"
}
