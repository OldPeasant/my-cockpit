# Test Report

Date: 2026-12-17

Task: and-high-prio-dash-review - Android: High prio dashboard widget and weekly review block

Scope: task commits on top of base 6e1089286a52fde0bdb32ae4116852066de6f62f (merge-base with origin/main after the parent's rebase), measured at HEAD 0674f4f129f753c9b8e8afead0407e965776bb09: 29889be20 (launcher), 7874598c8 + 190d547d6 (dashboard widget and its tests), 98fd50b7f + 0674f4f12 (review step 6 High prio block and adapted tests). The parent supplied base e1ccd5e72 with the pre-rebase commits ed059f538, 71db7aff4, 0f90a7f28, f81711fe9, 60683107a; `git diff 60683107a HEAD` over the task's production files is empty, so the rebase did not change the measured production code. Uncommitted at measurement time: only the test files listed below (and this report).

Requirements:
- tasks/and-high-prio-dash-review.md acceptance criteria 1-4 and recorded assumptions
- SPEC.md 8.6 (review step 6 High prio block), 8.7 (dashboard High prio widget), via the task file
- docs/ARCHITECTURE.md "Coverage" (Android: JaCoCo via `createDebugUnitTestCoverageReport`)
- Web reference for block behavior: web/src/app/features/review/steps/high-prio-block.ts
- Parent instructions (test list 1-4, Android only)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewHighPrioViewModelTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewHighPrioActionsTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewHighPrioBlockTest.kt` (new, Robolectric Compose)
- `android/app/src/test/java/ch/sonensei/cockpit/dashboard/DashboardHighPrioCardTest.kt` (new, Robolectric Compose)
- `android/app/src/test/java/ch/sonensei/cockpit/dashboard/DashboardRepositoryTest.kt` (4 tests added, nothing removed or weakened)

## Tests added or updated

Count: 41 (ViewModel 15, ReviewActions 6, block UI 10, dashboard repository 4, dashboard card 6)

## Requirement coverage

All rows ran in: `cd android && ./gradlew ktlintCheck createDebugUnitTestCoverageReport` (full Android unit suite, 6301 tests, 0 failures) and earlier in the focused command below.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC2: step 6 loads the block and the next actions from one call | ReviewHighPrioViewModelTest `step 6 fills the block and the next actions from one load`, `both parts load together, a failed first load fails both, a failed reload keeps both shown`; ReviewHighPrioActionsTest `the step's load maps the high-prio tasks...`, `an answer without the high prio field gives an empty block, and items without a flag time are dropped`, `next actions alone still answers only the next actions of the same call`, `a failed step load is offline...` | focused + full run | Pass |
| AC2: keep leaves the block only, no server call | `keep removes the task from the block only, with no server call` | focused + full run | Pass |
| AC2: unflag sends PATCH highPrio=false with If-Match, updates the next action's version and flag | ReviewHighPrioActionsTest `unflag patches only highPrio false with the task's version as If-Match...`, `a refused or offline unflag is reported...`; VM `unflag removes the flag on the server, leaves the block and gives the next action its new version` (checks the later Done sends version 5), `unflag of a task that is not a next action leaves the next actions as they are` | focused + full run | Pass |
| AC2: done in block removes the task from both parts | `done completes the task and removes it from the block and the next actions` | focused + full run | Pass |
| AC2: failure / offline keeps the task and says why; conflict reloads | `a refused or offline unflag or done keeps the task in both parts, frees it and says why`, `a task changed elsewhere (404, 409, 412) loads the step again, keeping tasks decided in the block out` | focused + full run | Pass |
| AC2: done/someday/delete in the next actions also leaves the block, keep does not | `done, someday or delete in the next actions also removes the task from the block, keep does not`, `a failed done in the next actions keeps the task in the block` | focused + full run | Pass |
| AC2: reload leaves out decided tasks; busy and step-change races | `a reload leaves out tasks completed in the block from both parts, and unflagged ones from the block`, `a task decided in the block while the step loads stays out of what the load returns`, `a decision is busy while saved and ignores a second tap, keep or another choice`, `a block decision finishing after the user moved to another step...`, `step 6 shown again offers the tasks kept in the block on its last visit again` | focused + full run | Pass |
| AC2: block UI (heading, order before the existing part, rows with badge and question, Keep/Unflag/Done callbacks, busy, empty, hidden while loading or failed, German) | ReviewHighPrioBlockTest (10 tests) | focused + full run | Pass |
| AC1: dashboard section data: list with list/flag time in server order, empty, available=false / absent section / HTTP errors fail the widget, item without highPrioSince skipped | DashboardRepositoryTest `high prio asks the summary for its section only...`, `high prio with no flagged task is an empty list...`, `a high prio item without its flag time is left out...`, `high prio fails its widget when the section is unavailable, absent or the call fails` | focused + full run | Pass |
| AC1: tapping a task opens it; outside the shell opens Next Actions; more hint; German labels | DashboardHighPrioCardTest (6 tests); existing DashboardScreenTest high-prio cases also ran | focused + full run | Pass |
| AC3: launcher screen=highPrio | existing ScreenOpenRequestsTest / LauncherShellTest (no new tests needed) | full run | Pass |
| AC4: ktlintCheck and testDebugUnitTest pass | the full run | `./gradlew ktlintCheck createDebugUnitTestCoverageReport` | Pass |
| AC4: lintDebug and `sh scripts/check.sh` | none | not run by the test-writer | Not run: left to the parent's final validation and `tasks.py done` |

## Focused test execution

Command:

`cd android && ./gradlew ktlintFormat` then `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.review.ReviewHighPrio*' --tests 'ch.sonensei.cockpit.dashboard.DashboardRepositoryTest'`, then `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*' --tests 'ch.sonensei.cockpit.dashboard.*' --tests 'ch.sonensei.cockpit.launcher.*' --tests 'ch.sonensei.cockpit.gtd.next.*' createDebugUnitTestCoverageReport` (632 tests), then `./gradlew ktlintFormat testDebugUnitTest --tests 'ch.sonensei.cockpit.dashboard.DashboardHighPrioCardTest'`

Result:

Pass (0 failures, 0 errors in every run)

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck createDebugUnitTestCoverageReport` (runs the whole `testDebugUnitTest`)

Result:

Pass: BUILD SUCCESSFUL in 4m 24s, 534 suites, 6301 tests, 0 skipped, 0 failures, 0 errors. Server and web suites were not run (no server or web changes in this task).

## .taskcheck

Result:

Not run by the test-writer (the parent runs `sh scripts/check.sh` and `tasks.py done` runs it on the merged result).

## Bugs found

None. No test exposed behavior that violates the acceptance criteria or the web reference.

Observation (not a defect against a stated requirement, no fix requested): after Unflag, the next-action row keeps its old `stale` marker and `updatedAt` (only `version` and `highPrioSince` are copied from the server answer), so a stale task stays marked stale until the step reloads. SPEC/AC do not define this; mentioned for the reviewer only.

## Coverage

Status: verified (fresh full run after the latest test additions; no production changes since).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: 233/233 executable added/modified lines covered (100.0%). Method: `git diff -U0 6e1089286..HEAD -- android/app/src/main/java/` added-line numbers intersected with JaCoCo `line` entries of the same report (a line counts as covered when `ci` is above 0). Changed-branch coverage is not inferred from it; partially covered branches on changed lines are listed below.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-high-prio-dash-review; base 6e1089286a52fde0bdb32ae4116852066de6f62f; HEAD 0674f4f129f753c9b8e8afead0407e965776bb09; task commits 29889be20, 7874598c8, 190d547d6, 98fd50b7f, 0674f4f12 (`git log 6e1089286..HEAD`, matches the parent's commit list before its rebase, production diff between 60683107a and HEAD empty).
- Source/test snapshot identifier (including uncommitted inputs): HEAD above with production tree clean (`git diff --quiet HEAD -- android/app/src/main`); uncommitted test files sha256: ReviewHighPrioActionsTest 906a9da8...cb75b, ReviewHighPrioBlockTest 6f3e84fe...612c, ReviewHighPrioViewModelTest 7dfe7558...5b25, DashboardRepositoryTest 515c5763...bfa, DashboardHighPrioCardTest 7fb36817...cc4; identical before and after the run.
- Exact included files: android/app/src/main/java/ch/sonensei/cockpit/{dashboard/DashboardRepository.kt, dashboard/DashboardScreen.kt, gtd/next/HighPrioBadge.kt, launcher/ScreenOpenRequests.kt, review/ReviewActionSteps.kt, review/ReviewActions.kt, review/ReviewScreen.kt, review/ReviewViewModel.kt}. Excluded: res/values*/strings_dashboard.xml and strings_review.xml (resources, not instrumented; covered by the English/German UI tests and the existing translation-parity test), docs/LAUNCHER.md (docs). No renamed or deleted files.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`; `./gradlew ktlintCheck createDebugUnitTestCoverageReport` in `android/`; all debug unit tests.
- Run start/completion time and exit status: 2026-12-17T00:33:05Z to 00:37:30Z, exit 0.
- Generated report paths and report hashes/run identifier: android/app/build/reports/coverage/test/debug/report.xml, sha256 4545e72e7ae910051144ad062cf30182949a0cd6140a656504a750e377e49c29, written 00:37:29Z.
- Evidence outputs are fresh and inputs stayed unchanged: report mtime inside the run window; test hashes and HEAD unchanged after the run.
- Final run after latest test additions and production fixes: yes (no production fixes were made).

Values below use covered/total (percentage). Statements = JaCoCo INSTRUCTION.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `dashboard/DashboardRepository.kt` | 1969/1982 (99.3%) | 87/93 (93.5%) | 98/98 (100.0%) | 210/212 (99.1%) |
| `dashboard/DashboardScreen.kt` | 5647/5726 (98.6%) | 231/256 (90.2%) | 113/117 (96.6%) | 450/454 (99.1%) |
| `gtd/next/HighPrioBadge.kt` | 366/366 (100.0%) | 10/10 (100.0%) | 7/7 (100.0%) | 40/40 (100.0%) |
| `launcher/ScreenOpenRequests.kt` | 215/245 (87.8%) | 16/20 (80.0%) | 10/10 (100.0%) | 21/21 (100.0%) |
| `review/ReviewActionSteps.kt` | 4121/4178 (98.6%) | 144/168 (85.7%) | 79/80 (98.8%) | 269/270 (99.6%) |
| `review/ReviewActions.kt` | 949/963 (98.5%) | 20/20 (100.0%) | 54/55 (98.2%) | 99/100 (99.0%) |
| `review/ReviewScreen.kt` | 2802/2879 (97.3%) | 101/106 (95.3%) | 77/107 (72.0%) | 285/286 (99.7%) |
| `review/ReviewViewModel.kt` | 4420/4445 (99.4%) | 203/220 (92.3%) | 135/135 (100.0%) | 399/402 (99.3%) |
| Aggregate (8 files, summed counters, none missing or excluded among Kotlin sources) | 20489/20784 (98.6%) | 812/893 (90.9%) | 573/609 (94.1%) | 1773/1785 (99.3%) |

Before the new tests, the scoped run (review, dashboard, launcher, gtd.next packages) left DashboardScreen.kt lines 593 and 705 with missed branches (the "and more" hint and the tap-to-open path of the High prio card); DashboardHighPrioCardTest closed both.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `review/ReviewActionSteps.kt:229` (null branch of `task.highPrioSince?.let`) | A block row without a flag time | Justified gap: ReviewActions drops such items before they reach the block (tested in ReviewHighPrioActionsTest), so the branch is defensive only |
| `review/ReviewViewModel.kt:571` (failed branch of delete in the next actions keeping the block) | A refused delete must not remove the task from the block | Low risk gap: same `also { if Ok }` pattern as done and someday, whose failed branches are tested (`a failed done in the next actions keeps the task in the block`, existing conflict test for someday) |
| Other partial lines in the eight files (for example ReviewScreen.kt 88-118 callback references, ScreenOpenRequests.kt 52-56) | Pre-existing code outside this task's changed lines | Not in the task's changed lines (changed-line coverage is 233/233); not addressed |

## Unable to test

- lintDebug and `sh scripts/check.sh` (AC4) were not run by the test-writer; the parent must run them.
- Real device / server end-to-end of the widget and review block: not in the criteria, not run.

## Summary

Tests added and all validation passed.
