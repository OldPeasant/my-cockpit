# Test Report

Date: 2026-11-29

Task: and-gtd-add-fab-label - Android lists: one labelled Add FAB, capture moves to the app bar

Scope: task base a947c4e2240fbcf4c624b107e3be70928e3cda3d (claim commit) to HEAD f120257a778149cc08f31d6e31ff18cea0b206cd
(task commits 6e4dd27bf assume, 3ac2a489f implementation, f120257a7 strings test), plus the uncommitted test files listed below.
Branch: main. Production files changed: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskCreate.kt`,
`android/app/src/main/java/ch/sonensei/cockpit/ui/FabClearance.kt` (KDoc only),
`android/app/src/main/java/ch/sonensei/cockpit/ui/navigation/CockpitDestination.kt`,
`android/app/src/main/res/values/strings_task_create.xml`, `android/app/src/main/res/values-de/strings_task_create.xml`.

Requirements:
- `tasks/and-gtd-add-fab-label.md` acceptance criteria 1-5 (primary source)
- `AGENTS.md` project notes, `docs/ARCHITECTURE.md` "Coverage"
- Parent worker instructions (shell test for criterion 5, label and description per list)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/AddToListFabInAppTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskCreateContentTest.kt` (3 tests added, one helper)

The parent worker had already updated `CaptureButtonTest`, `FabClearanceTest`, `TaskCreateContentTest` (72 dp clearance)
and `TaskCreateStringsTest` in the task commits; they were run, not changed here.

## Tests added or updated

Count: 7 (4 in `AddToListFabInAppTest`, 3 in `TaskCreateContentTest`)

`AddToListFabInAppTest` is a Hilt + Robolectric test of the real app: `MainActivity` with the real `CockpitShell` and
the real Next, Waiting, Scheduled and Someday screens (outside a Hilt activity those destinations render a placeholder
without the Add button, so `CockpitShell` in a plain `ComponentActivity` as in `CaptureButtonTest` cannot show it). It
opens every screen from the More list as a user does. Test data is fictitious (`access-fictitious` tokens).

- `each GTD list shows exactly one FAB, the labelled Add button, and capture in the app bar`: on each of the four lists
  `TaskCreateTags.FAB` count 1, displayed, content description "Add next action" / "Add waiting for" / "Add scheduled
  task" / "Add someday idea", visible label "Next action" / "Waiting for" / "Scheduled" / "Someday" drawn inside it;
  `CaptureButtonTags.FAB` count 0; `CaptureButtonTags.ACTION` count 1 and displayed.
- `the Add button sits in the bottom corner like other screens' own FABs, not stacked above a capture FAB`: on each list
  the Add button ends 16 dp from the content's bottom and end edges and is 56 dp high (the old stacked button sat 72 dp
  higher).
- `Inbox keeps the capture FAB and has no Add button`: capture FAB 1, app-bar capture action 0, Add button 0.
- `leaving a GTD list for the Dashboard brings the capture FAB back and leaves no Add button behind`.

`TaskCreateContentTest`:
- `the Add button shows a visible label per list and keeps the full description` (English, all four lists).
- `the Add button's label and description are German in German` (`@Config(qualifiers = "de")`, all four lists).
- `the Add button sits 16 dp from the bottom-end corner whatever clearance the shell provides` (regression for the
  removed stacking offset: the old code padded the button by the incoming clearance plus 16 dp).

