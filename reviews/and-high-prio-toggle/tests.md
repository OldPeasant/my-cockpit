# Test Report

Date: 2026-12-16

Task: and-high-prio-toggle - Android high prio toggle and more-than-3 hint

Scope: `git diff fa977a23a..HEAD` (base fa977a23adf017767988c5cc3a52b716fac42bf7, HEAD e86d6e57e42a79fef22743cee19f6ecdac51a5c6), Android only. Task commits as given by the parent: 318d14d41, b1535edb9 (production), 6b0259178, fc588bd8e, e86d6e57e (tests, review). Round 2 of the test-writer: the round-1 tests committed in fc588bd8e were reviewed, formatted and extended. Production code was not changed.

Requirements:
- tasks/and-high-prio-toggle.md (acceptance criteria 1-3 and the two recorded assumptions: count via dashboard summary, a failed count shows no hint; Inbox chip saved only with Next/Waiting/Schedule)
- SPEC.md §5.2 (high prio not allowed on SOMEDAY or in a tickler, "more than 3" hint)
- reviews/and-high-prio-toggle/review.md (CR-1, CR-4)
- docs/ARCHITECTURE.md "Coverage", AGENTS.md project notes

## Test files changed

Uncommitted, in the working tree (the parent commits them):

- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxHighPrioRepositoryTest.kt` (4 tests added)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDetailHighPrioViewModelTest.kt` (1 test added, ktlint format)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDetailHighPrioScreenTest.kt` (1 test added, fails on purpose: TW-1; ktlint format)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/data/HighPrioCounterTest.kt` (1 test added)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxHighPrioHintTest.kt` (ktlint format only)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxHighPrioScreenTest.kt` (ktlint format only)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDraftHighPrioTest.kt` (ktlint format only)

The round-1 files failed `ktlintCheck` (31 violations: chain-method-continuation, argument-list-wrapping and similar); `./gradlew ktlintTestSourceSetFormat` fixed them, the diff is formatting only.

## Tests added or updated

Count: 7 added (plus 5 files reformatted without changing assertions)

- InboxHighPrioRepositoryTest: `done with the flag set completes without sending it`, `done with the flag and another change patches only the other change`, `a retry as tickler after the flag was saved and then switched off sends nothing`, `a reloaded item newer than the cached save uses its own flag`
- TaskDetailHighPrioViewModelTest: `a server problem at highPrio stays until the flag itself is changed`
- TaskDetailHighPrioScreenTest: `a save the server refuses at highPrio shows its problem at the switch` (FAILS, TW-1)
- HighPrioCounterTest: `a cancelled count is not swallowed as unknown`

## Review findings re-checked

- CR-1 (P1, no TaskDetail tests): covered now. TaskDraftHighPrioTest (11 tests: createRequest, patch only when allowed and changed, no highPrio on a move to SOMEDAY/tickler, move from SOMEDAY with the flag), TaskDetailHighPrioViewModelTest (12 tests: edit-save hint above 3, none at 3 / no count / already flagged / clearing / refused save / move to Someday, hint cleared once shown, create hint, create without flag not counted, offline create), TaskDetailHighPrioScreenTest (switch shows and toggles the flag and PATCHes `{"highPrio":true}` with version 3, switch disabled and off on SOMEDAY, create form sends the flag and closes only after the hint is gone, closes at once without hint, EN and DE hint strings). All pass except the new TW-1 test.
- CR-4 (P3, InboxRepository untested): covered. InboxHighPrioRepositoryTest (MockWebServer, same harness as InboxRepositoryTest) asserts the PATCH body `{"highPrio":true}` with If-Match of the cached version for Next, Waiting and Schedule; `highPrio:false` when clearing; no highPrio PATCH for Someday, Tickler, Done and Trash; only other changed fields patched for Someday/Done; the `clarified` retry cache (retry as Someday, Tickler or Next after a saved flag sends nothing again; a reloaded newer item ignores the stale cache). The cache tests fail if `savedHighPrio` used the item's flag instead of the cache, or ignored the version check.

## Requirement coverage

Command A: `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*HighPrio*'` (2026-12-16 ~20:37, 18 suites, 118 tests, 1 failure).
Command B: `cd android && ./gradlew testDebugUnitTest --rerun createDebugUnitTestCoverageReport` (full unit suite, 20:30-20:34, exit 0; before the last 3 tests were added).

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 toggle in task detail, sends highPrio with If-Match (version) | TaskDetailHighPrioScreenTest `the switch shows the task's flag and toggling it saves highPrio with PATCH`, `a flagged task opens with the switch on...`; TaskDetailHighPrioViewModelTest `setting the flag sends highPrio with the loaded version...`, `clearing the flag sends false...`; TaskDraftHighPrioTest (11) | A | Pass |
| AC1 toggle in task create | TaskDetailHighPrioScreenTest `the create form sends the flag...`; TaskDraftHighPrioTest `a new task with the flag sends highPrio true...`, `...never sends the flag, even when it was switched on` | A | Pass |
| AC1 not on SOMEDAY / tickler (SPEC §5.2) | TaskDetailHighPrioScreenTest `on Someday the switch is off and cannot be used`, `a Someday task opens with the switch disabled`; TaskDraftHighPrioTest `a move to SOMEDAY or into the tickler sends no highPrio...`; TaskDetailHighPrioViewModelTest `moving a flagged task to Someday...` | A | Pass |
| AC1 toggle in Inbox processing, PATCH with If-Match | InboxHighPrioScreenTest (5); InboxHighPrioToggleTest (4); InboxHighPrioRepositoryTest (12, incl. 4 new) | A | Pass |
| AC1 a refused highPrio save is visible to the user | TaskDetailHighPrioViewModelTest `a server problem at highPrio stays until the flag itself is changed` (Pass); TaskDetailHighPrioScreenTest `a save the server refuses at highPrio shows its problem at the switch` (Fail, TW-1) | A | Fail |
| AC2 hint above 3 only, not at 3, not when count fails, not when already flagged | TaskDetailHighPrioViewModelTest (hint cases), InboxHighPrioHintTest (6), InboxHighPrioToggleTest, HighPrioCounterTest `the hint is due only above 3`, `an error status...`, `an unreachable server...`, `a cancelled count is not swallowed as unknown` | A | Pass |
| AC2 non-blocking snackbar (create form closes after it) | TaskDetailHighPrioScreenTest `the create form sends the flag and shows the hint before it closes`, `the create form without a hint closes at once`; InboxHighPrioScreenTest `the hint shows the count and is reported once it is gone` | A | Pass |
| AC2 text EN and DE | TaskDetailHighPrioScreenTest `the hint names the count in English and German`; HighPrioAgeTest (plurals present) | A | Pass |
| AC3 unit/Robolectric tests for toggle and hint | all of the above | A | Pass except TW-1 |
| AC3 `ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` | ktlintCheck: part of A (Pass). testDebugUnitTest: full suite in B passed; with the new TW-1 test it fails until fixed | A, B | Not run in final form: lintDebug and check.sh left to the parent; they fail on TW-1 until the fix |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*HighPrio*'`

