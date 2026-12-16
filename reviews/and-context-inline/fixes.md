# Fix Report

Date: 2026-12-16

Task: and-context-inline - Android: create a context inline from the context pickers

Scope: current task; findings CR-1, CR-2, CR-3 from `reviews/and-context-inline/review.md`. Fix code is commit f9599c928 (written by an earlier fixer session); this session reviewed it, validated it and wrote this report. No further code changes were needed.

## Fixed findings

### CR-1 — Reviewed revision contains no tests for the new behaviour

Files changed (commit 0f48c476a, test-writer):
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/data/ContextCreationRepositoryTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskDetailNewContextViewModelTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox/InboxNewContextViewModelTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/NewContextPickersScreenTest.kt`

Problem:
The reviewed revision had no tests for criterion 6.

Fix:
Already done by the test-writer in 0f48c476a. Confirmed the suites cover the cases listed in the finding: blank and `@`-only names, local duplicate ignoring case and leading `@`, 409 -> reload -> existing, IOException/5xx -> offline, 4xx -> failed, selection in the task-detail draft and the Inbox clarification, dialog error that keeps the name, and the chip in both pickers, also with zero contexts.

Validation:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*ContextCreationRepositoryTest' --tests '*TaskDetailNewContextViewModelTest' --tests '*InboxNewContextViewModelTest' --tests '*NewContextPickersScreenTest'` — Pass (39 tests, 0 failures)

### CR-2 — `ContextRepository.create` only catches `IOException`

Files changed (commit f9599c928):
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/data/GtdRepositories.kt`
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/NewContextDialog.kt`
- `android/app/src/main/res/values/strings_new_context.xml`, `android/app/src/main/res/values-de/strings_new_context.xml`

Problem:
An unreadable response (SerializationException, IllegalArgumentException, DateTimeException) or a cache failure (SQLiteException) escaped `create` and crashed the app from the ViewModels' `viewModelScope.launch`.

Fix:
`create` now wraps the network and cache part (`send`) and maps IOException to `ContextCreation.Offline`. It maps SerializationException, IllegalArgumentException, DateTimeException and SQLiteException to `ContextCreation.Failed(null)`, the same set `GtdConnectivity.refreshing` handles. `Failed.status` / `NewContextError.Failed.status` are now nullable. The dialog shows a new generic string `new_context_failed_unknown` (en + de) when there is no status. The name is kept because both ViewModels go through `NewContextState.after`.

Validation:
- `ContextCreationRepositoryTest` "an unreadable answer is a failure, not a crash" (truncated JSON and an invalid UUID -> `Failed(null)`) — Pass
- `TaskDetailNewContextViewModelTest` (Failed(null) reaches the dialog, name kept, nothing selected) — Pass
- `NewContextPickersScreenTest` (generic error text shown, input keeps "@garage") — Pass
- The SQLiteException branch has no test. No existing test in the project injects a SQLiteException into the Room cache, and the branch is the same catch clause as the others.

### CR-3 — Validation failures show only a raw HTTP status

Files changed (commit f9599c928):
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/data/GtdRepositories.kt`
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/NewContextDialog.kt`

Problem:
A 4xx refusal showed only "The context could not be created (400)." It did not show the server's Problem Details message, which "New project…" does show.

Fix:
For a non-409 4xx, `create` parses the error body with the existing `problem()` helper (same helper as `TaskDetailRepository`). It passes the first field message, or else the `detail`, as `Failed.message`, the same rule `TaskDetailViewModel.newProject` uses. The dialog shows the message when it is not blank. Otherwise it shows the status text, and with no status the generic text.

Validation:
- `ContextCreationRepositoryTest` "a refused name reports the server's validation message" — Pass
- `TaskDetailNewContextViewModelTest` "the server's validation message and an unreadable answer reach the dialog with the name kept" — Pass
- `NewContextPickersScreenTest` "a refused name shows the server's message, an unreadable answer a generic error" — Pass
- The existing status-only test ("400" in the error text) still passes.

## Not fixed

None.

## Validation summary

Focused tests:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*ContextCreationRepositoryTest' --tests '*TaskDetailNewContextViewModelTest' --tests '*InboxNewContextViewModelTest' --tests '*NewContextPickersScreenTest'` — BUILD SUCCESSFUL. ContextCreationRepositoryTest 12/12, InboxNewContextViewModelTest 8/8, NewContextPickersScreenTest 8/8, TaskDetailNewContextViewModelTest 11/11.

Full test suite:
- Not run in this session (time limit). The parent runs `.taskcheck`.

Lint/type-check/build:
- `cd android && ./gradlew ktlintCheck lintDebug` — BUILD SUCCESSFUL

`.taskcheck`:
- Not run (left to the parent worker)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
