# Test Report

Date: 2026-11-29

Task: and-mail-folder-nav - Android mail: collapsible accounts in the mailbox picker

Scope: `git diff 818b8b994c15a15b0c7f9289cce923e26c99ced8..8f9e755c2b9d799313983a8d8db2c481af3a0554` (one task commit, supplied by the parent worker; branch `main`, HEAD 8f9e755c2b9d799313983a8d8db2c481af3a0554, no uncommitted production changes).

Requirements:
- `tasks/and-mail-folder-nav.md` acceptance criteria and the two recorded assumptions (last opened account semantics; header semantics Role.Button + heading + stateDescription Expanded/Collapsed)
- `docs/ARCHITECTURE.md` "Coverage", `AGENTS.md` project notes

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailboxPickerAccountActionsTest.kt` (new, untracked)

Reviewed without changes (already part of the task commit): `MailboxPickerAccountsTest.kt` (7 tests), adapted `MailFolderManageGermanTest.kt` (asserts the German states "Eingeklappt"/"Ausgeklappt"), `MailFolderManageScreenTest.kt`, `MailFolderManageScreenEdgeCasesTest.kt`, `MailListScreenStatesTest.kt`, `MailListScreenTest.kt`.

## Tests added or updated

Count: 6 (all in `MailboxPickerAccountActionsTest`)

- `the new folder button of a collapsed account creates a top-level folder there and closes the picker`
- `the new folder button of the open account is a separate button from its header`
- `folders of a collapsed account offer no overflow actions, those of the open account still work` (new subfolder, rename, delete)
- `with the shown folder's account open, its folder actions are reachable without tapping the header`
- `a collapsed last opened account is open again the next time with All inboxes shown` (assumption 1)
- `the last opened account survives a saved state restore` (rememberSaveable, StateRestorationTester)

## Requirement coverage

