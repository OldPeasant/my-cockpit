# Test Report

Date: 2026-12-02

Task: and-open-screen-instances - Android: launcher/reminder open requests land in a hidden MainActivity (singleTask + lifecycle-aware)

Scope: base 6bd8208a6fb0ac72e45ce7e8ce901c5659fbe268 (claim commit) .. 990838cd8a0951e9b7e4cd1110af931e75e57c95 (task commit, rebased from 275e477be onto board-only commits; same production diff). Task-owned code changes: `android/app/src/main/AndroidManifest.xml`, `android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt`, `android/app/src/test/java/ch/sonensei/cockpit/launcher/LauncherStoppedShellTest.kt`, `docs/LAUNCHER.md`. Uncommitted: my additions to `LauncherStoppedShellTest.kt` only.

Requirements:
- `tasks/and-open-screen-instances.md` acceptance criteria
- parent instructions (gaps to cover: reminder TASK after restart, replacement while stopped, onNewIntent for reminders)
- `docs/ARCHITECTURE.md` "Coverage"

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/launcher/LauncherStoppedShellTest.kt`

## Tests added or updated

Count: 4 added (the file now has 8 tests; the 4 from the task commit are unchanged)

- `a task reminder taken after a restart opens the detail above Next` - TASK reminder offered while the activity is CREATED (stopped) stays pending; after RESUMED the route is the task detail with the offered id, the request is consumed, Back shows Next.
- `a later request while stopped replaces the pending one and only it opens, above the start screen` - inbox then upcoming offered while stopped; only upcoming is pending; after resume Calendar opens, Back reaches the start screen with nothing below it.
- `stopping and starting again does not reopen a request that was already taken` - repeatOnLifecycle restarts the collect on every start; a consumed request is not reopened (guards the no-reopen rule).
- `a paused but still started shell takes a request` - STARTED (paused, still visible, e.g. under a dialog) is enough to take a request, matching the "at least STARTED" criterion.

The onNewIntent path for reminders while the app runs is already covered by `ReminderActivityIntentTest` (`a notification tapped while the app is open is handed on and becomes the activity's intent`) and for screens by `LauncherActivityIntentTest`; no duplicate added.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 MainActivity is singleTask | `the main activity is singleTask` | focused command below | Pass |
| AC1 every screen value opens in the visible (running) instance | `a running shell opens every screen asked for while it is visible`; `LauncherShellTest` | focused command below | Pass |
| AC1 exactly one MainActivity on device (dumpsys) | none | none | Not run: needs emulator or device, outside Robolectric |
| AC2 requests taken only while at least STARTED; stopped instance leaves them pending | `a stopped shell leaves a screen request pending and opens it when started again`, `a stopped shell leaves a reminder request pending and opens it when started again`, `a later request while stopped replaces the pending one and only it opens, above the start screen`, `a paused but still started shell takes a request` | focused command below | Pass |
| AC3 reminder opens its item while the app runs; task opens detail above Next | `ReminderActivityIntentTest` onNewIntent test, `a task reminder taken after a restart opens the detail above Next`, `ReminderUiTest` task-detail test | focused command below | Pass |
| AC3 no reopen on Recents/recreation; survives login; Back to Dashboard | `LauncherActivityIntentTest`, `ReminderActivityIntentTest`, `LauncherPendingShellTest`, `stopping and starting again does not reopen a request that was already taken`, Back assertions above | focused command below | Pass |
| AC4 Robolectric: onNewIntent while running and request not taken by stopped shell; existing tests pass | all of the above; 155 tests in launcher and reminders packages | focused command below | Pass |
| AC5 docs/LAUNCHER.md | none | none | Not testable (documentation) |
| AC6 full ktlintCheck testDebugUnitTest lintDebug and scripts/check.sh | none by me | none | Not run: left to parent (.taskcheck), kept scope small as instructed |

## Focused test execution

Command:

`cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' --tests 'ch.sonensei.cockpit.reminders.*'`

Result:

Pass - 155 tests, 0 failures, 0 errors, 0 skipped (from `app/build/test-results/testDebugUnitTest/*.xml`; `LauncherStoppedShellTest` 8/8, run at 2026-12-02T07:05Z).

