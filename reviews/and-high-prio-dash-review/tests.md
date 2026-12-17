# Test Report

Date: 2026-12-17

Task: and-high-prio-dash-review - Android: High prio dashboard widget and weekly review block

Scope: task commits on top of base 33e10ce554fb93d2f7c1713d4d4208839770dd96 (`git merge-base HEAD origin/main`), measured at HEAD 877cf2b7cdf94ef57e2fd69dac72d9d8b24da120: 3e71460a2 (launcher), 8fd4230b7 + 3e2a89b55 (dashboard widget and its tests), 8c133c286 + 740fa1ae1 (review step 6 High prio block and adapted tests), e08dfc01e (tests and first reports), 45a85b921 (review fixes CR-1, CR-4, CR-5: `ReviewActions.unflag` sends the JSON object `{"highPrio":false}` through `InboxTaskPatchApi`; `nextActions()` removed; `StepData.replace` helper in ReviewViewModel), 877cf2b7c (round 2 review report only). This report replaces the earlier one measured at 0674f4f12, which was before the fixes and is stale. Working tree clean at measurement time (only this report changed afterwards).

Requirements:
- tasks/and-high-prio-dash-review.md acceptance criteria 1-4 and recorded assumptions
- SPEC.md 8.6 (review step 6 High prio block), 8.7 (dashboard High prio widget), via the task file
- docs/ARCHITECTURE.md "Coverage" (Android: JaCoCo via `createDebugUnitTestCoverageReport`)
- reviews/and-high-prio-dash-review/review.md and fixes.md (CR-1, CR-4, CR-5)
- Parent instructions for this re-run (Android only, focused packages, final code at 877cf2b7c)

## Test files changed

None in this round. No test was added or changed: the fixed code has no untested behavior. The fix commit 45a85b921 itself already updated the tests that cover it:
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewHighPrioActionsTest.kt`: `unflag patches only highPrio false with the task's version as If-Match and answers the task as it is now` captures the body sent through `InboxTaskPatchApi` and asserts it is exactly `{"highPrio":false}`, plus the If-Match value and the mapped answer; `a refused or offline unflag is reported with its status, never as success` covers 412, 404 and offline.
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewHighPrioViewModelTest.kt`: `unflag removes the flag on the server, leaves the block and gives the next action its new version` exercises the new `StepData.replace` path (the following Done sends version 5); `unflag of a task that is not a next action leaves the next actions as they are` covers the no-match case of `replace`.
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewActionsTest.kt`: adapted to the new constructor and to the removal of `nextActions()`; the step load is covered by `nextActionsStep` tests.

Task test files from earlier rounds (all committed, all ran in this round): ReviewHighPrioViewModelTest, ReviewHighPrioActionsTest, ReviewHighPrioBlockTest, DashboardHighPrioCardTest, DashboardRepositoryTest (4 high prio tests), plus the adapted existing dashboard, launcher and review tests.

## Tests added or updated

Count: 0 in this round (41 added by the test-writer in the earlier round, unchanged).

## Requirement coverage

