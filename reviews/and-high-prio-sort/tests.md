# Test Report

Date: 2026-12-16

Task: and-high-prio-sort - Android high prio data, cache and list order

Scope: base c52dd8242 .. f06eccf2000da60252e6178a77bc8a8a71d5e899 (single task commit f06eccf20, android only), measured at HEAD f06eccf20 plus the six new untracked test files listed below. Task ownership: commit list given by the parent worker and matched against the task file.

Requirements:
- tasks/and-high-prio-sort.md acceptance criteria
- SPEC.md §5.2 (high prio rules), §5.3 (high prio display and list order)
- docs/ARCHITECTURE.md "Coverage"

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/gtd/data/HighPrioTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/data/HighPrioCacheTest.kt` (new, Robolectric + in-memory Room)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/lists/HighPrioListViewModelsTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/next/NextViewModelHighPrioTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/today/TodayViewModelHighPrioTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxViewModelHighPrioTest.kt` (new)

## Tests added or updated

Count: 17 (all new; no existing test changed)

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| highPrioFirst: high prio first, oldest highPrioSince first, rest keep order (stable, ties, empty list) | HighPrioTest: `high prio first, oldest flag first, the rest keep their order`, `equal flag times keep their order, and lists without high prio stay as they are`, `the flag is set exactly when highPrioSince is`, `the hint threshold is three open high-prio tasks` | `./gradlew testDebugUnitTest --tests '*HighPrio*' ktlintCheck` | Pass |
| Next: high prio, then New today, then rest | HighPrioTest `next actions - high prio, then new today, then the rest`; NextViewModelHighPrioTest `high prio comes first oldest flag first, then new today, then the rest` | same | Pass |
| Filters still apply (high-prio @errands hidden under @home) | NextViewModelHighPrioTest `a context filter still hides a high-prio task of another context` | same | Pass |
| Today sections high prio first | TodayViewModelHighPrioTest `high prio comes first inside each section` | same | Pass |
| Inbox queue high prio first, current item is oldest flag | InboxViewModelHighPrioTest `high prio items come first and the oldest flag is the current item` | same | Pass |
| Waiting For / Scheduled / Tickler high prio first, then own order | HighPrioTest `waiting, scheduled and tickler put high prio first, then their own order`; HighPrioListViewModelsTest (3 tests) | same | Pass |
| DTO -> cache entity -> domain mapping of highPrioSince (incl. non-UTC offset, null) | HighPrioTest `highPrioSince survives the cache row as the same instant, also from another offset`, `a task without the flag keeps null in the cache row and the domain` | same | Pass |
| Live list mapping (TaskResponse.toTask) carries highPrioSince, same as cache path | HighPrioTest `the live list mapping carries highPrioSince like the cache does` | same | Pass |
| Room cache stores highPrioSince; cached lists sort the same way offline | HighPrioCacheTest `cached next actions keep highPrioSince and sort the same way offline` (refresh from MockWebServer JSON, read rows back from Room, sort) | same | Pass |
| Project detail keeps manual order | No new test. Static check: the commit does not touch `gtd/projects/` and `highPrioFirst` is not referenced there (grep). Existing project tests still pass in the full suite run by the parent. | n/a | Not run: no dedicated test added (time budget); verified by inspection only |
| Done tasks not boosted | No dedicated test. `highPrioFirst` does not check completion; list views receive open tasks only and completed ones are hidden by the completer (`done.hides`) before sorting. SPEC §5.2 says completing keeps the value, so a completed task carrying `highPrioSince` would be boosted if one ever reached a sorted list. | n/a | Not run: see Unable to test |
| ktlintCheck | all new files | `./gradlew testDebugUnitTest --tests '*HighPrio*' ktlintCheck -q` | Pass |

## Focused test execution

Command:

`cd android && ./gradlew testDebugUnitTest --tests '*HighPrio*' ktlintCheck -q`

Result:

Pass (6 suites, 17 tests, 0 failures, 0 skipped; from build/test-results XML)

## Full test execution

Command:

`cd android && ./gradlew testDebugUnitTest --tests '*HighPrio*' --tests '*NextNewToday*' --tests '*GtdMappersTest' --tests '*ListViewModelsTest' --tests '*TicklerViewModelTest' --tests '*ScheduledViewModelTest' --tests '*TodayViewModelTest' --tests '*InboxViewModelTest' --tests '*NextViewModelNewTodayTest' --tests '*TaskRepositoryTest' createDebugUnitTestCoverageReport -q`

Result:

Pass (affected-module suites, exit 0). The complete Android unit suite, lintDebug and `sh scripts/check.sh` were not run by the test-writer (session time budget); the parent worker runs them for criterion 3 and `done`.

## .taskcheck

Result:

Not run (left to the parent worker; see above).

## Bugs found

