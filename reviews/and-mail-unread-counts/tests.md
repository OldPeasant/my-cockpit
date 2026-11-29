# Test Report

Date: 2026-11-29

Task: and-mail-unread-counts - Android mail: unread counts in the mailbox picker

Scope: base 875790a457ca27a9a34b7ef0601a11582d46298d .. implementation bc5fe84ed (branch main, HEAD bc5fe84ed, working tree clean apart from the three new untracked test files below). Production files: android/app/src/main/java/ch/sonensei/cockpit/mail/list/{MailApi.kt, MailModels.kt, MailListViewModel.kt, MailScreen.kt}, android/app/src/main/res/values{,-de}/strings_mail.xml.

Requirements:
- tasks/and-mail-unread-counts.md acceptance criteria
- AGENTS.md project notes, docs/ARCHITECTURE.md "Coverage"
- parent worker instructions (test list, constraints)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailUnreadModelsTest.kt` (new, plain JUnit)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailboxPickerUnreadTest.kt` (new, Robolectric + Compose)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailUnreadReloadTest.kt` (new, view model, coroutine test dispatcher + MockK)

## Tests added or updated

Count: 27 (10 + 7 + 10), all new; no existing test changed.

## Requirement coverage

Command for all rows: `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*'` (2026-11-29, 411 tests, 1 failed).

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 DTO/model read `unreadCount`, 0 when absent | MailUnreadModelsTest: `a folder answer with unreadCount carries it into the folder`, `a folder answer of an older server without unreadCount reads as 0`, `a folder list answer reads every folder's count`, `the generated folder answer carries its unread count` | as above | Pass |
| AC2 badge rules: hidden at 0 / negative, "999+" above 999, none for Sent/Drafts/Trash | MailUnreadModelsTest: `Sent, Drafts and Trash show no badge...`, `a negative count shows no badge`, `the badge text is hidden at 0, the count up to 999, then 999+`; MailboxPickerUnreadTest: `folders with unread mail show a described badge and a bold name, Sent, Drafts, Trash and empty ones none`, `without any unread mail no badge is shown anywhere` | as above | Pass |
| AC2 bold name with unread mail | MailboxPickerUnreadTest: `folders with unread mail show ...` (Bold for Projects, Normal for Quiet/Sent), `each account label shows ...` (All inboxes bold) | as above | Pass |
| AC2 account label = its Inbox count, "All inboxes" = sum | MailUnreadModelsTest: `an account shows its Inbox count only, 0 without an Inbox`, `All inboxes sums every account's Inbox count`; MailboxPickerUnreadTest: `each account label shows its Inbox count and All inboxes the sum` | as above | Pass |
| AC3 top-bar button shows count of the shown mailbox | MailUnreadModelsTest: `the shown count is the folder's badge, or the All inboxes sum`; MailboxPickerUnreadTest: `the top-bar button shows the All inboxes sum`, `the top-bar button shows no badge in Sent or without unread mail`, `the badges follow new counts while shown` | as above | Pass |
| AC3/AC5 top-bar button content description names the count once | MailboxPickerUnreadTest: `the top-bar button shows the count of the shown folder` | as above | Fail (TW-1) |
| AC4 reload after read/unread, archive, delete, move, spam, undo; not after a refused action | MailUnreadReloadTest: `a swipe action the server did reloads the folders and shows the new count`, `marking the selection read reloads the folders`, `moving, deleting and spam each reload the folders`, `an action the server refused does not reload the folders`, `undoing a mark read reloads the folders again`, `a failed folder reload keeps the counts shown` | as above | Pass |
| AC4 reload after the read view marked / opened / removed a mail | MailUnreadReloadTest: `the read view opening, marking or removing a mail reloads the folders each time`, `a removing action reported by the read view as marked does not reload` | as above | Pass |
| AC4 reload on mail change events, burst gives one reload | MailUnreadReloadTest: `a mail change event reloads the folders and shows the new count`, `a burst of mail change events reloads the folders once` | as above | Pass |
| AC5 badge content descriptions ("Inbox, 3 unread") | MailboxPickerUnreadTest: badge `assertContentDescriptionEquals` on folder, account, unified and shown badges | as above | Pass |
| AC5 readable in light and dark theme | none | - | Not testable here: visual contrast; the badge uses the theme's primaryContainer / onPrimaryContainer pair (code inspection only) |
| AC6 `ktlintCheck testDebugUnitTest lintDebug` passes | ktlintCheck ran (Pass); full testDebugUnitTest and lintDebug | - | Not run (time budget; parent runs `.taskcheck`); mail.list suite fails on TW-1 |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*' createDebugUnitTestCoverageReport`

Result:

Fail - ktlintCheck passed; 411 tests, 410 passed, 1 failed (`MailboxPickerUnreadTest > the top-bar button shows the count of the shown folder`, TW-1). The 26 other new tests pass.

## Full test execution

Command:

`cd android && ./gradlew testDebugUnitTest` (whole Android suite)

Result:

Not run (12-minute budget; the focused suite already fails on TW-1).

## .taskcheck

Result:

Not run (parent worker runs `sh scripts/check.sh`).

## Bugs found

### Top-bar mailbox button announces the unread count twice

Finding ID:

`TW-1`

Test:

`MailboxPickerUnreadTest > the top-bar button shows the count of the shown folder`

