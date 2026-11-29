# Test Report

Date: 2026-11-29

Task: and-mail-refresh - Android mail: pull-to-refresh and automatic check of stale folders

Scope: round 2 on the final code. Task base `4c9d4943656c1cb26aa77b1d1e58e82bbada6f15` (given by the parent) to measured
HEAD `684217892046784a8b2c566787eace116fe30d6a`; task commits 0dfbc3843 (implementation), de5b0fa20 (compile fix and
format), eb663f526 (review), 3c0c6eb4e (tests round 1), acbd77966 (fixer: CR-1, CR-2 in `MailListViewModel.kt`),
684217892 (round-2 tests from an interrupted test-writer session). Branch `main`. The working tree has no uncommitted
source or test change (`git status --porcelain` shows only `reviews/and-mail-refresh/review.md`, not written by this
helper), so the tested state is exactly HEAD. This helper changed no production file and no test file in this round.

Requirements:
- `tasks/and-mail-refresh.md` acceptance criteria 1-5 and its two recorded assumptions
- `reviews/and-mail-refresh/review.md` (CR-1, CR-2) and `reviews/and-mail-refresh/fixes.md`
- `docs/ARCHITECTURE.md` "Coverage", `AGENTS.md`
- Parent instructions for round 2 (review the 4 interrupted-session tests, cover syncMailbox / syncCount generation and
  the reloadAfterSync paths)

## Test files changed

Over the whole task (round 1 plus round 2):

- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailActionsInAppTest.kt` (repaired: stub `sync(any())`)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailNextActionInAppTest.kt` (repaired: stub `sync(any())`)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailListScreenTest.kt` (repaired: row-action matcher excludes the `mail-refresh` node)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailSelectionScreenTest.kt` (repaired: same narrowing)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailSyncModelsTest.kt` (new, 7 tests)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailSyncRepositoryTest.kt` (new, 13 tests)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailListRefreshViewModelTest.kt` (new, 27 tests)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailListRefreshScreenTest.kt` (new, 8 tests)
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/StaleCheckRaceTest.kt` (new, 8 tests: 4 from round 1, 4 from round 2)

Round-2 review of the 4 tests added by the interrupted session (commit 684217892): all four were read against the fix
and kept unchanged. They are deterministic (CompletableDeferred and the test scheduler, no real delays), use fictitious
data, and each checks one path the fix introduced:

- `leaving the mailbox during a pull-to-refresh ends its indicator at once`: `select()` with another mailbox cancels the
  running sync and ends `refreshing` immediately; the late answer of the left Inbox neither reloads it nor shows anything.
- `the end of a cancelled refresh does not end the newer refresh of the next mailbox`: the `syncCount` generation guard
  in the `finally` of a manual sync (a cancelled older sync must not end the newer indicator).
- `a retry during a pull-to-refresh of the same stale mailbox starts no second check`: the `syncMailbox == mailbox`
  skip in `checkStaleOnOpen` (the opening produced by Retry does not start a second check of the same mailbox).
- `a change-event reload running when a refresh finishes is kept and loads once more`: the `firstPageQuiet` branch of
  `reloadAfterSync` (the quiet load is joined, not cancelled, and loads once more through `reloadPending`).

The manual branch of `reloadAfterSync` (a running manual load is replaced by a manual one) is covered by the round-1
test `a manual reload running when a refresh finishes still ends its loading bar`, and the "no first-page load running"
branch by every finished-refresh test in MailListRefreshViewModelTest. No further test was needed for the fix; see the
coverage gaps below for the branches deliberately left uncovered.

## Tests added or updated

Count: 0 in this round (4 round-2 tests from commit 684217892 reviewed and kept). Task total: 63 new tests (MailSyncModelsTest
7, MailSyncRepositoryTest 13, MailListRefreshViewModelTest 27, MailListRefreshScreenTest 8, StaleCheckRaceTest 8) and
10 existing tests in 4 classes repaired without removing assertions.

## Requirement coverage

Command F: `android/gradlew -p android ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*' createDebugUnitTestCoverageReport lintDebug`
(from the repository root; equivalent to `cd android && ./gradlew ...`) -> exit 0; 50 test classes, 474 tests, 0 failures,
0 errors, 0 skipped; ktlintCheck and lintDebug pass.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 refresh calls the folder sync for a folder, the all-Inboxes sync for "All inboxes" | MailSyncRepositoryTest `a folder is synced by a post to its sync endpoint...`, `All inboxes is synced by a post to the inboxes sync...`; MailListRefreshViewModelTest `refreshing a folder syncs that folder...`, `refreshing All inboxes syncs the Inboxes of all accounts` | F | Pass |
| AC1 refresh indicator while it runs, then reload of the first page | MailListRefreshViewModelTest `refreshing a folder syncs that folder, shows the indicator meanwhile, then reloads the first page`, `the indicator stays until the reloaded first page is shown`, `a refresh while one runs is ignored`, `there is no refresh while search results are shown`, `leaving the mailbox while it refreshes ends the indicator and drops the answer`; MailListRefreshScreenTest `the refresh indicator shows while refreshing only`, `pulling the list down refreshes it` | F | Pass |
| AC1 202 ends the indicator, the change event reloads | MailSyncRepositoryTest `a folder check still running after the server's wait (202) is not finished`, `All inboxes with checks still running (202 or pending accounts) is not finished`; MailListRefreshViewModelTest `a check still running (202) ends the indicator without a reload, the change event reloads later` | F | Pass |
| AC1 TalkBack refresh action without the gesture | MailListRefreshScreenTest `TalkBack reaches Refresh as an accessibility action of the list`, `an empty mailbox can be refreshed too` | F | Pass |
| AC1 indicator belongs to the mailbox shown (CR-1 fix) | StaleCheckRaceTest `the folder opened while the previous one refreshes shows no indicator and can be refreshed`, `leaving the mailbox during a pull-to-refresh ends its indicator at once`, `the end of a cancelled refresh does not end the newer refresh of the next mailbox` | F | Pass |
| AC2 stale (over 60 s) or unknown mailbox checked once in the background on opening, cached list shown | MailSyncModelsTest staleness tests; MailListRefreshViewModelTest `opening a folder checked over 60 s ago checks it in the background while the cached mail shows`, `opening a folder checked within 60 s does not check it`, `opening a folder whose check time is unknown (older server) checks it`, `opening All inboxes checks all Inboxes when any account's Inbox is stale`, `All inboxes with every Inbox fresh is not checked`, `a check still running in the background (202) does not reload`, `a pull-to-refresh during the background check takes over and shows its result` | F | Pass |
| AC2 only once per opening | MailListRefreshViewModelTest `each opening is checked once...`, `selecting the mailbox already shown is not a new opening`, `the screen collecting again (app back in the foreground) does not check the same opening again`, `an opening while the screen did not collect is checked once it collects again`; StaleCheckRaceTest `a retry during a pull-to-refresh of the same stale mailbox starts no second check` | F | Pass |
| AC2 not while search results are shown | MailListRefreshViewModelTest `no automatic check while search results are shown` | F | Pass |
| AC2 a stale mailbox opened while the previous mailbox's check runs is checked (CR-1 fix) | StaleCheckRaceTest `a stale folder opened while the previous folder's background check runs is checked too`, `a stale folder opened while a pull-to-refresh of the previous folder runs is checked too` | F | Pass |
| AC3 failures show the server's reason, per account for "All inboxes"; cached list stays | MailSyncRepositoryTest failure tests (502, 503, unreadable errorCode, failed accounts, malformed account id, other refusals); MailListRefreshViewModelTest failure tests; MailListRefreshScreenTest `a failed check of All inboxes names the failed accounts, and retry refreshes again`, `a failed check of a folder gives the server's reason without the account`, `a failure without a reason or a known account still says the check failed` | F | Pass |
| AC3 offline ends the refresh with the existing offline message | MailSyncRepositoryTest `no connection to the server is offline`, `a refused or failing All inboxes sync is failed or offline by its status`; MailListRefreshViewModelTest `offline ends the refresh with the offline message and keeps the list`; MailListRefreshScreenTest `offline after a refresh shows the existing offline message` | F | Pass |
| AC3 every load path ends its loading bar; reload after a finished check never cancels a running load wrongly (CR-2 fix) | StaleCheckRaceTest `a manual reload running when a refresh finishes still ends its loading bar`, `a change-event reload running when a refresh finishes is kept and loads once more` | F | Pass |
| AC4 `MailFolderDto` reads `lastSyncedAt`, absent means stale | MailSyncModelsTest `a folder answer with lastSyncedAt carries the instant into the folder`, `a folder answer of an older server without lastSyncedAt is unknown and so stale`, `a null or unreadable lastSyncedAt is unknown`, `the generated folder answer carries its lastSyncedAt`; MailSyncRepositoryTest `an older server's answer without lists reads as finished without failures` | F | Pass |
| AC5 `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` passes | ktlintCheck, lintDebug and the mail.list unit tests in F | F | Pass for ktlintCheck, lintDebug and the mail.list package; the full Android unit suite was not rerun in this round (see Full test execution), the parent must run the full command or `.taskcheck` for this criterion |

