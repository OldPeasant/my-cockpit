# Code Review

Date: 2026-11-29

Task: mail-folder-unread-api - Mail API: unread count per folder

Scope: round 2, the whole task diff `git diff 2cf51bbf8..8ccb82b9b` (final code), with a focus on the round 1 findings CR-1 (Android fixture) and CR-2 (no real-action test).

Requirements:
- `tasks/mail-folder-unread-api.md` acceptance criteria, notes and the two recorded assumptions (local-cache count; existing `MAIL_FOLDER` events reused)
- SPEC.md (mail actions and API conventions), docs/ARCHITECTURE.md, AGENTS.md project notes (generated API files, module conventions, `.taskcheck` = `scripts/check.sh`)
- Parent instructions: verify CR-1 and CR-2, review the final diff, do not run Gradle
- Round 1 report (previous content of this file), `reviews/mail-folder-unread-api/tests.md`, `reviews/mail-folder-unread-api/fixes.md`

Git range:
- Branch: main
- HEAD: 8ccb82b9b63cf1042af64931cee0fcbf2925c7bc
- Base/start: 2cf51bbf832ab6c1558ebe574f190617930bf93b
- Commits reviewed: 5 (6700f088f, 10851a5dd, 61cc89474 review only, 6cbff56f9, 8ccb82b9b); working tree clean

Summary: 0 P0, 0 P1, 0 P2, 0 P3

Gradle was not run for this review (a parallel helper may be using it). Test results are taken from `tests.md` (server `./gradlew check jacocoTestReport` 5350 tests passed; `integrationTest --tests '*MailFolderUnreadCountGreenMailTests'` 5 passed) and `fixes.md` (`cd android && ./gradlew ktlintCheck testDebugUnitTest` passed).

## Round 1 findings

- CR-1 (Android fixture does not compile): resolved. `MailFolderManageModelsTest.kt:51` now passes `unreadCount = 0` to the generated `MailFolderResponse`, and the JSON fixture in `MailFolderManageRepositoryTest.kt:39` now carries `"unreadCount":0`, which the generated kotlinx client needs to decode the create-folder answer. A grep of `android/app/src` finds no other construction of `MailFolderResponse`. The remaining folder JSON fixture in `MailRepositoryTest.kt:59` decodes into the hand-written `MailFolderDto` of `MailApi.kt` (the folder list call, `MailApi.folders`), not the generated model, so it does not need the field (it already lacks the required `roleOverridden` as well). Android production code only maps the response (`MailModels.kt:170`) and is unchanged, matching the task note.
- CR-2 (count change not tested through a real action): resolved. `MailFolderUnreadCountGreenMailTests.kt` (`@ExternalTest`, runs in `integrationTest`) calls `POST /api/v1/mail/messages/actions` against GreenMail and checks the next GET of the folder list after READ/UNREAD (3, 1, 2, 0), ARCHIVE, SPAM, DELETE and delete-from-Trash, plus a sync that brings new messages and a `\Seen` flag set by another IMAP client, and the folder list returned by `POST /folders/sync`. Each step asserts a `MAIL_FOLDER` UPDATED change event for every affected folder (source and target of moves) via `@RecordApplicationEvents`. The action results are asserted `ok`, so a silently failed action cannot pass.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Verified without findings

- Criterion 1: `MailMessageRepository.countUnreadByFolder` (`MailRepositories.kt`) is one JPQL aggregate grouped by `folderId` for one account, filtered on `folderId is not null and uid is not null and seen = false`, consistent with the located-row semantics of the message list. `MailFolderUnreadCounts.of(accountId, folders)` calls it once per list and does no IMAP access; empty folders (absent from the map) and non-selectable folders report 0. Every endpoint returning `MailFolderResponse` sets the field: GET folders and POST folders/sync through `toListResponse` (one query), PATCH folder and POST create through `unreadCounts.of(folder)`; no other server construction exists. `MailFolderUnreadCountWebTests` now proves the no-N+1 property with Hibernate statistics (same prepared statement count for 1 and 7 folders); statistics are restored in `finally`.
- Criterion 2: no events were added, and the GreenMail tests confirm the existing ones in `MailActionService` and `MailHeaderSyncService` fire for each affected folder, matching the recorded assumption. Explicit MOVE is not tested separately; it shares the move path exercised by ARCHIVE, SPAM and DELETE, which `tests.md` documents.
- Criterion 3: `api/openapi.yaml` and `web/src/app/api/generated/models/mail-folder-response.ts` agree with the Kotlin DTO (required `unreadCount`, int32, same description). Web fixtures typed as `MailFolderResponse` go through updated helpers (`settings/mail/testing.ts` `fakeFolder`, the mail list and read specs); `mail-testing.ts` only declares a function type and builds no literal.
- Criterion 4: the web tests cover the read/unread mix, empty and non-selectable folders, several folders and two accounts, unlocated rows, PATCH and the empty account; the GreenMail tests cover the change after real read/unread actions. The constructor change of `MailAccountController` is reflected in `MailAccountServiceTests.kt:328`. Evidence for criterion 4 is not yet recorded with `tasks.py verify` on the board; that is the parent worker's step before `done`, not a code defect.
- Test data is fictitious (example.test / example.com addresses, placeholder password in the GreenMail test); no secrets, logging, security or migration changes in the diff. Queries can use existing `mail_message` indexes on `account_id` and `folder_id`.

## Review conclusion

No material issues found.
