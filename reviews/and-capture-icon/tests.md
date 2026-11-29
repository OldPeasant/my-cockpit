# Test Report

Date: 2026-11-29

Task: and-capture-icon - Android: tray-with-arrow icon for the Capture button

Scope: `git diff 8992d81504af0793e911dae758b85d871691ae0c..e26e6aee58cc083596570b5e1461775bae4c9ff0` (task commit e26e6aee5, the rebased form of 82fce4464 with identical content; the only other commit in range, 16a7ff495, touches `tasks/` only). Branch `main`. Production file: `android/app/src/main/java/ch/sonensei/cockpit/capture/entry/CaptureButton.kt`. Test file: `android/app/src/test/java/ch/sonensei/cockpit/capture/entry/CaptureButtonTest.kt` (plus uncommitted test additions from this run).

Requirements:
- `tasks/and-capture-icon.md` acceptance criteria 1-3 and the recorded assumption about widget, tile and shortcut
- `docs/ARCHITECTURE.md` "Coverage"
- `AGENTS.md` project notes
- parent instructions (check the other capture entry points, test the icon in the real CockpitShell for a FAB screen and an own-FAB screen)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/capture/entry/CaptureButtonTest.kt`

## Tests added or updated

Count: 2 added by this run (the implementation commit already added 1 icon test).

- `in the real shell every screen's capture button draws the move-to-inbox icon`: renders the real `CockpitShell`, navigates to every `CockpitDestination` (FAB screens and own-FAB screens Notes, Files, Mail, Calendar, Contacts) and asserts the single capture icon sits inside the expected button (FAB or app-bar action) and carries `Icons.Outlined.MoveToInbox` in `CaptureIconKey`; also asserts exactly one capture icon exists on each screen.
- `the icon change keeps the badge and the description in both placements`: FAB with 0 pending and app-bar action with 5 pending render side by side; descriptions stay "Capture to Inbox" / "Capture to Inbox, 5 to sync" and the single badge belongs to the app-bar action.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: both placements show `Icons.Outlined.MoveToInbox` instead of `Add` | `both placements show the move-to-inbox icon, not a plus`; `in the real shell every screen's capture button draws the move-to-inbox icon` | `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*CaptureButton*' createDebugUnitTestCoverageReport` | Pass |
| AC1: badge, content description and test tags unchanged | `the icon change keeps the badge and the description in both placements`; existing `the badge shows the pending count and the description says it`, `one pending capture is described in the singular form and shown in the badge`, `a large count keeps the exact number in the description`, `the button is described in German`, `every screen has exactly one capture button and screens with their own FAB get it in the app bar` | same command | Pass |
| AC2: no other capture entry point uses a "+" | Code inspection (no automated test): widget (`CaptureWidget.kt:126`), quick-settings tile (`AndroidManifest.xml:82`) and app shortcut (`res/xml/shortcuts.xml:6`) all use `@drawable/ic_capture_inbox`, whose path is the Material "inbox" outline (tray, no plus). The share sheet (`capture/share/CaptureSheet.kt`) uses Inbox, Checklist and other non-plus icons. `CaptureButton` is the only Compose capture entry (used only by `ui/CockpitShell.kt`). All remaining `Icons.Outlined.Add` uses are screens' own add actions (calendar, bookmarks, contacts edit, projects, task create, habits, passkeys, linked items) and are untouched by the diff | `grep -rn` over `android/app/src/main` | Pass (inspection) |
| AC2: screens' own Add buttons keep their "+" | Diff touches only `CaptureButton.kt`; no screen file changed | `git diff --stat 8992d815..HEAD` | Pass (inspection) |
| AC3: Compose tests assert the icon in both placements | the three icon tests above | same command | Pass |
| AC3: `ktlintCheck testDebugUnitTest lintDebug` passes | ktlintCheck ran and passed; testDebugUnitTest ran only for `*CaptureButton*` (17 tests); lintDebug not run | same command | Partial: full testDebugUnitTest and lintDebug Not run (see below) |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*CaptureButton*' createDebugUnitTestCoverageReport --console=plain -q` (2026-11-29 13:50:54 to 13:51:18 +01:00, exit 0)

Result:

