# Fix Report

Date: 2026-12-16

Task: web-high-prio-dash-review - Web: High prio dashboard widget and weekly review block

Scope: current task, findings CR-1 (P2) and CR-2 (P3) of `reviews/web-high-prio-dash-review/review.md`

## Fixed findings

### CR-1 — High prio block and Next Actions part get out of sync for the same task

Files changed:
- `web/src/app/features/review/steps/step-list.ts`
- `web/src/app/features/review/steps/high-prio-block.ts`
- `web/src/app/features/review/steps/next-actions-step.ts`
- `web/src/app/features/review/steps/step-lists.spec.ts`

Problem:
A high-prio task in the NEXT list was held twice (block and Next Actions part), each with its own
version. Unflag in the block left a stale version on the Next Actions copy (a later done, someday or
delete sent an outdated If-Match), and done, someday or delete in the Next Actions part left the task
in the block.

Fix:
- `step-list.ts`: the decision logic (items, decide, drop, replace, status, busy) moved into a new
  base `DecisionList`, fed through `show(items)`; `StepList` extends it and keeps loading on creation
  (`fetch`, `load`, `failed`), so the other steps are unchanged. `replace` is now protected.
- `high-prio-block.ts`: the block is a `DecisionList` fed by the step through the inputs `tasks` and
  `failed`; it emits `retry`, `completed` (as before) and `unflagged` with the task returned by
  `updateTask`.
- `next-actions-step.ts`: on `unflagged` the Next Actions copy is replaced by the returned task,
  keeping its `stale` flag; done, someday and delete drop the task from the block once the server call
  succeeded (keep does not, the task is still open). Done in the block still drops it from Next
  Actions. The markup of the Next Actions part is unchanged.

Validation:
- `cd web && npx ng test --watch=false --include='src/app/features/review/**/*.spec.ts' --include='src/locale/*.spec.ts'` — Pass (8 files, 145 tests)
- New tests: unflag followed by Done in the Next Actions part sends `If-Match: "4"` (the new version);
  the stale mark survives the unflag; Done, Someday and Delete in the Next Actions part remove the task
  from the block; Keep leaves it in the block; a failed Done leaves it in both parts.

### CR-2 — Step 6 loads the same endpoint twice

Files changed:
- `web/src/app/features/review/steps/high-prio-block.ts`
- `web/src/app/features/review/steps/next-actions-step.ts`
- `web/src/app/features/review/steps/step-lists.spec.ts`

Problem:
The block and the Next Actions step each called `getReviewNextActions({ olderThanDays: 30 })`.

Fix:
Only `NextActionsStep.fetch` calls the endpoint; it keeps `highPrio` of the response in a signal that
feeds the block. The block shows the step's loading state, and on a failed load its own alert with
"Try again", which reloads the whole step once (the Next Actions part keeps its own alert and retry,
both trigger the same single load). The duplicated constant 30 is gone from the block.

Validation:
- New test "loads the block and the next actions with one request": exactly one
  `getReviewNextActions` call with `{ olderThanDays: 30 }`.
- Block load error test now expects one load and one reload (2 calls) and both parts loaded afterwards;
  new test for the block's loading state.
- The shared "load error with a retry" test for step 6 now expects 1 load, one click, 2 loads (it
  previously clicked once per part because there were two loads).

## Not fixed

### CR-3 — "N more" link of the High prio widget points to Next Actions only

Status:
Requires decision

Reason:
Per the parent worker, handled by a recorded assumption without a code change; not in the scope given
to the fixer.

## Validation summary

Focused tests:
- `cd web && npx ng test --watch=false --include='src/app/features/review/**/*.spec.ts' --include='src/locale/*.spec.ts'` — Pass, 145 tests
- `npx prettier --write` on the four changed files — no changes needed

Full test suite:
- `cd web && npm run test:ci` — Pass, 207 files, 5441 tests
- `cd web && npm run check` (api:check, lint, e2e:typecheck, test:ci, ng build) — Pass; the build
  prints only existing budget warnings for unrelated files (initial bundle, inbox-page.scss,
  calendar-view.scss)

Lint/type-check/build:
- `cd web && npm run lint` — Pass (all files pass linting)
- i18n: no message changed (same ids and texts), so no extract was needed

`.taskcheck`:
- Not run (it includes Gradle builds, which the parent worker asked not to run; the web part of it,
  `npm run check`, passed)

Remaining unresolved findings:
1 (CR-3, handled by the parent worker with an assumption)

## Final status

All validated findings fixed and validation passed.
