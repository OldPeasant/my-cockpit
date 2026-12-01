---
title: Dashboard summary endpoint for external clients (launcher)
status: done
owner: dell26/agent-1
deps: []
touches: [server/src/main/kotlin/ch/sonensei/cockpit/dashboard,server/src/test/kotlin/ch/sonensei/cockpit/dashboard,api/openapi.yaml,web/src/app/api/generated,docs/LAUNCHER.md]
prio: 2
lease_until: 
---
## Goal
The owner's custom Android launcher (a separate project) shows four dashboard sections: Today, Inbox, Upcoming events
and Waiting For overdue (SPEC.md §8.7). Today the web (`web/src/app/features/dashboard/dashboard-data.ts`) and Android
(`android/.../dashboard/DashboardRepository.kt`) build them on the client from 5-7 REST calls. Add one read-only server
endpoint that returns the four sections in a single call, so the launcher (and later the clients) doesn't repeat that
logic.

## Acceptance criteria
- [x] `GET /api/v1/dashboard/summary` (bearer token or session, like every other endpoint) returns the four sections.
  Each section has a total count and its first items (limit as a query parameter, default 5, capped). Contents follow
  the same rules as the web dashboard (`dashboard-data.ts`):
  - `today`: overdue tasks first, then tasks due today; today's events (occurrences, all-day included); habits due
    today with done/total
  - `inbox`: number of GTD Inbox tasks and number of unread mails in the inbox folders
  - `upcoming`: next event occurrences from now on (same window as the web widget)
  - `waitingOverdue`: Waiting For tasks whose due date is past
  "Today" and "now" use the owner's time zone setting. Items carry id, title and the dates the launcher needs to show
  them (no note contents, no mail bodies).
  - verified (2026-12-01 17:18+0100 by dell26/agent-1): cd server && ./gradlew test --tests 'ch.sonensei.cockpit.dashboard.*' (Postgres, MockMvc) -> 24 passed; DashboardSummaryWebTests asserts all four sections with totals + first items, owner TZ; DashboardSummaryAuthWebTests: device bearer token from /api/v1/auth/token -> 200, session (@WithCockpitUser) -> 200
- [x] Optional `sections` query parameter (e.g. `sections=today,inbox`) limits the response; unknown names give 400
  Problem Details.
  - verified (2026-12-01 17:19+0100 by dell26/agent-1): DashboardSummaryWebTests: sections=today,inbox -> other sections null; unknown/empty/blank sections -> 400 application/problem+json with field sections (cd server && ./gradlew test --tests 'ch.sonensei.cockpit.dashboard.*' -> 24 passed)
- [x] The new `dashboard` module reads data only through the other modules' services (no repository access across
  modules); a failure in one source (e.g. mail not configured) leaves that part empty or marked unavailable instead of
  failing the whole response (choose one and document it in the OpenAPI description).
  - verified (2026-12-01 17:05+0100 by dell26/agent-1): grep '^import ch.sonensei.cockpit' server/src/main/kotlin/ch/sonensei/cockpit/dashboard -> only services (TaskService, CalendarEventService, HabitService, MailAccountService, MailFolderService, MailFolderUnreadCounts, SettingsService) plus domain types/enums, no repositories; failed part -> available=false (documented in getDashboardSummary description in api/openapi.yaml); DashboardSummaryPartialFailureWebTests (3 tests, mail/calendar/habits mocked to throw) -> pass
- [x] `api/openapi.yaml` and the generated web client (`npm run api:gen`, see `api/README.md`) are regenerated; the
  endpoint has a summary and a description.
  - verified (2026-12-01 17:05+0100 by dell26/agent-1): cd server && ./gradlew updateOpenApi -> api/openapi.yaml has /api/v1/dashboard/summary (operationId getDashboardSummary, summary + description, required DTO fields); cd web && npm run api:gen -> web/src/app/api/generated/fn/dashboard + models committed
- [x] Integration tests (MockMvc/WebTestClient as in the other modules) cover: each section's contents and counts,
  time-zone boundary for "today" and "overdue", limit, `sections`, unauthenticated -> 401, the partial-failure case.
  - verified (2026-12-01 17:19+0100 by dell26/agent-1): server/src/test/kotlin/ch/sonensei/cockpit/dashboard/{DashboardSummaryWebTests (17), DashboardSummaryPartialFailureWebTests (3), DashboardSummaryAuthWebTests (2), DashboardSummaryServiceTests (2)}: section contents/counts, Zurich midnight boundary vs UTC for today/overdue/upcoming, limit default/0/50/51/-1, sections, 401 anonymous/invalid token, partial failure (mail/calendar/habits mocked) -> ./gradlew test --tests 'ch.sonensei.cockpit.dashboard.*' 24 passed; JaCoCo dashboard/api 148/148 lines, dashboard/domain 110/110 lines
- [x] `docs/LAUNCHER.md` (new) describes for third-party clients how to get a device token (`/api/v1/auth/token`,
  `/api/v1/auth/token/refresh`, revocation in Settings > Devices) and how to call the summary endpoint, with an example
  response.
  - verified (2026-12-01 17:05+0100 by dell26/agent-1): docs/LAUNCHER.md (existing file from and-open-screen-intent, new section 'Server: dashboard summary for third-party clients'): /api/v1/auth/token + /refresh with curl, rotation/reuse rules, revocation in Settings > Security > Devices, summary call with limit/sections, example response; checked against api/openapi.yaml TokenRequest/TokenResponse/RefreshRequest by code-reviewer (CR-1 fixed)
- [x] `cd server && ./gradlew check` and `sh scripts/check.sh` pass.
  - verified (2026-12-01 17:19+0100 by dell26/agent-1): cd server && ./gradlew check -> BUILD SUCCESSFUL, 5423 tests 0 failures (test-writer round 2); sh scripts/check.sh at c7d5319df -> '== all checks passed', exit 0

## Notes
Requested 2026-12-01 by the owner for a custom launcher. Read-only, no new entity, so no link/search or backup changes.
Switching the web/Android dashboards to this endpoint is not part of this task.
- ASSUMPTION (2026-12-01 16:56+0100 by dell26/agent-1): Partial failure: a failed source marks its part available=false (count/total 0, no items), HTTP 200; sections not requested are null; limit 0-50 (default 5, out of range 400); unread mail = cached unseen messages in INBOX-role folders of all accounts (exact, via MailFolderUnreadCounts) instead of the web's page-capped count
- done by dell26/agent-1: `sh scripts/check.sh` passed in 80s on 3d053ef9a; criteria verified 7/7
