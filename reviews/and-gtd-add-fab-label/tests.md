# Test Report

Date: 2026-11-29

Task: and-gtd-add-fab-label - Android lists: one labelled Add FAB, capture moves to the app bar

Scope: round 2 (final code). Base 10b81ce7aea80b7244fb58f50c26258d637ed0eb (merge-base with origin/main, given by the
parent) to HEAD 30fa98ea0a4d7afa2739c5e788805282810a1a96 on branch main; task commits e2d51ab03 (implementation),
8417cbe62 (strings test), 1c14c605c (Add FAB tests, round-1 reports), 69bde19ac (fixer: FabClearanceTest), 30fa98ea0
(round-2 code review). The branch history was rewritten since round 1; the round-1 hashes (a947c4e2, 3ac2a489f,
f120257a7, 29bdcdcb6) correspond to these commits. No uncommitted changes (working tree clean before and after the run).
Production files changed: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskCreate.kt`,
`android/app/src/main/java/ch/sonensei/cockpit/ui/FabClearance.kt` (KDoc only),
`android/app/src/main/java/ch/sonensei/cockpit/ui/navigation/CockpitDestination.kt`,
`android/app/src/main/res/values/strings_task_create.xml`, `android/app/src/main/res/values-de/strings_task_create.xml`.
Production code is unchanged since round 1; only `FabClearanceTest.kt` changed (fixer, commit 69bde19ac).

Requirements:
- `tasks/and-gtd-add-fab-label.md` acceptance criteria 1-5 (primary source)
- `AGENTS.md` project notes, `docs/ARCHITECTURE.md` "Coverage"
- `reviews/and-gtd-add-fab-label/fixes.md` (CR-1, CR-2) and `review.md` (round 2, no findings)
- Parent worker instructions for round 2

## Test files changed

- None in round 2.

Task test files as of HEAD (all committed): `gtd/task/AddToListFabInAppTest.kt` (new, test-writer round 1),
`gtd/task/TaskCreateContentTest.kt` (parent + test-writer round 1), `gtd/task/TaskCreateStringsTest.kt` (parent),
`capture/entry/CaptureButtonTest.kt` (parent), `ui/FabClearanceTest.kt` (parent, then fixer), all under
`android/app/src/test/java/ch/sonensei/cockpit/`.

## Tests added or updated

Count: 0 in round 2 (7 in round 1: 4 in `AddToListFabInAppTest`, 3 in `TaskCreateContentTest`).

Review of the fixer's `FabClearanceTest` change (69bde19ac):
- The two renamed tests (`on Someday in the shell, neither the Undo action nor the last row's action lies under its Add
  FAB`, `on Next in the shell, the Undo action and the last row lie above its Add FAB`) now compose the list exactly as
  production does: `AddToList(TaskList.SOMEDAY, modifier) { SomedayContent(...) }` and
  `AddToList(TaskList.NEXT, modifier) { NextContent(...) }`, matching the call sites in `SomedayScreen.kt:35` and
  `NextScreen.kt:82`, on the real Someday / Next route of `CockpitShellFrame`.
- Each asserts the capture FAB is absent on that route and measures the Undo snackbar action and the last row (Next) or
  the last row's action (Someday) against the `TaskCreateTags.FAB` bounds after scrolling to the end. A return of the
  removed stacking clearance, a missing clearance, or a capture FAB on these routes would fail them.
- The helper default (`fabTag = CaptureButtonTags.FAB`) keeps the Today, Projects and snackbar tests unchanged.
- No gap against the acceptance criteria remains, so no tests were added or changed (avoiding another review round).
  Waiting and Scheduled clearance is not measured by bounds separately; they use the same `AddToList` frame and the
  same `LiveList` content as Someday, and `AddToListFabInAppTest` checks their single FAB and placement.

Tests covering the task (from round 1 and the parent, unchanged):
- `AddToListFabInAppTest` (Hilt + Robolectric, real `MainActivity`, real `CockpitShell` and list screens opened from
  More): on each of Next, Waiting, Scheduled and Someday `TaskCreateTags.FAB` count 1 with content description "Add next
  action" / "Add waiting for" / "Add scheduled task" / "Add someday idea" and visible label "Next action" / "Waiting
  for" / "Scheduled" / "Someday" inside it, `CaptureButtonTags.FAB` count 0, `CaptureButtonTags.ACTION` count 1; the
  Add button ends 16 dp from the bottom and end edges and is 56 dp high; Inbox keeps the capture FAB and no Add button;
  leaving a list for the Dashboard restores the capture FAB.
- `TaskCreateContentTest`: label and description per list in English and German (`@Config(qualifiers = "de")`), one FAB
  node, 16 dp corner placement whatever clearance the shell provides, 72 dp clearance for the content.
- `CaptureButtonTest`: every destination has exactly one capture button, in the app bar on own-FAB screens (now
  including the four lists) and as the FAB elsewhere; badge kept in both placements.
- `FabClearanceTest`: shell clearance 0 dp on own-FAB screens; the Next and Someday bounds tests above.
- `TaskCreateStringsTest`: the label strings exist in both locales.

Note: Material 3's `ExtendedFloatingActionButton` wraps its text slot in `clearAndSetSemantics`, so the visible label is
found in the unmerged semantics tree as a descendant of the tagged button; TalkBack reads the full content description.
This is library behavior, not a defect.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| 1. `withOwnFab` includes Next, Waiting, Scheduled, Someday; capture is the app-bar action, no capture FAB | `AddToListFabInAppTest.each GTD list shows exactly one FAB, the labelled Add button, and capture in the app bar`; `CaptureButtonTest.every screen has exactly one capture button...`; `CockpitShellSearchTest.screensWithTheirOwnFabKeepTheCaptureActionNextToSearch`; `FabClearanceTest` Next/Someday tests (capture FAB count 0) | full command below | Pass |
| 1. pending badge on the app-bar action | `CaptureButtonTest.the icon change keeps the badge and the description in both placements` (same component in app-bar placement; not repeated per GTD screen) | full command below | Pass |
| 2. Extended FAB, Add icon, visible label per list, German labels, full content description kept | `TaskCreateContentTest.the Add button shows a visible label per list...`, `...German in German`; `AddToListFabInAppTest.each GTD list shows exactly one FAB...`; `TaskCreateStringsTest` | full command below | Pass (the Add icon has `contentDescription = null` and no tag, so its presence is not asserted) |
| 2. placed like other screens' own FABs, no stacking offset | `AddToListFabInAppTest.the Add button sits in the bottom corner like other screens' own FABs...`; `TaskCreateContentTest.the Add button sits 16 dp from the bottom-end corner...` | full command below | Pass |
| 2. collapse on scroll only if Notes/Contacts do | Not testable as behavior: Notes and Contacts use `ExtendedFloatingActionButton` without `expanded`, so they stay extended; the Add button matches by code inspection (recorded assumption) | n/a | Not testable (inspection only) |
| 3. `AddFabClearance` removed; content and snackbars get the normal FAB clearance, last row and snackbars not hidden | `TaskCreateContentTest.the Add button names its list and gives the content one FAB's clearance` (72 dp); `FabClearanceTest.on Next in the shell, the Undo action and the last row lie above its Add FAB`, `...on Someday in the shell, neither the Undo action nor the last row's action lies under its Add FAB`, `screens under the shell FAB get its clearance and screens with their own FAB get none`; `AddFabClearance` absent from the source (diff) | full command below | Pass |
| 4. Other screens unchanged (Inbox, Dashboard keep the capture FAB) | `AddToListFabInAppTest.Inbox keeps the capture FAB and has no Add button`, `...leaving a GTD list for the Dashboard brings the capture FAB back...`; `CaptureButtonTest.every screen has exactly one capture button...` | full command below | Pass |
| 5. Compose/unit tests for the above; `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` passes | all of the above | `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport` | Pass: ktlintCheck up to date (passed, inputs unchanged), 5893 tests 0 failures, lintDebug 0 errors 0 warnings (2 hints in unrelated files) |

