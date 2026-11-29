# Test Report

Date: 2026-11-29

Task: and-mail-unread-counts - Android mail: unread counts in the mailbox picker

Scope: base 875790a457ca27a9a34b7ef0601a11582d46298d .. final 2e7412e2901bd62ef2eba2e7a38a4c55bac74c08 (branch main, working tree clean). Task commits: 69108e3bf (implementation; the round-1 report measured it as bc5fe84ed before the rebase), ce4c90736 (test-writer tests), 2e7412e29 (fix of TW-1/CR-1, see reviews/and-mail-unread-counts/fixes.md). Production files: android/app/src/main/java/ch/sonensei/cockpit/mail/list/{MailApi.kt, MailModels.kt, MailListViewModel.kt, MailScreen.kt}, android/app/src/main/res/values{,-de}/strings_mail.xml.

Requirements:
- tasks/and-mail-unread-counts.md acceptance criteria
- AGENTS.md project notes, docs/ARCHITECTURE.md "Coverage"
- parent worker instructions (round 2 on final code; add tests only for a real gap)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailUnreadModelsTest.kt` (round 1, plain JUnit)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailboxPickerUnreadTest.kt` (round 1, Robolectric + Compose; the fix commit 2e7412e29 changed its top-bar assertions)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailUnreadReloadTest.kt` (round 1, view model, coroutine test dispatcher + MockK)

Round 2 added or changed no test file.

## Tests added or updated

Count: 27 in total (10 + 7 + 10), all from round 1; 0 added in round 2.

Round-2 review of the fix: the fixer's `assertShownBadge` checks that the top-bar badge still exists (tag `UNREAD_SHOWN`), carries no content description of its own, and that the merged button reads exactly `Choose mailbox: Inbox, 3 unread` (count once). Before the fix the same button read `Choose mailbox: Inbox, 3 unread, Inbox, 3 unread`, so the test would fail without the fix. It is used in the shown-folder, All-inboxes and live-update tests. No real gap remains, so no new test was added.

## Requirement coverage

Command for all rows: `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport --continue` (2026-11-29, full Android suite, 5883 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESSFUL).

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 DTO/model read `unreadCount`, 0 when absent | MailUnreadModelsTest: `a folder answer with unreadCount carries it into the folder`, `a folder answer of an older server without unreadCount reads as 0`, `a folder list answer reads every folder's count`, `the generated folder answer carries its unread count` | as above | Pass |
| AC2 badge rules: hidden at 0 / negative, "999+" above 999, none for Sent/Drafts/Trash | MailUnreadModelsTest: `Sent, Drafts and Trash show no badge...`, `a negative count shows no badge`, `the badge text is hidden at 0, the count up to 999, then 999+`; MailboxPickerUnreadTest: `folders with unread mail show a described badge and a bold name, Sent, Drafts, Trash and empty ones none`, `without any unread mail no badge is shown anywhere` | as above | Pass |
| AC2 bold name with unread mail | MailboxPickerUnreadTest: `folders with unread mail show ...` (Bold for Projects, Normal for Quiet/Sent), `each account label shows ...` (All inboxes bold) | as above | Pass |
| AC2 account label = its Inbox count, "All inboxes" = sum | MailUnreadModelsTest: `an account shows its Inbox count only, 0 without an Inbox`, `All inboxes sums every account's Inbox count`; MailboxPickerUnreadTest: `each account label shows its Inbox count and All inboxes the sum` | as above | Pass |
| AC3 top-bar button shows count of the shown mailbox | MailUnreadModelsTest: `the shown count is the folder's badge, or the All inboxes sum`; MailboxPickerUnreadTest: `the top-bar button shows the count of the shown folder`, `the top-bar button shows the All inboxes sum`, `the top-bar button shows no badge in Sent or without unread mail`, `the badges follow new counts while shown` | as above | Pass |
| AC3/AC5 top-bar button content description names the count once (TW-1/CR-1 fix) | MailboxPickerUnreadTest: `the top-bar button shows the count of the shown folder`, `the top-bar button shows the All inboxes sum`, `the badges follow new counts while shown` (via `assertShownBadge`) | as above | Pass |
| AC4 reload after read/unread, archive, delete, move, spam, undo; not after a refused action | MailUnreadReloadTest: `a swipe action the server did reloads the folders and shows the new count`, `marking the selection read reloads the folders`, `moving, deleting and spam each reload the folders`, `an action the server refused does not reload the folders`, `undoing a mark read reloads the folders again`, `a failed folder reload keeps the counts shown` | as above | Pass |
| AC4 reload after the read view marked / opened / removed a mail | MailUnreadReloadTest: `the read view opening, marking or removing a mail reloads the folders each time`, `a removing action reported by the read view as marked does not reload` | as above | Pass |
| AC4 reload on mail change events, burst gives one reload | MailUnreadReloadTest: `a mail change event reloads the folders and shows the new count`, `a burst of mail change events reloads the folders once` | as above | Pass |
| AC5 badge content descriptions ("Inbox, 3 unread") | MailboxPickerUnreadTest: badge `assertContentDescriptionEquals` on folder, account and unified badges; button description for the shown badge | as above | Pass |
| AC5 readable in light and dark theme | none | - | Not testable here: visual contrast; the badge uses the theme's primaryContainer / onPrimaryContainer pair (code inspection only) |
| AC6 `ktlintCheck testDebugUnitTest lintDebug` passes | whole Android suite, ktlint and Android lint | as above | Pass (ktlintCheck up to date and green, testDebugUnitTest 5883/5883, lintDebug ran and passed) |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport --continue` (the parent asked for the full run only; the three task test classes are part of it)

Result:

Pass - MailUnreadModelsTest 10/10, MailUnreadReloadTest 10/10, MailboxPickerUnreadTest 7/7 (JUnit XML in android/app/build/test-results/testDebugUnitTest/).

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport --continue`

