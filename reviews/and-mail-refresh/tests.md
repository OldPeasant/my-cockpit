# Test Report

Date: 2026-11-29

Task: and-mail-refresh - Android mail: pull-to-refresh and automatic check of stale folders

Scope: task base `ab0373fc9393ad849ee6d0ba63cc7e9a2473bd43` to measured HEAD `f7f0b0f2fcf7d8a31b310cfaa6998c7909ea37e7`
(task commits as given by the parent: 3e5fd163a, 8978d441c; after the parent's rebase they are 7bf8b204c and 69cad8abf,
plus the review commit f7f0b0f2f that only adds `reviews/and-mail-refresh/review.md`. `git diff 8978d441c HEAD -- android/`
is empty, so the production code tested is the code the parent named). Branch `main`. Uncommitted inputs: test files only
(listed below with hashes); no production file was changed by this helper.

Requirements:
- `tasks/and-mail-refresh.md` acceptance criteria 1-5
- `api/openapi.yaml` (`POST /api/v1/mail/folders/{id}/sync`, `POST /api/v1/mail/inboxes/sync`, `MailInboxesSyncResponse`)
- `docs/ARCHITECTURE.md` "Coverage", `AGENTS.md`
- Parent instructions (fix the 10 broken tests first, then add the listed tests)
- Code review `reviews/and-mail-refresh/review.md` (CR-1, CR-2 confirmed by tests below)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailActionsInAppTest.kt` (fixed: stub `sync(any())`)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailNextActionInAppTest.kt` (fixed: stub `sync(any())`)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailListScreenTest.kt` (fixed: row-action matcher excludes the node tagged `mail-refresh`)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailSelectionScreenTest.kt` (fixed: same narrowing; still asserts that no row action is offered while selecting)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailSyncModelsTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailSyncRepositoryTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailListRefreshViewModelTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailListRefreshScreenTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/StaleCheckRaceTest.kt` (new; 4 legitimate failing tests, see Bugs found)

The 10 previously failing tests (4 in MailActionsInAppTest, 4 in MailNextActionInAppTest, 1 in MailListScreenTest,
1 in MailSelectionScreenTest) failed only because of the new feature (strict mock had no `sync` answer; the list's new
"Refresh" custom action matched the row-action lookup). Their intent is unchanged; no assertion was removed.

## Tests added or updated

Count: 69 new tests (MailSyncModelsTest 7, MailSyncRepositoryTest 13, MailListRefreshViewModelTest 27,
MailListRefreshScreenTest 8, StaleCheckRaceTest 4) and 4 existing test classes updated (10 tests repaired).

## Requirement coverage

Command A: `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.Mail*' --tests 'ch.sonensei.cockpit.mail.list.FollowMailChangesTest' createDebugUnitTestCoverageReport` (49 classes, 466 tests, 0 failures)
Command B: `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.StaleCheckRaceTest'` (4 tests, 4 failures)

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 refresh calls the folder sync for a folder, the all-Inboxes sync for "All inboxes" | MailSyncRepositoryTest `a folder is synced by a post to its sync endpoint...`, `All inboxes is synced by a post to the inboxes sync...`; MailListRefreshViewModelTest `refreshing a folder syncs that folder...`, `refreshing All inboxes syncs the Inboxes of all accounts` | A | Pass |
| AC1 refresh indicator while it runs, then reload of the first page | MailListRefreshViewModelTest `refreshing a folder syncs that folder, shows the indicator meanwhile, then reloads the first page`, `the indicator stays until the reloaded first page is shown`, `a refresh while one runs is ignored`, `there is no refresh while search results are shown`, `leaving the mailbox while it refreshes ends the indicator and drops the answer`; MailListRefreshScreenTest `the refresh indicator shows while refreshing only`, `pulling the list down refreshes it` | A | Pass |
| AC1 202 ends the indicator, the change event reloads | MailSyncRepositoryTest `a folder check still running after the server's wait (202) is not finished`, `All inboxes with checks still running (202 or pending accounts) is not finished`; MailListRefreshViewModelTest `a check still running (202) ends the indicator without a reload, the change event reloads later` | A | Pass |
| AC1 TalkBack refresh action without the gesture | MailListRefreshScreenTest `TalkBack reaches Refresh as an accessibility action of the list`, `an empty mailbox can be refreshed too` | A | Pass |
| AC1 indicator belongs to the mailbox shown (switching mailbox during a refresh) | StaleCheckRaceTest `the folder opened while the previous one refreshes shows no indicator and can be refreshed` | B | Fail (TW-1 / CR-1) |
| AC2 stale (over 60 s) or unknown mailbox checked once in the background on opening, cached list shown | MailSyncModelsTest `a folder is stale only when checked more than 60 s ago`, `the folder shown decides staleness...`, `All inboxes is stale when any account's Inbox is stale...`; MailListRefreshViewModelTest `opening a folder checked over 60 s ago checks it in the background while the cached mail shows`, `opening a folder checked within 60 s does not check it`, `opening a folder whose check time is unknown (older server) checks it`, `opening All inboxes checks all Inboxes when any account's Inbox is stale`, `All inboxes with every Inbox fresh is not checked`, `a check still running in the background (202) does not reload`, `a pull-to-refresh during the background check takes over and shows its result` | A | Pass |
| AC2 only once per opening | MailListRefreshViewModelTest `each opening is checked once, reloads after the check or a change event are not openings`, `selecting the mailbox already shown is not a new opening`, `the screen collecting again (app back in the foreground) does not check the same opening again`, `an opening while the screen did not collect is checked once it collects again` | A | Pass |
| AC2 not while search results are shown | MailListRefreshViewModelTest `no automatic check while search results are shown` | A | Pass |
| AC2 a stale mailbox opened while the previous mailbox's check runs is checked | StaleCheckRaceTest `a stale folder opened while the previous folder's background check runs is checked too`, `a stale folder opened while a pull-to-refresh of the previous folder runs is checked too` | B | Fail (TW-1 / CR-1) |
| AC3 failures show the server's reason, per account for "All inboxes"; cached list stays | MailSyncRepositoryTest `a mail server that failed (502)...`, `busy connections (503)...`, `a 502 without a readable errorCode...`, `All inboxes lists the accounts that failed...`, `a failure with a missing or malformed account id...`, `other refusals of a folder sync...`; MailListRefreshViewModelTest `a folder whose mail server failed shows the server's reason...`, `All inboxes with some failed accounts names them and still reloads the others' mail`, `All inboxes whose accounts all failed keeps the list without a reload`, `a refused sync ends the refresh with the failure message...`, `a successful refresh clears the last sync failure and the offline message`, `a successful refresh keeps the message of an unrelated action`, `a failed background check is silent and keeps the list`; MailListRefreshScreenTest `a failed check of All inboxes names the failed accounts, and retry refreshes again`, `a failed check of a folder gives the server's reason without the account`, `a failure without a reason or a known account still says the check failed` | A | Pass |
| AC3 offline ends the refresh with the existing offline message | MailSyncRepositoryTest `no connection to the server is offline`, `a refused or failing All inboxes sync is failed or offline by its status`; MailListRefreshViewModelTest `offline ends the refresh with the offline message and keeps the list`; MailListRefreshScreenTest `offline after a refresh shows the existing offline message` | A | Pass |
| AC3 every load path ends its loading bar (reload after a finished check racing a manual reload) | StaleCheckRaceTest `a manual reload running when a refresh finishes still ends its loading bar` | B | Fail (TW-2 / CR-2) |
| AC4 `MailFolderDto` reads `lastSyncedAt`, absent means stale | MailSyncModelsTest `a folder answer with lastSyncedAt carries the instant into the folder`, `a folder answer of an older server without lastSyncedAt is unknown and so stale`, `a null or unreadable lastSyncedAt is unknown`, `the generated folder answer carries its lastSyncedAt`; MailSyncRepositoryTest `an older server's answer without lists reads as finished without failures` | A | Pass |
| AC5 `./gradlew ktlintCheck testDebugUnitTest lintDebug` passes | ktlintCheck and full testDebugUnitTest (see below) | `./gradlew ktlintCheck testDebugUnitTest --continue`; `./gradlew ktlintCheck` | ktlintCheck Pass; testDebugUnitTest Fail (only StaleCheckRaceTest); lintDebug Not run: not in the parent's requested command set, the parent must run it |

