---
title: Android: hide the High prio dashboard section when empty
status: done
owner: dell26/agent-21
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/dashboard,android/app/src/main/res,android/app/src/test/java/ch/sonensei/cockpit/dashboard]
prio: 2
lease_until: 
---
## Goal
Android: the dashboard "High prio" section is meant for rare exceptions, so it disappears entirely when there are
no open high-prio tasks, instead of showing "No high-prio tasks" (SPEC.md §8.7, updated), matching the web
(`web-dash-high-prio-hide-empty`). Follow-up to `and-high-prio-dash-review`.

## Acceptance criteria
- [x] Loaded with 0 open high-prio tasks: the section is not shown at all (no heading, no card, no empty slot or
  extra spacing); the other sections keep their order. The `dashboard_high_prio_empty` string (en + de) is removed
  - verified (2026-12-19 15:31+0100 by dell26/agent-21): ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.dashboard.*' (Robolectric Compose): DashboardScreenTest 'the high prio card is not shown without high-prio tasks, the other cards keep their order' + DashboardHighPrioHiddenTest shownWith tests -> pass; grep dashboard_high_prio_empty android/ -> no hits (en+de removed)
- [x] Loaded with >= 1 task: unchanged (list, oldest flag first, badge, tap opens the task)
  - verified (2026-12-19 15:31+0100 by dell26/agent-21): DashboardScreenTest 'high prio card shows title, list and badge age, oldest flag first' + DashboardHighPrioCardTest (badge, open task) -> pass
- [x] While loading the section is not shown; on failure (5xx, offline, summary `available=false`) it shows the usual
  error / offline state, as today
  - verified (2026-12-19 15:31+0100 by dell26/agent-21): DashboardScreenTest 'not shown while it loads', 'a failing high prio widget shows its error'; DashboardHighPrioHiddenTest offline card shows error; DashboardRepositoryTest available=false -> Failed -> all pass
- [x] The dashboard customize screen (hide / move) still lists "High prio", also when it is currently empty; its
  stored layout position is kept
  - verified (2026-12-19 15:31+0100 by dell26/agent-21): DashboardHighPrioHiddenTest 'the layout editor lists an empty high prio widget as shown, in its stored place' (listed, checked, between Inbox and Today, Move down -> 2) -> pass
- [x] When the data refreshes (pull to refresh, returning to the dashboard after flagging/unflagging a task) the
  section appears / disappears accordingly
  - verified (2026-12-19 15:31+0100 by dell26/agent-21): DashboardScreenTest 'appears and disappears as its data refreshes' (empty -> 1 task -> empty) + reload keeps prior task test -> pass; resume/pull refresh reuse ViewModel.refresh
- [x] Tests for empty (not shown), non-empty, loading and failure; `cd android && ./gradlew ktlintCheck
  testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-19 15:31+0100 by dell26/agent-21): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> pass (dashboard suite 192 tests, 0 failures); sh scripts/check.sh -> all checks passed

## Notes
Only the dashboard. The weekly review step 6 "High prio" block is out of scope.
- ASSUMPTION (2026-12-19 15:12+0100 by dell26/agent-21): During a reload the High prio card keeps showing its last non-empty data (no flicker); it is hidden only when loaded empty or on a first load. If High prio is the only visible widget and it is empty, the dashboard shows just the Customize button (no 'all hidden' hint, as the layout still has a visible widget).
- done by dell26/agent-21: `sh scripts/check.sh` passed in 90s on 131f34f72; criteria verified 6/6
