---
title: Mail API: unread count per folder
status: done
owner: dell26/agent-1
deps: []
touches: [server/src/main/kotlin/ch/sonensei/cockpit/mail,api/openapi.yaml,web/src/app/api/generated]
prio: 2
lease_until: 
---
## Goal
The mail folder API returns how many unread messages each folder has, so clients can show unread
counts in the folder sidebar (web task web-mail-unread-counts). Server only, plus the regenerated
`api/openapi.yaml`.

## Acceptance criteria
- [x] `MailFolderResponse` (GET `/api/mail/accounts/{id}/folders` and every other endpoint returning it)
      gets a required `unreadCount: Int`: the number of cached messages in that folder with `seen = false`.
      It is computed with one aggregate query per account's folder list (no N+1, no IMAP round trip);
      folders without messages and non-selectable folders report 0.
  - verified (2026-11-29 10:02+0100 by dell26/agent-1): ./gradlew test --tests '*MailFolderUnreadCountWebTests' -> 7 passed: GET folders reports unread per folder (3 unread/2 read -> 3), empty and non-selectable -> 0, PATCH returns own count; Hibernate statistics: same statement count for 1 and 7 folders (one aggregate query, no IMAP); sync/create also map via MailFolderUnreadCounts
- [x] The count follows changes: after marking read/unread, moving, deleting, archiving or spam-marking
      messages, and after a sync brings new or changed messages, the next folder list returns the new
      count, and a `MAIL_FOLDER` change event is published for each affected folder (reuse existing events
      where they already fire; add them only where missing) so clients know to reload.
  - verified (2026-11-29 10:02+0100 by dell26/agent-1): MailFolderUnreadCountGreenMailTests (./gradlew integrationTest --tests '*MailFolderUnreadCountGreenMailTests', GreenMail) -> 5 passed: READ/UNREAD 3->1->2->0, ARCHIVE/SPAM/DELETE move counts, sync of new mail and external seen flag; each publishes MAIL_FOLDER UPDATED for affected folders (existing events reused, none added)
- [x] `api/openapi.yaml` is regenerated (see `api/README.md`) and the generated web client
      (`web/src/app/api/generated/`) is regenerated with `npm run api:gen`; web still compiles and
      `cd web && npm run check` passes.
  - verified (2026-11-29 10:01+0100 by dell26/agent-1): cd server && ./gradlew updateOpenApi -> api/openapi.yaml +unreadCount (required); cd web && npm run api:gen -> mail-folder-response.ts regenerated; web fixtures updated; cd web && npm run check -> exit 0, 202 files / 5115 tests passed
- [x] Tests cover the count (unread/read mix, empty folder, several folders and accounts) and its change
      after a read/unread action; `cd server && ./gradlew check` passes.
  - verified (2026-11-29 10:03+0100 by dell26/agent-1): MailFolderUnreadCountWebTests (unread/read mix, empty, non-selectable, several folders, two accounts, seen flip, single query) via ./gradlew test --tests '*MailFolderUnreadCount*' -> 7 passed; GreenMail READ/UNREAD action test via integrationTest -> 5 passed; cd server && ./gradlew check -> 5350 tests, 0 failed, lint clean

## Notes
- The count reflects the local cache, not the whole server mailbox: messages older than the synced window
  are not counted. Record this as an assumption; an IMAP `STATUS (UNSEEN)` count is a possible later step.
- Android does not need to change; the new field is additive.
- ASSUMPTION (2026-11-29 09:50+0100 by dell26/agent-1): unreadCount counts only the local cache (located rows with seen=false, i.e. the synced window), not the whole server mailbox; an IMAP STATUS (UNSEEN) count is a possible later step
- ASSUMPTION (2026-11-29 09:50+0100 by dell26/agent-1): No new MAIL_FOLDER events were added: MailActionService (read/unread, move, delete, archive, spam, GTD archive) and MailHeaderSyncService (new/changed/removed rows incl. seen flag changes) already publish one per affected folder
- done by dell26/agent-1: `sh scripts/check.sh` passed in 76s on 5212cdd10; criteria verified 4/4