## Focused test execution

Command:

`android/gradlew -p android ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*' createDebugUnitTestCoverageReport lintDebug`

Result:

Pass. Exit 0; 50 classes, 474 tests, 0 failures, 0 errors, 0 skipped. StaleCheckRaceTest: 8 tests, 0 failures (the 4
tests that failed in round 1 on TW-1 / TW-2 now pass). `testDebugUnitTest`, `ktlintTestSourceSetCheck` and
`createDebugUnitTestCoverageReport` executed; `lintAnalyzeDebug` was up to date for the unchanged inputs and `lintDebug`
reported no error.

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` (full suite)

Result:

Not run in this round: the session had about 25 minutes left and the parent asked for the focused command. In round 1
the full Android unit suite (495 classes, 5948 tests) passed except the then-failing StaleCheckRaceTest tests. The fix
touched only `MailListViewModel.kt`, whose tests are all in the mail.list package run above. The parent runs
`.taskcheck` (which includes the full Android unit suite) before `done`.

## .taskcheck

Result:

Not run by this helper (time budget; the parent runs it as the final validation).

## Bugs found

None in this round. TW-1 (= CR-1) and TW-2 (= CR-2) from round 1 are fixed in acbd77966: every test that expressed them
now passes unchanged, and no test was weakened, skipped or removed.

Observation for the parent (not a defect): the fixer replaces a running manual load by a manual one in
`reloadAfterSync` instead of joining it (deviation documented in `fixes.md`). When that manual load was started by a
failed undo, `firstPageMessage` carries `UNDO_FAILED` into the replacement; this carry-over is not asserted by a test
(the line runs, its message value is unchecked). Low risk, listed under gaps.

## Coverage

Status: verified (fresh run on the final revision, exit 0, all selected tests passing).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured. Method: added lines of `git diff -U0 4c9d4943656c1cb26aa77b1d1e58e82bbada6f15 HEAD` for
the 5 Kotlin files intersected with the JaCoCo `line` entries of the same report; a line is covered when `ci` is not
zero, branches are `cb` / `cb + mb` on those lines. Result: 161/172 changed executable lines (93.6%), 141/151 branches on
changed lines (93.4%). Per file: MailApi.kt 8/17 lines (0 branches), MailListViewModel.kt 71/72 lines and 84/92
branches, MailModels.kt 11/11 and 6/6, MailRepository.kt 22/22 and 30/32, MailScreen.kt 49/50 and 21/21.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-mail-refresh; base
  `4c9d4943656c1cb26aa77b1d1e58e82bbada6f15` and commits 0dfbc3843..684217892 from the parent; file scope =
  `git diff --name-only 4c9d494..HEAD -- android/app/src/main`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD `684217892046784a8b2c566787eace116fe30d6a`, no
  uncommitted source or test change. sha256 before and after the run: `MailListViewModel.kt`
  d90fe33b0245bf5f65c372774f54132a22fd398e09a18e9b8a3982bd4c5d62b1, `StaleCheckRaceTest.kt`
  785f181bedd7e2772a93f31d582baadc3a736bbdc353d43caaa357e6dd1b8b65 (identical).
- Exact included files: `MailApi.kt`, `MailListViewModel.kt`, `MailModels.kt`, `MailRepository.kt`, `MailScreen.kt` in
  `android/app/src/main/java/ch/sonensei/cockpit/mail/list/`. Excluded: `res/values/strings_mail.xml` and
  `res/values-de/strings_mail.xml` (resources, not instrumented). No renamed or deleted files; all 5 files are in the report.
- Provider/version, command, working directory, and test selection: JaCoCo 0.8.15 via AGP `enableUnitTestCoverage`;
  Command F above, run from the repository root with `-p android`; selection = all test classes of
  `ch.sonensei.cockpit.mail.list` (50 classes, 474 tests).
- Run start/completion time and exit status: 2026-11-29T16:58:55Z to about 16:59:30Z, exit 0.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`,
  written 2026-11-29T16:59:27Z, sha256 `06c956915fee84fb9a1c74eb98d0243d9a7be59d401d9bea9957831c3c9eb030`;
  StaleCheckRaceTest result timestamp 2026-11-29T16:59:23Z.
