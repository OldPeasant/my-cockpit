---
title: Mail API: check a folder against the mail server now
status: done
owner: dell26/agent-1
deps: [mail-action-vanished-npe]
touches: [server/src/main/kotlin/ch/sonensei/cockpit/mail,server/src/test/kotlin/ch/sonensei/cockpit/mail,api/openapi.yaml,web/src/app/api/generated]
prio: 2
lease_until: 
---
## Goal
Let clients force an immediate check of a mail folder against the mail server, so messages deleted or moved
elsewhere (or new ones) show up now instead of at the next poll (non-Inbox folders are polled every 5 min,
`MailPushProperties.pollInterval`). Server + regenerated API; the web (web-mail-refresh) and Android
(and-mail-refresh) use it.

## Acceptance criteria
- [x] New endpoint (e.g. `POST /api/v1/mail/folders/{id}/sync`) runs a verified sync of that folder
      (`MailHeaderSyncService.verifyFolder`: new messages, flag changes, expunged messages by UID set) and
      answers when it finished (200 with the folder incl. `lastSyncedAt`), or 202 if it did not finish within
      a bounded wait (e.g. 15 s; the sync continues in the background and the usual `MAIL_FOLDER` change event
      announces the result). Unknown folder -> 404; non-selectable folder -> 400; mail-server failure -> a
      Problem Details error with the existing connection error code (`MailConnectionError`), no 500.
  - verified (2026-11-29 17:23+0100 by dell26/agent-1): MailFolderSyncNowGreenMailTests via server/gradlew -p server integrationTest (GreenMail; 200 with lastSyncedAt after verified sync, 404 unknown, 400 Noselect, 502 CONNECTION_FAILED with GreenMail stopped) + MailFolderSyncNowTests/ControllerTests (202 after 15 s wait, 503 POOL_EXHAUSTED) via gradlew test --tests 'ch.sonensei.cockpit.mail.*' -> 6 + 1546 passed
- [x] A way to check all Inboxes at once for "All inboxes" (e.g. `POST /api/v1/mail/inboxes/sync`, same wait
      semantics, one account failing does not fail the others; the response says which accounts failed).
  - verified (2026-11-29 17:23+0100 by dell26/agent-1): MailFolderSyncControllerTests + GreenMail tests for POST /mail/inboxes/sync (unreachable account listed in failures, others succeed, 202 when pending) via gradlew test/integrationTest -> passed
- [x] Concurrent requests for the same folder (double click, web + phone, a poll or IDLE sync already running)
      coalesce into one sync instead of queueing several; repeated requests within a few seconds of a finished
      sync return its result without contacting the mail server again (record the chosen debounce with
      `tasks.py assume`). It uses the existing pool/locking, so it can't run in parallel with the header sync
      of the same folder.
  - verified (2026-11-29 17:23+0100 by dell26/agent-1): MailFolderSyncNowTests (3 requests -> one queued sync; 4 threads -> verify called once; error path restarts), MailHeaderSyncServiceTests (waits for running sync under folder lock), GreenMail 5 s debounce test (no server contact) via gradlew test/integrationTest -> passed; debounce 5 s recorded as assumption
- [x] `MailFolderResponse` exposes `lastSyncedAt` (if not already), so clients can decide whether a folder
      is stale (used for the automatic check when a folder is opened).
  - verified (2026-11-29 16:58+0100 by dell26/agent-1): grep MailFolderResponse in api/openapi.yaml -> lastSyncedAt (date-time) present (already existed; returned by the new sync endpoints too)
- [x] `api/openapi.yaml` and `web/src/app/api/generated/` regenerated (see `api/README.md`); web still compiles.
  - verified (2026-11-29 16:58+0100 by dell26/agent-1): server/gradlew -p server updateOpenApi; npm --prefix web run api:gen -> openapi.yaml + generated client updated (sync-mail-folder.ts, sync-mail-inboxes.ts); npm --prefix web run api:check -> up to date; npm --prefix web run build -> success (only pre-existing budget warnings)
- [x] Tests (GreenMail or existing sync test setup) cover: a message deleted on the server disappears after the
      endpoint returns, a new one appears, coalescing of concurrent requests, 404/400, connection failure
      mapping; `cd server && ./gradlew check` passes.
  - verified (2026-11-29 17:23+0100 by dell26/agent-1): server/gradlew -p server integrationTest --tests MailFolderSyncNowGreenMailTests -> 6 passed (deleted msg gone, new msg appears, 404/400, 502 mapping); unit coalescing tests pass; sh scripts/check.sh (incl. server ./gradlew check) -> all checks passed
- ASSUMPTION (2026-11-29 16:57+0100 by dell26/agent-1): Debounce 5 s: a folder whose last sync (any: poll, IDLE, check) finished within 5 s before a sync-now request, or while the request waited for the folder lock, is answered without contacting the server; wait 15 s, then 202 with the folder as it is. /inboxes/sync returns {items, pending (accountIds), failures [{accountId, folderId, errorCode, detail}]}, 202 when any pending.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 80s on 0fe4dec13; criteria verified 6/6