Result:

Fail: 118 tests, 117 passed, 1 failed (`TaskDetailHighPrioScreenTest` / `a save the server refuses at highPrio shows its problem at the switch`, TW-1). ktlintCheck passed.

## Full test execution

Command:

`cd android && ./gradlew testDebugUnitTest --rerun createDebugUnitTestCoverageReport`

Result:

Pass (exit 0, BUILD SUCCESSFUL in 4m 17s) on the snapshot with the 4 new repository tests and the formatted round-1 files, before the ViewModel, screen and counter tests were added. Not rerun afterwards: with the deliberate TW-1 failure the full suite fails, the other two new tests passed in the focused run.

## .taskcheck

Result:

Not run: `sh scripts/check.sh` runs the Android unit suite, which fails on TW-1 until the production fix; the parent runs it after the fix.

## Bugs found

### A save refused at highPrio shows no reason

Finding ID:

`TW-1`

Test:

`TaskDetailHighPrioScreenTest` / `a save the server refuses at highPrio shows its problem at the switch` (`android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDetailHighPrioScreenTest.kt:113`)

Production source:

`android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailScreen.kt:1351-1374` (`HighPrioSwitch` renders no field problem), together with `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailViewModel.kt:777-787` (`refused`: a field error that maps to a `TaskField` is stored in `problems` and the message is set to null).

Requirement:

