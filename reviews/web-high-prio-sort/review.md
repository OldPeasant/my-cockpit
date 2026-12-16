# Code Review

Date: 2026-12-16

Task: web-high-prio-sort - Web high prio list sorting

Scope: `git diff 223469566..03c3e73b3 -- web` (the task's implementation commit; HEAD 6c9696d4d differs from 03c3e73b3 only in `tasks/web-high-prio-sort.md`)

Requirements:
- tasks/web-high-prio-sort.md (acceptance criteria and the two recorded assumptions: per date group / per Today section ordering; Inbox processing follows the same order)
- SPEC.md §5.3 "High prio display" (and "New today" ordering in Next Actions)
- AGENTS.md project notes, existing web conventions (TaskStore / ListStore, task-row badge)
- Server semantics checked read-only: `Task.isHighPrio` is `highPrioSince != null`, the flag is cleared for Someday and tickler tasks

Git range:
- Branch: main
- HEAD: 6c9696d4d (code identical to 03c3e73b3)
- Base/start: 223469566dcc6d6eb3ffcf6a6c2f1bc15a7f8285
- Commits reviewed: 1 code commit (plus two task-file assumption commits)

Summary: 0 P0, 0 P1, 2 P2, 2 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

- [ ] **CR-1 | Inbox processing: a task flagged high prio elsewhere replaces the current item mid-edit and discards the inline changes**
    - File: `web/src/app/features/gtd/inbox/inbox-page.ts:81-89`
    - Category: Correctness
    - Problem: `queue` is now derived from the live `highPrioFirst` order and `current` is `queue()[0]`. The TaskStore refreshes on every TASK change event (`list-store.ts:88-93`). If a high-prio item arrives in the Inbox while the user is processing (for example a capture with the high prio flag from Android, or a flag set on another Inbox item from another device), it sorts ahead of the item being processed and becomes `current`. `currentId` changes, so the `linkedSignal`s `changes`, `projectChange`, `newProjectName` and `prompt` reset: the contexts, energy, estimate, project choice or open date/person prompt the user was entering for the previous item are dropped without notice, and the screen switches to a different item. Before this change new Inbox items were appended by position, so the current item stayed put. The same will happen once the Inbox-processing toggle (web-high-prio-toggle) lets the user unflag the current item while younger high-prio items exist.
    - Why it matters: silent loss of user input in the main processing flow, triggered by a normal multi-device action; it follows directly from the recorded assumption that the processing queue follows the live sort order.
    - Suggested fix: keep the item being processed pinned while processing is active (for example hold the current id in a signal that only advances after an action, a skip or stopping, and fall back to `queue()[0]` when that item leaves the Inbox), and let the high-prio order decide only which item comes next. Add a component test: processing item A with an inline change, a refresh adds a high-prio item B, A stays current with its change.

- [ ] **CR-2 | The views' use of the sort is untested; only the pure helper has tests**
    - File: `web/src/app/features/gtd/data/task-order.spec.ts` (no view-level specs changed except the rename in `next/next-view.spec.ts:255-276`)
    - Category: Tests
    - Problem: Acceptance criterion 1 names six views plus "project detail keeps its manual order", and two assumptions define view-specific behavior (sorting within Scheduled date groups and within Today sections, Inbox processing order). No component test checks that Inbox, Today, Waiting For (high prio before `waitingSince` order), Scheduled (per date group) or Tickler actually render high-prio tasks first, that the Next view puts high prio before New today with a filter or preset applied, or that project detail keeps its manual order with a high-prio task present. A view that renders `tasks.items()` instead of the sorted signal (as the Inbox `@if (tasks.items().length > 0)` header still legitimately does) would not be caught.
    - Why it matters: the wiring in six views is the part of this task most likely to regress, for example when another task edits these templates; the helper tests cannot detect it.
    - Suggested fix: add one rendering assertion per view in the existing specs (`lists/list-pages.spec.ts`, `today/*.spec.ts`, `inbox/*.spec.ts`, `next/next-view.spec.ts`, `projects/projects-pages.spec.ts`) with one older and one younger high-prio task plus a plain task, and for Next one case with a context filter that excludes a high-prio task.

## P3 Low

- [ ] **CR-3 | Garbled doc comment on the Next view task list**
    - File: `web/src/app/features/gtd/next/next-view.ts:112-114`
    - Category: Quality
    - Problem: the edit left the old sentence fragment in place: "narrowed to the area. Tasks released from / Open high-prio tasks come first, then the ones released from Scheduled today".
    - Why it matters: misleading documentation of the display order.
    - Suggested fix: drop the dangling "Tasks released from" fragment.

- [ ] **CR-4 | Re-export of `isNewToday` from next-view exists only for its spec**
    - File: `web/src/app/features/gtd/next/next-view.ts:56`
    - Category: Quality
    - Problem: `export { isNewToday } from '../data';` keeps a second public path for a helper that now lives in `gtd/data`; its only consumer is `next-view.spec.ts:32`, which already imports `highPrioFirst` from `../data`. The spec's `describe('isNewToday / highPrioFirst')` block also duplicates cases now covered in `task-order.spec.ts`.
    - Why it matters: two import paths for one function invite drift; small cleanup.
    - Suggested fix: import `isNewToday` from `../data` in the spec and remove the re-export (optionally move the remaining cases to `task-order.spec.ts`).

## Notes on verified behavior

- `highPrioFirst` is pure, stable (index tiebreak), compares `highPrioSince` as instants, excludes done tasks from the high-prio block and keeps a high-prio task that is also new today in the high-prio block only. This matches SPEC.md §5.3 ordering (high prio oldest first, then New today, then the normal order).
- `isOpenHighPrio` keys on `highPrioSince` while the task row badge requires `highPrio && highPrioSince`; the server derives `highPrio` from `highPrioSince`, so the two agree for server data.
- Filters and presets still apply: Next sorts after the server query and the area narrowing; every other view sorts only what its store loaded. TaskStore fetches all pages, so no high-prio task is hidden behind paging.
- Project detail is untouched and keeps its manual order.
- Tickler tasks cannot carry the flag on the server (cleared when a tickler date is set), so the Tickler sort is a harmless no-op today.

## Review conclusion

Material issues found; fix before completing the task.
