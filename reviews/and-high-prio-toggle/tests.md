# Test Report

Date: 2026-12-17

Task: and-high-prio-toggle - Android high prio toggle and more-than-3 hint

Scope: task commits of and-high-prio-toggle, final revision 7985d64f220b6a0c8b4c0cbb2c5d9d8ae43fb415. Base given by the parent: 32564acdf55208fe6c7a7b2389848a6aac942110 (claim commit); `git log 32564acdf..HEAD` contains the task work merged from `origin/wip/and-high-prio-toggle` (original wip base fa977a23a). Production commits: 318d14d41 (task detail/create toggle, hint), b1535edb9 (Inbox toggle, hint), 7985d64f2 (TW-1 fix). Test/review commits: 6b0259178, fc588bd8e, e86d6e57e, d0a0fff4f. Round 3 of the test-writer: re-check after the TW-1 fix, the only production change since round 2 (one line in `TaskDetailScreen.kt`: `state.problems[TaskField.HIGH_PRIO]?.let { ProblemText(TaskField.HIGH_PRIO, it) }` under `HighPrioSwitch`). No uncommitted production or test changes.

Requirements:
- tasks/and-high-prio-toggle.md (acceptance criteria 1-3 and the two recorded assumptions: count via dashboard summary, a failed count shows no hint; Inbox chip saved only with Next/Waiting/Schedule)
- SPEC.md §5.2 (high prio not allowed on SOMEDAY or in a tickler, "more than 3" hint)
- reviews/and-high-prio-toggle/review.md (CR-1, CR-4), round-2 finding TW-1
- docs/ARCHITECTURE.md "Coverage", AGENTS.md project notes

## Test files changed

Round 3: none. All round-1 and round-2 test files are committed (6b0259178, fc588bd8e, d0a0fff4f):

- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxHighPrioRepositoryTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxHighPrioHintTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxHighPrioScreenTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxHighPrioToggleTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDetailHighPrioViewModelTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDetailHighPrioScreenTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDraftHighPrioTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/data/HighPrioCounterTest.kt`

## Tests added or updated

Count: 0 in round 3 (round 2 added 7, see d0a0fff4f).

Reason no further test was needed: the fix adds the problem text at the only `HighPrioSwitch` call site (`EditFields`, used by both the edit and the create form). The TW-1 test `a save the server refuses at highPrio shows its problem at the switch` now passes, and it asserts both that the form stays open (switch still on) and that the server text is displayed. Clearing the problem when the flag changes is covered at ViewModel level (`a server problem at highPrio stays until the flag itself is changed`); the screen only renders `state.problems`, so a UI duplicate would add no behavior. The new line is covered (changed-line coverage of `TaskDetailScreen.kt` 22/22).

## Review findings re-checked

- TW-1 (Low, refused highPrio save silent): fixed in 7985d64f2; the test that failed in round 2 passes now.
- CR-1 (P1, no TaskDetail tests): covered by TaskDraftHighPrioTest (11), TaskDetailHighPrioViewModelTest (12), TaskDetailHighPrioScreenTest (8); all pass.
- CR-4 (P3, InboxRepository untested): covered by InboxHighPrioRepositoryTest (12); all pass.

## Requirement coverage

Command A: `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*HighPrio*' --tests '*Inbox*' --tests '*TaskDetail*'` (2026-12-17 00:15 +01:00, BUILD SUCCESSFUL, 76 suites, 662 tests, 0 failures, 0 errors, 0 skipped).
Command B: `cd android && ./gradlew testDebugUnitTest --rerun createDebugUnitTestCoverageReport` (full unit suite, 2026-12-17 00:16:20 to 00:20:41 +01:00, exit 0, 527 suites, 6248 tests, 0 failures, 0 errors, 0 skipped).

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 toggle in task detail, sends highPrio with If-Match (version) | TaskDetailHighPrioScreenTest `the switch shows the task's flag and toggling it saves highPrio with PATCH`, `a flagged task opens with the switch on...`; TaskDetailHighPrioViewModelTest `setting the flag sends highPrio with the loaded version...`, `clearing the flag sends false...`; TaskDraftHighPrioTest (11) | A, B | Pass |
| AC1 toggle in task create | TaskDetailHighPrioScreenTest `the create form sends the flag...`; TaskDraftHighPrioTest `a new task with the flag sends highPrio true...`, `...never sends the flag, even when it was switched on` | A, B | Pass |
| AC1 not on SOMEDAY / tickler (SPEC §5.2) | TaskDetailHighPrioScreenTest `on Someday the switch is off and cannot be used`, `a Someday task opens with the switch disabled`; TaskDraftHighPrioTest `a move to SOMEDAY or into the tickler sends no highPrio...`; TaskDetailHighPrioViewModelTest `moving a flagged task to Someday...` | A, B | Pass |
| AC1 toggle in Inbox processing, PATCH with If-Match | InboxHighPrioScreenTest (5); InboxHighPrioToggleTest (4); InboxHighPrioRepositoryTest (12) | A, B | Pass |
| AC1 a refused highPrio save is visible to the user (TW-1) | TaskDetailHighPrioViewModelTest `a server problem at highPrio stays until the flag itself is changed`; TaskDetailHighPrioScreenTest `a save the server refuses at highPrio shows its problem at the switch` | A, B | Pass |
| AC2 hint above 3 only, not at 3, not when count fails, not when already flagged | TaskDetailHighPrioViewModelTest (hint cases), InboxHighPrioHintTest (6), InboxHighPrioToggleTest, HighPrioCounterTest (5, incl. `the hint is due only above 3`, `a cancelled count is not swallowed as unknown`) | A, B | Pass |
| AC2 non-blocking snackbar (create form closes after it) | TaskDetailHighPrioScreenTest `the create form sends the flag and shows the hint before it closes`, `the create form without a hint closes at once`; InboxHighPrioScreenTest `the hint shows the count and is reported once it is gone` | A, B | Pass |
| AC2 text EN and DE | TaskDetailHighPrioScreenTest `the hint names the count in English and German`; HighPrioAgeTest (plurals present) | A, B | Pass |
| AC3 unit/Robolectric tests for toggle and hint | all of the above | A, B | Pass |
| AC3 `ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` | ktlintCheck in A (Pass), full testDebugUnitTest in B (Pass) | A, B | ktlintCheck and testDebugUnitTest Pass; lintDebug and check.sh Not run: left to the parent (final validation) |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*HighPrio*' --tests '*Inbox*' --tests '*TaskDetail*'`

