# Code Review

Date: 2026-12-16

Task: and-context-inline - Android: create a context inline from the context pickers

Scope: `git diff 6d19d6fbb..5d9e12b8b` (implementation commit a49640729 plus the SPEC/PARITY doc commit 5d9e12b8b; the planning commit e9a102706 and `tasks/` changes are out of scope)

Requirements:
- tasks/and-context-inline.md (acceptance criteria and the recorded assumption)
- SPEC.md §9.2, docs/PARITY.md
- AGENTS.md project notes (conventions, strings in en/de)
- Web behaviour for comparison: web/src/app/features/settings/gtd/gtd-settings.ts, web/src/app/features/gtd/data/context-store.ts

Git range:
- Branch: main
- HEAD: 5d9e12b8b5ff2962e37d6f1e843cfad1c053e0ee
- Base/start: 6d19d6fbbe5a8139da1dce3ed499bdda3dc61ff5
- Commits reviewed: 2 (a49640729, 5d9e12b8b)

Uncommitted changes at review time: an untracked test file from the parallel test-writer
(`android/app/src/test/java/ch/sonensei/cockpit/gtd/data/ContextCreationRepositoryTest.kt`); not reviewed.

Summary: 0 P0, 1 P1, 1 P2, 1 P3

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Reviewed revision contains no tests for the new behaviour (criterion 6)**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/data/GtdRepositories.kt:176` (and the ViewModels/screens; no file under `android/app/src/test` changed in the range)
    - Category: Tests
    - Problem: Criterion 6 requires ViewModel/repository unit tests (blank name disabled, success selects + refreshes, local and 409 duplicate selects existing, network failure keeps input) and a Compose/Robolectric test that shows the chip in both pickers. The reviewed commits add no tests at all. A test-writer is adding them in parallel, but they are not part of the reviewed revision.
    - Why it matters: The acceptance criterion is not met by the reviewed code; `ContextRepository.create`, `confirmNewContext` in both ViewModels and the chip placement are currently unverified.
    - Suggested fix: Commit the test-writer's tests covering every case listed in criterion 6 (repository: Blank, local Existing ignoring case and leading `@`, 409 -> reload -> Existing, IOException/5xx -> Offline, 4xx -> Failed; both ViewModels: selection in draft/clarification and dialog error keeping the name; Compose: chip present in both pickers, including with zero contexts), then re-review the final revision.

## P2 Medium

- [ ] **CR-2 | `ContextRepository.create` only catches `IOException`; other failures crash the app and leave the dialog busy**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/data/GtdRepositories.kt:55-60` and `:76-81`
    - Category: Correctness
    - Problem: `api.createContext(...)` is wrapped in `catch (_: IOException)` only. A malformed/unexpected response body (kotlinx `SerializationException`, `IllegalArgumentException` from a bad UUID/date) and a `SQLiteException` from `dao.contextRows()` in `cachedByName` propagate out of `create`. The callers (`TaskDetailViewModel.confirmNewContext`, `InboxViewModel.confirmNewContext`) call it in a bare `viewModelScope.launch` without a handler, so the exception crashes the process. The rest of this repository maps exactly these exceptions to a result (`GtdConnectivity.refreshing`, GtdRefresh.kt:95-115).
    - Why it matters: Criterion 3 requires that other failures show an error and keep the typed name; an unexpected response instead crashes the app in normal use against a misbehaving or newer server.
    - Suggested fix: Catch the same exception set as `GtdConnectivity.refreshing` (SerializationException, IllegalArgumentException, DateTimeException, SQLiteException) in `create` and map them to `ContextCreation.Failed` (status unknown) so the dialog shows an error and keeps the name.

## P3 Low

- [ ] **CR-3 | Validation failures show only a raw HTTP status, unlike "New project…"**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/NewContextDialog.kt:407`, `android/app/src/main/res/values/strings_new_context.xml:9`
    - Category: Quality
    - Problem: A 400 (e.g. a name over the server's length limit) is shown as "The context could not be created (400)." The adjacent "New project…" flow (`TaskDetailViewModel.newProject`, TaskDetailViewModel.kt:589-592) surfaces the server's Problem Details field message instead.
    - Why it matters: The user cannot tell what to change in the kept name to make the retry succeed.
    - Suggested fix: Map a 4xx Problem Details response to its field/detail message (as `TaskResult.Invalid` does for projects) and show that in the dialog; keep the status-only text as fallback.

## Review conclusion

Material issues found; fix before completing the task.

Notes on what was checked and found in order: the chip is placed after the existing contexts in both pickers and is shown
when there are none (Inbox no longer hides the row; task detail shows "no contexts" text plus the chip); confirm is
disabled for blank or `@`-only names in the dialog and guarded again in both ViewModels; names are sent trimmed and as
typed, matching the web settings form (`name.trim()`); a successful or duplicate result is selected in the task-detail
draft or the Inbox clarification of the item the dialog was opened on, and shown immediately via `withCreated`; the
cache is reloaded after create and after a 409; offline/5xx keeps the dialog with the name and an error, and nothing is
selected; no rename/delete/reorder/color UI was added; SPEC.md §9.2 and docs/PARITY.md state the exception; strings
exist in English and German.
