# Backlog

Deferred items kept here so they survive across sessions. Add on defer, remove on implement.

## Open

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