Result:

Pass: ktlintCheck up to date and passing; 76 suites, 662 tests, 0 failures, 0 errors (counted from `android/app/build/test-results/testDebugUnitTest/*.xml` of this run). TaskDetailHighPrioScreenTest 8/8, including the TW-1 test.

## Full test execution

Command:

`cd android && ./gradlew testDebugUnitTest --rerun createDebugUnitTestCoverageReport`

Result:

Pass: exit 0, 527 suites, 6248 tests, 0 failures, 0 errors, 0 skipped.

## .taskcheck

Result:

Not run: `sh scripts/check.sh` is run by the parent as final validation (it covers all parts; Android unit tests and ktlint passed above).

## Bugs found

None open. TW-1 from round 2 (a save refused at `highPrio` showed no reason) is fixed in 7985d64f2 and its regression test passes.

## Coverage

Status: verified (fresh full-suite run on the final revision, exit 0).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured separately. Changed lines = lines that `git blame HEAD` attributes to the production commits 318d14d41, b1535edb9 or 7985d64f2 (this maps the task lines to their HEAD positions after the merges with main), intersected with JaCoCo `line` entries (source-mapped executable lines); removed lines are not counted.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-high-prio-toggle; base 32564acdf55208fe6c7a7b2389848a6aac942110 (from the parent; the wip work started from fa977a23a); HEAD 7985d64f220b6a0c8b4c0cbb2c5d9d8ae43fb415; production commits 318d14d41, b1535edb9, 7985d64f2 (from the parent and `git log 32564acdf..HEAD`); file list from `git show --name-only` of these commits under `android/app/src/main`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD 7985d64f2, no uncommitted production or test changes (working tree only has review.md/fixes.md from other helpers). SHA-256 before and after the run: TaskDetailScreen.kt c47776d50583a68bf70a6af92a3eafdf791766263b30fac327d44e9799cce196, TaskDetailHighPrioScreenTest d49ad79da375f97e169de99ac878f920c51763f0baf004bdef587bf2941b3da0, TaskDetailHighPrioViewModelTest 7a68ee88b2ec8d3e8c0d22ffe762a8ddc3f80cc2e00c5589bf1d00848de952b2, HighPrioCounterTest 4212b1d30d328b5eca82cc9a33419fedec2a5ab364e3457e4c39d07a9f81b665, InboxHighPrioRepositoryTest 00ff96cf3579560aadee27ef8d67355500420e6a3bd4a601a364f97f56ff1801, InboxHighPrioHintTest 4430b25789c9be3fda6114e2ca7b04381371252fe9b9d9b54cb4aaa0ee1681cb, InboxHighPrioScreenTest fe7d1504905bfe66a2f88cd0d716c4f5eea6b9771dd4c8cbd57a0cb243e5cdc0, TaskDraftHighPrioTest 78ec9113fba65daec1e8cd7d222113248b79151ab82a9ace069cec2d159b8d18.
- Exact included files; renamed/deleted/excluded files and reasons: included `gtd/data/HighPrio.kt`, `gtd/inbox/InboxActions.kt`, `gtd/inbox/InboxRepository.kt`, `gtd/inbox/InboxScreen.kt`, `gtd/inbox/InboxViewModel.kt`, `gtd/task/TaskDetailScreen.kt`, `gtd/task/TaskDetailViewModel.kt` (all under `android/app/src/main/java/ch/sonensei/cockpit/`). Excluded: `res/values/strings_high_prio.xml`, `res/values-de/strings_high_prio.xml` (resources, not instrumented; covered by the string test). No renames or deletions. All 7 files present in the report.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage` (Gradle 9.8.1); `./gradlew testDebugUnitTest --rerun createDebugUnitTestCoverageReport` in `android/`; the whole debug unit test suite.
- Run start/completion time and exit status: 2026-12-17 00:16:20 to 00:20:41 +01:00, exit 0.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`, written 2026-12-17 00:20:40 +01:00, SHA-256 78dceabb4d32b623578cd6021a7a1ffb960f4cda33c3338359469bd257372a5c.
- Evidence outputs are fresh and inputs stayed unchanged: yes (`--rerun` forced all tests, the report timestamp lies inside the run, hashes equal before and after).
- Final run after latest test additions and production fixes: yes (after the TW-1 fix 7985d64f2; no tests added since).

