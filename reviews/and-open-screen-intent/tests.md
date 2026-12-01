# Test Report

Date: 2026-12-01

Task: and-open-screen-intent - Android: exported intent to open Today/Inbox/Upcoming/Waiting from other apps

Scope: base ad3ef263779ae3857f58ce7f75f64ef1282cebe3 .. HEAD b7e99c1dc87e74b6483968b440377dac2f0c9d96 (branch main). The implementation commit named by the parent, 0212a5a2b38ccd28db33b887bc7908b7948eceb0, was rewritten to b7e99c1dc after a board commit; `git diff 0212a5a2b HEAD` only touches `tasks/and-open-screen-intent.md`, so the code under test is identical. Other commits in the range are TFP board commits (claim/assume/verify).

Requirements:
- tasks/and-open-screen-intent.md acceptance criteria and its three recorded assumptions (extra data or a data URI = invalid, values case-sensitive; screens open above the start screen; only the action+extra form, no deep link)
- docs/ARCHITECTURE.md "Coverage", AGENTS.md
- docs/LAUNCHER.md (the documented contract)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/launcher/LauncherActivityIntentTest.kt` (2 tests added)
- `android/app/src/test/java/ch/sonensei/cockpit/launcher/LauncherPendingShellTest.kt` (new, 1 test)

Existing tests reviewed and kept unchanged: `ScreenOpenRequestsTest` (6), `LauncherShellTest` (3), `LauncherActivityIntentTest` (6 original).

## Tests added or updated

Count: 3

- `LauncherPendingShellTest.a request pending from before the login opens its screen when the shell appears` - closes the gap between the activity tests (request stays pending while the login screen shows) and the shell tests (which composed the shell before offering): here the request is offered first, then the shell is composed, as after a login; the shell opens Calendar once, and Back returns to the start screen.
- `LauncherActivityIntentTest.a reminder notification intent makes a reminder request and no screen request` - the activity's reminder-first precedence (`offerOpenRequest`) keeps the two entry points apart.
- `LauncherActivityIntentTest.a plain launch while the login screen shows keeps the pending request` - a normal launcher-icon launch (onNewIntent with ACTION_MAIN) while logged out does not drop the pending request.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| Exported intent opens a named screen (action + extra `screen`; targets Today, Inbox, Calendar, Waiting) | `ScreenOpenRequestsTest.each public value opens the screen its dashboard card opens`; `LauncherShellTest.each value opens its screen, and back returns to the start screen`; `LauncherActivityIntentTest.the exported intent filter resolves the action to the main activity` | `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' createDebugUnitTestCoverageReport` | Pass |
| Only the four values; missing, unknown, extra data -> start screen, no item opened | `ScreenOpenRequestsTest` (missing/unknown/cased values, non-string extra, extra data and data URI, other action or null intent); `LauncherShellTest.an invalid request leaves the start screen shown`; `LauncherActivityIntentTest.an unknown or extended request opens the app normally and opens no item`; `...a reminder notification intent makes a reminder request and no screen request` | same | Pass |
| Request survives the login screen, opens after login | `LauncherActivityIntentTest.a cold start keeps the request across the login screen`; `...a plain launch while the login screen shows keeps the pending request`; `LauncherPendingShellTest.a request pending from before the login opens its screen when the shell appears` | same | Pass (the activity tests run the real MainActivity logged out; the shell test composes CockpitShellFrame after the request; the real login UI flow itself is not driven end to end) |
| Not replayed on recreate or relaunch from Recents | `LauncherActivityIntentTest.a recreated activity does not open the screen again`; `...a relaunch from Recents does not open the screen again`; `ScreenOpenRequestsTest.an offered request waits until one caller takes it` | same | Pass |
| Running app: onNewIntent goes to the screen, Back returns to start | `LauncherActivityIntentTest.a request while the app runs is handed on through onNewIntent`; `LauncherShellTest.a request while another screen is open replaces it above the start screen`; `LauncherShellTest.each value opens its screen, and back returns to the start screen` | same | Pass |
| Intent carries no data back | none | none | Not testable as a unit: the activity sets no result; verified by reading MainActivity (no setResult) |
| Contract documented in docs/LAUNCHER.md | none | none | Not testable by unit tests (documentation; for the parent/code-reviewer) |
| Unit/Robolectric tests cover the listed cases | all of the above | same | Pass (18 tests in `ch.sonensei.cockpit.launcher`) |
| `ktlintCheck testDebugUnitTest lintDebug` and `scripts/check.sh` pass | none | ktlintCheck ran in the command above | ktlintCheck Pass; full testDebugUnitTest, lintDebug and scripts/check.sh Not run (time budget of this helper run; the parent runs them) |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' createDebugUnitTestCoverageReport`