Pass. `CaptureButtonTest` 14 tests, 0 failures; `CaptureButtonFlowTest` 3 tests, 0 failures (from `app/build/test-results/testDebugUnitTest/*.xml`). ktlintCheck passed (a first attempt failed on a ktlint line-length/wrapping issue in a newly added test line, fixed in the test).

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`

Result:

Not run. A code-reviewer was running in parallel in the same clone, and parallel Gradle runs clash on the shared build directory; the full Android suite and lintDebug are left to the parent worker's final validation.

## .taskcheck

Result:

Not run (same reason; the parent runs `sh scripts/check.sh` before `done`).

## Bugs found

None.

## Coverage

Status: verified (whole-file, focused test selection).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: 8/8 executable changed lines covered (100%). Method: JaCoCo XML line entries of `CaptureButton.kt` intersected with the added/modified lines of the task diff (7, 17, 22, 23, 50, 53-58, 158-163); executable among them: 54, 57, 58, 158-162. Line 58 is partially covered (8 of 18 instructions): the delegated property's getter is never called, only its setter. Changed-branch coverage: the changed lines contain no branches.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-capture-icon; base 8992d81504af0793e911dae758b85d871691ae0c (from the parent); HEAD e26e6aee58cc083596570b5e1461775bae4c9ff0; task commit e26e6aee5 (`git log` and `git diff --stat` over the range, cross-checked with the parent's description of 82fce4464)
- Source/test snapshot identifier (including uncommitted inputs): `CaptureButton.kt` sha256 7405a2d915d218ce16b1d88ca7b0f0d2a60eed3fc76ef5e4b3fda22b9a55295b (committed, unchanged); `CaptureButtonTest.kt` sha256 b2db8070728ee924b668de539e4f4715cbd1ea04695dd429fe3a22e8330e5d30 (uncommitted, with this run's additions)
- Exact included files; renamed/deleted/excluded files and reasons: included `android/app/src/main/java/ch/sonensei/cockpit/capture/entry/CaptureButton.kt`; excluded `CaptureButtonTest.kt` (test) and `tasks/and-capture-icon.md` (task metadata); no renames or deletions
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`; `./gradlew ktlintCheck testDebugUnitTest --tests '*CaptureButton*' createDebugUnitTestCoverageReport` in `android/`; selection `*CaptureButton*` (CaptureButtonTest, CaptureButtonFlowTest)
- Run start/completion time and exit status: 2026-11-29 13:50:54 to 13:51:18 +01:00, exit 0
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`, sha256 0c9a8644a26f2cc256c0c89ac883e0eca6382a9ef5ea7aa45b88e9ef7851f00e, JaCoCo session `dell26-8af40e7f`
- Evidence outputs are fresh and inputs stayed unchanged: report and test-result files written 13:51:15-13:51:18 by this run; source hashes taken after the run match the files tested
- Final run after latest test additions and production fixes: yes (no production fixes made; run includes both new tests)

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/capture/entry/CaptureButton.kt` | 622/643 instructions (96.7%) | 14/17 (82.4%) | 26/28 methods (92.9%) | 64/65 (98.5%) |

No aggregate beyond the single file; no unmeasured or missing files.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `CaptureButton.kt:58` (10 instructions) | Getter of the private `captureIcon` semantics delegate; tests read the value through `CaptureIconKey`, never through the getter | Non-material: generated accessor, unreachable by design |
| `CaptureButton.kt:72` (1 branch) | Rethrow of `CancellationException` in the view model's `catch` (pre-existing, not changed by this task) | Not added: outside task scope |
| `CaptureButton.kt:93` (1 branch) | Default `modifier` argument of `CaptureButton` (pre-existing, compiler default-args branch) | Non-material |
| `CaptureButton.kt:132`, `:143` (1 branch, 9 instructions) | Compiler-generated exhaustive `when` fallback over `CaptureButtonPlacement` (pre-existing) | Non-material: unreachable |

## Unable to test

- AC2 has no automated test: the widget, tile and shortcut icons are XML/Glance resources; the check was done by inspecting `ic_capture_inbox.xml` (Material inbox path, no plus) and every reference to it. No follow-up needed unless the owner wants those switched to the move-to-inbox glyph (see the task's recorded assumption).
- Full `testDebugUnitTest`, `lintDebug` and `.taskcheck` were not run here (parallel Gradle with the code-reviewer); the parent must run them.

## Summary

Tests added and all focused validation passed; no production defects found. The full Android suite, lintDebug and .taskcheck remain for the parent worker's final validation.