AC1 (the toggle sends highPrio to the server and handles its answer as usual): the server refuses `highPrio` with a field error "is not allowed on the SOMEDAY list or in a tickler" (server `TaskService`, 400 Problem Details). The task adds `TaskField.HIGH_PRIO` so such an error is mapped to the flag (round-1 test `a server error for highPrio is shown at the flag`), like every other form field shows its server problem (`ProblemText` / `FormGroup`).

Expected behavior:

After a save the server refuses with a `highPrio` field error, the form stays open and the user sees the problem (at the switch, as the other fields do; or at least a failure message).

Actual behavior:

The ViewModel stores `problems[HIGH_PRIO] = Server(text)` and sets no message; `HighPrioSwitch` never reads `state.problems[TaskField.HIGH_PRIO]`. The save silently stops: no field text, no snackbar. Before this task an unknown `highPrio` field would at least have produced the generic `Failed` message (unplaced field).

Severity:

Low (the client already avoids sending the flag on SOMEDAY or with a tickler, so the server rejects it only when client and server disagree, but then the failure is silent).

Fix required:

`Yes — production code must be fixed by the parent worker / fixer.`

## Coverage

Status: verified for the snapshot of command B (full unit suite, exit 0); the final test snapshot adds 3 tests that could not be included in a coverage run because the full suite fails on TW-1 (the report would not be generated). The numbers below are therefore a lower bound for the final tests.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured separately by intersecting the JaCoCo `line` entries (source-mapped executable lines) with the added/modified lines of `git diff -U0 fa977a23a..HEAD -- android/app/src/main/java`; removed lines are not counted.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-high-prio-toggle; base fa977a23adf017767988c5cc3a52b716fac42bf7 (from the parent); HEAD e86d6e57e42a79fef22743cee19f6ecdac51a5c6; production commits 318d14d41 and b1535edb9; the file list from `git diff --name-only fa977a23a..HEAD -- android/app/src/main` matches the task acceptance criteria and the review.
- Source/test snapshot identifier (including uncommitted inputs): production files = HEAD (no uncommitted production changes). Coverage run (B) test snapshot SHA-256: InboxHighPrioRepositoryTest 00ff96cf...f1801, InboxHighPrioHintTest 4430b257...1cb, InboxHighPrioScreenTest fe7d1504...cdc0, TaskDetailHighPrioScreenTest 04c5fb84...c1a, TaskDetailHighPrioViewModelTest 0b7b6854...001, TaskDraftHighPrioTest 78ec9113...8d18, HighPrioCounterTest b1fd9f295b5bdcdc3f85b31d228a73080ce80abcd182065b609fe3a1a703cb6a; verified unchanged after the run. Final test snapshot (after the 3 later tests): HighPrioCounterTest 4212b1d30d328b5eca82cc9a33419fedec2a5ab364e3457e4c39d07a9f81b665, TaskDetailHighPrioScreenTest d49ad79da375f97e169de99ac878f920c51763f0baf004bdef587bf2941b3da0, TaskDetailHighPrioViewModelTest 7a68ee88b2ec8d3e8c0d22ffe762a8ddc3f80cc2e00c5589bf1d00848de952b2, others as above.
- Exact included files; renamed/deleted/excluded files and reasons: included `gtd/data/HighPrio.kt`, `gtd/inbox/InboxActions.kt`, `gtd/inbox/InboxRepository.kt`, `gtd/inbox/InboxScreen.kt`, `gtd/inbox/InboxViewModel.kt`, `gtd/task/TaskDetailScreen.kt`, `gtd/task/TaskDetailViewModel.kt` (all under `android/app/src/main/java/ch/sonensei/cockpit/`). Excluded: `res/values/strings_high_prio.xml`, `res/values-de/strings_high_prio.xml` (resources, not instrumented; covered by the string test). No renames or deletions. All 7 files were present in the report.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage` (Gradle 9.8.1); `./gradlew testDebugUnitTest --rerun createDebugUnitTestCoverageReport` in `android/`; the whole debug unit test suite.
- Run start/completion time and exit status: 2026-12-16 20:30:16 to 20:34:38 +01:00, exit 0.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`, written 20:34:37, SHA-256 405b93605c84ea83dd6e599facc21f90072c9714839f67e1b7e137421947ed95.
- Evidence outputs are fresh and inputs stayed unchanged: yes (`--rerun` forced the tests, the report timestamp is from this run, test hashes checked before and after).
- Final run after latest test additions and production fixes: no; 3 tests were added after it and the full suite now fails on TW-1. No production fix yet. After the fix a new coverage run is needed.

