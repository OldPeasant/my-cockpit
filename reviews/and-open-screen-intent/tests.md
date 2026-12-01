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
Changed-line coverage: measured by intersecting JaCoCo XML `<line>` counters of the files below with the added/modified lines of `git diff -U0 ad3ef2637..HEAD`: 34/34 executable changed lines covered (ScreenOpenRequests.kt 18/18, MainActivity.kt lines 30, 44, 45, 48, 49 all covered, CockpitShell.kt lines 118, 120, 121, 122, 325, 326, 328, 329, 330, 331, 333 all covered). Changed-branch coverage is not claimed beyond the per-line notes in the gap table.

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