`cd android && ./gradlew ktlintCheck` - Pass (no output).

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`

Result:

Not run (parent runs it and `.taskcheck`; avoids concurrent Gradle runs).

## .taskcheck

Result:

Not run (parent worker runs `sh scripts/check.sh`).

## Bugs found

None.

## Coverage

Status: verified (scoped to the launcher and reminder test packages, not the whole Android suite).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured from the JaCoCo XML line data intersected with the added/modified lines of `git diff -U0 6bd8208a6..990838cd8` for CockpitShell.kt (executable changed lines 114-130): 11/11 lines hit (7 fully, 4 partly), changed-line branches 8/10.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-open-screen-instances; base 6bd8208a6fb0ac72e45ce7e8ce901c5659fbe268; HEAD 990838cd8a0951e9b7e4cd1110af931e75e57c95; ownership from parent's task commit and `git diff 6bd8208a6..990838cd8 --stat` (only board commits besides it).
- Source/test snapshot identifier (including uncommitted inputs): sha256 CockpitShell.kt d47d34023a9f702c8a605e68790451e75b614e26a1945eefa5210be77be6ac47; AndroidManifest.xml 75fb23b6760d22893b99ea38ccd65e4ec744d32daa8b73e05efc6ad03b54af57; LauncherStoppedShellTest.kt (uncommitted) 781676ab526f4fa31bbbfe9e6ba969e135ab9c210da5eca41822fa3bd524fde6.
- Exact included files; renamed/deleted/excluded files and reasons: included `CockpitShell.kt`. Excluded `AndroidManifest.xml` (no executable code; launchMode verified by `the main activity is singleTask`), `docs/LAUNCHER.md` (documentation).
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`; `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' --tests 'ch.sonensei.cockpit.reminders.*' createDebugUnitTestCoverageReport` in `android/`. testDebugUnitTest was UP-TO-DATE, so the exec data is from the focused run just before with identical inputs.
- Run start/completion time and exit status: exec data written 2026-12-02T07:05Z, report 2026-12-02T07:06:30Z; BUILD SUCCESSFUL (exit 0).
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml` sha256 ba35036ad6ab9c822e8553c65d16d3341b5c121e355c70944d5d2222012dd3e3; exec `android/app/build/outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec`.
- Evidence outputs are fresh and inputs stayed unchanged: yes, hashes identical before and after the run.
- Final run after latest test additions and production fixes: yes (no production fixes so far).

Values below use covered/total (percentage); instructions are JaCoCo's statement equivalent.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt` | 1606/2449 (65.6%) | 79/154 (51.3%) | 44/63 (69.8%) | 154/201 (76.6%) |

Whole-file numbers include pre-existing shell code (search/item routes, task detail callbacks, titles) that only other test packages exercise; they are lower than a full-suite run would show.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `CockpitShell.kt:117,129` (5 missed instructions each) | none: code after `StateFlow.collect`, which never returns | Non-material, unreachable |
| `CockpitShell.kt:125,133` (3 missed instructions each) | none: return after `repeatOnLifecycle`, only reached when the lifecycle is destroyed while the effect is still active | Non-material |
| `CockpitShell.kt:118,130` (1 missed branch each) | `take()` returning false: another collector won the request | Not deterministically reachable with one shell; single-instance behavior covered by the stopped/started tests |
| `CockpitShell.kt` other missed lines (88-170, 217-389) | pre-existing code outside this task | Out of scope |

## Unable to test

- Exactly one MainActivity after mixed icon starts and OPEN_SCREEN (`dumpsys activity activities`): Robolectric does not model task stacks/launch modes; needs an emulator or device. The manifest attribute itself is tested.
- The full flow through the real MainActivity to an opened screen needs stored tokens (login screen otherwise); covered in two halves (activity hands the request on; shell takes it when started).

## Summary

Tests added and all validation passed (focused launcher and reminder suites and ktlintCheck); no production defects found. Full Android suite, lintDebug and `.taskcheck` are left to the parent.