## Focused test execution

Command:

No separate focused run in round 2: the full criterion-5 command below executed every test, and the per-class results
of the task's tests were read from its result files.

Result:

Pass - AddToListFabInAppTest 4, TaskCreateContentTest 9, TaskCreateStringsTest 1, CaptureButtonTest 14,
FabClearanceTest 8, CockpitShellSearchTest 7: 43 tests, 0 failures, 0 errors, 0 skipped.

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport`

Result:

Pass - exit 0, BUILD SUCCESSFUL in 5m 50s (started 2026-11-29T13:31:51Z, coverage report written 13:37:50Z).
- `ktlintCheck`: UP-TO-DATE, i.e. passed on identical inputs in an earlier run; no failure.
- `testDebugUnitTest`: executed (compiled and run in this build): 5893 tests, 0 failures, 0 errors, 0 skipped across
  490 result files, none older than the run start.
- `lintDebug`: executed; `android/app/build/reports/lint-results-debug.xml` written 13:37:46Z with 0 errors, 0 warnings,
  2 hints (`AutoboxingStateCreation` in `journal/JournalScreen.kt:182` and `notes/NoteEditorScreen.kt:176`, both
  outside this task).
- Kotlin compiler warnings in `FilesViewModel.kt`, `TaskReminders.kt`, `MailReadScreen.kt` are pre-existing and outside
  this task.

## .taskcheck

Result:

Not run - the Android part of `scripts/check.sh` (ktlint, unit tests, Android lint) passed above and no files changed
in round 2. The parent worker runs `.taskcheck` as part of final validation and `tasks.py done`.

## Bugs found

None.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: 17/17 executable added lines covered (100%), measured by intersecting the added lines of
`git diff -U0 10b81ce7..HEAD -- android/app/src/main/java` with JaCoCo line records (lines with instruction counters):
`TaskCreate.kt` lines 60-65, 80, 82, 83, 85, 86, 88-92 (16/16); `CockpitDestination.kt` line 81 (1/1). KDoc and import
lines are not executable. Changed-branch coverage is not derived from this.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-gtd-add-fab-label; base
  10b81ce7aea80b7244fb58f50c26258d637ed0eb (merge-base with origin/main, given by the parent); HEAD
  30fa98ea0a4d7afa2739c5e788805282810a1a96; task commits from `git log 10b81ce7..HEAD` (e2d51ab03, 8417cbe62,
  1c14c605c, 69bde19ac, 30fa98ea0), matching the parent's list; file scope from `git diff --stat 10b81ce7..HEAD`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD 30fa98ea0 with a clean working tree
  (`git status --porcelain` empty before and after the run, HEAD unchanged).
- Exact included files; renamed/deleted/excluded files and reasons: included `gtd/task/TaskCreate.kt`,
  `ui/FabClearance.kt` (KDoc-only change, measured anyway), `ui/navigation/CockpitDestination.kt`. Excluded: the two
  `strings_task_create.xml` resource files (not executable; checked by `TaskCreateStringsTest` and the German UI test).
  No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`;
  `./gradlew ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport` in `android/`; full debug unit
  suite (no filter).
