# Code Review

Date: 2026-11-29

Task: web-gtd-add-to-list - Web: add a task directly to Next/Waiting/Scheduled/Someday

Scope: `git diff 71ba03918 HEAD -- web/` (task commits 2277b6f05, 444ef4df1, f260c1013; production code primarily, the test-writer's parallel spec work is not part of this review)

Requirements:
- tasks/web-gtd-add-to-list.md (acceptance criteria and recorded assumptions)
- SPEC.md §5.3 "Add directly to a list"
- docs/ARCHITECTURE.md, AGENTS.md project notes
- Existing web conventions (shell/hotkeys.ts, shell/page-shortcuts.ts, task-detail form)

Git range:
- Branch: main
- HEAD: cdefc890a874241e17c618581b87a4bb8256fe09
- Base/start: 71ba0391836462da2d85b5f96c422a8dcc2bad33
- Commits reviewed: 3 (2277b6f05, 444ef4df1, f260c1013; the rest of the range is board commits and the wip merge)

Summary: 0 P0, 2 P1, 1 P2, 2 P3

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Create mode never starts: startCreate is never called, the form loads the task with an empty id**
    - File: `web/src/app/features/gtd/task-detail/task-detail.ts:576` (unused `startCreate`), `web/src/app/features/gtd/task-detail/task-detail.ts:241-249` (load effect)
    - Category: Correctness
    - Problem: `startCreate(list)` is private and has no caller anywhere in `web/src/app` (grep for `startCreate` finds only its declaration). In create mode `shownId()` is `newId()`, which stays `''`, so the constructor effect runs `this.load('', 'initial')`: `service.get('')` requests `GET /api/v1/tasks/` with an empty id. The state becomes `notFound` ("This task does not exist or is in the Trash.") or `failed`; it never becomes `ready` with a blank draft. No UUIDv7 is generated, the title is never focused, and the form with the "Add task" button is never shown.
    - Why it matters: Every "+ Next action / + Waiting for / + Scheduled / + Someday" button and the `N` hotkey open a dialog that cannot create anything. Acceptance criteria 1-4 fail in the running app, although the code compiles and the existing unit tests pass.
    - Suggested fix: In the load effect, branch on create mode: when `createIn()` is set, call `startCreate(createIn())` once, not `load(...)`. Make sure that changing `newId` inside `startCreate` does not trigger the effect again and call `load(newId)`, for example by reading `createIn` and keying on it rather than on `shownId`. Add a TaskDetail unit test that renders `[createIn]="'NEXT'"` and checks that no GET is made, the blank form is shown and Save sends `POST /api/v1/tasks` with a UUIDv7 id.

- [ ] **CR-2 | Dialog auto-focus moves focus off the title after it is set**
    - File: `web/src/app/features/gtd/task-detail/task-create-dialog.ts:47-56` (dialog config), `web/src/app/features/gtd/task-detail/task-detail.ts:586-589`
    - Category: Correctness (accessibility criterion)
    - Problem: `openTaskCreate` keeps MatDialog's default `autoFocus: 'first-tabbable'` together with the default `delayFocusTrap: true`. Material runs `_trapFocus` after the enter animation (`_openAnimationDone`, see `@angular/material/fesm2022/dialog.mjs:133-135`). It then calls `focusTrap.focusInitialElement()` (`@angular/cdk/fesm2022/dialog.mjs:187-192`), which focuses the first tabbable element. Here that is the form's close/back button in the header, not `#td-title`. TaskDetail's `afterNextRender` title focus runs earlier and is overridden. This holds once CR-1 is fixed.
    - Why it matters: Criterion 4 requires that focus moves to the title when the form opens. Keyboard and screen reader users land on the close button instead.
    - Suggested fix: Pass `autoFocus: '#td-title'` (or `autoFocus: false` and keep the component's own focus) in `openTaskCreate`. Cover it with a test that opens the dialog through `AddTaskButton` and checks `document.activeElement` after the dialog has opened.

## P2 Medium

- [ ] **CR-3 | Escape does nothing when focus is on the dialog container or was dropped to the body**
    - File: `web/src/app/features/gtd/task-detail/task-create-dialog.ts:52-53`, `web/src/app/features/gtd/task-detail/task-detail.ts:613-619`
    - Category: Correctness
    - Problem: The dialog sets `disableClose: true`, and Escape is handled only by TaskDetail's host `(keydown)` listener. A keydown reaches it only when the focused element is inside `app-task-detail`. Two common paths miss it:
        - A click on a non-focusable area of the form moves focus to the `mat-dialog-container` (tabindex -1), which is outside the component.
        - Pressing Escape in the "New project…" input (`task-detail.html:305`, `stopPropagation` + `cancelNewProject()`) removes the focused input, and focus falls to the body.
      In both cases, pressing Escape again neither closes the dialog nor asks to discard input.
    - Why it matters: Criterion 2 names Escape as a way to cancel, and keyboard users expect Escape to close a modal dialog wherever focus is inside it.
    - Suggested fix: Handle Escape at the dialog level, for example by subscribing to `ref.keydownEvents()` in `TaskCreateDialog` and asking the TaskDetail to close with the same dirty-confirm. Alternatively, keep focus inside the component (return focus to the project select after cancelling "New project…").

## P3 Low

- [ ] **CR-4 | A retry after an ambiguous network error silently drops edits made in between**
    - File: `web/src/app/features/gtd/task-detail/task-detail.ts:596-611`
    - Category: Correctness
    - Problem: When a first POST reached the server but its answer was lost, a retry with the same id returns the stored task unchanged (`TaskService.create` → `existingCreate`, server side, by design). If the user changed fields before retrying, `create()` emits the server's older version and the dialog closes. The new edits are lost without notice.
    - Why it matters: This is rare, but the user believes the corrected values were saved.
    - Suggested fix: After a create that returned 200 instead of 201, or when `hasChanges(result, draft)` is true, show the created task in edit mode, or apply the remaining draft as a PATCH, rather than closing silently.

- [ ] **CR-5 | The "hidden by the filter" notice is also shown when the user moved the new task to another list**
    - File: `web/src/app/features/gtd/task-detail/task-create-dialog.ts:366-369`
    - Category: Quality
    - Problem: `hidden` is `!shown(task)`. A task the user moved in the form to another list (for example Someday from the Next view) is not in the view either, so the notice says "Added, hidden by the filter." although no filter hides it.
    - Why it matters: The screen reader status message is misleading.
    - Suggested fix: Show the filter notice only when `task.list` equals the button's `list()`, and optionally a different short notice ("Added to Someday/Maybe") otherwise.

## Notes (no finding)

- Hotkey: `N` is checked in `isAddHotkey`: no modifier, `isTypingTarget` excluded, no MatDialog open, not repeated or composing. It does not clash with the shell keys (Ctrl+K, Q, Ctrl+Shift+Space, ?). Inbox's `n` is bound only on the Inbox page, which has no add button. The key is listed in the `?` overview through `PageShortcuts`.
- i18n: all 14 new units (`gtd.add.*`, `taskDetail.newTask`, `taskDetail.cancelCreate`, `taskDetail.add`) are in `messages.xlf` and translated in `messages.de.xlf`. The other changes in `messages.xlf` only update locations.
- `createRequest` sends list-bound fields only for their list. The server sets `waitingSince` to today for WAITING when it is omitted. Tickler is excluded in create mode, as the recorded assumption says.
- The button's accessible name is set through `aria-label` with `aria-keyshortcuts="N"`. Focus is returned to the button in `finally` (`restoreFocus: false`).

## Review conclusion

Material issues found; fix before completing the task.
