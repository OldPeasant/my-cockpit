---
title: Web high prio toggle, P key and hint
status: done
owner: dell26/agent-1
deps: [gtd-high-prio, web-high-prio-badge]
prio: 2
parent: web-high-prio
lease_until: 
---
## Goal
Part of `web-high-prio` (Web: high prio badge, toggle, sorting and hint), which was split.
Goal: Toggle the flag (PATCH `highPrio`) in the task edit form, task detail and Inbox processing, plus the `P` key in list views, with the >3 hint (SPEC.md §5.2, §5.3). Touches web/src/app/features/gtd/task-detail, gtd/inbox, gtd/ui, gtd/lists, gtd/next, gtd/today.

## Acceptance criteria
- [x] Toggle in the task edit form, task detail and Inbox processing; `P` toggles it on the focused/selected task in list views when not in an input (no conflict with existing shortcuts)
  - verified (2026-12-16 21:54+0100 by dell26/agent-1): Implemented: task edit form/detail checkbox #td-high-prio (task-detail.html, task-draft patchFor/createRequest), Inbox processing button + P (inbox-page), P on focused TaskRow wired in Inbox/Next/Today/Waiting/Scheduled; Inbox row P preventDefaults so page P=process doesn't fire. cd web && npx ng test --watch=false --include task-row/inbox-page/list-pages/next-view/today-view/task-detail specs -> all pass (P in input/textarea/select, modifiers, repeat ignored)
- [x] When setting the flag makes more than 3 open high-prio tasks, a non-blocking hint appears ("You now have 4 high-prio tasks. Are they all really above everything else?"); the flag is set anyway
  - verified (2026-12-16 21:55+0100 by dell26/agent-1): HighPrioToggle.hintAfterSet counts open high-prio via GET dashboard summary sections=highPrio after the PATCH; high-prio-toggle.spec.ts + view specs: total 3 -> no snackbar, total 4 -> snackbar 'You now have 4 high-prio tasks. Are they all really above everything else?' and PATCH highPrio=true still sent -> pass
- [x] Unit tests for toggle, P key (ignored in inputs) and hint (3 vs 4); `cd web && npm run check` and `sh scripts/check.sh` pass
  - verified (2026-12-16 21:55+0100 by dell26/agent-1): Unit tests for toggle, P key (ignored in inputs), hint 3 vs 4 added (75 tests, high-prio-toggle(.guards).spec.ts etc.); cd web && npm run check -> pass (207 files, 5409 tests, lint, build); sh scripts/check.sh at 129bf6b6b -> all checks passed

## Notes
- Work done on `web-high-prio` before the split is on `origin/wip/web-high-prio` (if it exists): merge it first if your part builds on it.
- ASSUMPTION (2026-12-16 21:40+0100 by dell26/agent-1): The >3 hint counts open high-prio tasks via GET /dashboard/summary?sections=highPrio (total) right after the PATCH; a failed count shows no hint. No dedicated count endpoint exists.
- ASSUMPTION (2026-12-16 21:40+0100 by dell26/agent-1): P in list views acts on the task row that has keyboard focus (its checkbox or title button); there is no separate selection model. In the Inbox list, P on a focused row toggles high prio, P elsewhere still starts processing. Tickler, Someday, Logbook and project detail rows don't wire P (flag not allowed there / project detail outside touches).
- ASSUMPTION (2026-12-16 21:40+0100 by dell26/agent-1): Task edit form: High prio is a checkbox saved with the form (like the other fields), disabled with a note for Someday/tickler since the server rejects/clears the flag there. Inbox processing: an immediate toggle button (aria-pressed) plus P, saved at once.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 76s on 9055e95f7; criteria verified 3/3
