# Test Report

Date: 2026-12-19

Task: and-dash-high-prio-hide-empty - Android: hide the High prio dashboard section when empty

Scope: `git diff 7d0f1dd2fa6e456b3c44f8b957f003efe70c9122..8d6fa219f12de0a87a37280dfc5f7b4d96e3058a` (task commit
8d6fa219f "Android: hide the High prio dashboard card when empty or loading", given by the parent as 2aa8127c5 before
a rebase; plus the assumption commit 91190b56c touching only `tasks/`). Uncommitted input: the new, untracked test file
`DashboardHighPrioHiddenTest.kt` (sha256 `5104147fb01df46d38157de0be4b72ea672bf23394bbddce92b1ce7bf065634d`).

Requirements:
- `tasks/and-dash-high-prio-hide-empty.md` acceptance criteria and its recorded assumption (stale non-empty data stays
  shown during a reload; hidden only when loaded empty or on a first load)
- SPEC.md §8.7 (High prio widget hidden when empty), `docs/ARCHITECTURE.md` "Coverage", AGENTS.md

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/dashboard/DashboardHighPrioHiddenTest.kt` (new, by the test-writer)
- `android/app/src/test/java/ch/sonensei/cockpit/dashboard/DashboardScreenTest.kt` (changed by the parent in the task
  commit; reviewed, not edited)

## Tests added or updated

Count: 8 (new file `DashboardHighPrioHiddenTest`)

- `high prio is hidden loaded empty and while it first loads` (unit, `shownWith`)
- `high prio is shown with tasks, also when only the total says there are some` (unit)
- `high prio is shown on a failed or offline load, with or without earlier data` (unit, every `WidgetError`)
- `during a reload high prio keeps showing earlier tasks and stays hidden when it was empty` (unit, assumption)
- `every other widget is shown whatever its state` (unit, no regression for the other widgets)
- `an offline high prio widget without data shows its card with the error` (Compose)
- `a reload keeps the high prio card with its earlier task` (Compose)
- `the layout editor lists an empty high prio widget as shown, in its stored place` (Compose: slot present, checkbox on,
  between Inbox and Today, card absent, "Move down" calls `move(HIGH_PRIO, 2)`)

`DashboardHighPrioCardTest` was reviewed: all its cases use non-empty data, so they remain valid for criterion 2 after
the change. Its assertion `inCard("No high-prio tasks").assertDoesNotExist()` is now trivially true (string removed)
but harmless; left as is.

## Requirement coverage

Command for every row: `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.dashboard.*' createDebugUnitTestCoverageReport`

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 Loaded with 0 tasks: not shown, others keep order; string removed | `DashboardScreenTest`: `the high prio card is not shown without high-prio tasks, the other cards keep their order`; `DashboardHighPrioHiddenTest`: `high prio is hidden loaded empty and while it first loads`, `every other widget is shown whatever its state`; string removal: `DashboardStringsTest` (en/de key parity) plus compile of all resources | above | Pass |
| AC2 >= 1 task unchanged | `DashboardScreenTest`: `the high prio card shows title, list and badge age, oldest flag first`; `DashboardHighPrioCardTest` (6 tests); `DashboardHighPrioHiddenTest`: `high prio is shown with tasks, ...` | above | Pass |
| AC3 Loading not shown; failure / offline shows error | `DashboardScreenTest`: `the high prio card is not shown while it loads`, `a failing high prio widget shows its error`; `DashboardHighPrioHiddenTest`: `high prio is shown on a failed or offline load, ...`, `an offline high prio widget without data shows its card with the error`, `during a reload ...`, `a reload keeps the high prio card with its earlier task`; summary `available=false` -> Offline mapping: existing `DashboardRepositoryTest` | above | Pass |
| AC4 Customize still lists High prio when empty, position kept | `DashboardHighPrioHiddenTest`: `the layout editor lists an empty high prio widget as shown, in its stored place`; existing `DashboardActionsScreenTest` customize tests | above | Pass |
| AC5 Appears / disappears on refresh | `DashboardScreenTest`: `the high prio card appears and disappears as its data refreshes` (state-driven; returning to the dashboard reloads via the view model, covered by existing `DashboardViewModelTest`) | above | Pass |
| AC6 `ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` | - | Only `ktlintCheck` + dashboard-filtered `testDebugUnitTest` run | Not run: `lintDebug`, full `testDebugUnitTest` and `scripts/check.sh` left to the parent (session time limit) |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.dashboard.*' createDebugUnitTestCoverageReport`

