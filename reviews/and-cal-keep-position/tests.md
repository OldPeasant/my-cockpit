# Test Report

Date: 2026-11-30

Task: and-cal-keep-position - Android calendar: closing an entry keeps the scroll position (no jump to today)

Scope: `git diff 21ffeb3aa HEAD -- android`, base 21ffeb3aa, task commits fa16a590c..3bcd0b7e2 (fa16a590c fix, 2d0cb94e1 round-trip tests, 039690f00 test-writer round 1, 3bcd0b7e2 fixer: TW-1 fix and CR-1 rename; the other commits in the range are board/review/merge commits without Android code). Measured at HEAD 3bcd0b7e2 with a clean working tree (round 2 changed no files besides this report).

Requirements:
- tasks/and-cal-keep-position.md acceptance criteria (primary)
- reviews/and-cal-keep-position/fixes.md (TW-1 fix, CR-1 rename)
- docs/ARCHITECTURE.md "Coverage", AGENTS.md project notes
- Parent instructions: round 2 on the final code, add tests only for a real remaining gap

## Test files changed

None in round 2. The task's test file is `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/CalendarWithEditorPositionTest.kt` (11 tests, written in earlier commits by the implementer, the round-1 test-writer and the fixer).

## Tests added or updated

Count: 0 in round 2.

The TW-1 fix is covered by two tests already in the file:
- `Today in the agenda goes back to today from a later day of the first loaded days` (the round-1 regression test, failed before the fix, passes now)
- `a Today press already handled does not move the agenda again after closing an entry` (added by the fixer: the new counter does not re-scroll the agenda after a round trip)

Both branches of the new agenda effect (`hasItems && handledToday != state.todayRequests`) are covered (JaCoCo reports no missed branch on any changed line), and the counter increment in `CalendarViewModel.goToToday()` is executed by these tests. The remaining case from the code comment (Today pressed in a grid view, then the agenda opened) is not separately tested: the agenda is then freshly composed at `from = today`, so a missing scroll is not observable and it is not an acceptance criterion. No gap justified a new test.

## Requirement coverage

All tests below are in `CalendarWithEditorPositionTest` and ran in the full suite command `android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug --continue` (2026-11-30, 5967 tests, 0 failures).

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 Agenda: later day (also days loaded by infinite scroll), open, close via back and save keeps position | `closing an entry far down the agenda, also in days loaded later, keeps the agenda where it was` | full suite command above | Pass |
| AC2 Day/week/month: other period and hour kept after open/close | `closing an entry in the week view keeps the week and the hour it was scrolled to`, `a new event cancelled in the month view keeps the month`, `a birthday opened from the day view goes back to its day and hour` | same | Pass |
| AC3 New event (add button) cancelled; birthday contact and back | `a new event from the add button, cancelled, keeps the agenda where it was`, week test (add part), month test, birthday test | same | Pass. Not exercised: a new event saved (no create stub; same state-holder path as save of an existing entry, which AC1 covers), and long press as the opener (opens the same editor state as the add button; opening itself covered by the existing CalendarWithEditorLongPressTest) |
| AC4 Fresh calendar opens the agenda at today | `a fresh calendar still opens the agenda at today` | same | Pass |
| AC4 Today button after a round trip (week) | `after closing an entry in a later week, Today still goes back to this week` | same | Pass |
| AC4 Today button after a round trip (agenda, range grown by infinite scroll) | `after closing an entry in days loaded later, Today still goes back to today` | same | Pass |
| AC4 Today button in the agenda within the first loaded days (TW-1) | `Today in the agenda goes back to today from a later day of the first loaded days` | same | Pass (fixed by 3bcd0b7e2) |
| TW-1 fix does not break the kept position | `a Today press already handled does not move the agenda again after closing an entry` | same | Pass |
| AC4 Saved change still shows after closing (reload) | `a change saved while the editor was open shows after closing it, at the kept agenda position`; AC1 test asserts the range survives the save | same | Pass |
| AC5 Compose round-trip tests fail on the old code | stated by the parent in round 1 (4 of the 5 original tests fail on the old code) | not re-run by the test-writer (needs the base revision checked out; branch changes are not allowed) | Not run: needs a checkout of the base revision |
| AC5 `./gradlew ktlintCheck testDebugUnitTest lintDebug` | full Android suite | `android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug --continue` | Pass: BUILD SUCCESSFUL, 5967 tests, 0 failures, 0 errors, 0 skipped; ktlintCheck and lintDebug pass |
| AC5 `sh scripts/check.sh` | | | Not run: the parent runs `.taskcheck` |

## Focused test execution

Command:

Not run separately in round 2: the full suite below includes all 11 tests of `CalendarWithEditorPositionTest` (its JUnit XML, written 2026-11-30T17:00:22Z, shows 11 tests, 0 failures, 0 errors) and the other calendar tests.

Result:

Pass

## Full test execution

Command:

`android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug --continue` from the repo root (2026-11-30 17:58 to 18:09 +01:00 wall clock; Gradle reported BUILD SUCCESSFUL in 4m 25s, exit 0)

Result:

Pass - 5967 tests, 0 failures, 0 errors, 0 skipped (summed from `android/app/build/test-results/testDebugUnitTest/*.xml`). ktlintCheck and lintDebug passed.

## .taskcheck

Result:

Not run (the parent worker runs it, as instructed).

## Bugs found