## Focused test execution

Command:

`cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.Mail*' --tests 'ch.sonensei.cockpit.mail.list.FollowMailChangesTest' createDebugUnitTestCoverageReport`
and `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.StaleCheckRaceTest'`

Result:

Fail. The mail.list package without StaleCheckRaceTest: 49 classes, 466 tests, 0 failures (includes all 10 repaired tests).
StaleCheckRaceTest: 4 of 4 fail on production defects TW-1 and TW-2.

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --continue` (then `./gradlew ktlintCheck` alone after the last test edit)

Result:

Fail: 495 classes, 5948 tests, 0 skipped, 2 failures, both in StaleCheckRaceTest (the run happened when that class had its
first 2 tests; the 2 tests added afterwards are in the mail.list package and were run by Command B, also failing on the
defects). Every other test passed. ktlintCheck passes (rerun after the final formatting).

## .taskcheck

Result:

Not run: `scripts/check.sh` would fail on the legitimate failing StaleCheckRaceTest tests until TW-1 and TW-2 are fixed;
the Android part (ktlintCheck plus the full unit suite) was run directly above. The parent runs `.taskcheck` after the fix.

## Bugs found

### A check still running for the previous mailbox suppresses the stale check of the newly opened mailbox and keeps its indicator

Finding ID:

`TW-1` (same defect as code review CR-1)

Test:

`StaleCheckRaceTest.a stale folder opened while the previous folder's background check runs is checked too`,
`StaleCheckRaceTest.a stale folder opened while a pull-to-refresh of the previous folder runs is checked too`,
`StaleCheckRaceTest.the folder opened while the previous one refreshes shows no indicator and can be refreshed`

