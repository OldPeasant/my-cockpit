# Code Review

Date: 2026-11-29

Task: and-gtd-add-to-list - Android: add a task directly to Next/Waiting/Scheduled/Someday

Scope: implementation commit 3fdd6e42269f60876ae77007909799ad0c0493a0 on top of base 1b6898ebec5a7447d4843a6cf46cd685de2e891a (`git diff 1b6898e..3fdd6e422`), Android production code only. The test-writer was adding tests under android/app/src/test at the same time, so those tests are outside this review.

Requirements:
- tasks/and-gtd-add-to-list.md acceptance criteria and its recorded assumption (the create form is a full-screen dialog)
- SPEC.md §5.3 "Add directly to a list", §2 (only capture works offline)
- AGENTS.md project notes (conventions, strings in EN and DE)
- Server TaskService (checked to confirm that a create with the same client id is idempotent)

Git range:
- Branch: main
- HEAD: ef8ced2ee18f052121109916eff00c13ad5c8db0 (working copy; the reviewed implementation is 3fdd6e42269f60876ae77007909799ad0c0493a0)
- Base/start: 1b6898ebec5a7447d4843a6cf46cd685de2e891a
- Commits reviewed: 1

Summary: 0 P0, 0 P1, 1 P2, 2 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

- [ ] **CR-1 | Full-screen create dialog ignores system bar and IME insets**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskCreate.kt:107`
    - Category: Correctness
    - Problem: `TaskCreateDialog` opens a `Dialog` with `decorFitsSystemWindows = false`, so its window draws behind the status bar, the navigation bar and the keyboard. The `Surface(Modifier.fillMaxSize())` and `TaskDetailContent`/`EditForm` add no `windowInsetsPadding`, `systemBarsPadding` or `imePadding`. On the detail route, the shell's Scaffold handles insets, but nothing does inside this dialog window.
    - Why it matters: The header row with Cancel and Save (EditForm, `TaskDetailScreen.kt:864`) can end up under the status bar or display cutout. The keyboard can also cover the lower fields while the user types (notes, estimate, waiting-for text) and the form cannot scroll them into view. This weakens the criterion that the create form offers all fields and can be saved or cancelled.
    - Suggested fix: Add `Modifier.windowInsetsPadding(WindowInsets.safeDrawing)` (or `systemBarsPadding().imePadding()`) to the dialog's Surface or content. Another option is to keep `decorFitsSystemWindows` at its default. Then check on an edge-to-edge device with the keyboard open.

## P3 Low

- [ ] **CR-2 | Back during an in-flight save closes the form, but the task is still created**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskCreate.kt:107`
    - Category: Correctness
    - Problem: While a save runs, Cancel is disabled (`EditForm` uses `enabled = !state.busy`). The dialog's `onDismissRequest = close` still handles system Back. The keyed view model stays in the list's ViewModelStore, so the POST already sent completes and creates the task after the user has "cancelled".
    - Why it matters: This is a small mismatch with "Back / Cancel creates nothing", and only within the save window. The server cannot undo a create that it may already have committed, so the honest behaviour is to not offer Back while busy.
    - Suggested fix: Ignore dismiss requests while `state.busy` (for example, pass the busy flag up or use `DialogProperties(dismissOnBackPress = false)` together with a `BackHandler` that checks busy).

- [ ] **CR-3 | Keyed create view models pile up per opening, and the "Saved" snackbar is never visible**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskCreate.kt:98`, `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskDetailViewModel.kt:676`
    - Category: Quality
    - Problem: Each opening calls `hiltViewModel(key = "task-create-<list>-<n>")` on the list's back stack entry. These view models are not cleared when the dialog closes; they stay until the list's back stack entry is destroyed. Separately, `saveNew` sets `message = DetailMessage.Saved`, but `TaskDetailContent` closes the dialog right away on `created`, so the snackbar hosted inside the dialog is never shown.
    - Why it matters: Each open/close cycle leaves one more TaskDetailViewModel in memory (small), and the Saved message is dead state that suggests feedback the user never gets.
    - Suggested fix: Scope the create view model to the dialog (for example, a dedicated ViewModelStoreOwner that is cleared on close), or accept the leak with a comment. Either drop the `Saved` message on create, or show the confirmation on the list screen's snackbar instead.

## Notes (verified, no finding)

- Create mode reuses `TaskDetailContent`/`EditForm` (not a second form). The list is preset via `TaskDraft.blank(list)` and can still be changed. The tickler chip is hidden in create mode because the create request carries no tickler. Scheduled date and waiting-for are required (`problems(creating = true)`).
- Only `EditForm` is rendered while `state.creating`, so the checklist, reminders, links, delete, convert and complete are hidden until saved.
- The client UUIDv7 id is made once per form in `create()` and reused on every retry. The server's `TaskService.create` is idempotent for a repeated id (`existingCreate`), so retries after a lost response are safe.
- When offline, `TaskResult.Offline` maps to `CreateOffline` and the draft is kept. Cancel/Back call `close` and send nothing.
- `source.changed()` emits `TaskEdits.changed()`, which the live Waiting/Scheduled/Someday lists (`TaskLists.taskChanges`) and Next (refresh) observe, so the new task shows up afterwards.
- The FAB is stacked above the shell's capture button (`below + 16.dp`) and raises `LocalFabClearance` by 72 dp for the list content.
- The new strings are present in `values/` and `values-de/`.
- The implementation commit itself adds no tests for the new behaviour (only `FakeTaskDetailSource` changed). Covering criterion 4 depends on the test-writer's concurrent work, which is outside this review.

## Review conclusion

Material issues found; fix before completing the task. CR-1 (P2) affects the usability of the create form on edge-to-edge devices and should be fixed or explicitly accepted. CR-2 and CR-3 are minor.
