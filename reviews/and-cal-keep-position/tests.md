# Test Report

Date: 2026-11-30

Task: and-cal-keep-position - Android calendar: closing an entry keeps the scroll position (no jump to today)

Scope: base d3adeafcb0bccb425faabdbb978ef1d0f461130b, task commits a25a4735e (fix) and 2792c8298 (tests); measured at HEAD 5620b91a8dfbd92044772d1ce6d55ba75505677d (5620b91a8 only adds reviews/and-cal-keep-position/review.md, no code). Uncommitted input: this report's test additions in CalendarWithEditorPositionTest.kt.

Requirements:
- tasks/and-cal-keep-position.md acceptance criteria (primary)
- docs/ARCHITECTURE.md "Coverage", AGENTS.md project notes
- Parent instructions: add tests only where a real gap remains, keep it small

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/CalendarWithEditorPositionTest.kt`

## Tests added or updated

Count: 5 added (the 5 existing tests are unchanged; the shared repository mock now also serves `addedMeanwhile` and can be held by a `CompletableDeferred` gate, both inactive unless a test sets them).

- `a fresh calendar still opens the agenda at today`
- `after closing an entry in days loaded later, Today still goes back to today` (Today pressed with a held load, as with a real server)
- `after closing an entry in a later week, Today still goes back to this week`
- `a change saved while the editor was open shows after closing it, at the kept agenda position`
- `Today in the agenda goes back to today from a later day of the first loaded days` (no round trip; FAILS, see TW-1)

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 Agenda: later day (also infinitely loaded), open, close via back and save keeps position | `closing an entry far down the agenda, also in days loaded later, keeps the agenda where it was` (existing) | `android/gradlew -p android testDebugUnitTest --tests '*calendar*'` | Pass |
| AC2 Day/week/month: other period and hour kept after open/close | `closing an entry in the week view keeps the week and the hour it was scrolled to`, `a new event cancelled in the month view keeps the month` (existing) | same | Pass |
| AC3 New event (add button) saved or cancelled; birthday contact and back | `a new event from the add button, saved or cancelled, keeps the agenda where it was`, week test (add part), `a birthday opened from the day view goes back to its day and hour` (existing) | same | Pass (long press as the opener is not exercised in the round trip; it opens the same editor state as the add button, existing CalendarWithEditorLongPressTest covers the opening) |
| AC4 Fresh calendar opens agenda at today | `a fresh calendar still opens the agenda at today` | same | Pass |
| AC4 Today button still goes to today after a round trip (week) | `after closing an entry in a later week, Today still goes back to this week` | same | Pass |
| AC4 Today button still goes to today after a round trip (agenda, range grown by infinite scroll) | `after closing an entry in days loaded later, Today still goes back to today` | same | Pass |
| AC4 Today button in the agenda within the first loaded days | `Today in the agenda goes back to today from a later day of the first loaded days` | same | Fail (TW-1, pre-existing, not caused by this task) |
| AC4 Saved change still shows after closing (reload) | `a change saved while the editor was open shows after closing it, at the kept agenda position`; existing agenda test asserts the range survives the save | same | Pass |
| AC5 Compose tests fail on old code | stated by the parent (4 of 5 existing tests fail on the old code) | not re-run by the test-writer (no branch changes allowed) | Not run: would need checking out the base revision |
| AC5 `./gradlew ktlintCheck testDebugUnitTest lintDebug` | full Android suite | `android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug --continue` | Fail: 5966 tests, 1 failed (TW-1); ktlintCheck and lintDebug pass |
| AC5 `sh scripts/check.sh` | | | Not run: the Android unit suite already fails on TW-1, so the check would fail the same way |

## Focused test execution

Command:

`android/gradlew -p android testDebugUnitTest --tests '*calendar*' --rerun`

Result:

Fail - 660 tests, 1 failed (`Today in the agenda goes back to today from a later day of the first loaded days`, TW-1). All other calendar tests, including all 9 other tests in CalendarWithEditorPositionTest, pass.

## Full test execution

Command:

`android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug --continue` (2026-11-30 17:47:56 to 17:53:36 +01:00)

Result:

Fail - 5966 tests, 1 failed (TW-1 only). ktlintCheck and lintDebug passed.

## .taskcheck

Result:

Not run (the Android unit tests it includes fail on TW-1; the parent runs it once TW-1 is resolved).

## Bugs found

### Agenda Today button does nothing when the agenda has not loaded beyond its first days

Finding ID:

`TW-1`

Test:

`CalendarWithEditorPositionTest.Today in the agenda goes back to today from a later day of the first loaded days`

Production source:

`android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarViewModel.kt:392-417` (`show(force = true)` keeps the occurrences when the range is unchanged) together with `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarScreen.kt:551-559` (the agenda only scrolls to its first day when `state.from` changes or the items become empty).

Requirement:

AC4 "the Today button still goes to today".

Expected behavior:

In the agenda, scrolled to a later day within the first 30 loaded days (no extra days loaded), pressing Today shows today's entries at the top.

Actual behavior:

`from` stays today and the range is the same, so the occurrences are kept, the items never become empty and `positionedFrom` already equals `from`: the list is not scrolled and today's entry stays off screen. This is independent of this task: the test has no open/close round trip and the code paths involved were not changed by a25a4735e. When the agenda had grown by infinite scroll, Today shrinks the range, the items are cleared while the load is pending, and the agenda does go back to today (passing test `after closing an entry in days loaded later, Today still goes back to today`, run with the load held by a gate).

Severity:

Medium (pre-existing; the AC only asks for "unchanged", so the parent decides whether it is fixed here or in a follow-up task)

Fix required:

`Yes — production code must be fixed by the parent worker / fixer.`

## Coverage

Status: partial-failed - fresh JaCoCo data from a test run that completed all 660 calendar tests but exited nonzero because of TW-1; numbers are diagnostic.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured by intersecting JaCoCo XML line entries with the added/modified lines of `git diff -U0 d3adeafcb HEAD -- android/app/src/main` (comment and import lines have no JaCoCo entry and are not counted). CalendarWithEditor.kt: 11/11 executable changed lines covered (lines 45, 55-63, 65). CalendarScreen.kt: 2/2 (lines 745, 748); line 745 (`rememberSaveable { state.anchor }`) has 3 of 6 branches missed, which are Compose compiler generated recomposition branches.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-cal-keep-position, base d3adeafcb0bccb425faabdbb978ef1d0f461130b, HEAD 5620b91a8dfbd92044772d1ce6d55ba75505677d, task commits a25a4735e and 2792c8298 given by the parent and matching the task's touches.
- Source/test snapshot identifier (including uncommitted inputs): sha256 CalendarWithEditorPositionTest.kt 4c4d91bd31dad613293cb6e7e191de827f703e6ac3d093805313bf9c67ddd633, CalendarWithEditor.kt b5d85efa7d0a0faa487c112df4ec41972ffc0e4fb91377d163abb2ebdfe4ba53, CalendarScreen.kt a1eeb83b4d5e4927fd353afc0dca23b6b91b97cc32d27de6af68fa757c7e5598 (same before and after the run).
- Exact included files; renamed/deleted/excluded files and reasons: `android/app/src/main/java/ch/sonensei/cockpit/calendar/edit/CalendarWithEditor.kt`, `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarScreen.kt`. No renames, deletions or exclusions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`; repo root; `android/gradlew -p android testDebugUnitTest --tests '*calendar*' --rerun` then `android/gradlew -p android createDebugUnitTestCoverageReport -x testDebugUnitTest` (the report task skips its test dependency so it reads the exec of the calendar run; the documented `createDebugUnitTestCoverageReport` alone stops at the failing test).
- Run start/completion time and exit status: test run ended 2026-11-30 17:47:35 +01:00, exit 1 (1 failing test, TW-1); report task exit 0 at 17:47:40.
- Generated report paths and report hashes/run identifier: `android/app/build/outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec` (written 17:47:34, sha256 ae49045721748bf6bc3e6f8b1f969a7780f7030a7aeda7c429092fc776746404), `android/app/build/reports/coverage/test/debug/report.xml` (written 17:47:40, sha256 e1f652577b4eb86e4c6b14e7b6e8618ff855de7ad0fa36eff65c930b1989b759).
- Evidence outputs are fresh and inputs stayed unchanged: yes, `--rerun` forced the test task; exec and report timestamps follow the run; input hashes unchanged.
- Final run after latest test additions and production fixes: yes for the test additions; no production fix has been made yet (TW-1 open), so coverage must be re-measured after a fix.