Production source:

`android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailScreen.kt:915` (TextButton semantics) and `:924` (UnreadBadge inside the same merged button)

Requirement:

AC3 / AC5: the picker button shows the shown mailbox's unread count; badges have content descriptions such as "Inbox, 3 unread".

Expected behavior:

TalkBack reads the button once with the count, e.g. content description `[Choose mailbox: Inbox, 3 unread]`.

Actual behavior:

The TextButton merges its descendants, so the badge's own content description is merged in after the button's explicit one: `ContentDescription = '[Choose mailbox: Inbox, 3 unread, Inbox, 3 unread]'`. The count is announced twice. (Fix idea for the fixer: drop the description from the badge inside the button, e.g. pass no description / clear its semantics there, or keep the button description as only "Choose mailbox: Inbox" and let the badge add its part; keep the `UNREAD_SHOWN` test tag reachable.)

Severity:

Low (accessibility, duplicated announcement; no data or functional impact)

Fix required:

`Yes — production code must be fixed by the parent worker / fixer.`

## Coverage

Status: partial - fresh JaCoCo run on a passing test selection that excludes the `MailboxPicker*` classes (including the new MailboxPickerUnreadTest, which fails on TW-1, so a run including it does not produce a report). The picker badge code is therefore under-reported below; numbers are diagnostic, describe the pre-fix revision bc5fe84ed, and must be re-measured after TW-1 is fixed.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured by intersecting JaCoCo `line` entries with added lines of `git diff -U0 875790a45 bc5fe84ed -- android/app/src/main/java` (executable lines only): MailApi.kt 1/1, MailModels.kt 12/12, MailListViewModel.kt 8/8, MailScreen.kt 48/60; total 69/81 (85.2%). Changed-branch coverage not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-mail-unread-counts; base 875790a457ca27a9a34b7ef0601a11582d46298d; HEAD bc5fe84ed (single task commit, supplied by the parent and matching the task's `touches`).
- Source/test snapshot identifier (including uncommitted inputs): production = bc5fe84ed (no uncommitted production changes); new untracked tests sha256: MailUnreadModelsTest.kt 2d9bdcd6cb17c7cf..., MailboxPickerUnreadTest.kt b04d3e15276d7b98..., MailUnreadReloadTest.kt 214a2a0b3bb88e8b...
- Exact included files; renamed/deleted/excluded files and reasons: included MailApi.kt, MailModels.kt, MailListViewModel.kt, MailScreen.kt; excluded strings_mail.xml (en, de) - resources, not instrumented. No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`; working directory `android/`; `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.MailUnread*' --tests '...MailModels*' --tests '...MailList*' --tests '...MailActions*' --tests '...MailFolderManage*' --tests '...MailRepository*' --tests '...MailSearch*' createDebugUnitTestCoverageReport`.
- Run start/completion time and exit status: 2026-11-29T10:38:27Z to 10:38:52Z, BUILD SUCCESSFUL (exit 0).
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`, sha256 a344a27c9b34f73599a1a7e509ac6cd06052b1e98e3f0f853b916d26a7c3ecac, mtime 2026-11-29T10:38:52Z (an earlier report from 10:22Z was stale and not used).
- Evidence outputs are fresh and inputs stayed unchanged: yes, report written at the end of this run; no source or test edits during it.
- Final run after latest test additions and production fixes: no - TW-1 is unfixed; re-run after the fix with the full `ch.sonensei.cockpit.mail.list.*` selection.

Values below use covered/total (percentage); JaCoCo instruction counters stand in for statements.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `MailApi.kt` | 540/1336 (40.4%) | N/A | 59/142 (41.5%) | 68/158 (43.0%) |
| `MailModels.kt` | 1087/1149 (94.6%) | 105/110 (95.5%) | 68/75 (90.7%) | 125/135 (92.6%) |
| `MailListViewModel.kt` | 4845/5487 (88.3%) | 402/472 (85.2%) | 122/133 (91.7%) | 446/511 (87.3%) |
| `MailScreen.kt` | 8872/9842 (90.1%) | 289/392 (73.7%) | 181/232 (78.0%) | 718/804 (89.3%) |
| Aggregate (summed counters, 4 files, resources excluded) | 15344/17814 (86.1%) | 796/974 (81.7%) | 430/582 (73.9%) | 1357/1608 (84.4%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `MailScreen.kt:1215-1227` (UnreadBadge body), partial branches at 1181, 1194, 1213, 1214, 1223 | badge rendering, descriptions, bold name | Covered by MailboxPickerUnreadTest, which this coverage selection had to exclude (TW-1 failure blocks the report); 6 of its 7 tests pass in the focused run |
| `MailApi.kt` (whole file 43%) | other endpoints' DTOs/Retrofit glue outside this task; the task's line (`unreadCount` default) is covered | Not material for this task |

## Unable to test

- Light/dark contrast of the badge (AC5): visual; only code inspection (theme container colour pair). No follow-up unless a screenshot test setup exists.
- Full Android unit suite and lintDebug (AC6): not run in the time budget; the parent must run them (`.taskcheck` and `lintDebug`) after TW-1 is fixed.

## Summary

Tests added; production defects were discovered and must be passed to the `fixer` before task completion (TW-1, low severity: the top-bar mailbox button's content description repeats the unread count).
