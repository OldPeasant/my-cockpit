# Fix Report

Date: 2026-12-16

Task: web-high-prio-sort - Web high prio list sorting

Scope: current task; findings CR-1, CR-3, CR-4 from `reviews/web-high-prio-sort/review.md` (base 223469566, HEAD 71432ce24). CR-2 was not passed to the fixer (the test-writer round covers it).

## Fixed findings

### CR-1 - Inbox processing: a high-prio item arriving mid-processing replaced the current item

Files changed:
- `web/src/app/features/gtd/inbox/inbox-page.ts`
- `web/src/app/features/gtd/inbox/inbox-page.spec.ts`

Problem:
`current` was `queue()[0]` of the live high-prio order. A refetch that brought a new high-prio item (or a flag set on another Inbox item) put it ahead of the item being processed, so it became current and the inline changes, project choice and open prompt (linked to `currentId`) were reset.

Fix:
`currentId` is now a `linkedSignal` over the queue and the processing flag: while processing, it keeps the previous id as long as that item is still in the queue; otherwise (item acted on, left the Inbox, or not processing) it takes the first item of the queue, so only the choice of the next item uses the high-prio order. `current` looks the pinned id up in the queue. `startProcessing` sets it explicitly to the first item (the template does not read it while the list is shown, so it could otherwise keep a stale pin). The existing behavior that an item whose action failed comes back as the current item is kept by setting `currentId` to that item after a failure (covered by the existing tests "brings an item back when its move/conversion fails after the next item came up").

New component tests in `inbox-page.spec.ts` ("high prio first" block):
- a high-prio item arriving via refetch does not replace the current item, which keeps its inline change (Creative) and is saved with it; the high-prio item comes next;
- another item getting the flag during processing does not replace the current item;
- after stopping (Esc) and starting again (P), processing begins with the first high-prio item.
All three fail with the pin disabled (checked by temporarily bypassing the pin condition, then restoring the file).

Validation:
- `npx ng test --include src/app/features/gtd/inbox/inbox-page.spec.ts --include src/app/features/gtd/next/next-view.spec.ts --watch=false` - Pass (170 tests)

### CR-3 - Garbled doc comment on the Next view task list

Files changed:
- `web/src/app/features/gtd/next/next-view.ts`

Problem:
The comment on the `tasks` computed kept the fragment "Tasks released from" before the new sentence.

Fix:
Removed the fragment; the comment now reads: the server's answer for the filter, narrowed to the area; open high-prio tasks come first, then the ones released from Scheduled today.

Validation:
- `npm run check` (lint and build) - Pass

### CR-4 - Re-export of isNewToday from next-view

Files changed:
- `web/src/app/features/gtd/next/next-view.ts`
- `web/src/app/features/gtd/next/next-view.spec.ts`

Problem:
`export { isNewToday } from '../data'` existed only for the spec.

Fix:
Removed the re-export; the component keeps its own import of `isNewToday` from `../data` (used by the template). The spec now imports `isNewToday` from `../data` and only the default `NextView` from `./next-view`. No other file imported `isNewToday` from next-view.

Validation:
- `npx ng test --include src/app/features/gtd/next/next-view.spec.ts --watch=false` - Pass (part of the 170 above)

## Not fixed

None of the supplied findings. CR-2 (view-level tests) was not in the list given to the fixer.

## Validation summary

Focused tests:
- `npx ng test --include src/app/features/gtd/inbox/inbox-page.spec.ts --include src/app/features/gtd/next/next-view.spec.ts --watch=false` - 170 passed

Full test suite:
- `cd web && npm run check` (api:check, lint, e2e:typecheck, test:ci, ng build) - exit 0; 205 test files, 5326 tests passed; "All files pass linting". Build warnings only for the existing bundle budget and the SCSS budgets of `inbox-page.scss` and `calendar-view.scss`, neither file touched by this task.

Lint/type-check/build:
- `npx prettier --write` on the four changed files - unchanged after formatting
- covered by `npm run check` above - Pass

`.taskcheck`:
- Not run (the parent runs it; the fixer was told not to run Gradle)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