Note for readers: Material 3's `ExtendedFloatingActionButton` wraps its text slot in `clearAndSetSemantics`, so the
visible label is absent from the merged semantics tree (TalkBack reads the button's content description, which is the
full "Add next action" etc.). The tests therefore find the label in the unmerged tree as a descendant of the tagged
button and check the description on the button itself. This is library behavior, not a defect.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| 1. `withOwnFab` includes Next, Waiting, Scheduled, Someday; capture is the app-bar action, no capture FAB | `AddToListFabInAppTest.each GTD list shows exactly one FAB...`; `CaptureButtonTest.every screen has exactly one capture button...` (OWN_FAB updated by parent); `CockpitShellSearchTest.screensWithTheirOwnFabKeepTheCaptureActionNextToSearch` | focused command below | Pass |
| 1. pending badge on the app-bar action | `CaptureButtonTest.the icon change keeps the badge and the description in both placements` (same component in AppBarAction placement; not re-tested per GTD screen) | focused command below | Pass |
| 2. Extended FAB, Add icon, visible label per list, German labels, full content description kept | `TaskCreateContentTest.the Add button shows a visible label per list...`, `...German in German`; `AddToListFabInAppTest.each GTD list shows exactly one FAB...`; `TaskCreateStringsTest` | focused command below | Pass (the Add icon has no semantics, contentDescription null, so its presence is not asserted) |
| 2. placed like other screens' own FABs, no stacking offset | `AddToListFabInAppTest.the Add button sits in the bottom corner...`; `TaskCreateContentTest.the Add button sits 16 dp from the bottom-end corner...` | focused command below | Pass |
| 2. collapse on scroll only if Notes/Contacts do | Not testable as behavior: Notes (`NotesScreen.kt:219`) and Contacts (`ContactsScreen.kt:364`) use `ExtendedFloatingActionButton` without `expanded`, so they stay extended; the Add button matches that by code inspection | n/a | Not testable (inspection only) |
| 3. `AddFabClearance` removed, content and snackbars get the normal FAB clearance | `TaskCreateContentTest.the Add button names its list and gives the content one FAB's clearance` (72 dp, parent-updated); `FabClearanceTest` (shell gives 0 dp on own-FAB screens) | focused command below | Pass |
| 4. Other screens unchanged (Inbox, Dashboard keep the capture FAB) | `AddToListFabInAppTest.Inbox keeps the capture FAB...`, `...leaving a GTD list for the Dashboard...`; `CaptureButtonTest.every screen has exactly one capture button...` (all destinations) | focused command below | Pass |
| 5. Compose/unit tests for the above; `ktlintCheck testDebugUnitTest lintDebug` passes | all of the above | `cd android && ./gradlew ktlintCheck testDebugUnitTest createDebugUnitTestCoverageReport` | ktlintCheck + full testDebugUnitTest Pass; `lintDebug` Not run here (left to the parent's final validation) |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.gtd.task.AddToListFabInAppTest' --tests 'ch.sonensei.cockpit.gtd.task.TaskCreateContentTest' --tests 'ch.sonensei.cockpit.gtd.task.TaskCreateStringsTest' --tests 'ch.sonensei.cockpit.capture.entry.CaptureButtonTest' --tests 'ch.sonensei.cockpit.ui.FabClearanceTest' --tests 'ch.sonensei.cockpit.ui.CockpitShellSearchTest'`

Result:

Pass - BUILD SUCCESSFUL; 43 tests, 0 failures (AddToListFabInAppTest 4, TaskCreateContentTest 9, TaskCreateStringsTest 1,
CaptureButtonTest 14, FabClearanceTest 8, CockpitShellSearchTest 7). An earlier iteration failed only because the first
draft asserted the label with `assertTextEquals` on the merged button node (see the note above); the tests were corrected.

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest createDebugUnitTestCoverageReport`

Result:

Pass - exit 0, BUILD SUCCESSFUL in 3m 36s; `testDebugUnitTest` executed (not up to date): 5893 tests, 0 failures,
0 errors, 0 skipped across 491 result files, all written by this run (none older than its start).

## .taskcheck

Result:

Not run - this change adds Android test files only; ktlintCheck and the full Android unit suite (the Android part of
`scripts/check.sh`) passed above. The parent worker runs `.taskcheck` as part of `tasks.py done`.

## Bugs found

None.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: 17/17 executable added lines covered (100%), measured by intersecting the added lines of
`git diff -U0 a947c4e2..HEAD -- android/app/src/main/java` with JaCoCo line records (lines with instruction counters):
`TaskCreate.kt` lines 60-65, 80, 82, 83, 85, 86, 88-92 (16/16); `CockpitDestination.kt` line 81 (1/1). Changed-branch
coverage is not derived from this.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-gtd-add-fab-label; base
  a947c4e2240fbcf4c624b107e3be70928e3cda3d (given by the parent, the claim commit, ancestor of HEAD); HEAD
  f120257a778149cc08f31d6e31ff18cea0b206cd; task commits from `git log a947c4e2..HEAD` (6e4dd27bf, 3ac2a489f, f120257a7);
  file scope from `git diff --name-only a947c4e2..HEAD -- android/app/src/main`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD f120257a7 plus uncommitted
  `AddToListFabInAppTest.kt` sha256 30b9bb62b14340e9f09e3d36a4461867f09f4dbc76624b4e96a0a70bfcaa498f and
  `TaskCreateContentTest.kt` sha256 7822f85cebe5f3c2b23c8deab7f6726f042b783ecc73cf717ca730da5c6081f1 (same hashes and
  HEAD before and after the run).
- Exact included files; renamed/deleted/excluded files and reasons: included `gtd/task/TaskCreate.kt`,
  `ui/FabClearance.kt` (only its KDoc changed; measured anyway), `ui/navigation/CockpitDestination.kt`. Excluded: the two
  `strings_task_create.xml` resource files (not executable, covered by `TaskCreateStringsTest` and the German UI test).
  No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`;
  `./gradlew ktlintCheck testDebugUnitTest createDebugUnitTestCoverageReport` in `android/`; full debug unit suite (no filter).
- Run start/completion time and exit status: 2026-11-29T13:07:45Z to 2026-11-29T13:11:22Z, exit 0.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`,
  sha256 fed15bbfddb8afb6326ffa26ae385ce34901bcf84ca433e26dc8590b6509074b (written 2026-11-29 13:11:22Z).
- Evidence outputs are fresh and inputs stayed unchanged: the report's mtime is the run's end; `testDebugUnitTest` and
  `createDebugUnitTestCoverageReport` both executed in this run; test inputs had the hashes above before and after.
- Final run after latest test additions and production fixes: yes (no production fixes were made).

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A. Statements = JaCoCo
INSTRUCTION counter.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskCreate.kt` | 504/752 (67.0%) | 21/30 (70.0%) | 16/24 (66.7%) | 44/57 (77.2%) |
| `android/app/src/main/java/ch/sonensei/cockpit/ui/FabClearance.kt` | 21/21 (100%) | N/A (0 branches) | 4/4 (100%) | 2/2 (100%) |
| `android/app/src/main/java/ch/sonensei/cockpit/ui/navigation/CockpitDestination.kt` | 416/416 (100%) | 9/9 (100%) | 13/13 (100%) | 39/39 (100%) |
| Aggregate (summed counters, the three files above; XML resources excluded) | 941/1189 (79.1%) | 30/39 (76.9%) | 33/41 (80.5%) | 85/98 (86.7%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `TaskCreate.kt:109-118` (partly: `rememberSaveable` lambdas, the Hilt branch `opened += 1; open = opened`, `if (open > 0) TaskCreateDialog`) | Opening the create form from the Add button inside the Hilt app; pre-existing code from and-gtd-add-to-list, not changed by this task | Justified gap for this task: none of its criteria concern opening the form. Note for a follow-up: no unit test taps the Add button in a Hilt activity, so the dialog path is unmeasured |
| `TaskCreate.kt:126-138` (`TaskCreateDialog`, incl. the 4 branches of the busy-aware dismiss at 129) | Create dialog and Back while saving; pre-existing, unchanged | Same as above; the form itself is covered through `TaskCreateRoute` in `TaskCreateContentTest` |
| `TaskCreate.kt:113, 118, 147, 148` (one missed branch each, plus 2 at 148) | Compose-generated branches (restart/skip groups, `LaunchedEffect` keys) in pre-existing code | Not material; no test added |

## Unable to test

- Whether the extended FAB collapses on scroll: the criterion makes collapsing conditional on Notes/Contacts doing so;
  they do not (no `expanded` argument), so "stays extended" is the required behavior and was verified by inspection only.
- The Add icon's presence: the icon has `contentDescription = null` and no test tag, so it has no semantics to assert
  without changing production code. Not a follow-up for this task.
- `lintDebug` (part of criterion 5) was not run by the test-writer; the parent runs it in final validation.

## Summary

Tests added and all validation passed. Tests and task-scoped coverage are sufficient; no production defects found.
