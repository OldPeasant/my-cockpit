---
title: Android: High prio dashboard widget and weekly review block
status: done
owner: dell26/agent-1
deps: [dash-review-high-prio-server,and-high-prio]
touches: [android/app/src/main/java/ch/sonensei/cockpit/dashboard,android/app/src/main/java/ch/sonensei/cockpit/review,android/app/src/main/res,android/app/src/test/java/ch/sonensei/cockpit/dashboard,android/app/src/test/java/ch/sonensei/cockpit/review,android/app/src/main/java/ch/sonensei/cockpit/launcher,android/app/src/test/java/ch/sonensei/cockpit/launcher,docs/LAUNCHER.md]
prio: 2
lease_until: 
releases: 2
extended: 
---
## Goal
Android: the "High prio" dashboard widget (SPEC.md §8.7) and the "High prio" block in weekly review step 6 (SPEC.md §8.6),
matching the web.

## Acceptance criteria
- [x] Dashboard shows a "High prio" section after Today: open high-prio tasks (title, list, age), oldest flag first,
  tapping opens the task; empty state "No high-prio tasks"; respects the shared layout setting (hidden/order) like the
  other widgets
  - verified (2026-12-17 02:00+0100 by dell26/agent-1): ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.dashboard.*' (DashboardScreenTest high-prio list/order/badge, empty 'No high-prio tasks', failure; DashboardHighPrioCardTest tap opens task; DashboardSlotsTest/LayoutTest with HIGH_PRIO after TODAY, hidden/order) at 877cf2b7c -> 637 tests in review/dashboard/launcher/next, 0 failures
- [x] Review step 6 starts with a "High prio" block: keep / unflag / done per task, then the existing part unchanged
  - verified (2026-12-17 02:00+0100 by dell26/agent-1): ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*' (ReviewHighPrioViewModelTest keep/unflag/done, ReviewHighPrioActionsTest unflag body {highPrio:false}+If-Match, ReviewHighPrioBlockTest block before existing step part) -> pass, 0 failures
- [x] Launcher open-screen request: `screen=highPrio` opens Next Actions (`launcher/ScreenOpenRequests.kt`
  `LauncherScreen`), with a test like the other values; `docs/LAUNCHER.md` drops its "planned" markers for it
  - verified (2026-12-17 02:00+0100 by dell26/agent-1): ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' (ScreenOpenRequestsTest screen=highPrio -> NEXT_ACTIONS) -> pass; grep planned docs/LAUNCHER.md: no highPrio planned marker
- [x] Reuses the badge from `and-high-prio`; tests for section (list, empty, failure) and review block;
  `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-17 02:00+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck lintDebug -> success; sh scripts/check.sh at ccc5e40e3 (full android ktlint+testDebugUnitTest+lint, server, web) -> all checks passed; dashboard uses HighPrioBadge from gtd/next
- ASSUMPTION (2026-12-17 01:13+0100 by dell26/agent-1): Android High prio widget: added an HighPrioBadge(id, since, today) overload in gtd/next/HighPrioBadge.kt (outside touches, tiny) so the dashboard reuses the badge without building a GtdTask; widget placed after Today in default order (as web WIDGET_IDS); summary section 'available=false' shows as offline like a 5xx
- release by dell26/agent-1: DONE (committed): launcher HIGH_PRIO(highPrio->Next) + tests + LAUNCHER.md planned markers removed; dashboard WidgetId.HIGH_PRIO after TODAY, WidgetData.HighPrio loaded via DashboardApi summary sections=highPrio (DashboardRepository now takes DashboardApi), HighPrioTasks rows (title, list label, HighPrioBadge overload by id/since in gtd/next), strings en/de. LEFT: (1) 12 existing dashboard tests hard-code the old 8-widget list and fail (DashboardSlotsTest, DashboardLayoutTest, DashboardSaveLayoutTest, DashboardDestinationTest, DashboardScreenTest 'each card opens'): add highPrio after today in expectations; (2) new tests for HighPrio section (list, empty, failure/available=false); (3) review step 6 High prio block: ReviewNextActionListResponse already has highPrio (WeeklyReviewApi next-actions), web ref web/src/app/features/review/steps/high-prio-block.ts; keep/unflag (PATCH highPrio=false)/done per task above the existing list + tests; (4) quality gate + verify + done.
- release by dell26/agent-1: DONE (committed): launcher highPrio + tests + LAUNCHER.md; dashboard HIGH_PRIO widget after Today (summary sections=highPrio, HighPrioBadge overload), existing dashboard tests updated to the 9-widget layout, new DashboardScreenTest cases (list/order/badge, empty 'No high-prio tasks', failure); dashboard+launcher unit tests green. LEFT: (1) DashboardRepositoryTest cases for highPrio (ok list, available=false -> failure, item without highPrioSince skipped) - can be left to test-writer; (2) review step 6 High prio block: ReviewNextActionListResponse.highPrio (TaskResponse list) from getReviewNextActions; add ReviewUiState.highPrio StepData, keep/unflag(PATCH highPrio=false with If-Match)/done per task above NextActionsStep, web ref web/src/app/features/review/steps/high-prio-block.ts, strings en/de, tests; (3) quality gate (test-writer, code-reviewer), verify, done.
- ASSUMPTION (2026-12-17 01:26+0100 by dell26/agent-1): Android review step 6 High prio block: loaded from the same getReviewNextActions answer (its highPrio field; missing field = empty block); shown only once the step's load arrived (the step's own spinner/retry covers loading and failure for both parts); done/delete/someday in the next-actions list also removes the task from the block; unflag updates the next action's version for later If-Match
- done by dell26/agent-1: `sh scripts/check.sh` passed in 81s on e9a406bf1; criteria verified 4/4
