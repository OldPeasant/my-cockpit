---
title: Server: high prio dashboard section and weekly review block
status: todo
owner:
deps: [gtd-high-prio]
touches: [server/src/main/kotlin/ch/sonensei/cockpit/dashboard,server/src/main/kotlin/ch/sonensei/cockpit/review,server/src/main/kotlin/ch/sonensei/cockpit/core/settings/infra/DashboardSettings.kt,server/src/test/kotlin/ch/sonensei/cockpit/dashboard,server/src/test/kotlin/ch/sonensei/cockpit/review,api/openapi.yaml,web/src/app/api/generated]
prio: 2
---
## Goal
Server data for the high-prio dashboard widget (SPEC.md §8.7 "High prio widget") and the "High prio" block of weekly
review step 6 (SPEC.md §8.6).

## Acceptance criteria
- [ ] Dashboard summary (`DashboardSummaryService` / `DashboardSummaryResponse`) gets a `highPrio` section when asked
  for: all open high-prio tasks (id, title, list, `highPrioSince`), oldest flag first, with the same
  `available`/failure handling as the other sections
- [ ] The server's dashboard layout setting (`DashboardSettings.DASHBOARD_WIDGETS`) knows the new widget id; by default
  it is shown and placed right after Today; existing stored layouts get it added (shown) without losing their order
- [ ] Weekly review step NEXT_ACTIONS data includes the open high-prio tasks of any list (not deleted, not completed),
  oldest flag first, separate from the stale/next list; "unflag" works through the normal task update (no new endpoint
  unless the step needs one)
- [ ] `api/openapi.yaml` and `web/src/app/api/generated/` regenerated
- [ ] Tests cover ordering, completed/deleted tasks excluded, empty case, layout default/migration.
  `cd server && ./gradlew check` and `sh scripts/check.sh` pass