Result:

Pass - BUILD SUCCESSFUL in 34s. JUnit XML: ScreenOpenRequestsTest 6/6, LauncherShellTest 3/3, LauncherPendingShellTest 1/1, LauncherActivityIntentTest 8/8; 0 failures, 0 errors, 0 skipped.

## Full test execution

Command:

`cd android && ./gradlew testDebugUnitTest` (full Android unit suite)

Result:

Not run - kept within the requested time budget; the parent worker runs the full suite and `.taskcheck` as part of criterion 6.

## .taskcheck

Result:

Not run (`sh scripts/check.sh` is left to the parent worker, see above).

## Bugs found

None.

## Coverage

Status: verified (whole-file, launcher test selection only)

Metric: whole-file coverage of task-changed production files, from the launcher tests only (not the full suite), so the pre-existing parts of MainActivity.kt and CockpitShell.kt show lower numbers than a full-suite run would.
Changed-line coverage: measured by intersecting JaCoCo XML line-element counters of the files below with the added/modified lines of `git diff -U0 ad3ef2637..HEAD`: 34/34 executable changed lines covered (ScreenOpenRequests.kt 18/18, MainActivity.kt lines 30, 44, 45, 48, 49 all covered, CockpitShell.kt lines 118, 120, 121, 122, 325, 326, 328, 329, 330, 331, 333 all covered). Changed-branch coverage is not claimed beyond the per-line notes in the gap table.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-open-screen-intent; base ad3ef263779ae3857f58ce7f75f64ef1282cebe3 (from the parent); HEAD b7e99c1dc87e74b6483968b440377dac2f0c9d96; scope from the parent's file list, confirmed by `git diff --stat ad3ef2637..HEAD`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD b7e99c1dc plus uncommitted tests, sha256 LauncherActivityIntentTest.kt 26e1ffe8882ffa0565974f30d225620cfd7c9e5e88df577c151b5259f2626755, LauncherPendingShellTest.kt ff4069a65753263534e0c49cd9f7f325370faaa7fc3c5720d51fd48059324323, LauncherShellTest.kt 5ce7e7f99c89a8df5620d7fe7fe809a42a34b70fd2655113128e9390c91273e2, ScreenOpenRequestsTest.kt 948c94ea605cdb0b891f37b1ab83be0d2cd1b372777148387923373af827c567. No production file was uncommitted.
- Exact included files; renamed/deleted/excluded files and reasons: included `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt`, `android/app/src/main/java/ch/sonensei/cockpit/MainActivity.kt`, `android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt`. Excluded: `android/app/src/main/AndroidManifest.xml` (not instrumentable; the intent filter is checked by the resolve test), `docs/LAUNCHER.md` (documentation), `tasks/` (board). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage` (AGP 9.4.1), `./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' createDebugUnitTestCoverageReport`, working directory `android/`, selection `ch.sonensei.cockpit.launcher.*`.
- Run start/completion time and exit status: 2026-12-01T16:36:09+01:00 to 16:36:44+01:00, exit 0 (BUILD SUCCESSFUL).
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml` (mtime 2026-12-01 16:36:43, sha256 9a91f2cacde8ddc27bea62f03f67c38195eb0022d85c312009c222e019c19051), `index.html` alongside.
- Evidence outputs are fresh and inputs stayed unchanged: the report was regenerated by this run (mtime inside the run window, test classes recompiled for the new tests); test file hashes taken after the run match the files written before it; no production change.
- Final run after latest test additions and production fixes: yes (no production fixes were made).

Values below use covered/total (percentage).

| Changed file | Statements (JaCoCo instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt` | 177/195 (90.8%) | 14/16 (87.5%) | 10/10 (100%) | 18/18 (100%) |
| `android/app/src/main/java/ch/sonensei/cockpit/MainActivity.kt` | 100/136 (73.5%) | 9/10 (90.0%) | 10/13 (76.9%) | 18/18 (100%) |
| `android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt` | 1113/2389 (46.6%) | 49/156 (31.4%) | 33/61 (54.1%) | 120/198 (60.6%) |
| Aggregate (summed counters, 3 files; Manifest and docs excluded as above) | 1390/2720 (51.1%) | 72/182 (39.6%) | 53/84 (63.1%) | 156/234 (66.7%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `ScreenOpenRequests.kt:46,48` (runCatching failure paths around `intent.extras` and `getString`) | Defensive handling of a malformed parcel from a foreign app (BadParcelableException) | Left uncovered: a foreign unparcelable extra cannot be built in a Robolectric unit test without app-external classes; the non-string extra case is covered |
| `CockpitShell.kt:121` (1 of 4 branches: `take` returning false) | Another collector took the request first | Left uncovered: needs two shells collecting at once; `take` single-consumer semantics are covered in `ScreenOpenRequestsTest` |
| `MainActivity.kt:21,23,37` | Pre-existing Hilt injection and onResume settings refresh when logged in | Outside this task's changed behavior |
| `CockpitShell.kt` remaining lines (85-383 range) | Pre-existing shell behavior (bottom bar, FAB, task routes, reminder effect) exercised by other suites not in this selection | Outside this task; not measured with the full suite here |

## Unable to test

- The real login UI followed by the shell opening the screen, end to end in MainActivity: the existing harness has no stored-token or login fake for MainActivity in unit tests; covered in two halves (logged-out MainActivity keeps the request; a shell composed afterwards takes and opens it). No follow-up needed unless the parent wants an instrumented test.
- Another app actually sending the intent across processes and "carries no data back": not reproducible in Robolectric; the exported filter is checked via PackageManager resolution.
- docs/LAUNCHER.md content: documentation, left to the code-reviewer.

## Summary

Tests added and all validation passed (focused launcher suite and ktlintCheck); the full Android unit suite, lintDebug and scripts/check.sh were not run by this helper and remain for the parent worker. No production defects found.

## Delta pass at revision b031e042f (fix of CR-1 and CR-2)

Date: 2026-12-01

Scope: delta dc51d857f..b031e042f6c9bde49a02c94ab7785fcaf09e2fda (see `reviews/and-open-screen-intent/fixes.md`). Production changes: `ScreenOpenRequests.kt` (`extras.keySet()` moved inside `runCatching`, CR-2) and `CockpitShell.kt` `openAboveStart` (always `navigate(route)` with `popUpTo(start) { saveState = true }` and `launchSingleTop`, no longer `navigateToTopLevel` for bottom-bar targets, CR-1). Test change by the fixer: 2 tests added to `LauncherShellTest` (`upcoming does not restore a screen saved on top of the Calendar tab`, `upcoming while a screen is open on top of Calendar shows Calendar itself`). MainActivity.kt is unchanged in the delta. Measured at HEAD 981b7b3d89976a76cb7f5ab858cc47ece49b98b8, whose only difference from b031e042f is `reviews/and-open-screen-intent/review.md`, so the code under test is b031e042f. Working tree clean (no uncommitted inputs).

Tests added or updated in this pass: 0. The fixer's two regression tests cover CR-1 (both the saved-stack restore case and the "screen open on top of Calendar" case, asserting route, displayed Calendar screen, selected Calendar tab, and Back to the start screen with nothing below). No real gap remains that a unit test can close (see the gap table below), so no test was added and the review stays current.

Requirement coverage for the delta:

| Requirement | Tests | Command | Result |
|---|---|---|---|
| CR-1: a launcher request opens the screen itself above the start screen, never a restored tab stack; Back returns to start | `LauncherShellTest.upcoming does not restore a screen saved on top of the Calendar tab`; `LauncherShellTest.upcoming while a screen is open on top of Calendar shows Calendar itself`; `LauncherShellTest.each value opens its screen, and back returns to the start screen`; `LauncherShellTest.a request while another screen is open replaces it above the start screen` | `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' --tests 'ch.sonensei.cockpit.ui.*' createDebugUnitTestCoverageReport` | Pass |
| CR-2: an unreadable bundle (keySet throws) is treated as invalid, not a crash | none (see gap table) | same | Not testable in Robolectric: needs a foreign unparcelable class; the guarded line itself executes on every valid and invalid request |
| No regression in the shell's own navigation (bottom bar, tab restore for normal tab clicks) | all `ch.sonensei.cockpit.ui.*` suites (CockpitShellNavigationTest 13, CockpitShellTest 8, CockpitShellSelectionTest 21, CockpitShellSelectionRestoreTest 3, MainActivityLaunchTest 2, and the rest below) | same | Pass |
| Earlier launcher criteria still hold | `ScreenOpenRequestsTest` 6, `LauncherActivityIntentTest` 8, `LauncherPendingShellTest` 1, `LauncherShellTest` 5 | same | Pass |

Focused test execution (delta):

Command: `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' --tests 'ch.sonensei.cockpit.ui.*' createDebugUnitTestCoverageReport`

Result: Pass - BUILD SUCCESSFUL in 33s, 123 tests, 0 failures, 0 errors, 0 skipped (JUnit XML: LauncherActivityIntentTest 8, LauncherPendingShellTest 1, LauncherShellTest 5, ScreenOpenRequestsTest 6, CockpitShellNavigationTest 13, CockpitShellSearchTest 7, CockpitShellSelectionRestoreTest 3, CockpitShellSelectionTest 21, CockpitShellTest 8, FabClearanceTest 8, LauncherIconTest 4, MailBackToOriginInAppTest 6, MailOriginShellTest 1, MainActivityLaunchTest 2, PlaceholderScreenTest 2, CockpitDestinationTest 12, CockpitSettingsThemeTest 7, CockpitThemeTest 9; all XML timestamps 2026-12-01T15:42:08Z to 15:42:31Z, this run).

Full test execution and .taskcheck: Not run by this helper (time budget; the parent runs the full Android unit suite, lintDebug and `sh scripts/check.sh`).

Bugs found in the delta: none.

### Coverage at b031e042f

Status: verified (whole-file, selection `ch.sonensei.cockpit.launcher.*` plus `ch.sonensei.cockpit.ui.*`; wider than the first pass, which used launcher tests only, so the whole-file numbers for MainActivity.kt and CockpitShell.kt are not comparable with the first table).

Metric: whole-file coverage of task-changed production files. Changed-line coverage: JaCoCo XML line-element counters (`ci` > 0) intersected with added/modified lines of `git diff -U0`, for both the delta and the whole task.

Evidence:
- Task id, immutable base, measured HEAD: and-open-screen-intent; base ad3ef263779ae3857f58ce7f75f64ef1282cebe3; delta start dc51d857f; code revision b031e042f6c9bde49a02c94ab7785fcaf09e2fda; HEAD 981b7b3d8 (review report only on top).
- Source/test snapshot: clean working tree at HEAD 981b7b3d8 before and after the run (`git status --porcelain` empty).
- Included files: `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt`, `android/app/src/main/java/ch/sonensei/cockpit/MainActivity.kt`, `android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt`. Excluded as before: `AndroidManifest.xml` (not instrumentable), `docs/LAUNCHER.md`, `tasks/`, `reviews/`.
- Provider, command, working directory: JaCoCo via AGP `enableUnitTestCoverage`; command above; working directory `android/`.
- Run time and exit status: tests 2026-12-01T15:42:08Z to 15:42:31Z, report written 2026-12-01T16:42:39+01:00; exit 0 (BUILD SUCCESSFUL).
- Report: `android/app/build/reports/coverage/test/debug/report.xml`, sha256 d6d3f8967bdab078bd0d84ea61d23fc2bd99f0ef3c6fcec14342f5ebb63b9a2f (regenerated by this run; mtime inside the run window).
- Final run after latest test additions and production fixes: yes (no change after b031e042f besides review.md).

| Changed file | Statements (JaCoCo instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt` | 199/229 (86.9%) | 16/20 (80.0%) | 10/10 (100%) | 19/19 (100%) |
| `android/app/src/main/java/ch/sonensei/cockpit/MainActivity.kt` | 128/136 (94.1%) | 10/10 (100%) | 11/13 (84.6%) | 18/18 (100%) |
| `android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt` | 2165/2381 (90.9%) | 119/154 (77.3%) | 51/61 (83.6%) | 186/196 (94.9%) |
| Aggregate (summed counters, 3 files; Manifest and docs excluded as above) | 2492/2746 (90.8%) | 145/184 (78.8%) | 72/84 (85.7%) | 223/233 (95.7%) |

Changed-line coverage:
- Delta dc51d857f..b031e042f: 5/5 executable changed lines covered (ScreenOpenRequests.kt 2/2, lines 48-49; CockpitShell.kt 3/3 in `openAboveStart`; MainActivity.kt has no delta lines).
- Whole task ad3ef2637..b031e042f: 32/32 executable changed lines covered (ScreenOpenRequests.kt 19/19, MainActivity.kt 4/4, CockpitShell.kt 9/9). The first pass counted 34 lines; the CR-1 fix removed the `navigateToTopLevel` branch, so fewer executable lines changed.
- Changed lines with missed branches: ScreenOpenRequests.kt:46 (1 of 4), :48 (2 of 4), :50 (1 of 2); CockpitShell.kt:121 (1 of 4). Explained below.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `ScreenOpenRequests.kt:48` (CR-2: `runCatching { extras.keySet() }` failure path, `?: return null`) | A foreign app sends an extra with an unknown Parcelable; keySet unparcels and throws on API 29-32 | Left uncovered: building such a bundle needs a class unknown to the app process, which Robolectric's in-process Bundle cannot reproduce; the line runs on every request, and the null-return contract is the same one covered for missing extras. Same class of gap as lines 46 and 50 in the first pass |
| `ScreenOpenRequests.kt:46,50` (runCatching failure paths around `intent.extras` and `getString`) | Malformed parcel from a foreign app | Unchanged from the first pass, same reason |
| `CockpitShell.kt:121` (1 of 4 branches: `take` returning false) | Another collector took the request first | Unchanged from the first pass: needs two shells collecting at once; single-consumer `take` is covered in `ScreenOpenRequestsTest` |
| `CockpitShell.kt` other uncovered lines and `MainActivity.kt` 2 methods | Pre-existing shell and Hilt code outside this task | Outside the task's changed behavior |

Delta summary: Tests and task-scoped coverage are sufficient; no production defects found. CR-1 is covered by the fixer's two regression tests, all launcher and shell suites pass at b031e042f, and every executable changed line is covered; the only uncovered changed branches are defensive parcel-failure paths that cannot be reproduced in unit tests.
