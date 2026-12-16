# Fix Report

Date: 2026-12-17

Task: and-high-prio - Android: high prio badge, toggle, sorting and hint

Scope: current task; findings CR-1, CR-2, CR-3 of `reviews/and-high-prio/review.md` (base 538f71f8d2aa42a3e290d27adc733af3bfa84fe2), plus a first run of the three test files the test-writer added (HighPrioOfflineViewsTest, HighPrioCacheMigrationTest, ProjectDetailHighPrioOrderTest).

## Fixed findings

### CR-1 — Logbook rows do not show the high-prio badge

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/lists/LogbookScreen.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/HighPrioBadgeScreensTest.kt`

Problem:
The Logbook row rendered only `Text(task.title)` as its headline, so a completed high-prio task showed no badge, unlike every other Android list and the web Logbook (SPEC.md §5.2 "Logbook shows it").

Fix:
The headline is wrapped in `TaskHeadline(task, state.today) { Text(...) }`, the same as `LiveTaskRow`; the age is counted against the Logbook state's `today`. New Robolectric case `Logbook keeps the badge of a completed high-prio task` in `HighPrioBadgeScreensTest` checks that the flagged row shows "High prio · 12 days" and the plain row shows no badge.

Validation:
- `./gradlew testDebugUnitTest --tests '*HighPrioBadgeScreensTest' --tests '*LogbookScreenTest'` (in `android/`) — Pass (15 and 17 tests)

### CR-2 — German age for day 0 differs from the web

Files changed:
- `android/app/src/main/res/values-de/strings_high_prio.xml`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/next/HighPrioBadgeTest.kt`

Problem:
German `tasks_high_prio_today` was "heute", rendering "Hohe Priorität · heute", while the web shows "Hohe Priorität · seit heute".

Fix:
German string changed to "seit heute"; the German expectation in `HighPrioBadgeTest` updated to "Hohe Priorität · seit heute". No other test asserted the old German text (`HighPrioAgeTest` only checks the key exists without placeholders, still true).

Validation:
- `./gradlew testDebugUnitTest --tests '*HighPrioBadgeTest' --tests '*HighPrioAgeTest'` (in `android/`) — Pass (10 and 10 tests)

### CR-3 — The more-than-3 hint uses different snackbar behaviour in Inbox and task detail

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailScreen.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDetailHighPrioScreenTest.kt`

Problem:
In task detail and the create form, `DetailMessage.HighPrioHint` fell into the generic `MessageEffect` branch (`SnackbarDuration.Short`, no dismiss action), unlike the Inbox `HighPrioHintEffect` (`SnackbarDuration.Long`, `withDismissAction = true`).

Fix:
`MessageEffect` has its own `HighPrioHint` branch: `host.showSnackbar(text, withDismissAction = true, duration = SnackbarDuration.Long)`, then `callbacks.dismiss(message)`, so the create form still closes once the hint is gone. Tests: the existing create-form test now asserts the hint is still shown (and the form still open) after a short snackbar's time (6 s) and that the form closes after a long one (15 s, as in the Inbox test); new test `the hint can be dismissed, which closes the create form at once` clicks the "Dismiss" action and checks the hint is gone and the form closed.

Validation:
- `./gradlew testDebugUnitTest --tests '*TaskDetailHighPrioScreenTest'` (in `android/`) — Pass (9 tests)

## Test-writer test files run for the first time

- `HighPrioOfflineViewsTest` — Pass (3 tests)
- `HighPrioCacheMigrationTest` — Pass (2 tests)
- `ProjectDetailHighPrioOrderTest` — Pass (2 tests)

No changes were needed in them.

## Not fixed

None.

## Validation summary

Focused tests:
- `cd android && ./gradlew ktlintFormat` — no changes needed
- `cd android && ./gradlew testDebugUnitTest --tests '*HighPrioBadgeScreensTest' --tests '*HighPrioBadgeTest' --tests '*HighPrioAgeTest' --tests '*TaskDetailHighPrioScreenTest' --tests '*HighPrioOfflineViewsTest' --tests '*HighPrioCacheMigrationTest' --tests '*ProjectDetailHighPrioOrderTest' --tests '*LogbookScreenTest'` — BUILD SUCCESSFUL, 68 tests, 0 failures

Full test suite:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` — BUILD SUCCESSFUL in 5m 40s; 530 suites, 6257 tests, 0 skipped, 0 failures, 0 errors

Lint/type-check/build:
- ktlintCheck and lintDebug — Pass (part of the command above)

`.taskcheck`:
- Not run (parent runs `scripts/check.sh`; only the Android part was requested here, and it passed)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