Values below use covered/total (percentage).

| Changed file | Statements (instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/calendar/edit/CalendarWithEditor.kt` | 505/542 (93.2%) | 22/32 (68.8%) | 12/13 (92.3%) | 38/38 (100.0%) |
| `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarScreen.kt` | 9358/9468 (98.8%) | 324/384 (84.4%) | 184/201 (91.5%) | 788/794 (99.2%) |
| Aggregate (both files, summed counters) | 9863/10010 (98.5%) | 346/416 (83.2%) | 196/214 (91.6%) | 826/832 (99.3%) |

No scoped file is missing or excluded.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `CalendarWithEditor.kt` missed branches/method | Compose compiler generated skip/changed branches and a synthetic lambda; all source lines covered | Justified gap, no behavior |
| `CalendarScreen.kt:745` 3 missed branches | `rememberSaveable` restore vs. initial value branches generated by Compose; both restore (round-trip tests) and initial paths run | Justified gap |
| `CalendarScreen.kt:151, 290, 446, 544, 759, 781` | Pre-existing code not changed by this task (759 and 781 are in PeriodPager's drag/follow logic) | Outside task change, no test added |

## Unable to test

- AC5 "the round-trip tests fail on the current code": not re-run here, it needs the base revision checked out (branch changes not allowed for the test-writer); the parent reported 4 of 5 fail on the old code.
- Process death/restart restoring the saved pager page next to a new view model is not tested (the code comment describes it; not an acceptance criterion).
- `sh scripts/check.sh` not run, see .taskcheck.

## Summary

Tests added; production defects were discovered and must be passed to the `fixer` before task completion. TW-1 is a pre-existing agenda Today defect, not a regression of this task; all round-trip behavior of the task passes.
