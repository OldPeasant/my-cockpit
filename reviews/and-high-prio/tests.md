# Test Report

Date: 2026-12-17

Task: and-high-prio - Android: high prio badge, toggle, sorting and hint

Scope: base 538f71f8d2aa42a3e290d27adc733af3bfa84fe2 .. HEAD 1a66d31fa208362bf8702747c0f53e0295665775 (branch main, working tree clean). Task-owned commits (all android commits in the range, from the task and its subtasks and-high-prio-sort, -badge, -toggle, -capture): 9470f9409, 41d9d89de, 120b5cdc6, fd5ccafac, 1a896e204, 1470640db, a178e578e, 1a2097a77, cea7d0fc6, ef667452d, b4b277036, 815b60236, 8af7d1e1c, 481166c33, 1a66d31fa (fixes CR-1..3). The only other android change in the range, `android/gradle.properties` (bae8c219e, task build-memory-defaults), is excluded.

Requirements:
- `tasks/and-high-prio.md` acceptance criteria 1-7
- SPEC.md 5.2 "High prio", 5.3 "High prio display", 4.5 `!!` (as referenced by the task)
- `docs/ARCHITECTURE.md` "Coverage", `docs/QUALITY.md`
- Parent instruction: document existing coverage, add tests only for a real acceptance-criteria gap

## Test files changed

- None in this run. No gap against the acceptance criteria was found, so no tests were added (this keeps the parallel code review fresh). The task's existing test files (added by the subtasks, the round-1 test-writer and the fixer) are listed under "Requirement coverage".

## Tests added or updated

Count: 0 (in this run). Existing task tests: 170 tests in 22 test classes, all executed in this run.

## Requirement coverage

