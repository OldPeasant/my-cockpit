# Code Review

Date: 2026-11-29

Task: mail-folder-sync-now - Mail API: check a folder against the mail server now

Scope: final code of the task, server and api changes `git diff b0ce37260..5d254de86 -- server api` (commits 2c2839f56 implementation, 524f88cef regeneration, 96517b7d4 tests, f164e0d4b fixes of round-1 findings CR-1..3, 5d254de86 tests round 2). Round 2 (below, up to f164e0d4b) focused on the fixes and the tests against criterion 6; round 3 covers the delta f164e0d4b..5d254de86, which changes only `server/src/test/kotlin/ch/sonensei/cockpit/mail/api/MailFolderSyncNowTests.kt` (plus review and test reports). Committed changes only; Gradle was not run by the reviewer (the test-writer ran it).

Requirements:
- tasks/mail-folder-sync-now.md (acceptance criteria and the recorded debounce/response-shape assumption)
- AGENTS.md project notes (Problem Details, regenerated API, logging rules, test tags)
- reviews/mail-folder-sync-now/fixes.md, reviews/mail-folder-sync-now/tests.md and the round-1 review
- Existing conventions in `mail/api/MailFolderResync.kt`, `mail/sync/MailHeaderSyncService.kt`, `server/build.gradle.kts` (`external` tag / `integrationTest`), `core/push/PushDispatcherTests.kt` (ListAppender log assertions)

Git range:
- Branch: main
- HEAD: 5d254de86bb259d74c19e3b07d827dbb09d74502
- Base/start: b0ce37260a765e4537b4e61925a5d7a3255a3752
- Commits reviewed: 7 (2c2839f56, 524f88cef, 0aefbbde5 reviews only, 96517b7d4, f164e0d4b, e3eab26f9 reviews only, 5d254de86)