- Run start/completion time and exit status: 2026-11-29T13:31:51Z to about 13:37:51Z, exit 0.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`,
  sha256 322075081860ab30236dcf358e368c198a96db19880ba725933cb5d3847c984f (written 2026-11-29T13:37:50Z).
- Evidence outputs are fresh and inputs stayed unchanged: `testDebugUnitTest` and `createDebugUnitTestCoverageReport`
  executed in this run (not up to date); the report and all test result files are newer than the run start; working
  tree and HEAD identical before and after.
- Final run after latest test additions and production fixes: yes (HEAD 30fa98ea0 includes the fixer's change; no
  production fixes were made in this task's quality rounds).

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A. Statements = JaCoCo
INSTRUCTION counter.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskCreate.kt` | 489/735 (66.5%) | 17/24 (70.8%) | 16/24 (66.7%) | 44/57 (77.2%) |
| `android/app/src/main/java/ch/sonensei/cockpit/ui/FabClearance.kt` | 21/21 (100%) | N/A (0 branches) | 4/4 (100%) | 2/2 (100%) |
| `android/app/src/main/java/ch/sonensei/cockpit/ui/navigation/CockpitDestination.kt` | 416/416 (100%) | 9/9 (100%) | 13/13 (100%) | 39/39 (100%) |
| Aggregate (summed counters, the three files above; XML resources excluded, no unmeasured files) | 926/1172 (79.0%) | 26/33 (78.8%) | 33/41 (80.5%) | 85/98 (86.7%) |

Round 1 measured `TaskCreate.kt` at 504/752 instructions and 21/30 branches on the pre-rebase history; the lower
totals now come from the rebuilt bytecode after the rebase onto the newer main (same source lines and the same 13 missed
lines). Lines and functions are identical to round 1.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `TaskCreate.kt:114-115` (the Hilt branch `opened += 1; open = opened`) and missed branches at 113 and 118 (`if (hilt)`, the `open` check before `TaskCreateDialog`) | Opening the create form from the Add button inside the Hilt app; pre-existing code from and-gtd-add-to-list, not changed by this task | Justified gap for this task: none of its criteria concern opening the form. Follow-up note: no unit test taps the Add button in a Hilt activity, so the dialog path is unmeasured |
| `TaskCreate.kt:126-138` (`TaskCreateDialog`, including the 4 missed branches of the busy-aware dismiss at 129) | Create dialog and Back while saving; pre-existing, unchanged | Same as above; the form itself is covered through `TaskCreateRoute` in `TaskCreateContentTest` |
| `TaskCreate.kt:147` (one missed branch) | Compose-generated branch (`LaunchedEffect` key / skip group) in pre-existing code | Not material; no test added |

## Unable to test

- Whether the extended FAB collapses on scroll: the criterion makes collapsing conditional on Notes/Contacts doing so;
  they do not (no `expanded` argument), so "stays extended" is the required behavior, verified by inspection only. No
  follow-up needed.
- The Add icon's presence: the icon has `contentDescription = null` and no test tag, so it has no semantics to assert
  without changing production code. No follow-up needed for this task.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. The fixer's `FabClearanceTest` change is
correct and closes CR-2; no tests were added or changed in round 2. The criterion-5 command (`ktlintCheck
testDebugUnitTest lintDebug`) passed on HEAD 30fa98ea0: 5893 tests, 0 failures, lint 0 errors and 0 warnings.