Command for every row (one fresh run, test task forced to re-execute):
`cd android && ./gradlew testDebugUnitTest --rerun createDebugUnitTestCoverageReport` -> BUILD SUCCESSFUL, 6257 tests, 0 failures, 0 errors, 0 skipped.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| 1. Toggle in task detail / task create and in Inbox processing | TaskDetailHighPrioScreenTest (switch shows flag and PATCHes highPrio, flagged task switches off with false, server problem at the switch, Someday disables the switch, create form sends the flag), TaskDetailHighPrioViewModelTest (12), TaskDraftHighPrioTest (11: flag allowed except SOMEDAY/tickler, sent only when changed, move cases), InboxHighPrioToggleTest (4: chip toggles, flagged item selected, offline disabled), InboxHighPrioRepositoryTest (12: flag saved with action, Someday/Tickler/Done/Trash never send it, retries), InboxViewModelHighPrioTest | as above | Pass |
| 2. Icon + text "High prio" / "Hohe Priorität" + age, not color only, in every task list, project detail and task detail | HighPrioBadgeTest (10: label and age, singular day, today, future clamps to today, no badge for normal task, TaskHeadline, Next row, per-task tag), HighPrioAgeTest (10: calendar days, zone, DST, clamping, EN/DE strings and placeholders), HighPrioBadgeScreensTest (15: Next, Today, Waiting For, Scheduled, Tickler, Someday, project detail, Logbook (CR-1), Inbox list and processing card, task detail with and without flag) | as above | Pass |
| 3. Inbox, Next, Today, Waiting For, Scheduled, Tickler: high prio first (oldest highPrioSince), then "New today", then the rest; filters still apply; project detail keeps manual order | HighPrioTest (9: ordering, stable ties, next-actions three-tier order, waiting/scheduled/tickler), NextViewModelHighPrioTest (incl. context filter hides a high-prio task of another context), TodayViewModelHighPrioTest (high prio first inside each section), HighPrioListViewModelsTest (waiting, scheduled, tickler), InboxHighPrioScreenTest (oldest flag is the current item), ProjectDetailHighPrioOrderTest (2: project order kept, manual reorder kept) | as above | Pass |
| 4. More-than-3 hint as a non-blocking snackbar | HighPrioCounterTest (5: hint due only above 3, count failure counts as unknown, cancellation not swallowed), InboxHighPrioHintTest (6), InboxHighPrioScreenTest (hint shows count and is reported once gone, no hint no snackbar), TaskDetailHighPrioViewModelTest (exactly 3 or unknown shows plain Saved, already-flagged not counted, refused save no hint), TaskDetailHighPrioScreenTest (hint before the create form closes, dismissible, EN/DE text; CR-3 fix) | as above | Pass |
| 5. Room cache stores highPrioSince (schema bump / destructive fallback); cached lists sort the same offline | HighPrioCacheMigrationTest (2: schema 4 column, v3 cache opens as v4 emptied then keeps highPrioSince), HighPrioCacheTest (round trip and offline sort), HighPrioTest (cache row instant and null round trip, live mapping), HighPrioOfflineViewsTest (3: offline inbox, next with context filter, today) | as above | Pass |
| 6. CaptureSyntax preview recognises `!!` | CaptureSyntaxTest (43, of which 12 on `!!`: standalone token, inside a word, tab, punctuation, NBSP, glued to a date, with due date in either order, with list tokens, later lines, title line of only tokens), CaptureHighPrioSheetTest (4: chip shown / not shown, next to other chips, hidden for read later) | as above | Pass |
| 7. Unit/Robolectric tests for sorting, badge, toggle, hint, `!!`; `./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass | all of the above; `cd android && ./gradlew ktlintCheck lintDebug` | as above, plus the lint command | testDebugUnitTest: Pass (fresh). ktlintCheck lintDebug: Pass (BUILD SUCCESSFUL, tasks UP-TO-DATE, i.e. Gradle had already verified identical inputs). `sh scripts/check.sh`: Not run here - it is run by the parent worker as `.taskcheck` |

## Focused test execution

Command:

`cd android && ./gradlew testDebugUnitTest --rerun createDebugUnitTestCoverageReport` (the focused high-prio classes ran inside this full run; per-class results read from `android/app/build/test-results/testDebugUnitTest/*.xml`)

Result:

Pass - 170 high-prio related tests in 22 classes (CaptureHighPrioSheetTest 4, CaptureSyntaxTest 43, HighPrioAgeTest 10, HighPrioBadgeScreensTest 15, HighPrioBadgeTest 10, HighPrioCacheMigrationTest 2, HighPrioCacheTest 1, HighPrioCounterTest 5, HighPrioListViewModelsTest 3, HighPrioOfflineViewsTest 3, HighPrioTest 9, InboxHighPrioHintTest 6, InboxHighPrioRepositoryTest 12, InboxHighPrioScreenTest 5, InboxHighPrioToggleTest 4, InboxViewModelHighPrioTest 1, NextViewModelHighPrioTest 2, ProjectDetailHighPrioOrderTest 2, TaskDetailHighPrioScreenTest 9, TaskDetailHighPrioViewModelTest 12, TaskDraftHighPrioTest 11, TodayViewModelHighPrioTest 1), 0 failures.

## Full test execution

Command:

`cd android && ./gradlew testDebugUnitTest --rerun createDebugUnitTestCoverageReport`, then `cd android && ./gradlew ktlintCheck lintDebug`

Result:

Pass - full Android unit suite 6257 tests, 0 failures, 0 errors, 0 skipped (3m 57s, exit 0). ktlintCheck + lintDebug exit 0. Server and web suites were not run (the task changes only `android/`).

## .taskcheck

Result:

Not run - `sh scripts/check.sh` is left to the parent worker (it runs `.taskcheck` before `done`; it also runs server and web, which this task does not touch).

## Bugs found

None. No production defect was found by the existing tests or by inspecting the uncovered changed lines.

## Coverage

Status: verified (fresh run, exit 0).

Metric: whole-file coverage of task-changed production files (JaCoCo counters; includes pre-existing code in those files and hits from pre-existing tests).
Changed-line coverage: measured separately - added/modified lines from `git diff -U0 538f71f8d..HEAD -- android/app/src/main/java` intersected with the JaCoCo `line` elements of the same report (non-executable lines not counted): 176/178 executable changed lines covered (98.9%); branches on changed lines 149/154 (96.8%, JaCoCo branch counters of those lines).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-high-prio; base 538f71f8d2aa42a3e290d27adc733af3bfa84fe2 (given by the parent); HEAD 1a66d31fa208362bf8702747c0f53e0295665775; scope from `git diff --name-only base..HEAD -- android/app/src/main/java`, checked against `git log --no-merges base..HEAD -- android` (only and-high-prio and subtask commits, plus bae8c219e for `android/gradle.properties`, excluded).
- Source/test snapshot identifier (including uncommitted inputs): HEAD 1a66d31fa, working tree clean (no uncommitted or untracked inputs); sha256 over the task-changed `android/app/src` files = daac1eb4bb653a10b223bfec190f834862d0274f65525764f3dcffb36ec327fb, identical before and after the run.
- Exact included files: 23 Kotlin files under `android/app/src/main/java/ch/sonensei/cockpit/` (table below). Excluded: `android/app/src/main/res/values/strings_high_prio.xml`, `values-de/strings_high_prio.xml` (resources, not instrumented; covered by HighPrioAgeTest string checks and lintDebug MissingTranslation), Room schema `4.json` (generated), `android/gradle.properties` (other task, config). No renamed or deleted files; no missing scoped file in the report.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage` (report.xml format 1.0, JDK 21.0.12.1, Gradle 9.8.1); `./gradlew testDebugUnitTest --rerun createDebugUnitTestCoverageReport` in `android/`; all debug unit tests.
- Run start/completion time and exit status: 2026-12-17T00:58:07+01:00 to 2026-12-17T01:02:05+01:00, exit 0.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml` sha256 eb0b58b808f4f97afc9180eff8868e6f982f8ad119fba42e4a136eecd644a8ce, JaCoCo session id dell26-4683050d; test results `android/app/build/test-results/testDebugUnitTest/`.
- Evidence outputs are fresh and inputs stayed unchanged: yes - `--rerun` forced testDebugUnitTest to execute (an earlier non-forced attempt was UP-TO-DATE and is not used); the report was regenerated by this run; the source hash was the same before and after.
- Final run after latest test additions and production fixes: yes - HEAD includes the fixer commit 1a66d31fa (CR-1..3) and this run added no tests.

Values below use covered/total (percentage); zero-denominator metrics are N/A. Statements = JaCoCo INSTRUCTION counter.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `capture/share/CaptureSheet.kt` | 3030/3050 (99.3%) | 116/119 (97.5%) | 47/48 (97.9%) | 288/289 (99.7%) |
| `capture/share/CaptureSyntax.kt` | 711/711 (100.0%) | 83/83 (100.0%) | 32/32 (100.0%) | 93/93 (100.0%) |
| `gtd/data/GtdCacheDatabase.kt` | 577/606 (95.2%) | N/A (0/0) | 55/56 (98.2%) | 68/69 (98.6%) |
| `gtd/data/GtdMappers.kt` | 672/672 (100.0%) | 56/56 (100.0%) | 7/7 (100.0%) | 85/85 (100.0%) |
| `gtd/data/GtdModels.kt` | 566/575 (98.4%) | 2/2 (100.0%) | 53/56 (94.6%) | 58/58 (100.0%) |
| `gtd/data/HighPrio.kt` | 79/82 (96.3%) | 8/8 (100.0%) | 5/6 (83.3%) | 13/14 (92.9%) |
| `gtd/inbox/InboxActions.kt` | 464/467 (99.4%) | 58/58 (100.0%) | 28/29 (96.6%) | 46/46 (100.0%) |
| `gtd/inbox/InboxRepository.kt` | 1373/1381 (99.4%) | 108/110 (98.2%) | 19/20 (95.0%) | 97/99 (98.0%) |
| `gtd/inbox/InboxScreen.kt` | 5843/5960 (98.0%) | 173/196 (88.3%) | 123/151 (81.5%) | 485/486 (99.8%) |
| `gtd/inbox/InboxViewModel.kt` | 2720/2772 (98.1%) | 216/236 (91.5%) | 102/104 (98.1%) | 247/249 (99.2%) |
| `gtd/lists/ListUi.kt` | 1657/1695 (97.8%) | 65/77 (84.4%) | 39/46 (84.8%) | 157/157 (100.0%) |
| `gtd/lists/ListViewModels.kt` | 766/802 (95.5%) | 27/28 (96.4%) | 50/55 (90.9%) | 99/102 (97.1%) |
| `gtd/lists/LogbookScreen.kt` | 2190/2320 (94.4%) | 107/134 (79.9%) | 45/53 (84.9%) | 153/162 (94.4%) |
| `gtd/lists/ScheduledScreen.kt` | 390/409 (95.4%) | 17/26 (65.4%) | 10/10 (100.0%) | 39/39 (100.0%) |
| `gtd/lists/TaskLists.kt` | 970/1012 (95.8%) | 34/36 (94.4%) | 34/34 (100.0%) | 107/107 (100.0%) |
| `gtd/lists/TicklerScreen.kt` | 242/346 (69.9%) | 7/20 (35.0%) | 6/8 (75.0%) | 27/35 (77.1%) |
| `gtd/lists/WaitingScreen.kt` | 1156/1182 (97.8%) | 65/74 (87.8%) | 23/24 (95.8%) | 96/97 (99.0%) |
| `gtd/next/HighPrioBadge.kt` | 333/333 (100.0%) | 8/8 (100.0%) | 6/6 (100.0%) | 36/36 (100.0%) |
| `gtd/next/NextViewModel.kt` | 1996/2012 (99.2%) | 136/140 (97.1%) | 105/106 (99.1%) | 218/220 (99.1%) |
| `gtd/next/TaskListUi.kt` | 1728/1740 (99.3%) | 82/91 (90.1%) | 26/26 (100.0%) | 136/136 (100.0%) |
| `gtd/task/TaskDetailScreen.kt` | 10891/12764 (85.3%) | 357/473 (75.5%) | 233/319 (73.0%) | 847/935 (90.6%) |
| `gtd/task/TaskDetailViewModel.kt` | 6880/7052 (97.6%) | 560/642 (87.2%) | 152/157 (96.8%) | 615/622 (98.9%) |
| `gtd/today/TodayViewModel.kt` | 525/525 (100.0%) | 40/40 (100.0%) | 29/29 (100.0%) | 61/61 (100.0%) |
| **Aggregate (23 files, summed counters)** | 45759/48468 (94.4%) | 2325/2657 (87.5%) | 1229/1382 (88.9%) | 4071/4197 (97.0%) |

All paths are relative to `android/app/src/main/java/ch/sonensei/cockpit/`. Aggregate excludes only the non-instrumented files named above (two string resource files, Room schema JSON, `android/gradle.properties`); no scoped Kotlin file is missing from the report.

Uncovered changed lines and branches (the rest of the whole-file gaps are pre-existing code outside this task's change, e.g. Tickler and task-detail paths of other features):

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `gtd/data/HighPrio.kt:53` | Hilt `@Module` binding of `DashboardHighPrioCounter` | Non-material DI glue; the counter itself is covered by HighPrioCounterTest (5 tests) |
| `gtd/inbox/InboxViewModel.kt:160` | Production wiring of the clock lambda in the Hilt constructor | Non-material; tests use the injectable constructor with a fixed clock |
| `gtd/inbox/InboxViewModel.kt:243` (1 of 2 branches) | `dismissHighPrioHint` with a non-matching count | Behavior covered by "dismissing another count keeps the hint" (InboxHighPrioHintTest); the missed branch is a JaCoCo lambda branch. Left as is |
| `gtd/inbox/InboxScreen.kt:260` (2 branches) | `count ?: return` inside the snackbar LaunchedEffect | Both outcomes are tested ("no hint, no snackbar", "the hint shows the count"); the missed counters are Compose/coroutine-generated branches. Left as is |
| `gtd/task/TaskDetailScreen.kt:1370, 1377` (`enabled && allowed`) | Switch disabled when the form is disabled but the list allows the flag | The allowed=false case is tested (Someday disables the switch); the enabled=false short-circuit is generic form disabling shared by all fields. Non-material |

## Unable to test

- `sh scripts/check.sh` (`.taskcheck`) was not run by the test-writer; the parent worker runs it before `done`. No follow-up beyond that.
- Visual "not color only" is verified through semantics (the badge node's text "High prio" plus age, set on the badge that also draws the PriorityHigh icon, in Robolectric Compose tests), not by screenshots; no screenshot test infrastructure exists in the project. No follow-up needed.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. No tests were added in this run: every acceptance criterion already maps to passing tests (170 high-prio related tests, full Android unit suite 6257 tests green on HEAD 1a66d31fa, ktlintCheck and lintDebug green). Changed-line coverage 176/178 (98.9%); the two uncovered changed lines are DI/wiring glue.