Result:

Pass. BUILD SUCCESSFUL in 48s (2026-12-19 15:15:16 - 15:16:04 +01:00). 18 dashboard test classes, 192 tests, 0
failures, 0 errors, 0 skipped (from `android/app/build/test-results/testDebugUnitTest/TEST-ch.sonensei.cockpit.dashboard.*.xml`;
`DashboardHighPrioHiddenTest` 8/8, `DashboardScreenTest` 24/24, `DashboardHighPrioCardTest` 6/6,
`DashboardActionsScreenTest` 25/25). A first run failed only on ktlint formatting of the new test file; fixed, then the
run above passed.

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`

Result:

Not run (session time limit; the parent runs it and `.taskcheck`).

## .taskcheck

Result:

Not run (left to the parent: `sh scripts/check.sh`).

## Bugs found

None.

## Coverage

Status: verified (dashboard-filtered test run; whole-file metric for the single executable changed file).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured from JaCoCo per-line counters of the same report. Added/modified executable lines
`DashboardScreen.kt:331-333` (`shownWith`) and `:382` (filtered `items`): 4/4 lines covered, branches on those lines
18/18 covered (331: 2/2, 332: 2/2, 333: 14/14). Line 330 (declaration) has no bytecode. The removed empty-text line in
`WidgetBody` has no denominator.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-dash-high-prio-hide-empty;
  base `7d0f1dd2fa6e456b3c44f8b957f003efe70c9122` (claim commit, given by the parent); HEAD
  `8d6fa219f12de0a87a37280dfc5f7b4d96e3058a`; task commits 91190b56c (tasks/ only) and 8d6fa219f, i.e. all of
  `7d0f1dd2f..HEAD`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD 8d6fa219f plus untracked
  `DashboardHighPrioHiddenTest.kt` sha256 `5104147f...065634d`; no other uncommitted source changes (`git status`).
- Exact included files; renamed/deleted/excluded files and reasons: included
  `android/app/src/main/java/ch/sonensei/cockpit/dashboard/DashboardScreen.kt`. Excluded
  `android/app/src/main/res/values/strings_dashboard.xml` and `values-de/strings_dashboard.xml` (resources, not
  instrumentable); `DashboardScreenTest.kt` (test); `tasks/` (task metadata). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`
  (version per AGP config); `./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.dashboard.*'
  createDebugUnitTestCoverageReport` in `android/`; only the `ch.sonensei.cockpit.dashboard.*` tests.
- Run start/completion time and exit status: 2026-12-19 15:15:16 - 15:16:04 +01:00, exit 0 (BUILD SUCCESSFUL).
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`,
  sha256 `1e251580c6046e3c054d81f416af7a65cb4655c0804f4e3e9d4201cdbec1bb56`.
- Evidence outputs are fresh and inputs stayed unchanged: the report task ran in this build after the tests re-ran
  (the new test class changed the inputs); no files changed during the run.
- Final run after latest test additions and production fixes: yes (no production fixes were made).

Values below use covered/total (percentage).

| Changed file | Statements (instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/dashboard/DashboardScreen.kt` | 5654/5753 (98.3%) | 246/272 (90.4%) | 114/118 (96.6%) | 451/456 (98.9%) |

The aggregate equals this single file; no scoped file is missing or unmeasured.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `DashboardScreen.kt` missed lines 110, 173, 222, 235, 650; partial branches 106, 107, 153, 197, 204, 221, 354, 361, 423, 596, 623, 637, 643, 646, 647, 671, 694, 745 | Pre-existing code outside this task's change (overlays, other cards, layout editor drag); measured only with the dashboard test subset | Not task behavior; no test added. All changed lines and branches are covered. |

## Unable to test

- Real pull-to-refresh / return-to-dashboard against a running server and flagging a task: only covered at the
  `DashboardContent` state level and by existing view-model tests; no device/emulator E2E in this session. Follow-up
  not required by the criteria.
- `lintDebug`, full Android unit suite and `scripts/check.sh` not run here; the parent must run them for AC6.

## Summary

Tests added and all validation passed (focused scope: ktlint plus all dashboard unit tests); no production defects
found. Full Android suite, `lintDebug` and `.taskcheck` remain for the parent.
