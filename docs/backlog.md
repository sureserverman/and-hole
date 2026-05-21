# Backlog

Deferred items kept here so they survive across sessions. Add on defer, remove on implement.

## Open

### BL-001 — Re-enable SetupWizardInstrumentedTest
- **Where:** `app/src/androidTest/java/org/andhole/android/SetupWizardInstrumentedTest.kt`
- **Why deferred:** Pre-existing flake under the test harness — `prefs.setOnboardingCompleted(false)` in `@Before` is not consistently observed by `SetupViewModel`'s `stateIn(WhileSubscribed(5_000))` before the wait timeout. Investigated three fixes (timeout bump, `useUnmergedTree`, `ActivityScenario.launch` with `createEmptyComposeRule`); none worked.
- **What to do:** dump the Compose semantics tree during the run, capture logcat for `DnsForegroundService`/`SetupViewModel`, and confirm whether the issue is (a) DataStore write not propagating, (b) viewmodel never recomposing, or (c) wizard rendered but on a different navigation destination. Likely fix is to drive the wizard state programmatically rather than through DataStore, or move the prefs write to a `@ClassRule` outer-wrapped resource.
- **When:** revisit during Stage 5 (Privacy Levels) when setup flow is touched for profile awareness, or sooner if another setup-related task lands.
- **Origin:** Pi-hole harmonization plan preflight, 2026-05-21.
