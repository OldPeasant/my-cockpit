---
title: Android mail: unread counts in the mailbox picker
status: done
owner: dell26/agent-1
deps: [mail-folder-unread-api]
touches: [android/app/src/main/java/ch/sonensei/cockpit/mail/list]
prio: 2
lease_until: 
---
## Goal
Show unread counts in the Android mail mailbox picker (`MailboxPicker` in
`android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailScreen.kt`), so the user sees where new mail
is without opening every folder. Uses the `unreadCount` field of the folder API (mail-folder-unread-api);
same display rules as the web (web-mail-unread-counts). Android only.

## Acceptance criteria
- [x] `MailFolderDto` / `MailFolder` read `unreadCount` (default 0 when absent, so older servers still work).
  - verified (2026-11-29 11:55+0100 by dell26/agent-1): MailUnreadModelsTest (JSON parse of MailFolderDto/MailFolderListDto with and without unreadCount -> 0 default; MailFolderResponse mapping) via ./gradlew testDebugUnitTest -> 10/10 pass
- [x] In the picker dropdown, every selectable folder with unread messages shows its count as a compact
      badge at the row's end (hidden at 0; "999+" above 999) and its name in bold; Sent, Drafts and Trash
      show no badge. Each account label shows that account's Inbox unread count, and "All inboxes" shows the
      sum of all accounts' Inbox counts.
  - verified (2026-11-29 11:55+0100 by dell26/agent-1): MailboxPickerUnreadTest (Compose: folder badges, hidden at 0 and for Sent/Drafts/Trash, bold names, account Inbox count, All inboxes sum) + MailUnreadModelsTest (999 / 999+) via ./gradlew testDebugUnitTest -> pass
- [x] The picker button in the top bar shows the unread count of the shown mailbox (the folder, or the
      "All inboxes" sum) next to its title.
  - verified (2026-11-29 11:55+0100 by dell26/agent-1): MailboxPickerUnreadTest top-bar button tests (UNREAD_SHOWN badge, folder count and All inboxes sum, description read once) -> pass
- [x] Counts update without leaving the screen: after read/unread, archive, delete, move or spam actions,
      and when mail change events arrive (`FollowMailChanges`), the folders are reloaded and the badges
      show the new counts; bursts of events cause one reload.
  - verified (2026-11-29 11:55+0100 by dell26/agent-1): MailUnreadReloadTest (folders reloaded after swipe archive/delete, selection read/move/spam, undo, markSeen/marked/removed from read view, and on change events; burst of 10 events -> one reload; refused action -> no reload) via ./gradlew testDebugUnitTest -> 10/10 pass
- [x] Badges have content descriptions (e.g. "Inbox, 3 unread") and are readable in light and dark theme.
  - verified (2026-11-29 11:55+0100 by dell26/agent-1): MailboxPickerUnreadTest asserts content descriptions 'Inbox, 3 unread' (en, de plurals added) -> pass; light/dark readability checked by code only: badge uses theme primaryContainer/onPrimaryContainer pair (no screenshot run)
- [x] Unit/Compose tests cover DTO parsing (with and without `unreadCount`), badge rules, the account and
      "All inboxes" sums, and the reload on change events;
      `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` passes.
  - verified (2026-11-29 11:55+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug on 2e7412e29 -> BUILD SUCCESSFUL, 5883 tests pass, lint clean
- ASSUMPTION (2026-11-29 11:34+0100 by dell26/agent-1): Web display rules (web-mail-unread-counts) not implemented yet; Android follows the task text: pill badge in primaryContainer colors, bold name, account label shows Inbox count, picker reloads folders after list actions and read-view mark/seen/remove; the 999+ badge's TalkBack text keeps the exact number.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 98s on a6a6ae982; criteria verified 6/6
