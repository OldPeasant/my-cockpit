---
title: Web: high prio badge, toggle, sorting and hint
status: done
owner: dell26/agent-1
deps: [gtd-high-prio, web-high-prio-badge, web-high-prio-sort, web-high-prio-toggle]
touches: [web/src/app/features/gtd,web/src/app/features/capture]
prio: 2
lease_until: 
subtasks: web-high-prio-badge, web-high-prio-sort, web-high-prio-toggle
releases: 0
extended: 
---
## Goal
High prio in the web task views (SPEC.md §5.3 "High prio display", §5.2 "High prio", §4.5 `!!`).

## Acceptance criteria
- [x] Toggle in the task edit form, task detail and Inbox processing; `P` toggles it on the focused/selected task in
  list views when not in an input (no conflict with existing shortcuts)
  - verified (2026-12-16 22:05+0100 by dell26/agent-1): cd web && npx ng test --watch=false --include src/app/features/gtd --include src/app/features/capture (code-reviewer, HEAD 75746d9b9) -> 46 files/1377 tests pass: task-detail.spec + task-draft.spec (edit form/detail checkbox), inbox-page.spec (processing button + P), task-row/next-view/today-view/list-pages specs (P on focused row in Inbox/Next/Today/Waiting/Scheduled; ignored in inputs, with modifiers and on key repeat; Inbox row P does not trigger process). Reviewer checked global shortcuts (Ctrl+K, Q, Ctrl+Shift+Space, ?) for no clash. P not wired on project detail (assumption recorded)
- [x] A high-prio task shows an icon plus the text "High prio" (de: "Hohe Priorität") and its age
  ("High prio · 12 days"), not color only, in every task list, project detail, task detail and Logbook
  - verified (2026-12-16 22:05+0100 by dell26/agent-1): npm --prefix web run check at f3d211078 (test-writer) -> 207 files/5412 tests pass: high-prio-badge.spec (icon svg + 'High prio · 12 days', 0/1/n days), task-row.spec (shared row of all lists), new inbox-page.spec + tickler-page.spec badge tests, task-detail.spec, projects-pages.spec (project detail), list-pages.spec (Logbook); messages-de.spec asserts 'Hohe Priorität' and all de high-prio texts
- [x] Inbox, Next Actions, Today, Waiting For, Scheduled and Tickler list open high-prio tasks first (oldest
  `highPrioSince` first), then "New today", then the rest; filters and presets still apply. Project detail keeps its
  manual order
  - verified (2026-12-16 22:05+0100 by dell26/agent-1): npm --prefix web run check at f3d211078 -> pass (5412 tests): task-order.spec (shared highPrioFirst: oldest highPrioSince first, then New today, then rest; filter composition; 100% coverage) + inbox-page, next-view, today-view (per section), list-pages (Waiting, Scheduled per date group), tickler-page specs assert order with filters/presets; projects-pages.spec asserts project detail keeps manual order
- [x] When setting the flag makes more than 3 open high-prio tasks, a non-blocking hint appears ("You now have 4
  high-prio tasks. Are they all really above everything else?"); the flag is set anyway
  - verified (2026-12-16 22:05+0100 by dell26/agent-1): npm --prefix web run check at f3d211078 -> pass: high-prio-toggle.spec + view specs: total 3 open high-prio -> no snackbar; total 4 -> non-blocking snackbar 'You now have 4 high-prio tasks. Are they all really above everything else?' while PATCH highPrio=true is still sent; code-reviewer confirmed the hint fires on every way of setting the flag
- [x] Capture dialog preview shows `!!` as high prio
  - verified (2026-12-16 22:05+0100 by dell26/agent-1): npm --prefix web run check at f3d211078 -> pass: capture-dialog.spec 'shows !! as a high prio token' (preview highPrio=true renders '!! High prio' token, false renders none); de text checked in messages-de.spec
- [x] Unit tests for sorting (with New today and filters), badge, toggle, hint; `cd web && npm run check` and
  `sh scripts/check.sh` pass. Use the frontend-design skill for the badge
  - verified (2026-12-16 22:08+0100 by dell26/agent-1): Unit tests: task-order.spec (sorting with New today and filters), high-prio-badge.spec, high-prio-toggle(.guards).spec, view specs (hint 3 vs 4) + new inbox/tickler badge and de-text specs; npm --prefix web run check at f3d211078 -> pass (207 files/5412 tests, lint, build); sh scripts/check.sh at f3d211078 -> all checks passed. frontend-design skill used for the badge in web-high-prio-badge
- split by dell26/agent-1: into web-high-prio-badge, web-high-prio-sort, web-high-prio-toggle. Nothing implemented yet; too big for one session with the quality gate (badge, sorting across 6 lists, toggle+P+hint, capture preview). Split into badge, sort, toggle; parent only integrates and verifies. Once they are done, this task is only integration: merge what is left on wip/web-high-prio (if anything), verify the acceptance criteria end to end, done.
- ASSUMPTION (2026-12-16 22:05+0100 by dell26/agent-1): P key toggles high prio in Inbox/Next/Today/Waiting/Scheduled list views; not wired on project detail, Someday, Logbook or Tickler (tickler/someday tasks cannot be flagged; project detail is not a list view per SPEC 5.3) and P is not listed in the ? shortcut overview. Accepted review findings CR-1/CR-2 (P3)
- done by dell26/agent-1: `sh scripts/check.sh` passed in 78s on 1b5904719; criteria verified 6/6
