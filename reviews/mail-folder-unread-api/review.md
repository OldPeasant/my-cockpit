# Code Review

Date: 2026-11-29

Task: mail-folder-unread-api - Mail API: unread count per folder

Scope: committed changes of the task, `git diff 23228630f..73c038df9` (commits 2e63ac320 and 73c038df9). The current HEAD holds the same code after a rebase (728610355 and 3bbf6adde): `git diff 73c038df9 3bbf6adde` changes only `tasks/mail-folder-unread-api.md`.

Requirements:
- `tasks/mail-folder-unread-api.md` acceptance criteria and notes (including the two recorded assumptions)
- SPEC.md (mail actions, section 7 and the API list)
- docs/ARCHITECTURE.md and AGENTS.md project notes (generated API files, module conventions, `.taskcheck` = `scripts/check.sh`)
- Parent instructions: verify single aggregate query, 0 for empty and non-selectable folders, every endpoint returning `MailFolderResponse`, and that `MAIL_FOLDER` events already fire after read/unread/move/delete/archive/spam/sync

Git range:
- Branch: main
- HEAD: 3bbf6addec5bc76676abdacbe0648440cf9a4236
- Base/start: 23228630f5f524ec992db7ec613cab149b6a5ef0
- Commits reviewed: 2 (2e63ac320, 73c038df9; rebased as 728610355, 3bbf6adde)

Summary: 0 P0, 1 P1, 1 P2, 0 P3

Gradle was not run for this review (a parallel helper was using it). Test results read from `server/build/test-results/test/`: `MailFolderUnreadCountWebTests` 5 tests, 0 failures (08:47 UTC today).

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Android unit tests no longer compile: the build-time generated `MailFolderResponse` now requires `unreadCount`**
    - File: `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailFolderManageModelsTest.kt:44`
    - Category: Integration
    - Problem: The Android app generates its Retrofit/kotlinx client from `../api/openapi.yaml` at build time (`android/app/build.gradle.kts:128-162`, generator `kotlin`, library `jvm-retrofit2`). The task adds `unreadCount` to the schema's `required` list (`api/openapi.yaml`), so the generated data class gets a non-null `val unreadCount: kotlin.Int` constructor parameter with no default (required properties are emitted without defaults, like `accountId`, `selectable`, `version` in the currently generated `android/app/build/generated/openapi/.../models/MailFolderResponse.kt`, which predates the change). The test fixture at line 44 builds `MailFolderResponse(accountId = ..., id = ..., name = ..., path = ..., roleOverridden = false, selectable = true, version = ..., delimiter = ..., role = ...)` without `unreadCount`, which fails with "No value passed for parameter 'unreadCount'" once the client is regenerated. `scripts/check.sh` (the `.taskcheck`) runs `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`, so the project check fails on machines with the Android SDK. The task note "Android does not need to change" holds for production code (only `MailModels.kt` maps the response and ignores the new field) but not for this fixture. The web fixtures were updated in 73c038df9; the Android one was missed.
    - Why it matters: `tasks.py done` runs `.taskcheck` on the merged result; the Android test compilation breaks it (and main, if it slipped through on a machine with `COCKPIT_NO_ANDROID=1`).
    - Suggested fix: Add `unreadCount = 0` to the fixture in `MailFolderManageModelsTest.kt` (one line, outside `touches`, but required for the check). Grep `android/` for any other `MailFolderResponse(` construction (currently only this file) and run the Android check part (`sh scripts/check.sh android`) as evidence.

## P2 Medium

- [ ] **CR-2 | The count change after a read/unread action is tested by writing the entity directly, not through the action**
    - File: `server/src/test/kotlin/ch/sonensei/cockpit/mail/imap/MailFolderUnreadCountWebTests.kt:120`
    - Category: Tests
    - Problem: Criterion 4 asks for tests of the count "and its change after a read/unread action". `the count follows a changed seen flag` flips `seen` with `messages.save(...)` and re-reads the folder list; it never calls `POST /api/v1/mail/messages/actions` with `READ`/`UNREAD` (or `MailActionService.apply`). The chain action, cache update (`MailActionService.applyToRows`, line 410), folder list count is therefore not exercised end to end, and neither is the `MAIL_FOLDER` event that criterion 2 relies on. `MailActionGreenMailTests` already runs real actions against GreenMail and would be the natural place.
    - Why it matters: A regression in the action's cache update (for example a filter in `applyToRows` that skips rows) would leave the count stale while this test still passes; the criterion's wording is only partly covered.
    - Suggested fix: Add a GreenMail-backed test that marks a message READ and then UNREAD through the action endpoint or service and asserts the folder list `unreadCount` after each step (and, if cheap, that a `MAIL_FOLDER` change event for the source folder was published).

## P3 Low

None.

## Verified without findings

- Single aggregate query: `MailMessageRepository.countUnreadByFolder` (`server/src/main/kotlin/ch/sonensei/cockpit/mail/model/MailRepositories.kt:39-49`) groups by `folderId` for one account in one JPQL query; `MailFolderUnreadCounts.of(accountId, folders)` calls it once per list and does no IMAP access. Conditions `folderId is not null and uid is not null and seen = false` match the located-row semantics of `MailMessage.isLocated` and the `m.uid is not null` filter of `MailMessageListQuery`, so detached rows (moved without COPYUID, UIDVALIDITY resync, linked rows kept after removal) are not counted.
- Empty and non-selectable folders report 0 (`MailFolderUnreadCounts.kt:29` and `:33`); covered by the first web test.
- Every endpoint returning `MailFolderResponse` sets the field: GET folders and POST folders/sync via `toListResponse` (one query), PATCH folder and POST create via `unreadCounts.of(folder)` (`MailAccountController.kt:213`, `:236`, `:302`, `:347`); no other constructor of `MailFolderResponse` exists in `server/src/main`.
- `MAIL_FOLDER` events already fire where the criterion needs them, so the assumption recorded on the task holds: `MailActionService.updateCache` (lines 390-392) publishes for the source folder after every READ/UNREAD/FLAG/MOVE/ARCHIVE/SPAM/DELETE (expunge in Trash included) and also for the destination of a move, even when the cache update gave up; GTD archive goes through `MailActionService.apply` (`MailGtdService.kt:119`). `MailHeaderSyncService` publishes after incremental and full syncs when rows were created, updated (`MailHeaderStore.applyFlags` counts a changed `seen` flag) or removed (lines 370-373), and after `loadOlder`/`searchServer` loads (lines 180, 226). Reading a body uses `BODY.PEEK` (`MailContentLoader.kt:63`), so opening a mail does not change `\Seen` behind the cache.
- `api/openapi.yaml` and `web/src/app/api/generated/models/mail-folder-response.ts` agree with the Kotlin DTO (required `unreadCount`, int32); all web fixtures building folder responses go through updated helpers (`web/src/app/features/settings/mail/testing.ts` and the mail list/read specs).
- No security, logging or migration changes; no secrets in the diff.

## Review conclusion

Material issues found; fix before completing the task.
