# Test Report

Date: 2026-11-29

Task: mail-folder-sync-now - Mail API: check a folder against the mail server now

Scope: base b0ce37260 (supplied by the parent worker) to HEAD f164e0d4b; task commits 2c2839f56 (implementation), 524f88cef (OpenAPI/web client regeneration), 96517b7d4 (tests, earlier test-writer round), f164e0d4b (fixes CR-1..3). Plus the uncommitted test change of this round in `server/src/test/kotlin/ch/sonensei/cockpit/mail/api/MailFolderSyncNowTests.kt` (sha256 e5596125f1b108d570def365edf253326c18d3d435f34b491d831a8badfcf4b3). No production file is modified in the working tree.

Requirements:
- `tasks/mail-folder-sync-now.md` acceptance criteria (focus: criterion 6) and the recorded debounce/response assumption
- `reviews/mail-folder-sync-now/fixes.md` (new behavior of CR-1 and CR-3)
- `docs/ARCHITECTURE.md` "Coverage", `AGENTS.md` (no INFO+ logging of secrets or mail content)

## Test files changed

- `server/src/test/kotlin/ch/sonensei/cockpit/mail/api/MailFolderSyncNowTests.kt`

Existing task tests reviewed and kept unchanged: `MailFolderSyncControllerTests.kt` (8), `MailFolderSyncNowGreenMailTests.kt` (6, tag `external`, runs in `integrationTest`), the four `verifyFolderUnlessSyncedSince` tests in `mail/sync/MailHeaderSyncServiceTests.kt`.

## Tests added or updated

Count: 6 added (MailFolderSyncNowTests: 16 before, 22 now)

- `an Error thrown by the sync completes the check and removes it, so a later request starts a new one` (CR-1)
- `a request waiting on a check that throws an Error gets the wrapped failure instead of hanging` (CR-1)
- `a connection failure is logged once at INFO with its error code, however many requests joined` (CR-3)
- `a check failing after the request answered Running is still logged` (CR-3; WARN with class name only, detail only at DEBUG)
- `a folder gone from the server or the cache is logged only at DEBUG` (CR-3)
- `a check the sync skipped because of a recent sync answers Finished` (debounce skip path: null sync result)

The log tests attach a Logback `ListAppender` to the `MailFolderSyncNow` logger, as `PushDispatcherFailureTests` does.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| Deleted message disappears after the endpoint returns, new one appears, lastSyncedAt advances (crit. 1, 6) | GreenMail: `a check removes a message deleted on the server, adds a new one and advances lastSyncedAt` | `server/gradlew -p server integrationTest --tests 'ch.sonensei.cockpit.mail.api.MailFolderSyncNowGreenMailTests'` | Pass |
| 200 finished / 202 still running (crit. 1) | Controller: `a finished check is 200 ...`, `a check still running after the wait is 202 ...`; Unit: `a check that does not finish within the wait answers Running ...`, `an interrupted wait answers Running ...` | `server/gradlew -p server test --tests 'ch.sonensei.cockpit.mail.*'` | Pass |
| Unknown folder 404, non-selectable 400 (crit. 1, 6) | Controller: `an unknown folder is 404, a non-selectable folder and a malformed id 400 ...`; GreenMail: `an unknown folder is 404, a non-selectable one 400 ...`, `a folder deleted on the server is 404`; Unit: `an unknown folder is not found and a non-selectable one invalid ...`, `a folder gone from the server is not found` | both commands above | Pass |
| Connection failure maps to Problem Details with MailConnectionError, no 500 (crit. 1, 6) | Controller: `an unreachable server is 502, busy connections 503 ...`; GreenMail: `an unreachable server is 502 with the connection error code`; Unit: `a mail server failure is thrown as the same connection exception ...` | both commands above | Pass |
| All inboxes at once, one failing account does not fail others, failures listed (crit. 2) | Controller: 4 inbox tests; GreenMail: `checking all inboxes syncs the reachable account and reports the unreachable one`; Unit: 4 `checking all inboxes ...` tests | both commands above | Pass |
| Concurrent requests coalesce; debounce answers without server contact; uses the folder lock (crit. 3, 6) | Unit: `requests for a folder whose check is pending join it ...`, `concurrent requests on several threads coalesce into one sync ...`, `a check the sync skipped because of a recent sync answers Finished`; MailHeaderSyncServiceTests: 4 `verifyFolderUnlessSyncedSince ...` tests (incl. waiting for a running sync); GreenMail: `a check right after a sync answers it without contacting the server again` | both commands above | Pass |
| CR-1: an Error does not leave the future in the map | the two new Error tests | `server/gradlew -p server test --tests 'ch.sonensei.cockpit.mail.*'` | Pass |
| CR-3: failures logged once, also after a 202; only ids, codes, class names at INFO/WARN | the three new log tests | same | Pass |
| `cd server && ./gradlew check` passes (crit. 6) | full `check` not run here (the parent restricted Gradle runs); `ktlintCheck` and the whole `mail.*` unit suite ran | `server/gradlew -p server ktlintCheck` | Pass (ktlint); full check: Not run, left to the parent |

## Focused test execution

Command:

`server/gradlew -p server test --tests 'ch.sonensei.cockpit.mail.*' jacocoTestReport ktlintCheck` (final run 2026-11-29 ~17:10-17:12 +01:00)

Result:

Pass - 1546 tests in `ch.sonensei.cockpit.mail.*`, 0 failures, 0 errors, 0 skipped (MailFolderSyncNowTests 22, MailFolderSyncControllerTests 8, MailHeaderSyncServiceTests 52); ktlintCheck passed; BUILD SUCCESSFUL.

Command:

`server/gradlew -p server integrationTest --tests 'ch.sonensei.cockpit.mail.api.MailFolderSyncNowGreenMailTests'`

Result:

Pass - 6 tests, 0 failures, 0 skipped (report timestamp 2026-11-29T16:11:53Z).

## Full test execution

Command:

`server/gradlew -p server check` / `sh scripts/check.sh`

Result:

Not run - the parent limited this helper to the Gradle runs listed above; the parent runs `.taskcheck`.

## .taskcheck

Result:

Not run (left to the parent worker).

## Bugs found

None.

## Coverage

Status: verified (server unit tests of `ch.sonensei.cockpit.mail.*`; the GreenMail integration tests are not included in this JaCoCo report).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured as a separate metric. By inspection of the JaCoCo line data, all added lines of `MailFolderSyncNow.kt`, `MailFolderSyncController.kt` and the added `verifyFolderUnlessSyncedSince` (MailHeaderSyncService.kt lines 118-130) are covered; the one changed line in `MailAccountController.kt` (681, visibility only) has no executable change.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: mail-folder-sync-now, base b0ce37260, HEAD f164e0d4b, commits as listed by the parent; `git diff --name-only b0ce37260..HEAD -- server/src/main` gives the four files below.
- Source/test snapshot identifier (including uncommitted inputs): HEAD f164e0d4b plus uncommitted `MailFolderSyncNowTests.kt` sha256 e5596125f1b108d570def365edf253326c18d3d435f34b491d831a8badfcf4b3; no other modified files.
- Exact included files; renamed/deleted/excluded files and reasons: `server/src/main/kotlin/ch/sonensei/cockpit/mail/api/MailFolderSyncController.kt`, `.../mail/api/MailFolderSyncNow.kt`, `.../mail/sync/MailHeaderSyncService.kt`, `.../mail/imap/MailAccountController.kt`. Excluded: `api/openapi.yaml` and `web/src/app/api/generated/` (generated). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via the Gradle `jacoco` plugin; `server/gradlew -p server test --tests 'ch.sonensei.cockpit.mail.*' jacocoTestReport ktlintCheck` from the repository root; selection `ch.sonensei.cockpit.mail.*`.
- Run start/completion time and exit status: 2026-11-29 ~17:10 to ~17:12 +01:00, BUILD SUCCESSFUL (exit 0). MailFolderSyncNowTests result timestamp 2026-11-29T16:11:04Z.
- Generated report paths and report hashes/run identifier: `server/build/reports/jacoco/test/jacocoTestReport.xml`, sha256 ecd8d9b0c4faa74f5d0f250d7f58d7a56899d3c54a1b099742db2ed9e4bff7d0.
- Evidence outputs are fresh and inputs stayed unchanged: Gradle reran the tests after the test-file change (22 tests in MailFolderSyncNowTests, including the test added last); no source changed during or after the run.
- Final run after latest test additions and production fixes: yes (after f164e0d4b and after the last test added in this round).

Values below use covered/total (percentage).

| Changed file | Instructions | Branches | Methods | Lines |
|---|---:|---:|---:|---:|
| `mail/api/MailFolderSyncNow.kt` | 520/527 (98.7%) | 25/26 (96.2%) | 26/27 (96.3%) | 89/89 (100%) |
| `mail/api/MailFolderSyncController.kt` | 222/222 (100%) | 22/22 (100%) | 13/13 (100%) | 37/37 (100%) |
| `mail/sync/MailHeaderSyncService.kt` | 1402/1425 (98.4%) | 118/120 (98.3%) | 40/41 (97.6%) | 185/187 (98.9%) |
| `mail/imap/MailAccountController.kt` | 1021/1139 (89.6%) | 34/40 (85.0%) | 82/108 (75.9%) | 236/242 (97.5%) |
| Aggregate (summed counters, all 4 files, none unmeasured) | 3165/3313 (95.5%) | 199/208 (95.7%) | 161/189 (85.2%) | 547/555 (98.6%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `MailFolderSyncNow.kt:143` (null result branch) | debounce skip answered as Finished | was partly covered; added `a check the sync skipped because of a recent sync answers Finished`, now covered |
| `MailFolderSyncNow.kt:150` (1 branch, 5 instructions partly missed) | none: the compiler duplicates the `finally` block for its exceptional exit, which is reached only if `running.remove` or `complete` itself throws | justified gap |
| `MailFolderSyncNow.kt:214` (`DEBOUNCE` accessor) | constant getter used only by the Spring constructor | justified gap; the value is exercised through the GreenMail debounce test |
| `MailHeaderSyncService.kt:340,344,366,368` | pre-existing code outside this task's change | out of scope |
| `MailAccountController.kt` (many lines, e.g. 239, 305, 414-480) | pre-existing code; the task only made `toResponse` internal | out of scope |

## Unable to test

- Full `./gradlew check` / `.taskcheck` not run by this helper (Gradle runs were restricted by the parent); the parent runs it.
- The GreenMail tests do not contribute to the JaCoCo numbers above (separate `integrationTest` task, no coverage report configured for it); they ran and passed separately.

## Summary

Tests added and all validation passed.