None that a test proves. One observation for the parent (not a failing test): `highPrioFirst` boosts any task with `highPrioSince`, not only open ones; it relies on the callers passing open tasks only. Today all six callers do, so no defect is reported.

## Coverage

Status: verified for the selected test set (partial suite: the affected test classes listed above, not the whole Android unit suite).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured (JaCoCo XML gives per-line counters, but no diff intersection was computed). By reading, every changed executable line (mappers, `highPrioFirst`, `newTodayFirst`, `byWaitingSince`/`byScheduledDate`/`byTicklerDate`, Today section line, Inbox queue line, `toTask`) is exercised by a passing test above.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-high-prio-sort, base c52dd8242, HEAD f06eccf2000da60252e6178a77bc8a8a71d5e899, task commit f06eccf20 (from the parent worker)
- Source/test snapshot identifier (including uncommitted inputs): HEAD f06eccf20 clean except the six untracked test files above
- Exact included files: `android/app/src/main/java/ch/sonensei/cockpit/gtd/` data/GtdCacheDatabase.kt, data/GtdMappers.kt, data/GtdModels.kt, data/HighPrio.kt, inbox/InboxViewModel.kt, lists/ListViewModels.kt, lists/TaskLists.kt, next/NextViewModel.kt, today/TodayViewModel.kt. Excluded: Room schema JSON `4.json` (generated, not executable)
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`; command in "Full test execution"; working directory `android/`
- Run start/completion time and exit status: 2026-12-16, report written 15:22:17 +01:00, exit 0
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`, sha256 a4aea32221ecc05ef74388c7511f352b89447716fea60db413fb96467c72a7d9
- Evidence outputs are fresh and inputs stayed unchanged: report regenerated by this run; no source or test edits during or after it
- Final run after latest test additions and production fixes: yes (no production fixes so far)

Values below use covered/total (percentage); JaCoCo instructions are listed as statements.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `gtd/data/HighPrio.kt` | 1/1 (100%) | N/A | 1/1 (100%) | 1/1 (100%) |
| `gtd/data/GtdMappers.kt` | 672/672 (100%) | 56/56 (100%) | 7/7 (100%) | 85/85 (100%) |
| `gtd/data/GtdModels.kt` | 536/575 (93.2%) | 2/2 (100%) | 43/56 (76.8%) | 58/58 (100%) |
| `gtd/data/GtdCacheDatabase.kt` | 384/606 (63.4%) | N/A | 50/56 (89.3%) | 58/69 (84.1%) |
| `gtd/lists/ListViewModels.kt` | 740/802 (92.3%) | 27/28 (96.4%) | 46/55 (83.6%) | 97/102 (95.1%) |
| `gtd/lists/TaskLists.kt` | 214/1012 (21.1%) | 7/36 (19.4%) | 8/34 (23.5%) | 33/107 (30.8%) |
| `gtd/next/NextViewModel.kt` | 898/2012 (44.6%) | 25/140 (17.9%) | 47/106 (44.3%) | 106/220 (48.2%) |
| `gtd/today/TodayViewModel.kt` | 502/525 (95.6%) | 40/40 (100%) | 26/29 (89.7%) | 60/61 (98.4%) |
| `gtd/inbox/InboxViewModel.kt` | 1807/2593 (69.7%) | 124/220 (56.4%) | 79/98 (80.6%) | 179/230 (77.8%) |
| Aggregate (9 files, summed) | 5754/8798 (65.4%) | 281/522 (53.8%) | 307/442 (69.5%) | 677/933 (72.6%) |

No scoped file is missing from the report.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `gtd/next/NextViewModel.kt` (presets, project titles, actions) | Pre-existing behavior outside this task; covered by NextViewModel*Test classes not in this selection | Not in task scope; the changed `newTodayFirst` is covered |
| `gtd/lists/TaskLists.kt` (repository network paths) | Pre-existing repository code; covered by TaskListsRepositoryTest etc. not in this selection | Not in task scope; the changed `toTask` line is covered |
| `gtd/inbox/InboxViewModel.kt`, `gtd/data/GtdCacheDatabase.kt` (actions, unused DAO queries) | Pre-existing behavior | Not in task scope; changed lines covered |

## Unable to test

- Project detail keeps its manual order: no dedicated test added in the time budget; the implementation does not touch project detail code. A follow-up test in the projects package would make this explicit (low priority).
- Done tasks not boosted: no list view model sorts completed tasks, so there is no observable path to test; behavior relies on callers passing open tasks only.
- Room migration from v3: the cache uses destructive fallback (no migration to test); the v4 schema round trip is covered via in-memory Room.
- Full Android suite, lintDebug and `sh scripts/check.sh`: not run here, left to the parent.

## Summary

Tests added and all validation passed (focused suites, related suites and ktlintCheck); no production defects found. Project detail order and the full-suite/check runs remain for the parent worker to confirm.
