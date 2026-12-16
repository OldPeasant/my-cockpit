# Code Review

Date: 2026-12-16

Task: web-high-prio-toggle - Web high prio toggle, P key and hint

Scope: committed changes d832c1044..4b1c2a983 (`git diff d832c1044 4b1c2a983`), web/src/app/features/gtd and web/src/locale

Requirements:
- tasks/web-high-prio-toggle.md (acceptance criteria 1-3)
- SPEC.md §5.2 "High prio" (rules, more-than-3 hint), §5.3 "High prio display" (toggle locations, `P` key)
- api/openapi.yaml (`PATCH /api/v1/tasks/{id}` `highPrio`, dashboard summary `sections=highPrio` total)
- server TaskService (high prio validation: rejected on SOMEDAY or with a tickler date; move clears it)
- AGENTS.md project notes, existing web conventions (TaskStore optimistic updates, ListPage `run` guard, shell hotkeys)
- Parent instructions (design decisions listed in the review request)

Git range:
- Branch: main
- HEAD: 4b1c2a983
- Base/start: d832c1044f1ccf9aae4be33a6d1dfffa24fa93d8
- Commits reviewed: 5

Summary: 0 P0, 1 P1, 1 P2, 1 P3

## Verified design decisions

- Hint count: `HighPrioToggle.hintAfterSet` calls the dashboard summary with `sections=highPrio`, `limit=1` after the PATCH resolved; per api/openapi.yaml `highPrio.total` is "all open high-prio tasks of any list", so the newly set task is included and `> 3` matches SPEC §5.2. A failed count shows nothing; the flag stays set (non-blocking snackbar, 8 s).
- `P` on a focused row: `TaskRow` host keydown with `isHighPrioKey` (ignores modifiers, repeats, IME composition, typing targets; checkboxes/buttons are not typing targets, so the row's own checkbox and title button count as focus). `preventDefault` makes the Inbox page handler (`onKeydown` returns on `defaultPrevented`) skip its "start processing" `P`. The shell hotkeys use only `Q`, `?`, Ctrl+K and Ctrl+Shift+Space and also return on `defaultPrevented`. No Inbox processing action uses `p` (inbox-actions.ts), so no shortcut conflict.
- Inbox processing: `P` and the "High prio" button toggle `current()`; the current item stays pinned (`currentId` linkedSignal), so the high-prio-first reordering does not swap the item being processed.
- Task form: the checkbox is disabled with a hint on Someday and Tickler (`highPrioAllowed`), `patchFor`/`createRequest` never send `highPrio: true` there, matching the server rule at TaskService.kt:437. Save order (move, then patch) means moving Someday to Next and flagging in one save works; moving to Someday clears it server-side without a conflicting patch. The hint fires on create with the flag and on save when the flag went from off to on.
- Locale: only the 5 new units are added to messages.xlf (the remaining churn is line-number context); German targets exist in messages.de.xlf.

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | No unit tests for the toggle, P key or hint in the reviewed commits**
    - File: `web/src/app/features/gtd/ui/high-prio-toggle.ts:42`
    - Category: Tests
    - Problem: Acceptance criterion 3 requires unit tests for the toggle, the `P` key (ignored in inputs) and the hint (3 vs 4). In d832c1044..4b1c2a983 the only spec change is an adjusted assertion in task-detail.spec.ts; there is no test for `HighPrioToggle.toggle`/`hintAfterSet`, `isHighPrioKey`, `TaskRow` keydown, the Inbox processing `P`, the list-view wiring, or `highPrioAllowed`/`patchFor`/`createRequest` with `highPrio`. (Untracked spec files from the parallel test-writer, e.g. ui/high-prio-toggle.spec.ts and ui/task-row.spec.ts, were appearing in the working tree during this review; they were not part of the reviewed scope.)
    - Why it matters: Criterion 3 is not met by the committed code; the boundary (3 open high-prio tasks: no hint, 4: hint) and the "ignored in inputs" rule are exactly the regression-prone parts.
    - Suggested fix: Commit the test-writer's specs covering at least: hint shown at total 4 and not at 3, hint not shown on clearing or on a failed count, toggle refuses setting on Someday/tickler/done, `P` ignored in text inputs/with modifiers/on repeat, row `P` prevents the Inbox "start processing", Inbox processing `P` toggles the current item, and the form's `highPrio` patch/create mapping (including disabled on Someday/Tickler).

## P2 Medium

- [ ] **CR-2 | Overlapping high prio writes are not guarded outside the ListPage views**
    - File: `web/src/app/features/gtd/next/next-view.ts:258`, `web/src/app/features/gtd/today/today-view.ts:129`, `web/src/app/features/gtd/inbox/inbox-page.ts:257`
    - Category: Correctness
    - Problem: `ListPage.togglePrio` (Waiting, Scheduled) runs inside `run()`, which ignores a second action on a task while one is running. Next, Today and the Inbox call `highPrio.toggle` directly. `TaskStore.update` sends `If-Match` from the version of the task it is given, and the optimistic item keeps the old version until the server answers. So pressing `P` twice quickly on the same row in Next/Today/Inbox list, or `P` and then an action key (`N`, `S`, ...) in Inbox processing before the PATCH has answered, sends a second write with a stale ETag: the server answers 412, the second change is rolled back and an error is shown (in processing, the item's action fails and the item comes back). The Inbox `togglePrio` checks `busy` (actions running), but `run()` does not wait for or check a pending prio toggle.
    - Why it matters: The review checklist's "overlapping writes" case; on a slower connection the natural Inbox flow "P, then N" produces a spurious conflict error and a failed processing step.
    - Suggested fix: Guard the toggle per task the way ListPage does (a busy/in-flight set) in NextView, TodayView and InboxPage, and in Inbox processing either ignore action keys for an item whose prio toggle is in flight or let `run()` await the pending toggle before it moves the item.

## P3 Low

- [ ] **CR-3 | Two diverging definitions of "may be high prio"**
    - File: `web/src/app/features/gtd/ui/high-prio-toggle.ts:28`, `web/src/app/features/gtd/task-detail/task-draft.ts:122`
    - Category: Quality
    - Problem: `canBeHighPrio` (task: not SOMEDAY, no tickler date, not done) and `highPrioAllowed` (draft: not SOMEDAY, no tickler) encode the same rule twice with a difference: the form lets the user flag a completed task (SPEC §5.2 says "any open task"), while `P` and the Inbox button refuse it.
    - Why it matters: The rule can drift further between form and keyboard paths; behavior for done tasks differs by entry point.
    - Suggested fix: Decide whether done tasks may be flagged (SPEC suggests not) and express the rule once, e.g. have `highPrioAllowed` also respect the base task's `completedAt`, or derive both from one shared predicate.

## Review conclusion

Material issues found; fix before completing the task.