Production source:

`android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailListViewModel.kt:283-285` (`checkedOpening = count`, then
`syncJob?.isActive == true` returns without checking which mailbox the running sync is for), `:268` (`pullRefresh` refuses
while `refreshing`), `:351-364` (`select` neither cancels the running sync nor ends `refreshing`)

Requirement:

AC2: opening a mailbox whose `lastSyncedAt` is older than 60 s (or unknown) starts the check in the background once.
AC1: the refresh indicator shows while the refresh (of the mailbox shown) runs.

Expected behavior:

Opening stale folder Projects while the Inbox's background check or pull-to-refresh still waits for the mail server
(the server may hold the request up to 15 s) calls `sync(Projects)` once; Projects shows no refresh indicator for the
Inbox's check, and pull-to-refresh on Projects calls `sync(Projects)`.

Actual behavior:

`sync(Projects)` is never called (mockk: only `sync(Inbox)` calls recorded); the opening is consumed and not retried.
After a pull-to-refresh on the Inbox, Projects shows `refreshing = true` and its pull-to-refresh is ignored until the
Inbox's request ends.

Severity:

Medium

Fix required:

`Yes — production code must be fixed by the parent worker / fixer.`

### The reload after a finished check cancels a running manual load and can leave the loading bar on

Finding ID:

`TW-2` (same defect as code review CR-2)

Test:

`StaleCheckRaceTest.a manual reload running when a refresh finishes still ends its loading bar`

Production source:

`android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailListViewModel.kt:302-304` (`load(mailbox, quiet = true)`
after a finished sync) with `:863` (`firstPageJob?.cancel()`) and `:910-913` (a quiet load leaves `loading` as it is on
Offline/Failed)

Requirement:

AC3 (failures and offline end with the existing message, the list stays) and the general rule that every load ends its
loading state.

Expected behavior:

Pull-to-refresh runs; meanwhile Retry (or the resume reload) starts a manual load (`loading = true`); the check
finishes and its reload finds the server unreachable: `loading` ends (false), the list stays, `refreshing` is false.

Actual behavior:

The manual load is cancelled by the quiet reload, which fails quietly, so `loading` stays `true` with no message
(assertion `every load ends its loading bar` fails).

Severity:

Low

Fix required:

`Yes — production code must be fixed by the parent worker / fixer.`

## Coverage

Status: verified for the selection described (the mail.list package without the failing StaleCheckRaceTest, which
cannot be part of a passing coverage run; its 4 tests only exercise code also covered by the other tests).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured. Method: added lines from `git diff -U0 ab0373fc9 HEAD` of the 5 Kotlin files intersected
with JaCoCo line entries of the same report (a line counts as covered when its covered-instruction count `ci` is not zero; branches are `mb`/`cb` on those
lines). Result: 146/156 changed executable lines (93.6%), 128/135 branches on changed lines (94.8%).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-mail-refresh; base
  `ab0373fc9393ad849ee6d0ba63cc7e9a2473bd43`; HEAD `f7f0b0f2fcf7d8a31b310cfaa6998c7909ea37e7`; task commits from the parent
  (3e5fd163a, 8978d441c, rebased to 7bf8b204c, 69cad8abf; android tree identical to 8978d441c); file scope =
  `git diff --name-only ab0373fc9 HEAD -- android/app/src/main`.
- Source/test snapshot identifier (including uncommitted inputs): production = HEAD f7f0b0f2f (clean); test files sha256:
  MailActionsInAppTest 19eebe52e9e9b813..., MailListScreenTest 069d099165745ff5..., MailNextActionInAppTest dc3c1d3f941bc637...,
  MailSelectionScreenTest 5e483c2a25ae3f40..., MailListRefreshScreenTest eb4a72c739884b16..., MailListRefreshViewModelTest
  1f29005f6ec38acd..., MailSyncModelsTest 2a02acb62453a1e2..., MailSyncRepositoryTest 1e22f7fcef9b0d85..., StaleCheckRaceTest
  0e4e5db95c115d5c....
- Exact included files: `MailApi.kt`, `MailListViewModel.kt`, `MailModels.kt`, `MailRepository.kt`, `MailScreen.kt` in
  `android/app/src/main/java/ch/sonensei/cockpit/mail/list/`. Excluded: `res/values/strings_mail.xml` and
  `res/values-de/strings_mail.xml` (resources, not instrumented; the English strings are asserted by MailListRefreshScreenTest).
  No renamed or deleted files.
