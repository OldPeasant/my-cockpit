---
title: Server: high prio dashboard section and weekly review block
status: done
owner: dell26/agent-1
deps: [gtd-high-prio]
touches: [server/src/main/kotlin/ch/sonensei/cockpit/dashboard,server/src/main/kotlin/ch/sonensei/cockpit/review,server/src/main/kotlin/ch/sonensei/cockpit/core/settings/infra/DashboardSettings.kt,server/src/test/kotlin/ch/sonensei/cockpit/dashboard,server/src/test/kotlin/ch/sonensei/cockpit/review,api/openapi.yaml,web/src/app/api/generated,docs/LAUNCHER.md]
prio: 2
lease_until: 
---
## Goal
Server data for the high-prio dashboard widget (SPEC.md §8.7 "High prio widget") and the "High prio" block of weekly
review step 6 (SPEC.md §8.6).

## Acceptance criteria
- [x] Dashboard summary (`DashboardSummaryService` / `DashboardSummaryResponse`) gets a `highPrio` section (also a
  valid `sections` value): a task part like `waitingOverdue` with all open high-prio tasks of any list, oldest flag
  first, `limit` and `total` as for the other parts, same `available`/failure handling. Every dashboard task item
  (all sections) gets `highPrioSince` (instant, null when not flagged). This is the launcher contract in
  `docs/LAUNCHER.md` "High prio (planned)": implement it exactly, then drop the "planned" markers for the server part
  - verified (2026-12-16 14:47+0100 by dell26/agent-1): cd server && ./gradlew test --tests '*HighPrio*' --tests '*DashboardSettingsWebTests*' (test-writer, final code) -> DashboardHighPrioWebTests 9 + DashboardHighPrioServiceTests 7 pass: ordering, limit/total, sections=highPrio, failure handling, highPrioSince; LAUNCHER.md planned markers dropped for server part (code-review)
- [x] The server's dashboard layout setting (`DashboardSettings.DASHBOARD_WIDGETS`) knows the new widget id; by default
  it is shown and placed right after Today; existing stored layouts get it added (shown) without losing their order
  - verified (2026-12-16 14:47+0100 by dell26/agent-1): same gradle run -> DashboardWidgetsHighPrioTests 10 + DashboardSettingsWebTests 6 pass: highPrio after today, migration of stored layouts keeps order, 49/50-entry cap
- [x] Weekly review step NEXT_ACTIONS data includes the open high-prio tasks of any list (not deleted, not completed),
  oldest flag first, separate from the stale/next list; "unflag" works through the normal task update (no new endpoint
  unless the step needs one)
  - verified (2026-12-16 14:49+0100 by dell26/agent-1): cd server && ./gradlew test --tests '*HighPrio*' (test-writer, final code) -> WeeklyReviewHighPrioWebTests 6 pass: any list, oldest flag first, completed/deleted excluded, empty, separate from stale list, unflag via PATCH
- [x] `api/openapi.yaml` and `web/src/app/api/generated/` regenerated
  - verified (2026-12-16 14:47+0100 by dell26/agent-1): UPDATE_OPENAPI regenerated api/openapi.yaml (da0c0c26d); npm --prefix web run api:gen on final code -> no diff in web/src/app/api/generated; OpenApiContractTest runs in sh scripts/check.sh
- [x] Tests cover ordering, completed/deleted tasks excluded, empty case, layout default/migration.
  `cd server && ./gradlew check` and `sh scripts/check.sh` pass
  - verified (2026-12-16 15:02+0100 by dell26/agent-1): Task tests (DashboardHighPrio*, DashboardWidgetsHighPrioTests, DashboardSettingsWebTests, WeeklyReviewHighPrioWebTests: 38 tests) pass, covering ordering, completed/deleted excluded, empty case, and layout default/migration; sh scripts/check.sh at a4fef6a97 (includes server ./gradlew ktlint + tests, OpenApiContractTest) -> all checks passed
- ASSUMPTION (2026-12-16 13:57+0100 by dell26/agent-1): dashboardWidgets layout migration is done on read/write in SettingType.TextList(normalize=...) (small change in core/settings/domain/SettingDefinition.kt): a non-empty stored layout without highPrio gets 'highPrio' inserted after the today entry (or appended when today is absent); the empty default stays empty (= clients' default, whose order web/android tasks set)
- ASSUMPTION (2026-12-16 13:57+0100 by dell26/agent-1): High prio tasks for dashboard and review are read via TaskService.list(TaskFilter()) and filtered in memory (no gtd repository query added, gtd is outside touches); fine for a single-user task count
- ASSUMPTION (2026-12-16 13:57+0100 by dell26/agent-1): Review NEXT_ACTIONS response gets an optional 'highPrio' array (TaskResponse items) next to 'items'; dashboard highPrio items compute 'overdue' from dueDate < summary date
- done by dell26/agent-1: `sh scripts/check.sh` passed in 89s on 794b91d74; criteria verified 5/5