Values below use covered/total (percentage); JaCoCo instruction counters are reported as statements.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `gtd/data/HighPrio.kt` | 76/82 (92.7%) | 8/8 (100.0%) | 5/6 (83.3%) | 11/14 (78.6%) |
| `gtd/inbox/InboxActions.kt` | 464/467 (99.4%) | 58/58 (100.0%) | 28/29 (96.6%) | 46/46 (100.0%) |
| `gtd/inbox/InboxRepository.kt` | 1373/1381 (99.4%) | 108/110 (98.2%) | 19/20 (95.0%) | 97/99 (98.0%) |
| `gtd/inbox/InboxScreen.kt` | 5843/5960 (98.0%) | 173/196 (88.3%) | 123/151 (81.5%) | 485/486 (99.8%) |
| `gtd/inbox/InboxViewModel.kt` | 2720/2772 (98.1%) | 216/236 (91.5%) | 102/104 (98.1%) | 247/249 (99.2%) |
| `gtd/task/TaskDetailScreen.kt` | 10732/12596 (85.2%) | 346/457 (75.7%) | 233/319 (73.0%) | 844/931 (90.7%) |
| `gtd/task/TaskDetailViewModel.kt` | 6871/7052 (97.4%) | 557/642 (86.8%) | 152/157 (96.8%) | 614/622 (98.7%) |
| Aggregate (summed counters, all 7 files, no file missing) | 28079/30310 (92.6%) | 1466/1707 (85.9%) | 662/786 (84.2%) | 2344/2447 (95.8%) |

Changed-line coverage (same run): 99/104 changed executable lines covered (95.2%); branches on changed lines 99/106 (93.4%). Per file: HighPrio.kt 10/13 lines, 8/8 branches; InboxActions.kt 4/4, 8/8; InboxRepository.kt 7/7, 16/16; InboxScreen.kt 17/17, 10/12; InboxViewModel.kt 19/20, 15/16; TaskDetailScreen.kt 21/21, 18/20; TaskDetailViewModel.kt 21/22, 24/26.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `HighPrio.kt:45-46` (rethrow of CancellationException) | a cancelled count must not be turned into "no count" | Test added after the run: HighPrioCounterTest `a cancelled count is not swallowed as unknown` (passes; not in the measured run) |
| `HighPrio.kt:53` (Hilt `dashboardApi` provider) | DI glue | Not tested: plain `retrofit.create`, no behavior |
| `TaskDetailViewModel.kt:1065` (`changed` for HIGH_PRIO) | a server problem at the flag is cleared when the flag changes | Test added after the run: TaskDetailHighPrioViewModelTest `a server problem at highPrio stays until the flag itself is changed` (passes; not in the measured run); the UI side is TW-1 |
| `InboxViewModel.kt:160` (Hilt constructor) | DI glue | Not tested |
| `InboxViewModel.kt:243` (1 of 4 branches of `dismissHighPrioHint`) | dismissing keeps a different count | Covered by behavior test `dismissing another count keeps the hint`; the missed branch is the `null` state path, no extra behavior |
| `InboxScreen.kt:260`, `TaskDetailScreen.kt:1365`, `:1372` (2 branches each) | Compose-generated and `enabled && allowed` combinations | Behaviors (offline chip disabled, switch disabled on SOMEDAY, enabled when allowed) are tested; remaining branch combinations add no behavior |

## Unable to test

- `lintDebug` and `sh scripts/check.sh` in the final state: not run here, they fail on TW-1 by design until the production fix; the parent runs them afterwards.
- Real device / emulator behavior of the snackbar: Robolectric only, as everywhere in this project's unit suite; no follow-up needed for the criteria.

## Summary

Tests added; production defects were discovered and must be passed to the `fixer` before task completion (TW-1, Low: a save refused at `highPrio` shows no reason). CR-1 and CR-4 are covered by tests that pass. Coverage of the task files was measured on a fresh full-suite run (whole-file lines 2344/2447, changed lines 99/104); a new coverage run is needed after the fix.