Values below use covered/total (percentage); JaCoCo instruction counters are reported as statements.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `gtd/data/HighPrio.kt` | 79/82 (96.3%) | 8/8 (100.0%) | 5/6 (83.3%) | 13/14 (92.9%) |
| `gtd/inbox/InboxActions.kt` | 464/467 (99.4%) | 58/58 (100.0%) | 28/29 (96.6%) | 46/46 (100.0%) |
| `gtd/inbox/InboxRepository.kt` | 1373/1381 (99.4%) | 108/110 (98.2%) | 19/20 (95.0%) | 97/99 (98.0%) |
| `gtd/inbox/InboxScreen.kt` | 5843/5960 (98.0%) | 173/196 (88.3%) | 123/151 (81.5%) | 485/486 (99.8%) |
| `gtd/inbox/InboxViewModel.kt` | 2720/2772 (98.1%) | 216/236 (91.5%) | 102/104 (98.1%) | 247/249 (99.2%) |
| `gtd/task/TaskDetailScreen.kt` | 10766/12630 (85.2%) | 348/459 (75.8%) | 233/319 (73.0%) | 845/932 (90.7%) |
| `gtd/task/TaskDetailViewModel.kt` | 6880/7052 (97.6%) | 560/642 (87.2%) | 152/157 (96.8%) | 615/622 (98.9%) |
| Aggregate (summed counters, all 7 files, no file missing) | 28125/30344 (92.7%) | 1471/1709 (86.1%) | 662/786 (84.2%) | 2348/2448 (95.9%) |

Changed-line coverage (same run): 103/105 changed executable lines covered (98.1%); branches on changed lines 103/108 (95.4%). Per file: HighPrio.kt 12/13 lines, 8/8 branches; InboxActions.kt 4/4, 8/8; InboxRepository.kt 7/7, 16/16; InboxScreen.kt 17/17, 10/12; InboxViewModel.kt 19/20, 15/16; TaskDetailScreen.kt 22/22, 20/22; TaskDetailViewModel.kt 22/22, 26/26.

Compared with round 2 (pre-fix revision, report 405b9360...): the cancellation rethrow in `HighPrio.kt` and `TaskDetailViewModel` `changed` for HIGH_PRIO are now covered by the round-2 tests, and the new TW-1 line in `TaskDetailScreen.kt` (986) is covered.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `HighPrio.kt:53` (Hilt `dashboardApi` provider) | DI glue | Not tested: plain `retrofit.create`, no behavior |
| `InboxViewModel.kt:160` (Hilt constructor) | DI glue | Not tested |
| `InboxViewModel.kt:243` (1 of 4 branches of `dismissHighPrioHint`) | dismissing keeps a different count | Covered by behavior test `dismissing another count keeps the hint`; the missed branch is the `null` state path, no extra behavior |
| `InboxScreen.kt:260`, `TaskDetailScreen.kt:1366`, `:1373` (2 branches each; the TaskDetailScreen lines moved by one since round 2) | Compose-generated and `enabled && allowed` combinations | Behaviors (offline chip disabled, switch disabled on SOMEDAY, enabled when allowed) are tested; remaining branch combinations add no behavior |

## Unable to test

- `lintDebug` and `sh scripts/check.sh`: not run here, left to the parent's final validation.
- Real device / emulator behavior of the snackbar: Robolectric only, as everywhere in this project's unit suite; no follow-up needed for the criteria.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. The TW-1 fix (7985d64f2) makes the round-2 regression test pass; the focused run (662 tests) and the full Android unit suite with coverage (6248 tests) pass on the final revision. Whole-file lines 2348/2448 (95.9%), changed lines 103/105 (98.1%); the remaining gaps are DI glue and Compose branch combinations.
