# Fix Report

Date: 2026-11-29

Task: web-gtd-add-to-list (Web: add a task directly to a GTD list)

Scope: current task, findings CR-1/TW-1, CR-2, CR-3 from `reviews/web-gtd-add-to-list/review.md` and `reviews/web-gtd-add-to-list/tests.md`

## Fixed findings

### CR-1 / TW-1 (P1) — create mode never started, the form loaded a non-existent task

Files changed:
- `web/src/app/features/gtd/task-detail/task-detail.ts`

Problem:
`startCreate(list)` was never called. The constructor effect loaded `shownId()`, which in create mode is the empty/new client id, so the blank form never appeared and a load would replace it.

Fix:
The effect now reads `createIn()` first. When it is set, it calls `startCreate(list)` exactly once (guarded by a `createStarted` flag, inside `untracked`) and returns without loading. Only outside create mode does it read `taskId()` and load as before. The effect no longer depends on `newId`, so setting the new id cannot trigger a load that replaces the blank form.

Validation:
- `npm --prefix web run test:ci -- --include src/app/features/gtd/task-detail` — Pass (10 files, 472 tests, including task-detail-create.spec.ts which failed before)

### CR-2 (P1) — dialog focus moved to the close button

Files changed:
- `web/src/app/features/gtd/task-detail/task-create-dialog.ts`
- `web/src/app/features/gtd/task-detail/task-create-dialog.spec.ts`

Problem:
`openTaskCreate` used Material's default `autoFocus`, which focuses the first tabbable element (the Close button) and competes with the form focusing `#td-title`.

Fix:
`autoFocus: false` in the dialog config; the form's own `afterNextRender` focus on `#td-title` (in `startCreate`) now takes effect. The existing config assertion in the spec also checks `autoFocus: false`.

Validation:
- `npm --prefix web run test:ci -- --include src/app/features/gtd/task-detail` — Pass

### CR-3 (P2) — Escape outside the form did nothing (disableClose: true)

Files changed:
- `web/src/app/features/gtd/task-detail/task-create-dialog.ts`
- `web/src/app/features/gtd/task-detail/task-detail.ts`
- `web/src/app/features/gtd/task-detail/task-create-dialog.spec.ts`

Problem:
With `disableClose: true`, an Escape pressed while focus is outside the form host (not handled by the form's keydown) left the dialog open.

Fix:
`TaskCreateDialog` subscribes to `ref.keydownEvents()` (until destroyed); an Escape that is not already `defaultPrevented` is prevented and routed to `TaskDetail.close()`, the same path as Cancel and the form's Escape (confirms unsaved input, then emits `closed`). `close()` became public for this. An Escape the form already handled is ignored, so there is no double confirm. The spec's `MatDialogRef` stub got a `keydownEvents` subject, plus two new tests (unhandled Escape closes with nothing; handled Escape is ignored).

Validation:
- `npm --prefix web run test:ci -- --include src/app/features/gtd/task-detail` — Pass

## Not fixed

None.

## Validation summary

Focused tests:
- `npm --prefix web run test:ci -- --include src/app/features/gtd/task-detail` — Pass, 10 files, 472 tests

Full test suite:
- Not run (time limit); the parent worker runs `.taskcheck`.

Lint/type-check/build:
- `npm --prefix web run lint` — Pass (ESLint and Prettier check)

`.taskcheck`:
- Not run (time limit)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
