# Test Report

Date: 2026-11-29

Task: and-gtd-add-to-list - Android: add a task directly to Next/Waiting/Scheduled/Someday

Scope: base 1b6898ebec5a7447d4843a6cf46cd685de2e891a .. HEAD a048031ed (implementation ef8ced2ee, rebased from 3fdd6e422; review-fix commit a048031ed by the fixer). Task ownership from the parent's base and implementation commit; `git diff --name-only 1b6898e..HEAD -- android/app/src/main` lists only this task's files. Uncommitted at measurement: the three new test files below (untracked), nothing else.

Requirements:
- tasks/and-gtd-add-to-list.md acceptance criteria and recorded assumptions
- SPEC.md §5.3 "Add directly to a list", §2 (offline: only capture) via the task text
- docs/ARCHITECTURE.md "Coverage"; parent instructions (incl. the coordinator note that a create no longer sets `DetailMessage.Saved`)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskCreateViewModelTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskCreateContentTest.kt` (new, Robolectric Compose)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskCreateStringsTest.kt` (new)

## Tests added or updated

Count: 23 (16 ViewModel, 6 Compose, 1 strings)

## Requirement coverage

Command for every row: `cd android && ./gradlew ktlintCheck createDebugUnitTestCoverageReport` (runs the full `testDebugUnitTest` suite).

| Requirement | Tests | Command | Result |
|---|---|---|---|
| FAB with content description per list | `the Add button names its list and gives the content the clearance of both buttons` | see above | Pass |
| FAB does not hide last row / collide with capture FAB (LocalFabClearance + 72dp) | same test (outer clearance 80dp -> content gets 152dp) | see above | Pass |
| Opens the reused task form in create mode, list preset | `create opens an empty form with the list preset and loads nothing`, `create again keeps the typed form`, `the create form shows the fields and none of an existing task's actions` | see above | Pass |
| Title required | `a blank title is required and nothing is sent` | see above | Pass |
| Scheduled: date required | `a scheduled task needs a date` | see above | Pass |
| Waiting For: text required | `a waiting task needs who it waits for`, `problems outside create mode do not require waiting text on a new draft` | see above | Pass |
| List can still be changed | `the list can be changed before saving` | see above | Pass |
| Project incl. "New project…" | `a new task in a project made here becomes its next step` | see above | Pass |
| Save creates exactly one task with a client UUIDv7 id; list refreshed | `save posts exactly one create with a UUIDv7 id and closes`, `each new form gets its own id`, `saving creates the task on the preset list and closes the form` | see above | Pass |
| Retry-safe (same id after offline) | `offline keeps the input, shows CreateOffline, and the retry reuses the same id` | see above | Pass |
| Offline refused with clear message, input kept | same test, `offline saving keeps the form open and says so` (Compose, English snackbar text) | see above | Pass |
| Other failures keep the form | `a failed create keeps the form and says it failed`, `a refused create shows the field problems and keeps the form` | see above | Pass |
| Cancel creates nothing | `cancel closes the form and creates nothing`, `cancel in create mode keeps the form and creates nothing` | see above | Pass |
| Back creates nothing / ignored while busy (dialog) | none: needs a Hilt activity (see Unable to test) | - | Not run: dialog path only opens in a Hilt activity |
| Checklist, reminders, links, delete, convert, complete hidden; no Tickler chip | `the create form shows the fields and none of an existing task's actions` | see above | Pass |
| POST body mapping (`createRequest`) | `createRequest maps the fields of the draft's list`, `createRequest maps energy and creativity` | see above | Pass |
| Strings in English and German | `every string exists in German, is not blank and is translated` | see above | Pass |
| Outside Hilt the Add button opens nothing | `AddToList outside a Hilt activity shows the button but opens nothing` | see above | Pass |
| `lintDebug`, `sh scripts/check.sh` | not run by the test-writer | - | Not run: parent runs them for the final validation |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.task.TaskCreate*'` (first revision of the tests, before the fixer's commit)

Result:

