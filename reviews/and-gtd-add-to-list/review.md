# Code Review

Date: 2026-11-29

Task: and-gtd-add-to-list - Android: add a task directly to Next/Waiting/Scheduled/Someday

Scope: round 2, final code. `git diff a4dd16faf..HEAD -- android` (task commits cb0a1f98e implementation, b5fc06126 round-1 review, a2dd06962 fixes for CR-1..CR-3, fd05032a7 tests; plus the claim commit 3521458a5 and the merge 0219b67ce, which add no Android changes of their own). Committed changes only; the working tree was clean. Gradle was not run for this review (the parent runs it at the same time). The review is based on reading the code.

Reviewed revision: 0219b67cef0a9a4d92409764c86cbaba4442e93a

Requirements:
- tasks/and-gtd-add-to-list.md acceptance criteria and the three recorded assumptions (full-screen dialog instead of a nav route, waiting-for text only and no Tickler chip on create, FAB stacked 72 dp above the capture FAB)
- SPEC.md §5.3 "Add directly to a list" and §2 (only capture works offline), as the task cites them
- AGENTS.md project notes (EN and DE strings, conventions)
- Round-1 report and reviews/and-gtd-add-to-list/fixes.md

Git range:
- Branch: main
- HEAD: 0219b67cef0a9a4d92409764c86cbaba4442e93a
- Base/start: a4dd16faf
- Commits reviewed: 6 (4 task commits with changes, the claim commit and the merge commit)

Summary: 0 P0, 0 P1, 1 P2, 0 P3

## Round-1 findings

- CR-1 (dialog ignores system bar and IME insets): resolved. `TaskCreate.kt:114` wraps the form in `Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing))` inside the edge-to-edge Surface. The Cancel/Save header and the scrolling fields now stay clear of the status bar, cutout, navigation bar and keyboard. Nobody has checked this on a device (fixes.md says so). That is a limit of the verification, not a code problem.
- CR-2 (Back during an in-flight save): resolved. `TaskCreate.kt:110` dismisses only when `viewModel.uiState.value.busy` is false. The view model comes from the same store owner and key as before, and the value is read when Back is pressed, so it is current. This also blocks Back while "New project…" is running, which is consistent with the disabled Cancel.
- CR-3 (unseen Saved message, view models piling up): the message part is resolved. `saveNew` no longer sets `DetailMessage.Saved` (`TaskDetailViewModel.kt:676`), and `TaskCreateViewModelTest` asserts `assertNull(state.message)`. The parent accepted the per-opening view models as they are (fixes.md, "Not fixed"). They are small and are freed with the list's back stack entry.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

- [ ] **CR-1 | No test opens the create form from a list screen's FAB, and none covers Back on the dialog**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/gtd/task/TaskCreate.kt:89`
    - Category: Tests
    - Problem: `AddToList` and `TaskCreateDialog`, together with how Next, Waiting, Scheduled and Someday use them, have no test. `TaskCreateContentTest` covers `AddToListFrame` with a fake `onAdd`, covers `TaskCreateRoute` with a hand-built view model, and checks that outside Hilt the button opens nothing. Three behaviours from criteria 1 and 2 are therefore never run by a test: (a) a FAB tap opens the dialog with that screen's list preset; (b) system Back closes the dialog and creates nothing; (c) Back is ignored while a save is running (the CR-2 fix). tests.md lists (b) and (c) as "Not run: dialog path only opens in a Hilt activity". However, the project already has Hilt Robolectric screen tests that could host these, for example `android/app/src/test/java/ch/sonensei/cockpit/gtd/next/NextScreenInAppTest.kt` and `gtd/projects/ProjectsScreensInAppTest.kt`.
    - Why it matters: Criterion 4 asks for UI tests of the criteria above. Back creating nothing and the guard while a save is running are regression-prone. The guard reads the view model state inside a lambda, and a later refactor (for example, passing `close` straight to `onDismissRequest`) would silently undo CR-2.
    - Suggested fix: Add a Hilt in-app test, following the pattern of `NextScreenInAppTest`, that taps the "Add next action" FAB, checks that `TaskCreateTags.DIALOG` and the NEXT chip are selected, presses Back (`Espresso.pressBack()` or the activity's `onBackPressedDispatcher`) and asserts that no create request was sent. If the in-app setup is too heavy, at least extract the dismiss rule (close only when not busy) into a small function that a plain test can call.

## P3 Low

None.

## Notes (verified, no finding)

- Criterion 1: each of the four routes wraps its content in `AddToList(TaskList.X, modifier)`. The FAB content descriptions are "Add next action", "Add waiting for", "Add scheduled task" and "Add someday idea". The form is `TaskDetailContent`/`EditForm` in create mode (`state.creating`), not a second form. Projects and contexts come from the view model's `combine` flows, which do not depend on `open()`, so the pickers and "New project…" work in create mode (`newProject` checks `readOnly`, which is false while creating). The preset list can be changed through the list chips. Scheduled needs a date and Waiting needs its text (`problems(creating = true)`). The "waiting since" picker only appears for a task that already exists, which fits a create request that has no such field. The FAB sits at `below + 16.dp`, above the shell FAB (`ShellFabClearance` is 72 dp). The list content gets `below + 72.dp`, and every affected list (`ListUi.kt:96`, `NextScreen.kt:218`) and snackbar pads by `LocalFabClearance`.
- Criterion 2: the UUIDv7 id is generated once in `create()` and reused when a save is retried. `saveNew` refuses a second send while busy or after `created`. Success calls `source.changed()`, which updates the live lists. Offline maps to `CreateOffline` with a clear EN/DE message, and the draft is kept. Other refusals (`Invalid`, `Conflict`, `NotFound`, `Failed`) clear `busy` and keep the form. They do not go through `afterRefusal`, which would return early without a task id. Cancel in create mode calls `close`. Only `EditForm` is rendered while creating, so the checklist, reminders, links, delete, convert, complete and the Tickler chip are hidden.
- Criterion 3: `strings_task_create.xml` exists in `values/` and `values-de/` with the same six keys, and `TaskCreateStringsTest` guards this.
- The `createRequest` mapping sends list-bound fields (`scheduledDate`, `waitingForText`) only for their own list, and sends the due time only together with a due date. This matches the existing PATCH logic.
- The changes in the list routes only move `modifier` from the content to the `AddToList` frame. The behaviour of `WaitingRoute`'s draft-mail logic is unchanged.

## Review conclusion

Material issues found; fix before completing the task. The round-1 findings are resolved. The one remaining finding (CR-1, P2) is a test gap for the FAB-to-dialog path and for Back on the dialog. No production defect was found in the final code.