None in round 2. TW-1 from round 1 (agenda Today button did nothing within the first loaded days) is fixed by 3bcd0b7e2; its regression test passes.

## Coverage

Status: verified - fresh JaCoCo data from the passing full-suite run above.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured by intersecting JaCoCo XML line entries with the added/modified lines of `git diff -U0 21ffeb3aa HEAD` per file (comment, import and declaration-only lines have no JaCoCo entry and are not counted). CalendarWithEditor.kt 11/11, CalendarScreen.kt 8/8, CalendarViewModel.kt 4/4 executable changed lines covered; no changed line has a missed branch.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-cal-keep-position, base 21ffeb3aa, HEAD 3bcd0b7e2, task commits fa16a590c..3bcd0b7e2 given by the parent; the diff touches only files within the task's touches.
- Source/test snapshot identifier (including uncommitted inputs): clean tree at 3bcd0b7e2; sha256 CalendarScreen.kt 2a5796fd1a4a09c9b5a9a192dc89a5615b73d173e40ac48768e65b1c92f47196, CalendarViewModel.kt 67b4b3ab74f39d4594d313e76c094037b8eccde2f610b7754714b05c79df586a, CalendarWithEditor.kt b5d85efa7d0a0faa487c112df4ec41972ffc0e4fb91377d163abb2ebdfe4ba53, CalendarWithEditorPositionTest.kt 0b275333cbbf323d3ef360bbd425ec406468f433f79333e4440f20064b9fe051 (identical before and after the runs).
- Exact included files; renamed/deleted/excluded files and reasons: `android/app/src/main/java/ch/sonensei/cockpit/calendar/edit/CalendarWithEditor.kt`, `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarScreen.kt`, `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarViewModel.kt`. No renames, deletions or exclusions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage` (Gradle 9.8.1); repo root; full `testDebugUnitTest` (all tests) in the full-suite command, then `android/gradlew -p android createDebugUnitTestCoverageReport` (testDebugUnitTest UP-TO-DATE, so the report reads the exec of the full run).
- Run start/completion time and exit status: full suite started 17:58 +01:00, exit 0; coverage report task exit 0 at 18:09:14 +01:00.
- Generated report paths and report hashes/run identifier: `android/app/build/outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec` (written 18:03:22, sha256 b9ca174cca3a2ee6c92530ee239b5c33f9580103712d85f08f9900301e5600ac), `android/app/build/reports/coverage/test/debug/report.xml` (written 18:09:14, sha256 6fa97ded98b4257ba3ec6b308d7dbdce9487bcdda0b786c3ef8e6057f74246ba).
- Evidence outputs are fresh and inputs stayed unchanged: yes; the exec was written during this test run (test task executed, not up to date) and the input hashes are unchanged.
- Final run after latest test additions and production fixes: yes (after the fixer's commit 3bcd0b7e2; round 2 changed no code or tests).

Values below use covered/total (percentage); statements are JaCoCo instructions, functions are JaCoCo methods.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/calendar/edit/CalendarWithEditor.kt` | 493/524 (94.1%) | 20/26 (76.9%) | 12/13 (92.3%) | 38/38 (100.0%) |
| `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarScreen.kt` | 9264/9370 (98.9%) | 276/304 (90.8%) | 188/205 (91.7%) | 794/800 (99.3%) |
| `android/app/src/main/java/ch/sonensei/cockpit/calendar/agenda/CalendarViewModel.kt` | 3415/3440 (99.3%) | 267/280 (95.4%) | 71/71 (100.0%) | 312/312 (100.0%) |
| Aggregate (3 files, summed counters) | 13172/13334 (98.8%) | 563/610 (92.3%) | 271/289 (93.8%) | 1144/1150 (99.5%) |

No scoped file is missing or excluded.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `CalendarWithEditor.kt` partially covered lines 37, 41, 67; 1 method missed | Compose compiler generated skip/changed branches and a synthetic lambda; all source lines covered | Justified gap, no behavior |
| `CalendarScreen.kt` uncovered lines 152, 291, 447, 545, 770, 792 | Pre-existing code not changed by this task (770 and 792 are in PeriodPager's drag/follow logic, shifted by the added lines) | Outside the task change, no test added |
| `CalendarScreen.kt` partially covered pre-existing lines (e.g. 147-205, 860-862) | Compose generated branches and pre-existing UI branches | Outside the task change; all changed lines (new Today effect, saveable PeriodPager base and pager state) have no missed branches |
| `CalendarViewModel.kt` 13 missed branches on pre-existing lines (33-37, 187, 199, 251, 343, 384, 435, 528) | Data class/generated and pre-existing branches | Outside the task change; `goToToday` and `todayRequests` fully covered |

## Unable to test

- AC5 "the round-trip tests fail on the current code": not re-run here, it needs the base revision checked out (branch changes are not allowed for the test-writer); the parent reported 4 of 5 original tests fail on the old code.
- A new event saved (instead of cancelled) in the round trip: no create stub in the test's repository mock; the state-holder path is the same as saving an existing entry (covered by AC1). Low risk, no follow-up needed unless the parent wants it.
- Process death/restart restoring the pager page next to a new view model (CR-2): not an acceptance criterion; left out as the fixer recorded.
- `sh scripts/check.sh`: left to the parent.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. TW-1 is fixed and its regression test passes; the full Android suite (ktlintCheck, 5967 unit tests, lintDebug) passes on 3bcd0b7e2.