Summary: 0 P0, 0 P1, 0 P2, 0 P3 open on the final revision 5d254de86 (round-2 finding CR-1 P3 resolved in 5d254de86)

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [x] **CR-1 | The round-1 fixes for Error handling and background-failure logging have no regression test** (resolved in 5d254de86, see round 3)
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/mail/api/MailFolderSyncNow.kt:140-172`
    - Category: Tests
    - Problem: f164e0d4b changed `run` to remove the coalescing entry and complete the future for any `Throwable` (round-1 CR-1) and to log every failure once in `run` (round-1 CR-3), but `MailFolderSyncNowTests` had no case where the sync throws an `Error` and a later request for the same folder then starts a new check instead of joining a dead future.
    - Why it matters: the permanent "every request answers 202 forever" failure mode that the fix removes could come back unnoticed with a later refactoring of `run`.
    - Suggested fix: add a unit test with `ManualExecutor` or a thread executor whose sync throws an `Error` once: the first request ends (failed or running), and a second request triggers a second `verifyFolderUnlessSyncedSince` call.

## Round 3: delta f164e0d4b..5d254de86

Production code is unchanged in this delta (`git diff --stat f164e0d4b..5d254de86` shows only `MailFolderSyncNowTests.kt` and reports). The new tests were checked against the current `MailFolderSyncNow.run`, `logFailure`, `await` and `failure`:

- CR-1 resolved. `MailFolderSyncNowTests.kt:254` throws a `FictitiousError` from the sync on a `ManualExecutor`: the first request answers Running, `runAll` rethrows the Error (matching `if (error is Error) throw error` after the `finally` block), and a second request queues exactly one new task and leads to a second `verifyFolderUnlessSyncedSince` call. Without the `running.remove` in `finally` the second request would join the old future and queue no task, so the test catches the regression. `MailFolderSyncNowTests.kt:271` covers the waiting side on real (virtual) threads: the request gets `IllegalStateException` with the Error as cause (`failure` wraps non-Exception causes) instead of hanging until the 5 s wait ends.
- Round-1 CR-3 behaviour is now asserted with a `ListAppender` on the class logger, the same pattern as `PushDispatcherTests`; the appender is detached and the previous level restored in `tearDown`:
  - `:281` three joined requests on a failing connection produce exactly one INFO-or-above event, `Check of mail folder {id} failed: AUTHENTICATION_FAILED`, without a throwable, so the fictitious server reply is not logged at INFO;
  - `:298` a failure after the request already answered Running is still logged once at WARN with only the exception class name; the message detail appears only on the DEBUG event;
  - `:316` folder gone from the server or the cache logs nothing at INFO or above, and the exact DEBUG messages match `logFailure`.
- `:100` covers the debounce skip (`verifyFolderUnlessSyncedSince` returns null) answering Finished, which matches `run` completing the future normally for a null result.
- Test data stays fictitious (`FictitiousError`, "fictitious server reply", "fictitious internal detail").
- The uncaught Error on the virtual thread in `:271` only reaches the default uncaught-exception handler (stderr output); it does not fail the test or leak state, since `tearDown` shuts the executor down.

No new findings in the delta.

## Verified without findings (round 2, still valid for 5d254de86)

- Round-1 CR-1 fix: `run` catches `Throwable`, and in `finally` removes its own entry (`running.remove(folderId, future)`) before completing the future, normally or exceptionally; an `Error` is rethrown afterwards. No path leaves the entry in the map or the future uncompleted.
- Round-1 CR-2 fix: the `syncMailFolder` description now says the `MAIL_FOLDER` event follows only when the folder content changed, and tells clients to re-read the folder after a timeout; `api/openapi.yaml` carries the same text (only the description changed in the regeneration).
- Round-1 CR-3 fix: `logFailure` logs each check failure once, independent of waiting requests: connection errors at INFO with the `MailConnectionError` code only, unexpected exceptions at WARN with the class name only, causes at DEBUG. No credentials or mail content at INFO or above. `failure()` only maps.
- Criterion 1: 200 with the folder (`lastSyncedAt` read after the check), 202 after 15 s, 404 unknown or gone from the server, 400 non-selectable, `MailConnectionException` passed through to `MailConnectionAdvice` (502/503 with `errorCode`), unexpected exceptions wrapped without their message.
- Criterion 2: one shared deadline for all Inboxes, per-account failures collected with `errorCode`/`detail`, 202 when any is pending.
- Criterion 3: `computeIfAbsent` coalesces concurrent requests; `verifyFolderUnlessSyncedSince` checks `lastSyncedAt` while holding the per-folder sync lock, so a running poll/IDLE sync is waited for and counts, and the 5 s debounce (recorded assumption) skips server contact.
- Criterion 6 test coverage:
  - deleted message disappears and new one appears after the endpoint returns, with `lastSyncedAt` advanced: `MailFolderSyncNowGreenMailTests` first test (real GreenMail IMAP, expunge by a second client, then `POST /folders/{id}/sync` expecting 200);
  - coalescing: `MailFolderSyncNowTests` "requests for a folder whose check is pending join it" (one task for three requests) and "concurrent requests on several threads coalesce into one sync" (one sync call for four threads); debounce against GreenMail (second message not fetched within 5 s); lock waiting in `MailHeaderSyncServiceTests` "waits for a running sync of the folder and counts it";
  - 404/400: GreenMail test (unknown, non-selectable, folder deleted on the server) plus controller and unit tests, all asserting `application/problem+json`;
  - connection failure mapping: GreenMail test with the server stopped -> 502 with `errorCode` `CONNECTION_FAILED`; controller test for 502/503; Inboxes test with an unreachable account reported in `failures` while the other account syncs.
- The GreenMail tests are tagged `external` and run only with `./gradlew integrationTest`, not in `./gradlew check`, as the project convention requires (`server/build.gradle.kts`). The evidence for criterion 6 therefore needs both `./gradlew check` and an `integrationTest` run that includes `MailFolderSyncNowGreenMailTests`; this is a note for the parent worker's verification, not a code defect.
- Test data is fictitious (`example.test` addresses, placeholder password).

## Review conclusion

No material issues found.