All rows ran in the focused command below (637 tests, 0 failures) at HEAD 877cf2b7c.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC2: step 6 loads the block and the next actions from one call | ReviewHighPrioViewModelTest `step 6 fills the block and the next actions from one load`, `both parts load together, a failed first load fails both, a failed reload keeps both shown`; ReviewHighPrioActionsTest step load mapping tests and `a failed step load is offline...` | focused command | Pass |
| AC2: keep leaves the block only, no server call | `keep removes the task from the block only, with no server call` | focused command | Pass |
| AC2: unflag sends PATCH with only highPrio=false and If-Match (CR-1 fix), updates the next action's version and flag | ReviewHighPrioActionsTest `unflag patches only highPrio false with the task's version as If-Match...` (exact body `{"highPrio":false}`), `a refused or offline unflag is reported...`; VM `unflag removes the flag on the server, leaves the block and gives the next action its new version`, `unflag of a task that is not a next action leaves the next actions as they are` | focused command | Pass |
| AC2: done in block removes the task from both parts | `done completes the task and removes it from the block and the next actions` | focused command | Pass |
| AC2: failure / offline keeps the task and says why; conflict reloads | `a refused or offline unflag or done keeps the task in both parts, frees it and says why`, `a task changed elsewhere (404, 409, 412) loads the step again, keeping tasks decided in the block out` | focused command | Pass |
| AC2: done/someday/delete in the next actions also leaves the block, keep does not | `done, someday or delete in the next actions also removes the task from the block, keep does not`, `a failed done in the next actions keeps the task in the block` | focused command | Pass |
| AC2: reload leaves out decided tasks; busy and step-change races | reload, busy, step-change and revisit tests in ReviewHighPrioViewModelTest | focused command | Pass |
| AC2: block UI (heading, order, rows with badge and question, Keep/Unflag/Done, busy, empty, hidden while loading or failed, German) | ReviewHighPrioBlockTest (10 tests) | focused command | Pass |
| AC1: dashboard section data (server order, empty, unavailable or failing section, item without flag time skipped) | DashboardRepositoryTest high prio tests (4) | focused command | Pass |
| AC1: tapping a task opens it; outside the shell opens Next Actions; more hint; German labels | DashboardHighPrioCardTest (6 tests), DashboardScreenTest high prio cases | focused command | Pass |
| AC3: launcher screen=highPrio | ScreenOpenRequestsTest, LauncherShellTest | focused command | Pass |
| AC4: ktlintCheck and unit tests pass | the focused run (ktlintCheck over all source sets, unit tests of the review, dashboard, launcher and gtd.next packages) | focused command | Pass (partial: whole unit suite not run in this round) |
| AC4: lintDebug, whole testDebugUnitTest and `sh scripts/check.sh` | none | not run by the test-writer in this round | Not run: time limit; left to the parent's final validation and `tasks.py done` |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*' --tests 'ch.sonensei.cockpit.dashboard.*' --tests 'ch.sonensei.cockpit.launcher.*' --tests 'ch.sonensei.cockpit.gtd.next.*' createDebugUnitTestCoverageReport`

Result:

Pass: BUILD SUCCESSFUL in 1m 1s, exit 0; `testDebugUnitTest` and `createDebugUnitTestCoverageReport` executed (not up-to-date), ktlintCheck up-to-date (no inputs changed since its last pass). 62 suites, 637 tests, 0 failures, 0 errors, 0 skipped (summed from the 62 fresh result XML files, all written during this run).

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck createDebugUnitTestCoverageReport` (whole suite)

Result:

Not run in this round (parent asked for the focused run because of the time limit). The previous round ran the whole Android suite at 0674f4f12 (6301 tests, 0 failures); the fixes since then only touch ReviewActions.kt and ReviewViewModel.kt, whose packages are fully inside the focused run. A search for other users of the removed `ReviewActions.nextActions()` or of the `ReviewActions` constructor outside the review package was not needed for compilation: the test sources compiled as a whole in this run. Server and web suites not run (no server or web changes).

## .taskcheck

Result:

Not run by the test-writer (the parent runs `sh scripts/check.sh`, and `tasks.py done` runs it on the merged result).

## Bugs found

None. No test exposed behavior that violates the acceptance criteria.

Observation carried over (not a defect against a stated requirement, no fix requested): after Unflag the next-action row keeps its old `stale` marker and `updatedAt` (only `version` and `highPrioSince` are updated), so a stale task stays marked stale until the step reloads.

## Coverage

Status: verified for the focused test selection (fresh run on the final code; the selection is the review, dashboard, launcher and gtd.next packages, not the whole suite).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: 224/224 executable added/modified lines covered (100.0%). Method: added-line numbers from `git diff -U0 33e10ce55..HEAD -- android/app/src/main/java/` intersected with JaCoCo `line` entries of this run's report (covered when `ci` is above 0). Changed-branch coverage is not inferred from it; changed lines with a missed branch are listed below.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-high-prio-dash-review; base 33e10ce554fb93d2f7c1713d4d4208839770dd96 (`git merge-base HEAD origin/main`); HEAD 877cf2b7cdf94ef57e2fd69dac72d9d8b24da120; task commits from `git log 33e10ce55..HEAD` (listed under Scope), matching the parent's description.
- Source/test snapshot identifier (including uncommitted inputs): HEAD above, `git status --short` empty before and after the run; tree of android/app/src at HEAD bd5ece319a9d08d3c3383d62e0109ff46a91ffeb. No uncommitted inputs.
- Exact included files: android/app/src/main/java/ch/sonensei/cockpit/{dashboard/DashboardRepository.kt, dashboard/DashboardScreen.kt, gtd/next/HighPrioBadge.kt, launcher/ScreenOpenRequests.kt, review/ReviewActionSteps.kt, review/ReviewActions.kt, review/ReviewScreen.kt, review/ReviewViewModel.kt}. Excluded: res/values and values-de strings_dashboard.xml and strings_review.xml (resources, not instrumented; exercised by the English and German UI tests), docs/LAUNCHER.md (docs). No renamed or deleted files.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`; the focused command above in `android/`; tests in the packages review, dashboard, launcher, gtd.next.
- Run start/completion time and exit status: 2026-12-17T00:52:04Z to 00:53:05Z, exit 0.
- Generated report paths and report hashes/run identifier: android/app/build/reports/coverage/test/debug/report.xml, sha256 54f98a39be33383389c2dca9209d305db29581f7117b8b4c4af4fd03420e5e5b, written 00:53:05Z.
- Evidence outputs are fresh and inputs stayed unchanged: report and all 62 test result files written inside the run window; HEAD and clean tree unchanged after the run.
- Final run after latest test additions and production fixes: yes (after 45a85b921; 877cf2b7c changes only a report).

