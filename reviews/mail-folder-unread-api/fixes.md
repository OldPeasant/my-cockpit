# Fix Report

Date: 2026-11-29

Task: mail-folder-unread-api - unreadCount per folder in MailFolderResponse

Scope: current task, finding CR-1 only (CR-2 is handled by another helper)

## Fixed findings

### CR-1 — Android unit tests no longer compile: the generated MailFolderResponse now requires unreadCount

Files changed:
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailFolderManageModelsTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailFolderManageRepositoryTest.kt`

Problem:
`api/openapi.yaml` lists `unreadCount` as required in `MailFolderResponse`, so the Android client generated at build time has a non-null `unreadCount: Int` constructor parameter with no default. The fixture in `MailFolderManageModelsTest.kt` built `MailFolderResponse(...)` without it and failed to compile. Once compilation worked, a second problem with the same cause showed up: the JSON fixture `folderJson` in `MailFolderManageRepositoryTest.kt` had no `unreadCount` key. The generated kotlinx client then could not decode the create-folder answer, and the test `a new subfolder is created under its parent and read back with its depth and version` failed with a ClassCastException (MailResult.Failed instead of Ok).

Fix:
- Added `unreadCount = 0` to the `MailFolderResponse(...)` construction in `MailFolderManageModelsTest.kt`. A grep of `android/` for `MailFolderResponse(` found no other construction. Production code (`MailModels.kt`) only maps the response and is unchanged.
- Added `"unreadCount":0` to the JSON in `folderJson` in `MailFolderManageRepositoryTest.kt`, so the fake server's answer matches the new contract. No assertion was changed.
- `MailRepositoryTest.kt` also has a folder JSON fixture, but the folder list call decodes into the app's own `MailApi` model, not the generated `MailFolderResponse`. It passes unchanged, so it was left alone.

Validation:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*MailFolder*'` (before the JSON fixture fix) — Fail: compiles now, 72 tests, 1 failed (the decode failure above)
- `cd android && ./gradlew testDebugUnitTest --tests '*MailRepositoryTest' --tests '*MailFolder*'` (after both fixes) — Pass
- `cd android && ./gradlew ktlintCheck testDebugUnitTest` — Pass (BUILD SUCCESSFUL)

## Not fixed

### CR-2 — The count change after a read/unread action is tested by writing the entity directly

Status:
Out of scope

Reason:
The parent worker gave this finding to another helper. This fixer did not touch it.

## Validation summary

Focused tests:
- `cd android && ./gradlew testDebugUnitTest --tests '*MailRepositoryTest' --tests '*MailFolder*'` — Pass

Full test suite:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest` — Pass (full Android unit suite). Server Gradle was not run because another helper was using it.

Lint/type-check/build:
- `cd android && ./gradlew ktlintCheck` — Pass. `lintDebug` not run.

`.taskcheck`:
- Not run (it includes server Gradle, which another helper was using)

Remaining unresolved findings:
0 for this fixer's scope (CR-2 is handled elsewhere)

## Final status

All validated findings fixed and validation passed.
