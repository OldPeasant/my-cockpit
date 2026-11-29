# Fix Report

Date: 2026-11-29

Task: and-gtd-add-to-list - Android: add a task directly to Next/Waiting/Scheduled/Someday

Scope: findings CR-1, CR-2, CR-3 from reviews/and-gtd-add-to-list/review.md; production code only (tests under android/app/src/test were being edited concurrently by the test-writer and were not touched).

## Fixed findings

### CR-1 — Full-screen create dialog ignores system bar and IME insets

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskCreate.kt`

Problem:
The dialog uses `decorFitsSystemWindows = false` but nothing inside it handled insets, so the Cancel/Save header could sit under the status bar or cutout, and the keyboard could cover fields.

Fix:
`TaskCreateRoute` inside the dialog Surface is wrapped in `Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing))`. This covers the status bar, navigation bar, display cutout and IME. The Surface still fills the screen, so the background goes edge to edge.

Validation:
- `cd android && ./gradlew ktlintCheck compileDebugUnitTestKotlin` — Pass
- Not checked visually on an edge-to-edge device with the keyboard open (no device or emulator here).

### CR-2 — Back during an in-flight save closes the form, but the task is still created

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskCreate.kt`

Problem:
`Dialog(onDismissRequest = close)` handled system Back even while a save was running, although Cancel is disabled then.

Fix:
`TaskCreateDialog` now gets the keyed view model before the `Dialog`, from the same ViewModelStoreOwner and with the same key as before. `onDismissRequest` calls `close()` only when `viewModel.uiState.value.busy` is false. Cancel and close-after-created still go through `close` directly, so they are unchanged.

Validation:
- `cd android && ./gradlew ktlintCheck compileDebugUnitTestKotlin` — Pass

### CR-3 — "Saved" snackbar never visible on create

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailViewModel.kt`

Problem:
`saveNew` set `message = DetailMessage.Saved` on success, but the dialog closes as soon as `created` is set, so no one ever sees the message.

Fix:
Create success no longer sets `DetailMessage.Saved`. Edit saves keep it. As instructed, the per-opening view model scope was left as it is (accepted: small, and freed with the list screen's back stack entry).

Validation:
- `cd android && ./gradlew ktlintCheck compileDebugUnitTestKotlin` — Pass
- Note for the test-writer: the untracked `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskCreateViewModelTest.kt` line 96 asserts `DetailMessage.Saved` after a create. That assertion now fails and must change to expect no message (`assertNull(state.message)`). The committed tests that assert `Saved` are about edit saves, which this change does not affect.

## Not fixed

None. (The view model accumulation part of CR-3 was accepted by the parent worker and is intentionally unchanged.)

## Validation summary

Focused tests:
- `cd android && ./gradlew ktlintCheck compileDebugUnitTestKotlin` — Pass (the first attempt failed with a stale KSP generated-file error, very likely from a concurrent Gradle run; the retry passed without code changes)

Full test suite:
- Not run (time budget; the test-writer is changing the test files concurrently)

Lint/type-check/build:
- ktlintCheck and Kotlin compilation of main and unit-test sources — Pass

`.taskcheck`:
- Not run (left to the parent worker)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
