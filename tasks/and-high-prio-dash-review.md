---
title: Android: High prio dashboard widget and weekly review block
status: in_progress
owner: dell26/agent-1
deps: [dash-review-high-prio-server,and-high-prio]
touches: [android/app/src/main/java/ch/sonensei/cockpit/dashboard,android/app/src/main/java/ch/sonensei/cockpit/review,android/app/src/main/res,android/app/src/test/java/ch/sonensei/cockpit/dashboard,android/app/src/test/java/ch/sonensei/cockpit/review,android/app/src/main/java/ch/sonensei/cockpit/launcher,android/app/src/test/java/ch/sonensei/cockpit/launcher,docs/LAUNCHER.md]
prio: 2
lease_until: 2026-12-17T00:33:55Z
---
## Goal
Android: the "High prio" dashboard widget (SPEC.md §8.7) and the "High prio" block in weekly review step 6 (SPEC.md §8.6),
matching the web.

## Acceptance criteria
- [ ] Dashboard shows a "High prio" section after Today: open high-prio tasks (title, list, age), oldest flag first,
  tapping opens the task; empty state "No high-prio tasks"; respects the shared layout setting (hidden/order) like the
  other widgets
- [ ] Review step 6 starts with a "High prio" block: keep / unflag / done per task, then the existing part unchanged
- [ ] Launcher open-screen request: `screen=highPrio` opens Next Actions (`launcher/ScreenOpenRequests.kt`
  `LauncherScreen`), with a test like the other values; `docs/LAUNCHER.md` drops its "planned" markers for it
- [ ] Reuses the badge from `and-high-prio`; tests for section (list, empty, failure) and review block;
  `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
- ASSUMPTION (2026-12-17 01:13+0100 by dell26/agent-1): Android High prio widget: added an HighPrioBadge(id, since, today) overload in gtd/next/HighPrioBadge.kt (outside touches, tiny) so the dashboard reuses the badge without building a GtdTask; widget placed after Today in default order (as web WIDGET_IDS); summary section 'available=false' shows as offline like a 5xx
