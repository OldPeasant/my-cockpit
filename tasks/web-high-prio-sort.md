---
title: Web high prio list sorting
status: done
owner: dell26/agent-1
deps: [gtd-high-prio]
prio: 2
parent: web-high-prio
lease_until: 
---
## Goal
Part of `web-high-prio` (Web: high prio badge, toggle, sorting and hint), which was split.
Goal: Inbox, Next Actions, Today, Waiting For, Scheduled and Tickler list open high-prio tasks first (SPEC.md §5.3). Touches web/src/app/features/gtd/data, gtd/lists, gtd/next, gtd/today, gtd/inbox.

## Acceptance criteria
- [x] Inbox, Next Actions, Today, Waiting For, Scheduled and Tickler list open high-prio tasks first (oldest `highPrioSince` first), then "New today", then the rest in their normal order; filters and presets still apply. Project detail keeps its manual order
  - verified (2026-12-16 21:23+0100 by dell26/agent-1): cd web && npm run check at dab1229d0 -> 205 files / 5329 tests pass; component specs (inbox-page, next-view, today-view, list-pages [Waiting, Scheduled per date group], tickler-page, projects-pages) assert open high-prio first by oldest highPrioSince, then New today, then normal order; context/area filter and preset still applied; project detail keeps manual order
- [x] One shared, pure sort helper with unit tests (high prio ordering, with New today, with filters/presets); `cd web && npm run check` and `sh scripts/check.sh` pass
  - verified (2026-12-16 21:23+0100 by dell26/agent-1): shared pure helper highPrioFirst in web/src/app/features/gtd/data/task-order.ts with task-order.spec.ts (high prio order, New today, filter composition; 100% stmt/branch); cd web && npm run check -> pass; sh scripts/check.sh -> all checks passed

## Notes
- Work done on `web-high-prio` before the split is on `origin/wip/web-high-prio` (if it exists): merge it first if your part builds on it.
- ASSUMPTION (2026-12-16 21:07+0100 by dell26/agent-1): Scheduled is grouped by date and Today by section: high-prio tasks come first within each date group / section (not a separate block above), so date headings and Today sections stay intact.
- ASSUMPTION (2026-12-16 21:07+0100 by dell26/agent-1): Inbox processing mode follows the same order (high-prio items are processed first), since the queue is the Inbox list.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 78s on 638bc5960; criteria verified 2/2
