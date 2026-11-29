# Code Review

Date: 2026-11-29

Task: and-mail-unread-counts - Android mail: unread counts in the mailbox picker

Scope: `git diff 875790a457ca27a9a34b7ef0601a11582d46298d bc5fe84ed` (Android `mail/list`: MailApi.kt, MailModels.kt, MailListViewModel.kt, MailScreen.kt, strings_mail.xml en/de)

Requirements:
- tasks/and-mail-unread-counts.md acceptance criteria
- AGENTS.md project notes (conventions, lint, i18n)
- Parent agent notes: change events reload accounts through load() and loadFirstPage(); MailRefreshTriggers debounces bursts (1 s)

Git range:
- Branch: main
- HEAD: bc5fe84ed
- Base/start: 875790a457ca27a9a34b7ef0601a11582d46298d
- Commits reviewed: 1

Summary: 0 P0, 0 P1, 0 P2, 1 P3

Review method: the diff and the changed files were read; Gradle was not run, as the parent agent asked (another process uses the build directory). Callers of `markSeen`, `removed` and `marked` in `mail/read/MailReadScreen.kt` were checked to confirm they fire after the server has done the change.

## Acceptance criteria check

1. DTO and model: `MailFolderDto.unreadCount: Int = 0` (default when the field is absent), mapped to `MailFolder.unreadCount` in both `MailFolderDto.toFolder()` and `MailFolderResponse.toFolder()`. Met.
2. Picker rows: `UnreadLabel` makes the name bold and shows `UnreadBadge` at the row's end when `badgeCount > 0`. `badgeCount` is 0 for SENT, DRAFTS and TRASH. `unreadBadgeText` hides the badge at 0 and shows "999+" above 999. Account headers show `inboxUnread`, and "All inboxes" shows `unifiedUnread` (the sum of the Inbox counts). Met.
3. Top-bar button: `shownUnread` gives the folder's badge count, or the unified sum, and the badge sits next to the title. Met.
4. Live updates: `perform` (archive, delete, spam, move, read/unread on swipe or selection) and `unmark` call `reloadFolders()` after a server success. The read-view callbacks (`marked`, `markSeen`, `removed`) do too. Change events go through `load(quiet = true)` and then `loadFirstPage`, which reloads the accounts, and bursts are debounced upstream. `reloadFolders` and `loadFirstPage` share `folderGeneration`, so an older snapshot cannot overwrite a newer one. Met.
5. Accessibility and theme: each badge uses `clearAndSetSemantics` with the plural description "Name, N unread" (en/de). Colors are the `primaryContainer`/`onPrimaryContainer` pair, which stays readable in light and dark theme. Met. One small duplication is listed as CR-1.
6. Tests: this commit adds no tests. Per the AGENTS.md quality workflow, the test-writer step supplies them. The `ktlintCheck testDebugUnitTest lintDebug` run was not part of this read-only review. This is left to the parent's evidence and not reported as a finding.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | TalkBack reads the unread count twice on the top-bar mailbox button**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/mail/list/MailScreen.kt:915` (with `UnreadBadge` at line 925)
    - Category: Quality
    - Problem: The `TextButton` sets `contentDescription = "$choose: $titleDescription"`, and `titleDescription` already contains "Title, N unread". The `UnreadBadge` inside the button also sets its own `contentDescription` (the same "Title, N unread"). A Material button merges its descendants' semantics, and Compose merges `ContentDescription` by joining the lists. So the button's accessibility node ends up as "Choose mailbox: Inbox, 3 unread, Inbox, 3 unread". The dropdown rows and account headers do not have this problem, because there the parent sets no description of its own.
    - Why it matters: Screen-reader users hear the count twice, which is noisy and goes against the "Inbox, 3 unread" wording the criterion asks for.
    - Suggested fix: Leave the badge in the top-bar button out of the semantics tree. For example, give `UnreadBadge` an option to set only the test tag there (`clearAndSetSemantics { testTag = tag }`), or use the plain title in the button's own description. Keep the `UNREAD_SHOWN` tag so tests can still find the badge.

## Review conclusion

No material issues found.
