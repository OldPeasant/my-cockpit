---
title: Android mail: pull-to-refresh and automatic check of stale folders
status: done
owner: dell26/agent-1
deps: [mail-folder-sync-now]
touches: [android/app/src/main/java/ch/sonensei/cockpit/mail/list]
prio: 2
lease_until: 
---
## Goal
Pull-to-refresh on the Android mail list that makes the server check the shown mailbox against the mail server
now (endpoint from mail-folder-sync-now), plus an automatic check when a stale folder is opened. Android only.

## Acceptance criteria
- [x] The mail list supports pull-to-refresh (Material 3 `PullToRefreshBox` or equivalent): it calls the folder
      sync endpoint for the shown folder, or the all-Inboxes sync for "All inboxes", shows the refresh indicator
      while it runs, then reloads the first page. A 202 (still running) ends the indicator and the change event
      (`FollowMailChanges`) reloads the list when the sync ends. TalkBack: a refresh action is reachable without
      the gesture (e.g. a custom accessibility action or an overflow menu item "Refresh").
  - verified (2026-11-29 18:05+0100 by dell26/agent-1): android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug at 684217892 -> BUILD SUCCESSFUL, 0 failures; MailListRefreshScreenTest (PullToRefreshBox swipeDown, indicator, TalkBack custom action Refresh) + MailListRefreshViewModelTest (folder sync vs all-inboxes sync, reload after Ok, 202 ends indicator without reload, FollowMailChanges reload) pass
- [x] Opening a mailbox whose `lastSyncedAt` is older than 60 s (or unknown) starts the same check in the background
      once, while the cached messages are shown; not while search results are shown.
  - verified (2026-11-29 18:05+0100 by dell26/agent-1): android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug at 684217892 -> BUILD SUCCESSFUL, 0 failures; MailListRefreshViewModelTest + StaleCheckRaceTest (8 tests): lastSyncedAt older than 60s or null starts one background check with cached list shown, fresh folder none, search results none, same opening not rechecked, mailbox switch races pass
- [x] Failures show the existing snackbar/error with the server's reason (for "All inboxes": which accounts failed);
      the cached list stays. Offline: the refresh ends with the existing offline message.
  - verified (2026-11-29 18:05+0100 by dell26/agent-1): android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug at 684217892 -> BUILD SUCCESSFUL, 0 failures; MailListRefreshViewModelTest/MailSyncRepositoryTest: folder errorCode shown, All inboxes failures listed per account address, cached list kept, Offline ends refresh with offline message
- [x] `MailFolderDto` reads `lastSyncedAt` (absent -> treated as stale, so older servers still work).
  - verified (2026-11-29 18:05+0100 by dell26/agent-1): android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug at 684217892 -> BUILD SUCCESSFUL, 0 failures; MailSyncModelsTest + MailSyncRepositoryTest: MailFolderDto decodes lastSyncedAt, absent -> null -> treated as stale
- [x] Unit/Compose tests cover the refresh call per mailbox type, indicator state, reload after success, 202, the
      automatic stale check and errors; `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` passes.
  - verified (2026-11-29 18:05+0100 by dell26/agent-1): android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug at 684217892 -> BUILD SUCCESSFUL (full Android suite, ktlint, lint); focused mail.list run with coverage: 474 tests in 50 classes pass, changed lines 93.6% covered (reviews/and-mail-refresh/tests.md)
- ASSUMPTION (2026-11-29 17:33+0100 by dell26/agent-1): The automatic stale check (cache older than 60 s or unknown) runs silently: its failures show nothing, only pull-to-refresh shows the server's reason; it runs after each non-change-event load of a mailbox (opening, resume, Retry), once per load.
- ASSUMPTION (2026-11-29 17:33+0100 by dell26/agent-1): Sync failures show the raw server errorCode (e.g. AUTH_FAILED), for All inboxes prefixed by the account address; a 502/503 on a single folder is a failure of its account, other 4xx show the generic load error. 202 ends the indicator without a reload (the change event reloads).
- done by dell26/agent-1: `sh scripts/check.sh` passed in 101s on ff5a64e8e; criteria verified 5/5