Pass. A later run of `--tests 'ch.sonensei.cockpit.gtd.*'` failed in `:app:hiltJavaCompileDebugUnitTest` with a stale incremental Hilt aggregation error (`Could not get element for ...MailNextActionInAppTest_BindValueModule`), unrelated to this task; fixed by `./gradlew --rerun-tasks :app:hiltAggregateDepsDebugUnitTest :app:hiltJavaCompileDebugUnitTest` (BUILD SUCCESSFUL), no source changes.

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck createDebugUnitTestCoverageReport` (whole Android unit test suite + ktlint)

Result:

Pass (BUILD SUCCESSFUL in 3m 55s, 2026-11-29 09:23:25 -> 09:27:21 +01:00). JUnit XML: TaskCreateViewModelTest 16/0 failures, TaskCreateContentTest 6/0, TaskCreateStringsTest 1/0.

## .taskcheck

Result:

Not run (the parent runs `sh scripts/check.sh` for the final validation; the Android part of it, ktlint and unit tests, passed above).

## Bugs found

None. The one adjusted assertion (`assertNull(state.message)` after a successful create) follows the fixer's intended change in a048031ed (CR-3: no unseen Saved message).

## Coverage

Status: verified (whole-file, Android JaCoCo, at HEAD a048031ed with the new tests).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-gtd-add-to-list; base 1b6898ebec5a7447d4843a6cf46cd685de2e891a; HEAD a048031ed; commits ef8ced2ee (implementation), a048031ed (fixes); scope from parent and `git diff --name-only 1b6898e..HEAD -- android/app/src/main`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD a048031ed plus untracked tests, sha256: TaskCreateViewModelTest.kt 4c40ffe4b01456b1ec054c6a46bf3856eb5c97593b073b1b0f2ff320b98d45cd, TaskCreateContentTest.kt e7ba35fe15098cf086ef1d7593f6b880c285fe376eb7fc31b9fa2da35d8e01b7, TaskCreateStringsTest.kt ade194acc3b9c9e13750a240812748202d006f23664f907ed0212cb95045637c (identical before and after the run).
- Exact included files: the 9 Kotlin files in the table. Excluded: `res/values{,-de}/strings_task_create.xml` (resources, no executable code; checked by TaskCreateStringsTest).
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`; `./gradlew ktlintCheck createDebugUnitTestCoverageReport` in `android/`; full debug unit test suite.
- Run start/completion time and exit status: 2026-11-29T09:23:25+01:00 -> 09:27:21+01:00, BUILD SUCCESSFUL (exit 0).
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`, sha256 28c4cf31e345bdb783667a8e2108541ef7ce5638f15abd35951d1856b9dbc1e3.
- Evidence outputs are fresh and inputs stayed unchanged: report rewritten by this run (hash differs from the previous run, 7d3fbd88...); test hashes unchanged across the run.
- Final run after latest test additions and production fixes: yes (includes a048031ed and all 23 tests).

| Changed file | Instructions (statements) | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `gtd/task/TaskCreate.kt` | 437/683 (64.0%) | 13/20 (65.0%) | 13/21 (61.9%) | 36/49 (73.5%) |
| `gtd/task/TaskDetailViewModel.kt` | 6160/6312 (97.6%) | 514/587 (87.6%) | 139/143 (97.2%) | 565/572 (98.8%) |
| `gtd/task/TaskDetailScreen.kt` | 10188/12142 (83.9%) | 327/437 (74.8%) | 223/307 (72.6%) | 797/894 (89.1%) |
| `gtd/task/TaskDetailListFields.kt` | 3185/3219 (98.9%) | 115/128 (89.8%) | 75/75 (100.0%) | 245/245 (100.0%) |
| `gtd/task/TaskDetailRepository.kt` | 1825/1895 (96.3%) | 112/118 (94.9%) | 102/108 (94.4%) | 174/182 (95.6%) |
| `gtd/next/NextScreen.kt` | 3071/3129 (98.1%) | 74/81 (91.4%) | 82/102 (80.4%) | 277/277 (100.0%) |
| `gtd/lists/WaitingScreen.kt` | 1148/1174 (97.8%) | 65/74 (87.8%) | 23/24 (95.8%) | 95/96 (99.0%) |
| `gtd/lists/ScheduledScreen.kt` | 380/399 (95.2%) | 17/26 (65.4%) | 10/10 (100.0%) | 38/38 (100.0%) |
| `gtd/lists/SomedayScreen.kt` | 334/350 (95.4%) | 14/20 (70.0%) | 8/8 (100.0%) | 32/32 (100.0%) |
| Aggregate (summed counters, 9 files, none unmeasured) | 26728/29303 (91.2%) | 1251/1491 (83.9%) | 675/798 (84.6%) | 2259/2385 (94.7%) |

Paths are under `android/app/src/main/java/ch/sonensei/cockpit/`. Whole-file numbers include pre-existing code and tests.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `TaskCreate.kt:96-98, 101, 109-121` | Opening the dialog with a Hilt view model, Back ignored while busy, safeDrawing insets | Not testable in plain Robolectric Compose: only runs in a Hilt activity (`GeneratedComponentManagerHolder`) with `hiltViewModel`. Needs a Hilt in-app test (`*InAppTest` pattern) or manual check; follow-up suggested |
| `TaskDetailViewModel.kt:665-666` | `newId == null` / busy-or-readOnly guards of saveNew | Defensive; double save after success is tested (no second create) |
| `TaskDetailViewModel.kt:159, 161` (partial) | waiting text blank on WAITING; recurrence mode mapping | Low risk; recurrence on create not tested |
| `TaskDetailRepository.kt` create (null body branch) | `it!!` on empty 201 body | Pre-existing pattern of all calls; not tested |
| Next/Waiting/Scheduled/Someday screens wrapping content in `AddToList` | FAB present on each real screen | Not asserted on the real screens; `AddToListFrame` is tested per list |

## Unable to test

- Full dialog path (`AddToList` opening `TaskCreateDialog` in a Hilt activity, Back/dismiss ignored while busy, insets): needs a Hilt-instrumented in-app Robolectric test; follow-up recommended.
- That the new task "shows in the list afterwards": only verified indirectly (`source.changed()` called once after a create); the list reload is pre-existing behavior.
- `lintDebug` and `sh scripts/check.sh`: left to the parent's final validation.

## Summary

Tests added and all validation passed. No production defects found. The remaining gap is the Hilt-only dialog path in `TaskCreate.kt`.
