---
title: Android mail: collapsible accounts in the mailbox picker
status: done
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/mail/list]
prio: 2
lease_until: 
---
## Goal
Less scrolling in the Android mail mailbox picker (`MailboxPicker` in
`android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailScreen.kt`): today the dropdown lists every
folder of every account, so reaching a folder of a later account takes a lot of scrolling. Accounts become
collapsible, one open at a time, matching the web sidebar (web-mail-folder-nav), except that tapping an
account does not navigate, because the dropdown closes on every navigation. Android only.

## Acceptance criteria
- [x] Each account in the dropdown is a header row (account label, expand/collapse chevron, the existing
      "new folder" button) that reads as a section header. Its folders are shown only while it is open;
      at most one account is open.
  - verified (2026-11-29 11:28+0100 by dell26/agent-1): MailboxPickerAccountsTest (header row with label/chevron/new-folder button, heading semantics; folders only for open account, one open) run via ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.mail.list.*' -> 384 passed, 0 failed
- [x] Tapping a closed account opens it in place and closes the others; the dropdown stays open and
      nothing is navigated. Tapping the open account closes it. The header row has role/state semantics
      (expanded/collapsed) for TalkBack and a touch target of at least 48dp.
  - verified (2026-11-29 11:28+0100 by dell26/agent-1): MailboxPickerAccountsTest: tap opens in place/closes others, no select call, dropdown stays open; tap open closes; Role.Button + stateDescription Expanded/Collapsed + expand/collapse actions + assertHeightIsAtLeast(48.dp); German states in MailFolderManageGermanTest -> all pass (Robolectric, cd android && ./gradlew testDebugUnitTest)
- [x] Each time the dropdown opens, the account of the shown folder is open; with "All inboxes" shown, the
      last opened account is open (none the first time). "All inboxes" stays at the top. Choosing a folder,
      the folder overflow actions (new subfolder, rename, delete) and the move dialog work as before.
  - verified (2026-11-29 11:28+0100 by dell26/agent-1): MailboxPickerAccountsTest (auto-open shown folder's account, last opened with All inboxes, none first time) + MailboxPickerAccountActionsTest (new folder, subfolder/rename/delete still work) + existing MailFolderManage*/MailActions*/move dialog tests -> all pass in ./gradlew testDebugUnitTest
- [x] Unit/Compose tests cover expand/collapse, one-open-at-a-time, the auto-open on dropdown open, and
      that tapping an account header does not navigate;
      `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` passes.
  - verified (2026-11-29 11:28+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug on 6739e95c -> BUILD SUCCESSFUL in 4m 26s
- ASSUMPTION (2026-11-29 11:15+0100 by dell26/agent-1): Mailbox picker: 'last opened account' = the last account the user opened or that was auto-opened for a shown folder; if the user collapsed it, it still reopens next time All inboxes is shown. Remembered per screen via rememberSaveable (not persisted across app restarts).
- ASSUMPTION (2026-11-29 11:15+0100 by dell26/agent-1): Account header semantics: Role.Button + heading + stateDescription Expanded/Collapsed (new strings mail_account_expanded/collapsed in strings_mail_folders.xml, en+de, outside touches) + expand/collapse actions; existing mail tests that open folders from All inboxes now tap the account header first.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 100s on 0e47c3d12; criteria verified 4/4
