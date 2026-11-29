# Code Review

Date: 2026-11-29

Task: mail-folder-sync-now - Mail API: check a folder against the mail server now

Scope: final code of the task, server and api changes `git diff b0ce37260..f164e0d4b -- server api` (commits 2c2839f56 implementation, 524f88cef regeneration, 96517b7d4 tests, f164e0d4b fixes of round-1 findings CR-1..3). Focus: the fixes and the tests against criterion 6. Committed changes only; Gradle was not run (a test-writer runs it in parallel).

Requirements:
- tasks/mail-folder-sync-now.md (acceptance criteria and the recorded debounce/response-shape assumption)
- AGENTS.md project notes (Problem Details, regenerated API, logging rules, test tags)
- reviews/mail-folder-sync-now/fixes.md and the round-1 review
- Existing conventions in `mail/api/MailFolderResync.kt`, `mail/sync/MailHeaderSyncService.kt`, `server/build.gradle.kts` (`external` tag / `integrationTest`)

Git range:
- Branch: main
- HEAD: f164e0d4b
- Base/start: b0ce37260
- Commits reviewed: 5 (2c2839f56, 524f88cef, 0aefbbde5 reviews only, 96517b7d4, f164e0d4b)

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | The round-1 fixes for Error handling and background-failure logging have no regression test**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/mail/api/MailFolderSyncNow.kt:140-172`
    - Category: Tests
    - Problem: f164e0d4b changed `run` to remove the coalescing entry and complete the future for any `Throwable` (round-1 CR-1) and to log every failure once in `run` (round-1 CR-3), but `MailFolderSyncNowTests` has no case where the sync throws an `Error` (for example `AssertionError` or `StackOverflowError`) and a later request for the same folder then starts a new check instead of joining a dead future.
    - Why it matters: the permanent "every request answers 202 forever" failure mode that the fix removes could come back unnoticed with a later refactoring of `run`.
    - Suggested fix: add a unit test with `ManualExecutor` or a thread executor whose sync throws an `Error` once: the first request ends (failed or running), and a second request triggers a second `verifyFolderUnlessSyncedSince` call.

## Verified without findings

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
