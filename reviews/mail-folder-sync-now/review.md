# Code Review

Date: 2026-11-29

Task: mail-folder-sync-now - Mail API: check a folder against the mail server now

Scope: task commits on top of base 53c143fc6, server and api changes (`git diff 53c143fc6..HEAD -- server api`); the regenerated client under `web/src/app/api/generated/` was only checked for consistency with `api/openapi.yaml`. Committed changes only. Gradle was not run (parallel test-writer build).

Requirements:
- tasks/mail-folder-sync-now.md (acceptance criteria and the recorded debounce/response-shape assumption)
- AGENTS.md project notes (Problem Details, regenerated API, logging rules)
- Existing conventions in `mail/api/MailFolderResync.kt`, `mail/api/MailConnectionAdvice.kt`, `core/web/ProblemDetailsAdvice.kt`, `mail/sync/MailHeaderSyncService.kt`

Git range:
- Branch: main
- HEAD: 883546306fe7f44f42cd6161e8fab7a8ef123c87
- Base/start: 53c143fc661cd2a69e6c07230c3d2c0e167208da
- Commits reviewed: 2 code commits (cdb7041e5, 883546306; rebased from d23d6cd6a and 626c24857 with identical code, the two other commits in range only touch `tasks/`)

Summary: 0 P0, 0 P1, 0 P2, 3 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | A thrown Error leaves the folder's future in the coalescing map forever**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/mail/api/MailFolderSyncNow.kt:144`
    - Category: Correctness
    - Problem: `run` removes the future from `running` and completes it only in the success path and in `catch (e: Exception)`. A `Throwable` that is not an `Exception` (for example `StackOverflowError`, `NoClassDefFoundError`, `OutOfMemoryError` in the sync) skips both, so the entry stays in `running` and the future never completes.
    - Why it matters: every later request for that folder joins the dead future through `computeIfAbsent` and answers 202 after 15 s, and that folder is never checked again through this endpoint until the server restarts. Rare, but the failure mode is permanent and silent.
    - Suggested fix: do the `running.remove(folderId, future)` in a `finally` block and complete the future exceptionally for any `Throwable` (rethrowing `Error` afterwards if wanted).

- [ ] **CR-2 | 202 docs promise a MAIL_FOLDER event that is not sent when the check changes nothing**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/mail/api/MailFolderSyncController.kt:37` (also `api/openapi.yaml` description of `syncMailFolder`)
    - Category: Integration
    - Problem: the operation description says that after a 202 "the usual `MAIL_FOLDER` change event announces the result". `MailHeaderSyncService.announce` publishes only when `created + updated + removed > 0`, so a background check that finds nothing new sends no event, and also none when it fails.
    - Why it matters: the clients built on this (web-mail-refresh, and-mail-refresh) may wait for the event to clear a "checking" state or to refresh `lastSyncedAt`, which then stays stale or spins in the common case of an unchanged folder.
    - Suggested fix: state in the description that the event comes only when the folder content changed (clients should stop waiting after a timeout or re-read the folder), or publish the folder event after every sync-now check.

- [ ] **CR-3 | A background check that fails after the 202 is not logged at all**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/mail/api/MailFolderSyncNow.kt:144-146`
    - Category: Quality
    - Problem: failures are logged only in `failure()`, which runs inside `await` for a request still waiting. When the wait timed out (202), the later `completeExceptionally` is observed by nobody, so a connection failure or unexpected exception of that check leaves no trace, unlike `MailFolderResync.run`, which logs every failure.
    - Why it matters: diagnosing "the check never arrived" after a 202 is not possible from the logs.
    - Suggested fix: log in `run`'s catch block (INFO with the `MailConnectionError` for connection failures, WARN with the class name otherwise, cause at DEBUG, as in `MailFolderResync`) and keep `failure()` for the mapping only.

## Verified without findings

- Coalescing: `computeIfAbsent` plus `created` capture starts exactly one check per folder; `run` removes its own entry (`remove(key, value)`) before completing, so a request arriving in that gap starts a new check that is then skipped by the debounce (the just-written `lastSyncedAt` is within `since`). No request is lost, and rejected submissions remove and fail their future.
- Locking: `verifyFolderUnlessSyncedSince` checks `lastSyncedAt` while holding the same per-folder `ReentrantLock` that `sync` (re-entrantly) takes, and all other header sync callers (`MailPushService` poll/IDLE, `MailFolderResync`, `DraftService`, `syncAccount`) go through that lock, so a sync-now never runs in parallel with another sync of the folder and a running poll/IDLE sync is waited for and counts. `since` and `lastSyncedAt` use the same injected `Clock`.
- Error mapping: unknown folder -> `NotFoundException` (404); `\Noselect` -> `InvalidRequestException` (400); malformed UUID -> 400 by Spring's type-mismatch handling; `MailConnectionException` is rethrown unchanged and mapped by `MailConnectionAdvice` (502, 503 for `POOL_EXHAUSTED`, `errorCode` set); `RemoteFolderNotFoundException` -> 404. IMAP `MessagingException`s inside `ImapRemoteMailbox.withFolder` are wrapped as `MailConnectionException`, so mail-server failures do not reach the 500 catch-all.
- Inboxes endpoint: one shared 15 s deadline, per-account failures collected in `failures` with `errorCode`/`detail` without leaking server responses; 202 when any check is pending, matching the recorded assumption.
- `MailFolderResponse.lastSyncedAt` already existed; making `MailFolder.toResponse` internal is the minimal change to reuse it.
- `api/openapi.yaml` matches the controller annotations, and the generated client adds `syncMailFolder`, `syncMailInboxes`, `MailInboxesSyncResponse` and `MailInboxSyncFailure` consistently.
- Logging: only ids, error codes and exception class names at INFO/WARN; no credentials or mail content.

## Notes

- The reviewed commits contain no tests; criterion 6 (deleted/new message visible after the call, coalescing, 404/400, connection failure mapping) depends on the tests the test-writer is adding in parallel. Those tests were not part of this review and should be checked against criterion 6 on the final revision.
- The debounce counts any finished sync, including non-verified poll/IDLE syncs, so within 5 s of such a sync the UID-set comparison of `verifyFolder` is skipped. This is the documented assumption of the task, not a finding.

## Review conclusion

No material issues found.
