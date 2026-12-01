# Code Review

Date: 2026-12-01

Task: dash-summary-api - Dashboard summary endpoint for external clients (launcher)

Scope: task commits 95d23c766, 5f0da2a74, 1a551ee80, a1bb93fc7 (`git diff 737470af1..HEAD`); generated files (`api/openapi.yaml`, `web/src/app/api/generated/`) sanity-checked only. Static review (Gradle not run, at the parent's request). Integration tests in `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/` are being written in parallel by the test-writer and are out of this review's scope.

Requirements:
- `tasks/dash-summary-api.md` acceptance criteria and recorded assumption (partial failure as `available: false`, limit 0-50 with 400 outside, unread mail from cached INBOX-role folders)
- SPEC.md §8.7, §4.2
- AGENTS.md project notes (module boundaries, logging, generated files)
- `web/src/app/features/dashboard/dashboard-data.ts` (reference semantics)
- `api/openapi.yaml` (auth/token contract), `server/.../core/auth/domain/DeviceTokenService.kt`

Git range:
- Branch: main
- HEAD: a1bb93fc7070791d283d1096e7e5c9a495bb09b9
- Base/start: 737470af126b3e49ad665e630bb3d92edd5ffcfc
- Commits reviewed: 4

Summary: 0 P0, 0 P1, 1 P2, 1 P3

## What was checked

- Section semantics against `dashboard-data.ts`: Today = OVERDUE then TODAY task filters (deduplicated, overdue first), today's occurrences from local midnight to next midnight with cancelled ones left out, habits `dueToday` with `doneToday` count; Inbox = open INBOX tasks plus unread mail; Upcoming = now to local midnight seven days ahead (`UPCOMING_DAYS = 7`, same as the web); Waiting overdue = `list=WAITING, due=OVERDUE`. All match; the server counts every matching item instead of the web's 50-item page, which is an improvement.
- Module boundaries: the dashboard module uses only `TaskService`, `CalendarEventService`, `HabitService`, `MailAccountService`, `MailFolderService`, `MailFolderUnreadCounts` (a `@Service`) and `SettingsService`; no repository of another module is referenced.
- Partial failure: each part is wrapped (`part`, `count`, habits try/catch); the summary service is not `@Transactional` and `spring.jpa.open-in-view=false`, so one failed read cannot mark a shared transaction rollback-only. Behavior matches the OpenAPI description and the recorded assumption.
- Time zone: `today`/`now` from `SettingsService.timeZone()` and the injected `Clock`; `TaskService` and `HabitService` also evaluate their "today" in the owner's zone.
- Data exposure: DTOs carry ids, titles, dates, location, list and project id only; no task notes, event descriptions or mail content. Failure logs record only the exception class at WARN.
- Security: `/api/**` requires authentication in `SecurityConfiguration`; the GET endpoint needs no CSRF.
- Controller validation: limit 0..50 (400 Problem Details otherwise), `sections` parsing with trimming, empty value and unknown names giving 400.
- OpenAPI: operation has summary and description, parameters with bounds, 400 response; schemas use required fields consistently; the generated web client (`get-dashboard-summary.ts`, models) matches.
- `docs/LAUNCHER.md` request/response fields of `/api/v1/auth/token` and `/refresh` against `TokenRequest`/`TokenResponse`; the example summary matches the DTO field names and the null serialization of sections not asked for.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

- [ ] **CR-1 | LAUNCHER.md misdescribes device revocation and omits that refresh-token reuse revokes the device**
    - File: `docs/LAUNCHER.md:92`, `docs/LAUNCHER.md:96`
    - Category: Integration
    - Problem: Line 96 says revoking a device in Settings makes its refresh token invalid and "its current access token runs out within 15 minutes". The server deletes the device on revocation (`DeviceTokenService.revoke`: "its tokens stop working at once"; operation `revokeDevice` summary "its tokens stop working immediately"), so the access token is rejected right away. Line 92 says the old refresh token is invalid after a refresh, but not what the OpenAPI description of `refreshDeviceToken` states: sending an already rotated refresh token again revokes the whole device. Also, the device list sits under Settings > Security (heading "Devices"), not a top-level Settings > Devices page.
    - Why it matters: LAUNCHER.md is the contract for third-party clients. A launcher (or a launcher plus its widget sharing one device) that refreshes twice with the same token, e.g. after a lost response or two parallel refreshes, gets its device silently revoked and has to log in again with TOTP; the doc gives no reason to serialize refreshes. The revocation text gives a wrong expectation of a 15-minute grace period.
    - Suggested fix: State that revocation stops both tokens immediately; add that presenting a rotated refresh token again revokes the device, so a client must refresh one at a time and persist the new pair before using it; name the location as Settings > Security > Devices.

## P3 Low

- [ ] **CR-2 | `overdue` flag and `date` come from a different clock read than the task filters**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/domain/DashboardSummaryService.kt:115`, `:147`
    - Category: Correctness
    - Problem: The summary computes `today` once (line 115), but `TaskService` evaluates `DueFilter.OVERDUE`/`TODAY` with its own `LocalDate.now(...)` on each call. A request that spans the owner's midnight can return a task from the OVERDUE query with `overdue: false` (because `dueDate.isBefore(today)` uses the earlier date), or a TODAY-query task dated after the response's `date`.
    - Why it matters: Rare, but produces self-contradictory items (an item listed among the overdue ones without the flag) exactly at the day boundary the criterion calls out.
    - Suggested fix: Derive `overdue` from which query returned the task (items of the OVERDUE query are overdue) instead of re-comparing with the summary's own `today`; that keeps the flag consistent with the filter that selected the task.

## Review conclusion

No material issues found. CR-1 is a documentation accuracy issue in a deliverable of this task and should be corrected; CR-2 is an optional boundary-consistency improvement.
