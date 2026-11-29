---
title: Mail sidebar: unread counts per folder and account
status: done
owner: dell26/agent-1
deps: [mail-folder-unread-api,web-mail-folder-nav]
touches: [web/src/app/features/mail/list]
prio: 2
lease_until: 
releases: 1
extended: 
---
## Goal
Show unread counts in the web mail sidebar, so the user sees where new mail is without opening every
account. Builds on the collapsible account sidebar (web-mail-folder-nav) and the `unreadCount` field of
the folder API (mail-folder-unread-api). Web only.

## Acceptance criteria
- [x] Every selectable folder row with unread messages shows its `unreadCount` as a compact badge at the
      row's end (hidden at 0; "999+" above 999); the folder name gets bold when it has unread mail.
      Sent, Drafts and Trash show no badge.
  - verified (2026-11-29 12:16+0100 by dell26/agent-1): cd web && npm run check -> exit 0, 202 files/5178 tests pass incl. mail-folder-tree.spec.ts badge tests (hidden at 0, 999+, bold class, no badge on Sent/Drafts/Trash/non-selectable) and folderUnread/unreadBadge store tests
- [x] Each account header shows that account's Inbox unread count, also while the account is collapsed,
      and "All inboxes" shows the sum of all accounts' Inbox counts.
  - verified (2026-11-29 12:16+0100 by dell26/agent-1): cd web && npm run check -> pass; mail-folder-tree.spec.ts 'shows each account Inbox count in its header, also while collapsed', 'sum of all Inbox counts on All inboxes' (+999+), store 'sums the Inbox unread counts by account and in total'
- [x] Counts update without a page reload: after read/unread, archive, delete, move or spam actions in the
      list or read view, and when new mail arrives (change events / resync), the badges show the new counts
      within a few seconds. Bursts of events cause one reload, not one per event.
  - verified (2026-11-29 12:21+0100 by dell26/agent-1): cd web && npm run e2e -- e2e/mail-list e2e/phase5 (docker compose e2e stack, GreenMail) -> phase5 demo 6/6 pass (SMTP arrival without reload; read/unread, move, archive, delete, spam); phase1 demo step 5 (GTD tickler, unrelated) failed twice so the mail-list project was skipped; then npm run e2e -- --project=chromium --no-deps e2e/mail-list -> 1 passed (mark read, archive, move, live updates). npm run check -> store spec 'reloads once for a burst of message events and then holds the new counts' (10 events -> 1 reload) passes
- [x] Badges are accessible (the screen-reader label says e.g. "Inbox, 3 unread") and readable in light
      and dark theme.
  - verified (2026-11-29 12:16+0100 by dell26/agent-1): cd web && npm run check -> pass; tree spec checks aria-label 'Inbox, 3 unread' (exact count above 999), badge aria-hidden, header 'All inboxes, 5 unread'. Theme: badge uses --mat-sys-primary/on-primary; compiled web/dist tokens light-dark(#005cbb,#abc7ff) on light-dark(#ffffff,#002f65): WCAG contrast computed 6.46:1 light, 7.74:1 dark (>=4.5). No screenshot taken.
- [x] Vitest tests cover badge display rules, account and "All inboxes" sums, and the refresh on change
      events; `cd web && npm run check` passes.
  - verified (2026-11-29 12:16+0100 by dell26/agent-1): cd web && npm run check -> exit 0 (api:check, lint, 202 files/5178 Vitest tests, prod build); badge rules, sums and burst-refresh tests in mail-folder-tree.spec.ts and mail-folders-store.spec.ts
- ASSUMPTION (2026-11-29 12:09+0100 by dell26/agent-1): The folder store now reloads the whole folder list (debounced 300 ms) on every MAIL_FOLDER event instead of only unknown/created/deleted folders, because the server signals unread-count changes only via MAIL_FOLDER UPDATED; no separate count endpoint.
- ASSUMPTION (2026-11-29 12:09+0100 by dell26/agent-1): Badges are hidden from screen readers; the row's aria-label carries 'Inbox, 3 unread' with the exact count (also above 999). Archive and Spam show badges (only Sent, Drafts, Trash excluded); badge uses Material primary/on-primary tokens for both themes.
- release by dell26/agent-1: Implementation + tests committed (f95c63716). Done: badges/bold/aria in mail-folder-tree.ts, store inboxUnread + reload on every MAIL_FOLDER event, e2e locators fixed (CR-2 by fixer, fixes.md), test-writer tests.md (27 tests, 974 mail tests pass). Left: review.md is for f12eaa871, so the tests added in f95c63716 and the 20510fdd9 e2e fix need a quick delta code-review; then tasks.py verify 1-5 (criterion 4 dark theme: visual check or skip), e2e mail-list + phase5 demo run, quality.json (CR-1 fixed by test-writer tests, CR-2 fixed, CR-3 invalid: prettier requires it), .taskcheck, done.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 78s on 1f0a86705; criteria verified 5/5
