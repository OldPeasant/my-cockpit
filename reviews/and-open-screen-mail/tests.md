# Test Report

Date: 2026-12-02

Task: and-open-screen-mail - Android: launcher intent can open Mail (screen=mail)

Scope: base 3d065cfd884230a2ffd745195df72a6d7d4f145e .. task commit c2930f908 (given by the parent). During this run
the task commit was rebased onto two board-only commits (`tasks/` heartbeat and verify); HEAD is now
787f8b64ff10b8ad9f1c114427736f1caf59a4ba. `git diff c2930f908 787f8b64f -- android docs` is empty, so the tested code
is identical. Task-owned production change: `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt`
(new `LauncherScreen.MAIL("mail", CockpitDestination.Mail)`). `docs/LAUNCHER.md` changed too (documentation, not
tested here).

Requirements:
- `tasks/and-open-screen-mail.md` acceptance criteria 1 and 3 (criterion 2 is documentation only)
- `docs/ARCHITECTURE.md` "Coverage"; `AGENTS.md`

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/launcher/ScreenOpenRequestsTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/launcher/LauncherActivityIntentTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/launcher/LauncherShellTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/launcher/LauncherPendingShellTest.kt`

## Tests added or updated

Count: 12 added (plus the two map entries for `mail` the implementation commit already added; one KDoc word
"four" -> "five" in `ScreenOpenRequestsTest`)

- ScreenOpenRequestsTest: `mail is matched exactly, like the other values` ("Mail", "MAIL", " mail", "mail ", "mails",
  "unreadMail" rejected), `a mail request with extra data is no request` (extra extra, data URI, other action),
  `an offered mail request is taken once, and a later value replaces it`
- LauncherActivityIntentTest (real `MainActivity`, Robolectric): `a cold start with mail keeps the mail request across
  the login screen`, `a mail request while the app runs is handed on through onNewIntent`, `a mail request replaces an
  earlier pending inbox request`, `mail is neither reopened on recreate nor from Recents`, `a differently cased or
  extended mail request opens the app normally`
- LauncherShellTest: `mail while the Inbox is open replaces it above the start screen`, `mail while Mail is already
  shown keeps a single Mail entry`, `a differently cased mail request leaves the start screen shown`
- LauncherPendingShellTest: `a mail request pending from before the login opens Mail when the shell appears`

## Requirement coverage

Command for all rows: `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' createDebugUnitTestCoverageReport`

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: `screen=mail` parses to `CockpitDestination.Mail` | `each public value opens the screen its dashboard card opens`, `mail is matched exactly, like the other values` | above | Pass |
| AC1: opens Mail in the shell, Back returns to the Dashboard | `each value opens its screen, and back returns to the start screen`, `mail while the Inbox is open replaces it above the start screen`, `mail while Mail is already shown keeps a single Mail entry` | above | Pass |
| AC1: login first (request survives the login screen, opened once after it) | `a cold start with mail keeps the mail request across the login screen`, `a mail request pending from before the login opens Mail when the shell appears` | above | Pass |
| AC1: reuse of the running activity (onNewIntent) | `a mail request while the app runs is handed on through onNewIntent`, `a mail request replaces an earlier pending inbox request` | above | Pass |
| AC1: no reopen on recreate / Recents | `mail is neither reopened on recreate nor from Recents` | above | Pass |
| AC1: strict validation unchanged (casing, extra extras, data URI, other action) | `a mail request with extra data is no request`, `a differently cased or extended mail request opens the app normally`, `a differently cased mail request leaves the start screen shown`, existing validation tests | above | Pass |
| AC1: the four existing values unchanged | existing tests in all four classes (unchanged, still passing) | above | Pass |
| AC2: `docs/LAUNCHER.md` content | none | - | Not testable (documentation; for the reviewer) |
| AC3: `ktlintCheck` | ktlint over the test source set | above | Pass |
| AC3: full `testDebugUnitTest lintDebug` and `sh scripts/check.sh` | - | - | Not run: the parent asked for focused tests only; the parent runs these |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' createDebugUnitTestCoverageReport`

