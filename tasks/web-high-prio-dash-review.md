---
title: Web: High prio dashboard widget and weekly review block
status: done
owner: dell26/agent-1
deps: [dash-review-high-prio-server,web-high-prio]
touches: [web/src/app/features/dashboard,web/src/app/features/review]
prio: 2
lease_until: 
---
## Goal
Web: the "High prio" dashboard widget (SPEC.md §8.7) and the "High prio" block in weekly review step 6 (SPEC.md §8.6).

## Acceptance criteria
- [x] Dashboard widget "High prio": open high-prio tasks (title, list, age), oldest flag first, each opens the task;
  empty state "No high-prio tasks"; shown by default after Today; can be hidden and moved like the other widgets
  (`dashboard-layout.ts` `WIDGET_IDS`, stored layouts without it get it added)
  - verified (2026-12-16 22:44+0100 by dell26/agent-1): cd web && npx ng test --watch=false --include dashboard/review/locale specs -> 11 files, 246 passed: dashboard-data/page/layout specs cover highPrio widget list (title link /tasks/:id, list name, badge, oldest-first server order), empty 'No high-prio tasks', failure+retry, default position after Today, hide/move, stored layout without highPrio gets it appended and shown
- [x] Review step 6 starts with a "High prio" block: each open high-prio task with its age, "Still high prio?" with
  keep / unflag / done; then the existing Next Actions part unchanged
  - verified (2026-12-16 22:44+0100 by dell26/agent-1): same ng test run -> step-lists.spec.ts: step 6 starts with High prio block (age badge, 'Still high prio?', keep no call / unflag PATCH highPrio:false If-Match / done completeTask If-Match), Next Actions part tests unchanged and passing, block and list stay in sync
- [x] Reuses the badge from `web-high-prio`; tests for widget (list, empty, failure), layout migration and the review
  block; `cd web && npm run check` and `sh scripts/check.sh` pass
  - verified (2026-12-16 22:45+0100 by dell26/agent-1): HighPrioBadge from gtd/ui reused in widget and review block; tests in dashboard-data/page/layout and step-lists specs (widget list/empty/failure, layout migration, review block); cd web && npm run check -> pass (fixer, 5441 tests + ng build); sh scripts/check.sh at 26da93f48 -> all checks passed, exit 0 (web 5443 tests passed, server + android ok)
- ASSUMPTION (2026-12-16 22:29+0100 by dell26/agent-1): High prio widget loads via GET /dashboard/summary?sections=highPrio (listTasks has no high-prio filter); its heading and 'N more' link to /next since there is no dedicated high-prio list page
- ASSUMPTION (2026-12-16 22:29+0100 by dell26/agent-1): Stored layouts without highPrio get it appended at the end (existing parseLayout rule for widgets added later), not inserted after Today; default layout puts it after Today
- ASSUMPTION (2026-12-16 22:29+0100 by dell26/agent-1): Review High prio block loads getReviewNextActions itself (second request to the same endpoint) to keep the Next Actions part unchanged; Done in the block also removes the task from the Next Actions part
- done by dell26/agent-1: `sh scripts/check.sh` passed in 79s on 25aa060d8; criteria verified 3/3
