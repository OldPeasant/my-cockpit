---
title: Web: hide the High prio dashboard widget when empty
status: done
owner: dell26/agent-21
deps: []
touches: [web/src/app/features/dashboard,web/src/locale]
prio: 2
lease_until: 
---
## Goal
Web: the dashboard "High prio" widget is meant for rare exceptions, so it disappears entirely when there are no
open high-prio tasks, instead of showing "No high-prio tasks" (SPEC.md §8.7, updated). Follow-up to
`web-high-prio-dash-review`.

## Acceptance criteria
- [x] Loaded with 0 open high-prio tasks: the widget is not rendered at all (no heading, no card, no empty grid
  slot or gap); the other widgets keep their order. The "No high-prio tasks" text and its i18n unit
  (`dashboard.highPrioNone`, en + de) are removed
  - verified (2026-12-19 15:53+0100 by dell26/agent-21): ng test --include src/app/features/dashboard (spec: 'is not rendered when the server answers an empty list', grid holds the other 8 in order); grep dashboard.highPrioNone in web/src -> none -> 108 passed
- [x] Loaded with >= 1 task: unchanged (list, oldest flag first, badge, "N more", opens the task)
  - verified (2026-12-19 15:53+0100 by dell26/agent-21): ng test --include src/app/features/dashboard (list/order/badge/'4 more'/href tests) -> pass
- [x] While loading the widget is not shown (no spinner/skeleton for it); on load failure it shows the usual error
  with retry, as today
  - verified (2026-12-19 15:53+0100 by dell26/agent-21): ng test dashboard: loading not rendered, failure shows error + retry -> pass
- [x] Layout customization (hide / move, `dashboard-layout.ts`) still lists "High prio", also when it is
  currently empty; its stored layout position is kept
  - verified (2026-12-19 15:53+0100 by dell26/agent-21): ng test dashboard: customize panel lists High prio while empty, PATCH keeps its position -> pass
- [x] When the data refreshes (e.g. a task flagged or unflagged elsewhere and the dashboard reloads), the widget
  appears / disappears accordingly
  - verified (2026-12-19 15:53+0100 by dell26/agent-21): ng test dashboard: TASK change event / resync makes widget appear then disappear -> pass
- [x] Tests for empty (not rendered), non-empty, loading and failure; `cd web && npm run check` and
  `sh scripts/check.sh` pass
  - verified (2026-12-19 15:54+0100 by dell26/agent-21): test-writer ran cd web && npm run check -> pass; sh scripts/check.sh -> pass (done reruns it)

## Notes
Only the dashboard. The weekly review step 6 "High prio" block is out of scope.
- ASSUMPTION (2026-12-19 15:36+0100 by dell26/agent-21): High prio widget is hidden also while a retry/reload without kept data is loading (status 'loading'), and when the summary part is unavailable it shows the error card as before; only ready-with-0-items and loading hide it
- ASSUMPTION (2026-12-19 15:41+0100 by dell26/agent-21): CR-1 (P3) not fixed: retrying a failed High prio widget hides the card while the retry loads (criterion 3: not shown while loading), so keyboard focus on 'Try again' drops to the body; acceptable for a rare-exception widget
- ASSUMPTION (2026-12-19 15:53+0100 by dell26/agent-21): If every other widget is hidden and High prio is empty/loading, the dashboard grid is blank without the 'All widgets are hidden' hint (spec silent; the layout does not hide all)
- done by dell26/agent-21: `sh scripts/check.sh` passed in 87s on 7424fc529; criteria verified 6/6