Command for every row: `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*' createDebugUnitTestCoverageReport ktlintCheck` (Robolectric Compose tests).

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: account is a header row (label, chevron, new-folder button), reads as a section header; folders only while open; at most one open | `MailboxPickerAccountsTest`: first-time none open, open-closes-others, header semantics (heading); `MailboxPickerAccountActionsTest`: new folder button of collapsed and open account | see above | Pass |
| AC2: tapping a closed account opens it in place, closes others, dropdown stays open, no navigation; tapping the open one closes it | `MailboxPickerAccountsTest`: `tapping a closed account opens it in place...`, `tapping the open account closes it` | see above | Pass |
| AC2: role/state semantics for TalkBack, touch target at least 48dp | `MailboxPickerAccountsTest`: `the header is a 48dp button with expanded or collapsed state...` (Role.Button, Heading, Expand/Collapse actions, height at least 48dp); `MailFolderManageGermanTest`: German state descriptions | see above | Pass |
| AC3: auto-open on dropdown open (shown folder's account; last opened with All inboxes; none the first time); All inboxes at the top | `MailboxPickerAccountsTest`: 4 auto-open tests; `MailboxPickerAccountActionsTest`: collapsed-last-opened reopens, survives state restore | see above | Pass |
| AC3: choosing a folder, folder overflow actions (new subfolder, rename, delete) and the new-folder button work as before | `MailboxPickerAccountActionsTest` (4 action tests); existing `MailFolderManageScreenTest`, `MailFolderManageScreenEdgeCasesTest`, `MailListScreenTest` (adapted to tap the header first) | see above | Pass |
| AC3: move dialog works as before | Existing move tests in `mail.list` (`MailSelectionScreenTest`, `MailActionsInAppTest`, `MailActionsGermanTest`); the move dialog does not use `MailboxPicker` (only call site MailScreen.kt:488) | see above | Pass |
| AC4: unit/Compose tests for expand/collapse, one-open-at-a-time, auto-open, header does not navigate | as above | see above | Pass |
| AC4: `./gradlew ktlintCheck testDebugUnitTest lintDebug` passes | ktlintCheck ran (pass); testDebugUnitTest only for `mail.list.*` | see above | Not run in full: per parent instruction only the focused package and ktlintCheck were run; full `testDebugUnitTest` and `lintDebug` are left to the parent worker |

## Focused test execution

Command:

`cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*' createDebugUnitTestCoverageReport ktlintCheck --console=plain` (preceded by `./gradlew ktlintFormat`, which changed nothing)

Result:

Pass. BUILD SUCCESSFUL in 40s; JUnit XML: 384 tests, 0 failures, 0 errors, 0 skipped (all in `ch.sonensei.cockpit.mail.list`); `MailboxPickerAccountsTest` 7/7, `MailboxPickerAccountActionsTest` 6/6, `MailFolderManageGermanTest` 5/5.

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`

Result:

Not run (parent instruction: focused tests and ktlintCheck only, no full lintDebug).

## .taskcheck

Result:

Not run (parent worker runs `sh scripts/check.sh`).

## Bugs found

None. No production defect was found by the existing or the new tests.

## Coverage

Status: verified (focused selection `ch.sonensei.cockpit.mail.list.*`)

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured by intersecting JaCoCo `line` entries of `MailScreen.kt` (ci/mi/cb/mb) with the added lines of `git diff -U0 818b8b99..8f9e755c -- .../MailScreen.kt`: 54/54 executable changed lines covered; branches on changed lines 24/28.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-mail-folder-nav; base 818b8b994c15a15b0c7f9289cce923e26c99ced8; HEAD 8f9e755c2b9d799313983a8d8db2c481af3a0554; single task commit 8f9e755c, supplied by the parent worker and checked against the diff and the criteria.
- Source/test snapshot identifier (including uncommitted inputs): HEAD 8f9e755c plus untracked `MailboxPickerAccountActionsTest.kt` sha256 b9a7496ecdb315301a1639cd8c1f4da1a9159aa098a2a0b4f266305748463422; no other modified files (git status before and after the run).
- Exact included files; renamed/deleted/excluded files and reasons: included `android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailScreen.kt`. Excluded `android/app/src/main/res/values/strings_mail_folders.xml` and `values-de/strings_mail_folders.xml` (string resources, not instrumented; exercised by the English and German state description assertions). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage` (Gradle 9.8.1); `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*' createDebugUnitTestCoverageReport ktlintCheck` in `android/`; selection `ch.sonensei.cockpit.mail.list.*`.
- Run start/completion time and exit status: 2026-11-29 about 11:21:20 to 11:22:00 +01:00, exit 0 (BUILD SUCCESSFUL).
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml` sha256 7af3e273af594c9a0862dbcc5d4e7dd265e90ef730359aca78dd5eded3fb63e8; test results `android/app/build/test-results/testDebugUnitTest/` written 11:22:00.
- Evidence outputs are fresh and inputs stayed unchanged: yes; test task executed (not up to date, new test compiled), result files time-stamped at the end of this run, working tree unchanged afterwards.
- Final run after latest test additions and production fixes: yes (no production fixes so far; if the fixer changes MailScreen.kt this is stale).

Values below use covered/total (percentage).

| Changed file | Statements (instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailScreen.kt` | 9719/10069 (96.5%) | 476/600 (79.3%) | 188/227 (82.8%) | 739/750 (98.5%) |

Aggregate equals the single measured file; the two string resource files are excluded as noted above. Whole-file numbers include old code in MailScreen.kt and hits from pre-existing tests in the package.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `MailScreen.kt:896` (4/6 branches) | `onClick` lambda of the picker button; the behavioral branches on lines 897-899 (folder shown or not, fallback to last opened) are fully covered | Remaining 2 branches are Compose compiler generated `changed` checks of the remembered lambda; not behavioral, no test added |
| `MailScreen.kt:977` (2/4 branches) | `semantics` block of `AccountHeader`; both open and closed paths (expand and collapse actions) are covered | Remaining 2 branches are Compose compiler generated recomposition checks; not behavioral, no test added |

## Unable to test

- Real TalkBack announcement of the header ("heading, Expanded/Collapsed, button") and the physical 48dp touch target on a device: verified only through Compose semantics and layout height in Robolectric; a device check would need an emulator. Low risk, optional follow-up.
- Full `testDebugUnitTest` and `lintDebug` (AC4 command): not run here by instruction; the parent worker must run them for AC4 evidence.

## Summary

Tests added and all validation passed (focused `mail.list` package and ktlintCheck). Tests and task-scoped coverage are sufficient; no production defects found.
