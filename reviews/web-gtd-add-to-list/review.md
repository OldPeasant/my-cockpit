# Code Review

Date: 2026-11-29

Task: web-gtd-add-to-list - Web: add a task directly to Next/Waiting/Scheduled/Someday

Scope: `git diff 71ba03918 HEAD -- web/` (round 2: full task scope, with focus on fix commit 04ae269b0 and the test commit 9f17f6eda)

Requirements:
- tasks/web-gtd-add-to-list.md (acceptance criteria and recorded assumptions)
- SPEC.md §5.3 "Add directly to a list"
- docs/ARCHITECTURE.md, AGENTS.md project notes
- reviews/web-gtd-add-to-list/fixes.md (claimed fixes for CR-1..CR-3)

Git range:
- Branch: main
- HEAD: 04ae269b0962a42690c37cd71d900beca5b44297
- Base/start: 71ba0391836462da2d85b5f96c422a8dcc2bad33
- Commits reviewed: 5 task code commits (2277b6f05, 444ef4df1, f260c1013, 9f17f6eda, 04ae269b0; the rest of the range is board, review and merge commits)

Summary: 0 P0, 0 P1, 0 P2, 2 P3

## Round-1 findings, verified

- CR-1 (P1, create mode never started): fixed. The constructor effect in `task-detail.ts:243-256` now reads `createIn()` first and, when set, calls `startCreate(list)` once (guarded by `createStarted`, inside `untracked`) and returns without loading. Outside create mode it tracks `taskId()` instead of `shownId()`, so setting `newId` in `startCreate` cannot trigger a load. In edit mode `shownId()` equals `taskId()`, so edit behaviour is unchanged. `task-detail-create.spec.ts` covers it ("list preset, no title, nothing loaded or saved" per list, focus on title, POST with a client UUIDv7 id).
- CR-2 (P1, dialog focus went to the Close button): fixed. `openTaskCreate` passes `autoFocus: false` (`task-create-dialog.ts:71-72`), so the form's own `afterNextRender` focus on `#td-title` is no longer overridden. The config assertion in `task-create-dialog.spec.ts` checks it.
- CR-3 (P2, Escape outside the form did nothing): fixed. `TaskCreateDialog` subscribes to `ref.keydownEvents()` (`task-create-dialog.ts:45-55`) and routes an Escape that is not `defaultPrevented` to `TaskDetail.close()`, which keeps the dirty-confirm. No double handling: the CDK `OverlayKeyboardDispatcher` listens on `body` (and re-enters the Angular zone), so the form's host `(keydown)` handler, which calls `preventDefault()` on Escape in create mode (`task-detail.ts:627-629`), runs first while the event bubbles. The "New project…" input's Escape uses `stopPropagation()`, so it never reaches the dialog listener and only cancels the inline project input, as intended. Making `close()` public is a minimal, documented change. Two new specs cover the handled and unhandled cases.

No regressions found in the fix. Focused tests: `npm --prefix web run test:ci -- --include src/app/features/gtd/task-detail` -> 10 files, 472 tests passed.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-4 | A retry after an ambiguous network error silently drops edits made in between**
    - File: `web/src/app/features/gtd/task-detail/task-detail.ts:609-624`
    - Category: Correctness
    - Problem: When a first POST reached the server but its answer was lost, a retry with the same id returns the stored task unchanged (server `existingCreate`, by design). If the user changed fields before retrying, `create()` takes the server's older version and the dialog closes. The new edits are lost without notice.
    - Why it matters: This is rare, but the user believes the corrected values were saved.
    - Suggested fix: When the create result differs from the draft (`hasChanges(result, draft)`), keep the form open on the created task in edit mode or apply the remaining draft as a PATCH, rather than closing silently.

- [ ] **CR-5 | The "hidden by the filter" notice is also shown when the user moved the new task to another list**
    - File: `web/src/app/features/gtd/task-detail/task-create-dialog.ts` (`hidden` computed as `!shown(task)` in `AddTaskButton`)
    - Category: Quality
    - Problem: A task the user moved in the form to another list (for example Someday from the Next view) is not in the view either, so the notice says it is hidden by the filter although no filter hides it.
    - Why it matters: The screen reader status message is misleading.
    - Suggested fix: Show the filter notice only when `task.list` equals the button's `list()`, and optionally a short "Added to" notice naming the other list otherwise.

## Review conclusion

No material issues found. CR-1, CR-2 and CR-3 are fixed without regressions; CR-4 and CR-5 remain as non-blocking P3 findings.