- Provider/version, command, working directory, and test selection: JaCoCo 0.8.15 via AGP `enableUnitTestCoverage`;
  `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.Mail*' --tests 'ch.sonensei.cockpit.mail.list.FollowMailChangesTest' createDebugUnitTestCoverageReport`
  in `android/`; selection = all 49 classes of the mail.list test package except StaleCheckRaceTest (466 tests).
- Run start/completion time and exit status: 2026-11-29T16:46:17Z to 16:46:54Z, exit 0.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`,
  written 2026-11-29T16:46:51Z, sha256 `658127864ebd1e5beb391c3683d37f855ef82af3bdc545f4647b2830f2ccce33`.
- Evidence outputs are fresh and inputs stayed unchanged: the report mtime falls inside the run; test hashes were taken
  after the run and no file changed after it; production unchanged (HEAD clean for `android/app/src/main`).
- Final run after latest test additions and production fixes: yes for test additions; no production fix exists yet
  (TW-1, TW-2 open), so this describes the pre-fix revision f7f0b0f2f. Re-measure after the fixer's change.

Values below use covered/total (percentage); JaCoCo counters (statements = instructions).

| Changed file | Statements (instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `MailApi.kt` | 675/1474 (45.8%) | N/A (0 branches) | 78/157 (49.7%) | 92/175 (52.6%) |
| `MailListViewModel.kt` | 6123/6201 (98.7%) | 523/548 (95.4%) | 145/145 (100.0%) | 567/567 (100.0%) |
| `MailModels.kt` | 1232/1234 (99.8%) | 115/116 (99.1%) | 84/84 (100.0%) | 146/146 (100.0%) |
| `MailRepository.kt` | 1480/1494 (99.1%) | 121/130 (93.1%) | 38/38 (100.0%) | 147/149 (98.7%) |
| `MailScreen.kt` | 9968/10327 (96.5%) | 357/406 (87.9%) | 204/244 (83.6%) | 830/842 (98.6%) |
| Aggregate (summed counters, 5 files; resources excluded) | 19478/20730 (94.0%) | 1116/1200 (93.0%) | 549/668 (82.2%) | 1782/1879 (94.8%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `MailApi.kt:163-180` (`MailInboxesSyncDto`, `MailInboxSyncFailureDto`, `MailProblemDto`) and the file's other DTOs | Generated kotlinx-serialization encoders, `copy`/`toString`/`equals` of DTOs that the app only decodes | Justified gap: decoding is covered by MailSyncRepositoryTest; the encode paths are never used |
| `MailListViewModel.kt:280` (end of `checkStaleOnOpen`) | `Nothing` return after a never-ending collect | Unreachable; no test |
| `MailListViewModel.kt:282` | Same opening delivered again | Covered by `the screen collecting again ... does not check the same opening again` (added after the first coverage run) |
| `MailListViewModel.kt:285` one branch (`current.mailbox != mailbox` at collect time) | Opening for a mailbox already left | Not reachable with the synchronous collector the screen uses; the related race is TW-1 |
| `MailListViewModel.kt:304, 308, 312, 875` one branch each | `firstPageJob` null after `load`, mailbox changed inside the final `update`, `sync == null` after the Offline/Failed cases, mailbox changed right after a loaded first page | Defensive or unreachable in practice; no test |
| `MailRepository.kt:292` (`problemCode`) 2 branches | A non-success response without an error body | Retrofit always gives an error body for non-2xx; blank and unreadable bodies are covered |
| `MailScreen.kt:1321` | `ListMessage` text for `SYNC_FAILED` | Unreachable: `SYNC_FAILED` is shown by `SyncFailureMessage`; exhaustive `when` only |
| `MailScreen.kt:173, 267` partial | `checkStaleOnOpen()` default clock in `MailRoute`; default `refresh = {}` callback | The route path runs in MailActionsInAppTest / MailNextActionInAppTest (they now receive `sync(Unified)`); default lambda trivial |

## Unable to test

- AC5 `lintDebug`: not run by this helper (not part of the requested commands); the parent must run it for the criterion.
- The actual TalkBack reading of the custom action on a device: covered at the semantics level (custom action label
  "Refresh", invoking it calls refresh); a device screen-reader run is not possible here.
- The pull gesture is tested with a Robolectric `swipeDown`; the Material indicator animation timing is not asserted.
- The German strings are not asserted (only presence in `values-de/strings_mail.xml` by inspection).

## Summary

Tests added; production defects were discovered and must be passed to the `fixer` before task completion.
TW-1 (Medium, = CR-1) and TW-2 (Low, = CR-2) fail in `StaleCheckRaceTest`; all other 466 mail.list tests and the rest
of the Android unit suite pass, and the 10 tests broken by the change are repaired.
