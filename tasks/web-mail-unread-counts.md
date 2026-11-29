---
title: Mail sidebar: unread counts per folder and account
status: in_progress
owner: dell26/agent-1
deps: [mail-folder-unread-api,web-mail-folder-nav]
touches: [web/src/app/features/mail/list]
prio: 2
lease_until: 2026-11-29T11:28:17Z
---
## Goal
Show unread counts in the web mail sidebar, so the user sees where new mail is without opening every
account. Builds on the collapsible account sidebar (web-mail-folder-nav) and the `unreadCount` field of
the folder API (mail-folder-unread-api). Web only.

## Acceptance criteria
- [ ] Every selectable folder row with unread messages shows its `unreadCount` as a compact badge at the
      row's end (hidden at 0; "999+" above 999); the folder name gets bold when it has unread mail.
      Sent, Drafts and Trash show no badge.
- [ ] Each account header shows that account's Inbox unread count, also while the account is collapsed,
      and "All inboxes" shows the sum of all accounts' Inbox counts.
- [ ] Counts update without a page reload: after read/unread, archive, delete, move or spam actions in the
      list or read view, and when new mail arrives (change events / resync), the badges show the new counts
      within a few seconds. Bursts of events cause one reload, not one per event.
- [ ] Badges are accessible (the screen-reader label says e.g. "Inbox, 3 unread") and readable in light
      and dark theme.
- [ ] Vitest tests cover badge display rules, account and "All inboxes" sums, and the refresh on change
      events; `cd web && npm run check` passes.
- ASSUMPTION (2026-11-29 12:09+0100 by dell26/agent-1): The folder store now reloads the whole folder list (debounced 300 ms) on every MAIL_FOLDER event instead of only unknown/created/deleted folders, because the server signals unread-count changes only via MAIL_FOLDER UPDATED; no separate count endpoint.
- ASSUMPTION (2026-11-29 12:09+0100 by dell26/agent-1): Badges are hidden from screen readers; the row's aria-label carries 'Inbox, 3 unread' with the exact count (also above 999). Archive and Spam show badges (only Sent, Drafts, Trash excluded); badge uses Material primary/on-primary tokens for both themes.
