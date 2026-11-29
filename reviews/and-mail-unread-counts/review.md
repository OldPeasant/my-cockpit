# Code Review

Date: 2026-11-29

Task: and-mail-unread-counts - Android mail: unread counts in the mailbox picker

Scope: `git diff 875790a457ca27a9a34b7ef0601a11582d46298d 2e7412e29` (round 2, final revision): implementation (69108e3bf), test-writer tests (ce4c90736) and the fix of round-1 finding CR-1 (2e7412e29). Files: Android `mail/list` MailApi.kt, MailModels.kt, MailListViewModel.kt, MailScreen.kt, strings_mail.xml (en/de), tests MailUnreadModelsTest.kt, MailUnreadReloadTest.kt, MailboxPickerUnreadTest.kt.

Requirements:
- tasks/and-mail-unread-counts.md acceptance criteria and its recorded assumption
- AGENTS.md project notes (conventions, lint, i18n, test data)
- reviews/and-mail-unread-counts/fixes.md (claimed fix of CR-1 / TW-1)
- Parent agent notes: round 2 on the final code; Gradle must not be run

Git range:
- Branch: main
- HEAD: 2e7412e29
- Base/start: 875790a457ca27a9a34b7ef0601a11582d46298d
- Commits reviewed: 6 (3 with code or tests; the others touch only tasks/ and reviews/)

Summary: 0 P0, 0 P1, 0 P2, 0 P3

Review method: the full diff and the changed files were read, including `reloadFolders`, `load` and `loadFirstPage` in MailListViewModel.kt and the read-view callbacks in `mail/read/MailReadScreen.kt`. Gradle was not run, as the parent agent asked; test results are taken from fixes.md and tests.md and were not re-run here.

## Round-1 finding CR-1: resolved

CR-1 (TalkBack read the unread count twice on the top-bar mailbox button) is fixed. `UnreadBadge` now takes a nullable `description`; inside its `clearAndSetSemantics` block it sets `contentDescription` only when the description is not null, and it always sets the test tag. The top-bar button passes `null` for its badge (`MailScreen.kt`, the `UnreadBadge(shownUnread, null, MailListTags.UNREAD_SHOWN, ...)` call), so the merged button node carries only "Choose mailbox: Inbox, 3 unread". Picker rows (`UnreadLabel`) and account headers still pass "Name, N unread". The test `assertShownBadge` in MailboxPickerUnreadTest.kt checks both sides: the badge has no `ContentDescription` of its own, and the button's description is exactly one entry, `"Choose mailbox: ..."`. The three changed assertions still cover the count, the All-inboxes sum and the live update, so the test change does not weaken coverage.

## Acceptance criteria check

1. DTO and model: `MailFolderDto.unreadCount: Int = 0` (0 when the field is absent), mapped in `MailFolderDto.toFolder()` and `MailFolderResponse.toFolder()` to `MailFolder.unreadCount`. Tested with and without the field, for a list answer and for the generated response. Met.
2. Picker rows: `badgeCount` is 0 for SENT, DRAFTS and TRASH, and negative counts are clamped to 0. `unreadBadgeText` hides the badge at 0 and shows "999+" above 999. The name is bold while there is a count. Account headers show `inboxUnread`, and "All inboxes" shows `unifiedUnread`. Covered by the model tests and the Compose tests (badge present or absent per role, bold or normal weight, account and sum badges). Met.
3. Top-bar button: `shownUnread` is the folder's badge count, or the unified sum. The badge sits next to the title, which now ellipsizes with `weight(1f, fill = false)` so the badge stays visible. Tested for a folder, for All inboxes, for Sent (no badge) and for a live state change. Met.
4. Live updates: list actions (`perform`, undo) reload folders only when the server did something (`done.isNotEmpty()`). The read-view callbacks `marked` (non-removing actions only), `markSeen` and `removed` reload too. Change events reload through `load(quiet = true)` and `loadFirstPage`, debounced upstream by `MailRefreshTriggers`. `reloadFolders` cancels the previous job and shares `folderGeneration` with `loadFirstPage` and folder edits, so an older answer cannot overwrite a newer one, and a failed reload keeps the counts shown. MailUnreadReloadTest covers swipe, selection read, move, delete, spam, a refused action (no reload), undo, the three read-view callbacks, a removing `marked` (no reload), one change event, a burst of ten events (one reload), and a failed reload. Met.
5. Accessibility and theme: badges set "Name, N unread" through an en/de plural resource. The top-bar badge relies on the button's description (see CR-1). Colors are the `primaryContainer`/`onPrimaryContainer` pair, which Material keeps readable in light and dark theme. Met.
6. Tests: the required areas (DTO parsing with and without `unreadCount`, badge rules, account and All-inboxes sums, reload on change events) are covered by meaningful behavior tests. The tests use fictitious example.org/example.net data and mock only the repository, so the view-model logic and the debounce run for real. Whether `ktlintCheck testDebugUnitTest lintDebug` passes on the final revision was not run in this review. fixes.md records a focused `ktlintCheck testDebugUnitTest` run on `mail.list.*`. The full command, including `lintDebug`, must be in the parent's recorded evidence.

## Observation (not a finding)

The generated `MailFolderResponse` (from `api/openapi.yaml`, owned by the dependency mail-folder-unread-api and unchanged here) declares `unreadCount` as required. Folder create and rename responses parsed through it would fail against a server that predates that API change. The criterion names `MailFolderDto`/`MailFolder`, which do default to 0, and the generated code is outside this task's scope. So this is noted only for the parent, not reported as a finding.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None. Round-1 CR-1 is resolved (see above).

## Review conclusion

No material issues found.
