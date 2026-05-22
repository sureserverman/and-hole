# Backlog

Deferred items kept here so they survive across sessions. Add on defer, remove on implement.

## Open

### BL-005 — Pi-hole sub-status vocabulary in query log
- **Where:** `QueryLogEntity.decision` + filter chips in LogsScreen
- **Why deferred:** the current vocabulary is `{blocked, allowed, pass}`. Pi-hole exposes `{cached, forwarded, blocked-gravity, blocked-exact, blocked-regex, blocked-special, blocked-external, retried, ...}`. The information needed to populate the wider set is already in adjacent fields (`matchedRuleId`, `matchedSourceId`, `answeredFromCache`) — no schema bump required — but surfacing it as filter chips needs design work (probably a tag-cloud filter rather than a one-per-chip row). Skipping to keep Stage 4 tight.
- **What to do:** add a `LogSubStatus` enum derived from the existing fields at read time; expand the filter UI to a multi-select chip group; update LogsViewModel.computeInsights to also surface sub-status counts.
- **When:** Stage 8 (Polish) or when a UX pass on Logs is opened.
- **Origin:** Pi-hole harmonization, Stage 4 task 4.1.

### BL-006 — "Search adlists for domain X" tool
- **Where:** new mini-screen under Settings or Logs
- **Why deferred:** the engine already has the suffix trie + per-source domain cache files; surfacing them as a lookup tool requires (a) reading each per-source cache file, (b) finding suffix-trie matches, (c) presenting which lists contributed. Not technically hard but requires its own composable + ViewModel; deferred so Stage 4 stays bounded.
- **What to do:** read `AdlistDomainCacheStore` for each enabled source, run a per-source suffix-match against the input qname, return list of (source URL, match kind). Add a single-line input + result list under Settings → Tools.
- **When:** Stage 8 (Polish), bundled with the in-app log tail and theme picker.
- **Origin:** Pi-hole harmonization, Stage 4 task 4.4.

### BL-004 — Per-list domain count column
- **Where:** `AdlistSourceEntity` + `ListsScreen` source rows
- **Why deferred:** the existing status pill (Off/Failed/Stale/New/Healthy), last-error, last-result, and last-success timestamp are already surfaced — that satisfies the "fully surfaced" half of Stage 2 task 2.4. Adding a per-list domain count requires a v6 schema migration (`domainCount INTEGER NOT NULL DEFAULT -1`) and a write at the end of `AdlistRefreshEngine.refreshAll` per source. Skipping to stay within the parity-quick-wins budget.
- **What to do:** add `domainCount` to `AdlistSourceEntity`, write a v5→v6 migration, populate the count from `AdlistDomainCacheStore.read(...).size` (or the parser output before write), and surface as a chip in the source row.
- **When:** Stage 8 (Polish) or when the next adlist-related task brings the DAO into focus.
- **Origin:** Pi-hole harmonization, Stage 2 task 2.4.

### BL-002 — "Flush DNS cache" Settings button
- **Where:** Settings screen DNS engine section
- **Why deferred:** The flush operation has to call `DnsServerController.flushCache()` on the live foreground service, which needs a service binding or a debug broadcast — out of scope for the engine-completeness stage. Cache size and TTL settings already shipped; flushing is a usability nice-to-have.
- **What to do:** add a `bound-service` interface or a `LocalBroadcastManager` channel from Settings → service that invokes `flushCache()`. Pair with a "Cache: N entries" stat row.
- **When:** Stage 8 (Polish), bundled with the in-app log tail.
- **Origin:** Pi-hole harmonization, Stage 1 task 1.3.

### BL-003 — Actual on-device DNSSEC validation
- **Where:** `core/dns` upstream forwarding path
- **Why deferred:** the DNSSEC toggle currently sets the AD/DO bit on the upstream query but the engine does not verify signatures. Pi-hole defers validation to its upstream too; users opting in expect at least the bit set, which we provide.
- **What to do:** integrate a Rust-side or pure-Kotlin DNSSEC validator (e.g. denial-of-existence handling, RRSIG verification) into the cache layer; gate behind the existing `dnssecEnabled` pref.
- **When:** post-Stage 8; this is a security feature that warrants its own design.
- **Origin:** Pi-hole harmonization, Stage 1 task 1.5.

### BL-001 — Re-enable SetupWizardInstrumentedTest
- **Where:** `app/src/androidTest/java/org/andhole/android/SetupWizardInstrumentedTest.kt`
- **Why deferred:** Pre-existing flake under the test harness — `prefs.setOnboardingCompleted(false)` in `@Before` is not consistently observed by `SetupViewModel`'s `stateIn(WhileSubscribed(5_000))` before the wait timeout. Investigated three fixes (timeout bump, `useUnmergedTree`, `ActivityScenario.launch` with `createEmptyComposeRule`); none worked.
- **What to do:** dump the Compose semantics tree during the run, capture logcat for `DnsForegroundService`/`SetupViewModel`, and confirm whether the issue is (a) DataStore write not propagating, (b) viewmodel never recomposing, or (c) wizard rendered but on a different navigation destination. Likely fix is to drive the wizard state programmatically rather than through DataStore, or move the prefs write to a `@ClassRule` outer-wrapped resource.
- **When:** revisit during Stage 5 (Privacy Levels) when setup flow is touched for profile awareness, or sooner if another setup-related task lands.
- **Origin:** Pi-hole harmonization plan preflight, 2026-05-21.
