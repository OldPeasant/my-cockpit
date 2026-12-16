# Code Review

Date: 2026-12-16

Task: web-high-prio-sort - Web high prio list sorting

Scope: `git diff 223469566..cf12f847e -- web` (final revision; second review round). Focus on the fix commit cf12f847e (Inbox processing pin, CR-3/CR-4 cleanups) and the view tests added in 71432ce24.

Requirements:
- tasks/web-high-prio-sort.md (acceptance criteria and the two recorded assumptions: per date group / per Today section ordering; Inbox processing follows the same order)
- SPEC.md §5.3 "High prio display" (and "New today" ordering in Next Actions)
- AGENTS.md project notes, existing web conventions (TaskStore / ListStore, task-row badge)
- reviews/web-high-prio-sort/fixes.md (claimed fixes, verified against the code)

Git range:
- Branch: main
- HEAD: cf12f847e2c296c6b2e7646b6938c858e20bf182
- Base/start: 223469566dcc6d6eb3ffcf6a6c2f1bc15a7f8285
- Commits reviewed: 3 code commits (6c9696d4d feature, 71432ce24 tests, cf12f847e fixes) plus two task-file assumption commits
- Uncommitted changes: none at review start (only this report is written)

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Status of the first-round findings

- [x] **CR-1 | Inbox processing: a high-prio item arriving mid-processing replaced the current item** - Resolved.
    - `web/src/app/features/gtd/inbox/inbox-page.ts:92-109`: `currentId` is now a `linkedSignal` over `{ queue, processing }` that keeps the previous id while processing and while that item is still in the queue, otherwise falls back to `queue()[0]`. `current` looks the pinned id up in the queue, so a refetch with a new object for the same item keeps `currentId` (and thus `changes`, `projectChange`, `newProjectName`, `prompt`) intact.
    - Advancing still works: `run` adds the item to `busy`, it leaves the queue and the computation picks the first of the queue (high-prio order decides only the next item).
    - `startProcessing` (line 212) explicitly resets the pin; this is needed because the linkedSignal is lazy and is not read while the list is shown, so a stale pin from an earlier session could otherwise survive. Covered by the test "starts again with the first high-prio item after processing stopped".
    - Failure path (lines 330, 364, 373-375): after a failed action the item is set as current again when it is back in the queue and processing is still on. This preserves the pre-existing behavior (formerly implied by `queue()[0]`) that the existing tests "brings an item back when its move/conversion fails after the next item came up" assert; it does not newly discard inline changes compared to the base.
    - `toCalendar` (line 284) now also benefits: the item stays current while the calendar dialog is open even if a high-prio item arrives.
    - Tests: `inbox-page.spec.ts` "high prio first" block covers arrival via refetch with an inline change kept and saved, another item gaining the flag, and restart after Esc. I ran `npx ng test --include src/app/features/gtd/inbox/inbox-page.spec.ts --watch=false` -> 1 file, 110 tests passed.

- [x] **CR-2 | The views' use of the sort was untested** - Resolved by 71432ce24. Rendering assertions now exist for Inbox list and processing order (`inbox-page.spec.ts`), Waiting For (high prio before waiting-since order, `list-pages.spec.ts`), Scheduled (within date group, headings kept, `list-pages.spec.ts`), Tickler (`tickler-page.spec.ts`), Today (within each section, no lift across sections, `today-view.spec.ts`), Next (high prio, then New today with badge kept, context filter, area filter, preset, done task not lifted, `next-view.spec.ts`) and project detail manual order (`projects-pages.spec.ts`).

- [x] **CR-3 | Garbled doc comment on the Next view task list** - Resolved (`web/src/app/features/gtd/next/next-view.ts:109-112`).

- [x] **CR-4 | Re-export of `isNewToday` from next-view** - Resolved: the re-export is removed and `next-view.spec.ts` imports `isNewToday` from `../data`. The spec's remaining `isNewToday / highPrioFirst` block still partly overlaps `task-order.spec.ts`; that was the optional part of the suggestion and is not reported again.

## Notes on verified behavior

- `highPrioFirst` (`web/src/app/features/gtd/data/task-order.ts`) is pure, stable (index tiebreak), compares `highPrioSince` as instants, excludes done tasks from the high-prio block and keeps a high-prio task that is also new today in the high-prio block only, matching SPEC.md §5.3.
- Filters and presets still apply: Next sorts after the server query and the area narrowing; the other views sort only what their store loaded.
- Scheduled sorts within each date group and Today within each section, as the recorded assumption states; project detail is untouched.
- No security-relevant code, API contract, build file or dependency changes in scope.

## Delta review (cf12f847e to dab1229d0)

Scope: `git diff cf12f847e..dab1229d0 -- web`, final reviewed revision dab1229d0de9e6cfaa863d149e721c72555951d6. The delta adds only three tests to `web/src/app/features/gtd/inbox/inbox-page.spec.ts` (lines 307-383, "high prio first" block); no production code changed. Findings: 0 P0, 0 P1, 0 P2, 0 P3.

- "goes on with the first high-prio item when the item being processed leaves elsewhere": checks the `currentId` fallback to `queue()[0]` when the pinned item disappears from a refetch, that `changes` is reset (Creative not pressed, no `updateTask` call) and that the next action targets t5. Would fail if the pin survived a missing item or inline changes were carried over.
- "keeps a high-prio item being processed when its flag is cleared elsewhere": the pinned t4 sorts last after losing the flag, yet stays current; the `If-Match: "2"` assertion proves the refetched object (not a stale copy) is used. Would fail without the pin (Young flag would be shown).
- "brings a failed item back before a high-prio item that arrived meanwhile": covers the failure path in `run` (`currentId.set(task.id)` after a rejected move) together with a concurrent refetch; would fail without that line (the pinned t3 would remain). The deferred rejection is controlled by the test, the shared `refresh()` helper is used as in the existing tests, so there is no timing dependency.
- Assertions are behavioral (rendered title, remaining count, aria-pressed, API call parameters); fixtures are fictitious.
- I ran `npx ng test --include src/app/features/gtd/inbox/inbox-page.spec.ts --watch=false` at dab1229d0 -> 1 file, 110 tests passed.

## Review conclusion

No material issues found. All four first-round findings (CR-1 to CR-4) are resolved, and the test-only delta adds no new findings. Final reviewed revision: dab1229d0de9e6cfaa863d149e721c72555951d6.
