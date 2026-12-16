# Code Review

Date: 2026-12-16

Task: and-context-inline - Android: create a context inline from the context pickers

Scope: `git diff 7c9db38e9..80641b1cf` (merge base with origin/main to the final revision), excluding `tasks/` and `reviews/`. Commits: e799dad8a (implementation), 39411e8a1 (SPEC/PARITY), 48ec1acb9 (tests), 7b6f23fbd (fixes for CR-2/CR-3), 80641b1cf (two extra tests, test-only); c4c769e91 and 6664599bd only touch `reviews/`. Revision 6664599bd was reviewed in full; 80641b1cf was reviewed as a delta on top of it.

Requirements:
- tasks/and-context-inline.md (acceptance criteria and the recorded assumption)
- SPEC.md §9.2, docs/PARITY.md
- AGENTS.md project notes (conventions, strings in en/de, lint)
- Previous review of this task (CR-1..CR-3) and reviews/and-context-inline/fixes.md

Git range:
- Branch: main
- HEAD: 80641b1cf935c7a3e0bc73a856323d5601aac4dd
- Base/start: 7c9db38e988fd03336c36785ee71e587818d66e8
- Commits reviewed: 7 (5 with code, test or doc changes in scope)

Uncommitted changes from a parallel test-writer, if any, were not reviewed.

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## Status of the previous findings

- CR-1 (no tests, P1): resolved. Commit 48ec1acb9 adds `ContextCreationRepositoryTest` (blank and `@`-only names, local
  duplicate ignoring case and leading `@`, 409 -> reload -> existing, 409 without match -> failure, 5xx and unreachable ->
  offline, 4xx status and Problem Details message, unreadable answer -> `Failed(null)`), `TaskDetailNewContextViewModelTest`,
  `InboxNewContextViewModelTest`, and the Robolectric `NewContextPickersScreenTest`, which shows the chip in both pickers,
  with and without existing contexts. The tests run against MockWebServer and the real Room cache, not mocks of
  the repository under test.
- CR-2 (only `IOException` caught, P2): resolved. `ContextRepository.create` (GtdRepositories.kt:64-76) now maps
  `SerializationException`, `IllegalArgumentException`, `DateTimeException` and `SQLiteException` to
  `ContextCreation.Failed(null)`, the same set `GtdConnectivity.refreshing` handles. `refresh()` called inside `send`
  returns a `RefreshResult` and does not throw, so a successful create cannot be misreported as offline because the
  reload failed. The dialog shows `new_context_failed_unknown` (en + de) and keeps the name through `NewContextState.after`.
- CR-3 (raw status only, P3): resolved. A non-409 4xx uses the existing `problem()` parser and shows the first field
  message or the `detail`, the same rule "New project…" uses. The status text and then the generic text are fallbacks.

## Delta 6664599bd..80641b1cf

Test-only. `git show 80641b1cf -- android` adds two tests and changes no production code:
- `ContextCreationRepositoryTest`: "a refused name without field errors reports the problem detail". A 422 Problem
  Details answer without `errors` gives `ContextCreation.Failed(422, "Context limit reached")`. This covers the `detail`
  fallback from the CR-3 fix through MockWebServer.
- `InboxNewContextViewModelTest`: "the server's message and an unreadable answer reach the dialog with the name kept".
  A server message and then `Failed(null)` reach `NewContextState.error`, the typed name stays, and the clarification
  selects no context.

Both tests assert observable behavior, use the existing fixtures, and do not weaken any existing test. No new findings.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | The data layer now imports a helper from the task feature package**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/data/GtdRepositories.kt:10`
    - Category: Architecture
    - Problem: `gtd.data` imports `ch.sonensei.cockpit.gtd.task.problem` (defined in `gtd/task/TaskDetailRepository.kt:474`
      and returning `TaskResult.Invalid`). Before this change nothing in `gtd/data` imported `gtd.task`, while `gtd.task`
      depends on `gtd.data`. The fix adds a package cycle between the shared data layer and one feature.
    - Why it matters: The shared repository now depends on a task-detail result type. A change to `TaskResult` or
      `problem()` for the task screen can break context creation, and the layering gets harder to follow.
    - Suggested fix: Move the Problem Details parser (or a neutral `fields`/`message` result type) into `gtd/data` or a core
      network package and use it from both places. This does not block the task.

## Review conclusion

No material issues found.

Checked against the acceptance criteria. Both pickers show "New context…" after the existing contexts and also when
there are none (the Inbox row is no longer hidden). Confirm is disabled for blank or `@`-only names in the dialog and
guarded again in both ViewModels. Names are sent trimmed and as typed, as the recorded assumption says. Success or
duplicate (local or 409) selects the context in the task-detail draft or in the Inbox clarification of the item the
dialog was opened on, and `withCreated` shows it at once. The cache is reloaded after a create and after a 409. Offline,
5xx, 4xx and unreadable answers keep the dialog open with the typed name and an error, and select nothing. Dismiss is
blocked while a create runs. No rename/delete/reorder/color UI was added. SPEC.md §9.2 and docs/PARITY.md item 2 state
the exception. Strings exist in English and German. I did not re-run any tests during this review. The pass counts
come from fixes.md and tests.md.
