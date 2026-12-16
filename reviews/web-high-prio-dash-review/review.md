# Code Review

Date: 2026-12-16

Task: web-high-prio-dash-review - Web: High prio dashboard widget and weekly review block

Scope: round 2 review of the final code, `git diff 000018dde46cd1175efbb82dbf3d7258ef40a027..14dd16b84 -- web` (implementation 3adcabf22, tests 91936baed, fixes 14dd16b84)

Requirements:
- tasks/web-high-prio-dash-review.md acceptance criteria and recorded assumptions
- SPEC.md 5.2 (high prio rules: moving to SOMEDAY clears the flag), 5.3 (display), 8.6 step 6, 8.7 High prio widget
- AGENTS.md project notes
- Round 1 review (previous version of this file) and reviews/web-high-prio-dash-review/fixes.md

Git range:
- Branch: main
- HEAD: 14dd16b841eea9177e088d2d8a6472a1bcb7d7ca
- Base/start: 000018dde46cd1175efbb82dbf3d7258ef40a027
- Commits reviewed: 7 (3 touch web code; 4 touch only tasks/ or reviews/)
- Uncommitted changes: none at review start

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## Verification of round 1 findings

- CR-1 (P2, copies out of sync): fixed. `NextActionsStep.fetch` is the only loader and feeds the block
  through the `tasks` input. Unflag in the block emits the updated task and `NextActionsStep.unflagged`
  replaces the Next Actions copy, keeping `stale` (next-actions-step.ts:117). Done, Someday and Delete in
  the Next Actions part drop the task from the block only after the server call succeeded
  (next-actions-step.ts:123-130); Keep leaves it there. Dropping on Someday matches SPEC.md 5.2 (moving
  to SOMEDAY clears the flag, so the task is no longer high prio). Done in the block still drops it from
  the Next Actions part. Tests cover unflag then Done with `If-Match: "4"`, the kept stale mark, Done,
  Someday and Delete removing from the block, Keep leaving it, and failed actions leaving both parts.
- CR-2 (P3, double request): fixed. One `getReviewNextActions({ olderThanDays: 30 })` call per load;
  the block shows the step's loading and failure state and its retry reloads the whole step once
  (test "loads the block and the next actions with one request", block retry test expects 2 loads).
- CR-3 (P3, "N more" link to /next): handled by the recorded assumption in the task file (no
  dedicated high-prio list page exists); SPEC.md 8.7 defines no target. Accepted, not repeated.

## Regression check of the StepList refactor

`StepList` now extends the new `DecisionList`; `load` sets `failed`, then calls `show`, which sets
items, clears decided and sets `loaded` exactly as the old inline code did. `replace` changed from
private to protected and `drop`/`show` were added; none of `WaitingStep`, `ProjectsStep` or
`SomedayStep` defines a member with these names, so their behavior is unchanged. The shared "load
error with a retry" test still runs for all steps; for step 6 it now asserts one load before and two
after the retry.

## Acceptance criteria

1. Widget: `highPrio` sits right after `today` in `WIDGET_IDS`; the widget loads
   `GET /dashboard/summary?sections=highPrio` (server order, oldest flag first), shows title link to
   `/tasks/:id`, list name and `HighPrioBadge` age, "No high-prio tasks" empty state, and the shared
   failure/retry branch (also for an unavailable or missing part). Stored layouts without it get it
   appended (recorded assumption); hide and move work through the existing layout code. Met.
2. Review block: placed first in step 6, each task with badge age and "Still high prio?", Keep /
   Unflag / Done with If-Match; the Next Actions markup below is unchanged. Met.
3. Reuses `HighPrioBadge` from `features/gtd/ui`; tests exist for the widget (list, more, empty, three
   failure cases, hidden not loaded), layout migration (layout spec and page spec) and the review block.
   German translations exist for all new message ids. Whether `npm run check` and `sh scripts/check.sh`
   pass was not run by this reviewer (no Gradle per instructions); fixes.md records `npm run check`
   passing, and the parent must record `.taskcheck` evidence itself.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | Same task can be acted on in both parts while one action is still running**
    - File: `web/src/app/features/review/steps/next-actions-step.ts:123` and `web/src/app/features/review/steps/high-prio-block.ts:117`
    - Category: Correctness
    - Problem: the busy state is kept per list. While Unflag (or Done) on a task runs in the block, the
      buttons of the same task in the Next Actions part stay enabled and still carry the old version;
      clicking Done there before the first call returns sends a stale `If-Match` and gets a conflict
      (and the reverse for an action started in the Next Actions part).
    - Why it matters: narrow timing window, and the HTTP layer shows the error and the item stays, so
      nothing is lost; the user just sees an avoidable conflict message.
    - Suggested fix: optional; e.g. disable a task's buttons in both parts while either part has it in
      `busy`, or leave as is.

## Review conclusion

No material issues found. Round 1 findings CR-1 and CR-2 are fixed and tested, CR-3 is covered by a
recorded assumption; the remaining P3 is optional.
