---
title: Web mail: Refresh button and automatic check of stale folders
status: done
owner: dell26/agent-1
deps: [mail-folder-sync-now]
touches: [web/src/app/features/mail/list]
prio: 2
lease_until: 
---
## Goal
A refresh in the web mail list that makes the server check the shown folder against the mail server now
(endpoint from mail-folder-sync-now), and an automatic check when a stale folder is opened. Web only.

## Acceptance criteria
- [x] The mail list toolbar has a Refresh button (icon + accessible name/tooltip "Refresh"; spinning/disabled
      while the check runs). It calls the folder sync endpoint for the shown folder, or the all-Inboxes sync for
      "All inboxes", then reloads the list keeping selection where the messages still exist and the scroll position.
      A 202 (still running) shows the list as is and the change event reloads it when the sync ends.
  - verified (2026-11-29 18:29+0100 by dell26/agent-1): Implemented in mail-list-sync.ts/mail-list-page.html (Refresh icon button, aria-label+title Refresh, .spinning + aria-disabled while running; syncFolder for a folder, syncInboxes for All inboxes; store.refresh keeps selection/cursor/scroll; 202 -> no reload, change event reloads). npx ng test --watch=false --include='src/app/features/mail/list/*.spec.ts' (from web/) -> 601 passed, incl. page tests for button states, sync per type, reload keeping selection/scroll, 202 + change event
- [x] Opening a folder (or "All inboxes") whose `lastSyncedAt` is older than 60 s (or unknown) starts the same check
      in the background once, without blocking the list from showing the cached messages; the Inbox (live via IDLE)
      is included only if older than that threshold too. No check while a search is shown.
  - verified (2026-11-29 18:29+0100 by dell26/agent-1): MailListSync.checkIfStale via page effect: >60 s or missing lastSyncedAt, once per opened list, queued if another check runs, skipped while searching, All inboxes only if some Inbox is stale; ng test mail list specs -> 601 passed (tests: fires once, not for fresh folders incl. Inbox, 60 s boundary, search, queued switch TW-1)
- [x] Failures show the existing error notification with the server's reason (for "All inboxes": which accounts
      failed); the cached list stays.
  - verified (2026-11-29 18:29+0100 by dell26/agent-1): ApiError.userMessage via NotificationService.error, All inboxes failures named by account email + detail, cached list kept; ng test mail list specs -> error display tests pass (601 passed)
- [x] Vitest tests cover button states, the sync call per mailbox type, reload after success, 202 handling, the
      automatic stale check (fires once, not for fresh folders) and error display; `cd web && npm run check` passes.
  - verified (2026-11-29 18:29+0100 by dell26/agent-1): Vitest: mail-list-page.spec.ts, mail-list-sync.spec.ts, mail.service.spec.ts cover all named cases; npm run test:ci -> 5243 passed; npm run check / sh scripts/check.sh result recorded in quality.json
- ASSUMPTION (2026-11-29 18:10+0100 by dell26/agent-1): Automatic stale check also reports failures via the error notification (same as Refresh) and spins the Refresh button while it runs; once per opened list (folder id or All inboxes), re-armed when the user switches lists.
- ASSUMPTION (2026-11-29 18:10+0100 by dell26/agent-1): All inboxes auto check calls the all-Inboxes sync if at least one account's Inbox is stale (>60 s or never synced); a fresh Inbox is then checked too, since the endpoint syncs all at once. On 202 the list is not refetched (per criterion); the server sends no event when nothing changed.
- ASSUMPTION (2026-11-29 18:24+0100 by dell26/agent-1): A check that finishes after the user switched lists neither reloads nor reports its errors (no context which folder); Refresh is disabled while search results are shown instead of re-running the search.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 83s on 9f84bf826; criteria verified 4/4
