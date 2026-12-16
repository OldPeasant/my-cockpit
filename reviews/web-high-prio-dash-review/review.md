# Code Review

Date: 2026-12-16

Task: web-high-prio-dash-review - Web: High prio dashboard widget and weekly review block

Scope: implementation commit 29b682c1b on top of task base 000018dde (`git diff 000018dde..29b682c1b`)

Requirements:
- tasks/web-high-prio-dash-review.md acceptance criteria
- SPEC.md sections 5.2/5.3 (high prio display), 8.6 step 6, 8.7 High prio widget
- AGENTS.md project notes

Git range:
- Branch: main
- HEAD: 29b682c1b
- Base/start: 000018dde46cd1175efbb82dbf3d7258ef40a027
- Commits reviewed: 1

Summary: 0 P0, 0 P1, 1 P2, 2 P3

Notes: the reviewed commit adds no tests; the parent stated the test-writer is adding them in
parallel (widget list/empty/failure, layout migration, review block). Test coverage for criterion 3 was
therefore not assessed here and must be confirmed from tests.md and a fresh review of the final code.
Checked and found correct: `highPrio` added to `WIDGET_IDS` right after `today` (stored layouts without
it get it through the existing layout merge), widget reuses `HighPrioBadge`, shows title, list name
and age, links to `/tasks/:id` (route exists in gtd.routes.ts), empty state "No high-prio tasks",
failure handled by the shared widget error branch; review block placed before the unchanged Next
Actions part with keep / unflag / done, loading, error and retry states.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

- [ ] **CR-1 | High prio block and Next Actions part get out of sync for the same task**
    - File: `web/src/app/features/review/steps/high-prio-block.ts:108` and `web/src/app/features/review/steps/next-actions-step.ts:27`
    - Category: Correctness
    - Problem: an open high-prio task in the NEXT list appears in both the block and the Next Actions part, each holding its own copy (with its own `version`). Only "done" in the block is propagated (`completed` -> `drop`). "Unflag" in the block bumps the server version, but the Next Actions copy keeps the old version, so a later done/someday/delete on it sends a stale `If-Match` and fails with a conflict. In the other direction, completing/deleting/moving the task in the Next Actions part leaves it in the High prio block, where keep/unflag/done then act on a task that is no longer open (or fail with a stale version).
    - Why it matters: in a normal weekly review flow (unflag first, then go through next actions) the user hits a conflict error for an action that should just work.
    - Suggested fix: after unflag, update the Next Actions item with the returned task (e.g. emit the updated task and `replace` it in the step), and drop the task from the block when the Next Actions part completes, deletes or moves it; alternatively let one owner hold both lists from a single `getReviewNextActions` response. Add a test for unflag followed by done in the Next Actions part.

## P3 Low

- [ ] **CR-2 | Step 6 loads the same endpoint twice**
    - File: `web/src/app/features/review/steps/high-prio-block.ts:102`
    - Category: Quality
    - Problem: the block and the Next Actions step each call `getReviewNextActions({ olderThanDays: 30 })`; the 30 is duplicated, and the two parts can load different snapshots (one may fail while the other succeeds).
    - Why it matters: double request and duplicated constant; contributes to CR-1.
    - Suggested fix: fetch once in the step and pass `highPrio` to the block as an input, or share a constant at least.

- [ ] **CR-3 | "N more" link of the High prio widget points to Next Actions only**
    - File: `web/src/app/features/dashboard/dashboard-page.html:188` and `web/src/app/features/dashboard/dashboard-page.ts:28`
    - Category: Correctness
    - Problem: the widget lists high-prio tasks of any list, but the title link and the "more" link go to `/next`, which does not show high-prio tasks in Inbox, Waiting For, Scheduled or Someday.
    - Why it matters: with more than the shown number of tasks, the remaining ones may not be reachable from the link. Minor, since SPEC.md 8.7 does not define a target.
    - Suggested fix: link to a view that shows all high-prio tasks (e.g. search with a high-prio filter, if one exists), or record the choice with `tasks.py assume`.

## Review conclusion

Material issues found; fix before completing the task (CR-1 is a medium-priority correctness issue; tests for criterion 3 still need to be confirmed on the final code).