Values below use covered/total (percentage). Statements = JaCoCo INSTRUCTION. Numbers are from the focused selection, so a few lines covered only by tests in other packages (for example the dashboard and review screens as used by the app shell) count as missed here; none of them is a changed line.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `dashboard/DashboardRepository.kt` | 1966/1982 (99.2%) | 87/93 (93.5%) | 98/98 (100.0%) | 208/212 (98.1%) |
| `dashboard/DashboardScreen.kt` | 5627/5726 (98.3%) | 230/256 (89.8%) | 113/117 (96.6%) | 449/454 (98.9%) |
| `gtd/next/HighPrioBadge.kt` | 366/366 (100.0%) | 10/10 (100.0%) | 7/7 (100.0%) | 40/40 (100.0%) |
| `launcher/ScreenOpenRequests.kt` | 215/245 (87.8%) | 16/20 (80.0%) | 10/10 (100.0%) | 21/21 (100.0%) |
| `review/ReviewActionSteps.kt` | 4121/4178 (98.6%) | 144/168 (85.7%) | 79/80 (98.8%) | 269/270 (99.6%) |
| `review/ReviewActions.kt` | 911/925 (98.5%) | 16/16 (100.0%) | 53/54 (98.1%) | 97/98 (99.0%) |
| `review/ReviewScreen.kt` | 2782/2879 (96.6%) | 100/106 (94.3%) | 77/107 (72.0%) | 284/286 (99.3%) |
| `review/ReviewViewModel.kt` | 4429/4454 (99.4%) | 203/220 (92.3%) | 137/137 (100.0%) | 391/394 (99.2%) |
| Aggregate (8 files, summed counters, none missing; only the resource and doc files above excluded) | 20417/20755 (98.4%) | 806/889 (90.7%) | 574/610 (94.1%) | 1759/1775 (99.1%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `review/ReviewActionSteps.kt:229` (null branch of `task.highPrioSince?.let`) | A block row without a flag time | Justified gap: ReviewActions drops such items before they reach the block (tested in ReviewHighPrioActionsTest), so the branch is defensive only |
| `review/ReviewViewModel.kt:558-559` (failed branch of `deleteNextAction`'s `also { if Ok }`, JaCoCo line 559) | A refused delete in the next actions must not remove the task from the block | Low risk gap: same pattern as done and someday, whose failed branches are tested (`a failed done in the next actions keeps the task in the block`, existing conflict test for someday) |
| Other partial lines in the eight files (for example ReviewScreen.kt callback references, ScreenOpenRequests.kt 52-56, DashboardRepository.kt and DashboardScreen.kt lines reached only from tests outside the focused packages) | Pre-existing code outside this task's changed lines | Not in the task's changed lines (changed-line coverage is 224/224); not addressed |

## Unable to test

- Whole Android unit suite, lintDebug and `sh scripts/check.sh` (AC4) were not run by the test-writer in this round because of the time limit; the parent must run them.
- Real device and server end-to-end of the widget and review block: not in the criteria, not run.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. No tests were added or changed in this round; the focused validation passed on the final code at 877cf2b7c.