Result:

Pass (BUILD SUCCESSFUL in 34s). LauncherActivityIntentTest 13, LauncherShellTest 8, LauncherPendingShellTest 2,
ScreenOpenRequestsTest 9 tests; 0 failures, 0 errors, 0 skipped (32 total).

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`

Result:

Not run (the parent asked for focused tests only and runs the full suites itself; no parallel Gradle runs).

## .taskcheck

Result:

Not run (left to the parent, per its instructions).

## Bugs found

None.

## Coverage

Status: verified (focused selection: launcher package tests only).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: 1/1 executable changed line covered (line 23, `MAIL("mail", CockpitDestination.Mail)`, 20
instructions covered, 0 missed). The other changed lines (11, 21, 22) are comment/blank lines and not executable.
Method: intersected the JaCoCo XML line entries for `ScreenOpenRequests.kt` with the added lines of
`git diff 3d065cfd8..c2930f908`.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-open-screen-mail; base
  3d065cfd884230a2ffd745195df72a6d7d4f145e; task commit c2930f908 from the parent, rebased to
  787f8b64ff10b8ad9f1c114427736f1caf59a4ba with an identical code diff; scope from
  `git diff --name-only 3d065cfd8..HEAD -- android/app/src/main web/src server/src/main`.
- Source/test snapshot identifier (including uncommitted inputs): sha256 ScreenOpenRequests.kt 13e731e7bab6...;
  ScreenOpenRequestsTest.kt 6dae0b07e10c...; LauncherActivityIntentTest.kt e414620682da...; LauncherShellTest.kt
  06d8b54c926c...; LauncherPendingShellTest.kt 0fc4662877d4... (test files uncommitted).
- Exact included files; renamed/deleted/excluded files and reasons: included
  `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt`; excluded `docs/LAUNCHER.md`
  (documentation); no renamed or deleted files.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`
  (`createDebugUnitTestCoverageReport`); command above; working directory `android/`; selection
  `--tests 'ch.sonensei.cockpit.launcher.*'`.
- Run start/completion time and exit status: 2026-12-02 about 07:49:54 to 07:50:28 +0100 (report written
  07:50:28); exit 0.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`
  sha256 96b2726a1a471907028749674ae267f6d8ed342144723de217e395a5e015a498.
- Evidence outputs are fresh and inputs stayed unchanged: yes; the test sources were recompiled and the tests reran in
  this invocation, the report timestamp matches the run, and the production code did not change (the rebase touched
  only `tasks/`).
- Final run after latest test additions and production fixes: yes (no production fixes were made).

Values below use covered/total (percentage); JaCoCo has no statement counter, so instructions are shown in that column.

| Changed file | Statements (instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt` | 207/237 (87.3%) | 16/20 (80.0%) | 10/10 (100%) | 20/20 (100%) |

No aggregate beyond this single file; no files missing or unmeasured.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `ScreenOpenRequests.kt:49` (1 branch, 9 instr.) | `intent.extras` throwing / null fallback | Pre-existing defensive code, not changed by this task; justified gap |
| `ScreenOpenRequests.kt:51` (2 branches, 12 instr.) | `keySet()` throwing for an unknown Parcelable on API 29-32 | Pre-existing, needs a bad-Parcelable bundle; not changed by this task; justified gap |
| `ScreenOpenRequests.kt:53` (1 branch, 9 instr.) | `getString` throwing | Pre-existing defensive code; not changed by this task; justified gap |

## Unable to test

- `docs/LAUNCHER.md` content (AC2): documentation, checked by the reviewer, not by tests.
- The launcher-side rule (0 Inbox tasks and unread mail -> `mail`) lives in the owner's launcher app, not in this
  repository; the task says the cockpit app does not load counts for it. Nothing to test here.
- Full Android suite, `lintDebug` and `sh scripts/check.sh` (AC3): not run by this helper on purpose; the parent runs them.

## Summary

Tests added and all validation passed (focused launcher tests, ktlint and task-scoped coverage); no production
defects found.