Result:

Pass - BUILD SUCCESSFUL in 4m 42s, exit 0; 489 test classes, 5883 tests, 0 failures, 0 errors, 0 skipped. The known flakes (NotePhotoFilesTest OOM, SearchRouteInAppTest CME) did not occur, so no rerun was needed.

## .taskcheck

Result:

Not run (parent worker runs `sh scripts/check.sh`; the Android part of it, ktlint plus unit tests plus lint, passed above).

## Bugs found

No open defects. Round-1 finding TW-1 (the top-bar mailbox button announced the unread count twice, `MailScreen.kt` MailboxPicker / UnreadBadge) is fixed in 2e7412e29: the badge inside the button now gets a null description, so `UnreadBadge` sets only its test tag, and the merged button reads `Choose mailbox: Inbox, 3 unread`. Verified by the passing MailboxPickerUnreadTest cases listed above. The other badges (folders, accounts, All inboxes in the menu) still carry their own descriptions, and their assertions pass.

## Coverage

Status: verified - fresh JaCoCo run on the final code 2e7412e29, full Android unit suite, exit 0.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: 81/81 executable added lines (100.0%), measured by intersecting JaCoCo `line` entries (lines with instructions) with added lines of `git diff -U0 875790a457ca27a9a34b7ef0601a11582d46298d HEAD` per file: MailApi.kt 1/1, MailModels.kt 12/12, MailListViewModel.kt 8/8, MailScreen.kt 60/60. Changed-branch coverage not measured as a number; the only changed line with a missed branch is `MailScreen.kt:1214` (see gaps table).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-mail-unread-counts; base 875790a457ca27a9a34b7ef0601a11582d46298d; HEAD 2e7412e2901bd62ef2eba2e7a38a4c55bac74c08; task commits 69108e3bf, ce4c90736, 2e7412e29 (from `git log 875790a45..HEAD`, supplied by the parent, matching the task's `touches`).
- Source/test snapshot identifier (including uncommitted inputs): HEAD 2e7412e29, working tree clean (no uncommitted inputs). sha256 before and after the run, identical: MailApi.kt 17d5f7ebe440c27b..., MailModels.kt 4e1df10fe1058387..., MailListViewModel.kt 16c2945332253ac7..., MailScreen.kt c8a598dc9a7c8279..., MailUnreadModelsTest.kt 2d9bdcd6cb17c7cf..., MailboxPickerUnreadTest.kt ed087a1f7e237820..., MailUnreadReloadTest.kt 214a2a0b3bb88e8b...
- Exact included files; renamed/deleted/excluded files and reasons: included MailApi.kt, MailModels.kt, MailListViewModel.kt, MailScreen.kt; excluded strings_mail.xml (en, de): resources, not instrumented. No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage` (Gradle 9.8.1); working directory `android/`; `./gradlew ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport --continue`; selection: whole debug unit suite.
- Run start/completion time and exit status: started after 2026-11-29T10:42:56Z, test results written 10:47:40Z, coverage report 10:47:44Z; BUILD SUCCESSFUL, exit 0 (testDebugUnitTest executed, not up to date).
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`, sha256 7ee7595156ee70667b05ff8033f110ee07fa4fb99d366069833fae40b3859c32, mtime 2026-11-29T10:47:44Z; HTML at `android/app/build/reports/coverage/test/debug/index.html`.
- Evidence outputs are fresh and inputs stayed unchanged: yes; report regenerated by this run (round-1 report hash a344a27c... replaced), source and test hashes identical before and after.
- Final run after latest test additions and production fixes: yes (after fix 2e7412e29; no test changes since).

Values below use covered/total (percentage); JaCoCo instruction counters stand in for statements.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `MailApi.kt` | 762/1336 (57.0%) | N/A | 96/142 (67.6%) | 110/158 (69.6%) |
| `MailModels.kt` | 1147/1149 (99.8%) | 109/110 (99.1%) | 75/75 (100.0%) | 135/135 (100.0%) |
| `MailListViewModel.kt` | 5419/5487 (98.8%) | 452/472 (95.8%) | 133/133 (100.0%) | 511/511 (100.0%) |
| `MailScreen.kt` | 10219/10456 (97.7%) | 496/616 (80.5%) | 197/232 (84.9%) | 795/804 (98.9%) |
| Aggregate (summed counters, 4 files; strings_mail.xml en/de excluded as resources; no unmeasured files) | 17547/18428 (95.2%) | 1057/1198 (88.2%) | 501/582 (86.1%) | 1551/1608 (96.5%) |

The MailScreen.kt totals differ from round 1 (instructions 9842 to 10456, branches 392 to 616) because round 1 had to exclude the MailboxPicker test classes and the fix changed the file. JaCoCo only counts classes the run loaded, so the round-1 totals were partial.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `MailScreen.kt:1214` (closing line of the UnreadBadge parameter list), one missed branch | none: a Compose compiler branch for the default `modifier` parameter / recomposition skip, not task behavior | Justified gap; every call site passes a modifier. No test added |
| `MailScreen.kt` other missed branches (whole file 496/616) | mostly Compose-generated skip/default branches in code outside this task; all 60 changed executable lines are covered | Not material for this task |
| `MailApi.kt` (whole file 69.6% lines) | other endpoints' DTOs and Retrofit glue outside this task; the task's line (`unreadCount` default) is covered | Not material for this task |

## Unable to test

- Light/dark contrast of the badge (AC5): visual; only code inspection (theme container colour pair). No follow-up unless a screenshot test setup exists.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. Round-1 finding TW-1 is fixed in 2e7412e29 and its test passes. The full Android ktlint, unit (5883/5883) and lint run on the final code passed, and the task-changed lines are 81/81 covered.
