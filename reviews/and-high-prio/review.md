# Code Review

Date: 2026-12-17

Task: and-high-prio - Android: high prio badge, toggle, sorting and hint (integration parent of and-high-prio-sort, and-high-prio-badge, and-high-prio-toggle, and-high-prio-capture)

Scope: round 2 on the final code. `git diff 538f71f8d2aa42a3e290d27adc733af3bfa84fe2..1a66d31fa208362bf8702747c0f53e0295665775 -- android`, with a focus on the fix commit 1a66d31fa for the round-1 findings CR-1..3, and a re-check of the whole Android range against the parent task's acceptance criteria.

Requirements:
- `tasks/and-high-prio.md` acceptance criteria
- SPEC.md §4.5 (`!!` capture token), §5.2 "High prio", §5.3 "High prio display"
- AGENTS.md project notes; `docs/QUALITY.md` report contract
- Web implementation (badge, Logbook, German translations), since the task goal says "matching the web"
- Round-1 review and `reviews/and-high-prio/fixes.md`

Git range:
- Branch: main
- HEAD: 1a66d31fa208362bf8702747c0f53e0295665775
- Base/start: 538f71f8d2aa42a3e290d27adc733af3bfa84fe2
- Commits reviewed: 16 commits touching `android/` (9470f9409 to 1a66d31fa); the `android/gradle.properties` line from bae8c219e belongs to build-memory-defaults and is out of scope. No uncommitted changes.

What was run (static review only; Gradle was not run, at the parent's request, because a test-writer runs the Android build in parallel; the fixer reports `./gradlew ktlintCheck testDebugUnitTest lintDebug` passing with 6257 tests, 0 failures):
- `git log` / `git show 1a66d31fa` (production and test changes)
- Read of `TaskDetailScreen.kt` `MessageEffect` and the create-form close logic (`hintPending`), `LogbookScreen.kt` row, `HighPrioBadge.kt` `TaskHeadline`, German `strings_high_prio.xml`
- `grep` for every `HighPrioHint` producer and consumer

## Round-1 findings and status

- CR-1 (P2) Logbook rows did not show the high-prio badge: fixed. `LogbookScreen.kt:213` now wraps the headline in `TaskHeadline(task, state.today)`, the same as `LiveTaskRow`. New Robolectric case `Logbook keeps the badge of a completed high-prio task` in `HighPrioBadgeScreensTest` asserts the flagged row has the badge and the plain row has none. Verified.
- CR-2 (P3) German day-0 age differed from the web: fixed. `values-de/strings_high_prio.xml:6` is now "seit heute", giving "Hohe Priorität · seit heute" like the web; `HighPrioBadgeTest` expectation updated. Verified.
- CR-3 (P3) Hint snackbar behaviour differed between Inbox and task detail: fixed. `TaskDetailScreen.kt:1305` gives `DetailMessage.HighPrioHint` its own branch with `SnackbarDuration.Long` and `withDismissAction = true`, matching the Inbox `HighPrioHintEffect`. The create form still closes when the hint ends: `callbacks.dismiss(message)` clears the message, so `hintPending` at line 332 becomes false and the `LaunchedEffect` calls `close()`; this holds for timeout and for the dismiss action. The edit path (hint replaces `Saved`) is unaffected beyond the longer duration. Tests cover both: the hint survives a short snackbar's time (6 s) and the form closes after a long one (15 s), and clicking "Dismiss" closes the form at once. Verified.

## Acceptance criteria check

1. Toggle in task detail / create and Inbox processing: present, with consistent Someday/tickler handling. Met (unchanged since round 1).
2. Badge with icon, text and age, not color only, in every task list, project detail and task detail: now also in the Logbook (CR-1). Met.
3. Sorting high prio first (oldest `highPrioSince` first), then "New today", then the rest, filters applied before sorting; project detail keeps its manual order. Met (unchanged since round 1).
4. More-than-3 hint as a non-blocking snackbar: Inbox and task detail/create, now with the same long, dismissable snackbar (CR-3). Met.
5. Room cache stores `highPrioSince` (v4, existing destructive-fallback policy); cached lists sort the same offline. Met (unchanged since round 1).
6. `CaptureSyntax` recognises `!!` with the server's rule. Met (unchanged since round 1).
7. Tests for sorting, badge, toggle, hint and `!!` exist, including the new Logbook and dismiss cases. The Gradle and `scripts/check.sh` runs are the parent's evidence to record; not run here by instruction.

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Review conclusion

No material issues found. All three round-1 findings are fixed correctly and covered by tests; the fix commit introduces no new problems, and the Android range satisfies the parent task's acceptance criteria, subject to the parent recording the Gradle and `scripts/check.sh` runs as evidence for criterion 7.