- Evidence outputs are fresh and inputs stayed unchanged: `testDebugUnitTest` and `createDebugUnitTestCoverageReport`
  executed (not up to date) in this run; report mtime falls inside the run; input hashes identical before and after.
- Final run after latest test additions and production fixes: yes (after acbd77966 and 684217892; nothing changed since).

Values below use covered/total (percentage); JaCoCo counters (statements = instructions).

| Changed file | Statements (instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `MailApi.kt` | 675/1474 (45.8%) | N/A (0 branches) | 78/157 (49.7%) | 92/175 (52.6%) |
| `MailListViewModel.kt` | 6239/6327 (98.6%) | 536/564 (95.0%) | 146/146 (100.0%) | 582/583 (99.8%) |
| `MailModels.kt` | 1232/1234 (99.8%) | 115/116 (99.1%) | 84/84 (100.0%) | 146/146 (100.0%) |
| `MailRepository.kt` | 1480/1494 (99.1%) | 121/130 (93.1%) | 38/38 (100.0%) | 147/149 (98.7%) |
| `MailScreen.kt` | 9968/10327 (96.5%) | 357/406 (87.9%) | 204/244 (83.6%) | 830/842 (98.6%) |
| Aggregate (summed counters, 5 files; the 2 string resources excluded, none unmeasured) | 19594/20856 (93.9%) | 1129/1216 (92.8%) | 550/669 (82.2%) | 1797/1895 (94.8%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `MailApi.kt:164-179` (`MailInboxesSyncDto`, `MailInboxSyncFailureDto`, `MailProblemDto`) and the file's other DTOs | Generated kotlinx-serialization encoders, `copy`/`toString`/`equals` of DTOs the app only decodes | Justified gap: decoding is covered by MailSyncRepositoryTest; encode paths are unused |
| `MailListViewModel.kt:295` one branch (`current.mailbox != mailbox` at collect time) | Opening for a mailbox already left | Not reachable with the synchronous collector the screen uses; same as round 1 |
| `MailListViewModel.kt:297` one of 8 branches | `syncJob?.isActive` null/inactive combinations | The paths that matter (same mailbox running: skip; other mailbox running: replace; none running: check) are covered by StaleCheckRaceTest and MailListRefreshViewModelTest |
| `MailListViewModel.kt:312` true branch (`state.value.mailbox != mailbox` after the sync answer) | A sync answering for a mailbox no longer shown | Defensive since the fix: `select()` now cancels the sync, so the answer of a left mailbox never resumes (asserted by `leaving the mailbox during a pull-to-refresh ends its indicator at once`) |
| `MailListViewModel.kt:321, 325` one branch each | Suspension resume of `if (!manual)`, mailbox changed inside the final `update` | Defensive; same race as line 312 |
| `MailListViewModel.kt:348, 352-353` (`firstPageJob` null) | `reloadAfterSync` before any first-page load | Unreachable: a sync only starts on a shown, loaded mailbox, so `firstPageJob` is set |
| `MailListViewModel.kt:350` value of `firstPageMessage` | A manual load with a message (failed undo) replaced by the reload after a check keeps its message | Line executed, message value not asserted; low risk, no test added in this round (time) |
| `MailListViewModel.kt:912` one branch (`state.value.mailbox == next` false) | Mailbox changed right after a loaded first page | Defensive; pre-existing pattern |
| `MailRepository.kt:292` (`problemCode`) 2 branches | A non-success response without an error body | Retrofit always gives an error body for non-2xx; blank and unreadable bodies are covered |
| `MailScreen.kt:1321` | `ListMessage` text for `SYNC_FAILED` | Unreachable: `SYNC_FAILED` is shown by `SyncFailureMessage`; exhaustive `when` only |

## Unable to test

- The full Android unit suite and `.taskcheck` were not rerun in this round (time budget); the parent runs them.
- The actual TalkBack reading of the custom action on a device: covered at the semantics level only.
- The pull gesture is tested with a Robolectric `swipeDown`; the Material indicator animation timing is not asserted.
- The German strings are not asserted (present in `values-de/strings_mail.xml` by inspection).

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. The CR-1 / CR-2 fixes pass all 8
StaleCheckRaceTest tests (the 4 round-1 regression tests unchanged, plus 4 round-2 tests for the select cancellation,
the syncCount generation guard, the syncMailbox skip and the quiet-load join in reloadAfterSync). The mail.list package
(474 tests), ktlintCheck and lintDebug pass on HEAD 684217892; the full suite and `.taskcheck` remain for the parent.
