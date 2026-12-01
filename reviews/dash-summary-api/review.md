# Code Review

Date: 2026-12-01

Task: dash-summary-api - Dashboard summary endpoint for external clients (launcher)

Scope: final revision of the task. Delta review since the first review (report commit 5eb53fe5d, previously e42201b25 before a rebase): test-writer commits 58e562c7d and 983ceb6b4 (integration tests in `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/`) and fixer commit b2ad3f927 (CR-1, CR-2). The earlier task commits (d2d61451f, 0043e94d7, ba16ea004, 888bde0f4) were reviewed in the first round; their code is unchanged apart from the fix. Static review only (Gradle not run, at the parent's request).

Requirements:
- `tasks/dash-summary-api.md` acceptance criteria and the recorded assumption (partial failure as `available: false`, limit 0-50 with 400 outside, unread mail from cached INBOX-role folders)
- SPEC.md §8.7, §4.2
- AGENTS.md project notes (module boundaries, logging, fictitious test data)
- `api/openapi.yaml` (`refreshDeviceToken`, `revokeDevice`), `server/.../core/auth/domain/DeviceTokenService.kt`
- `reviews/dash-summary-api/fixes.md`

Git range:
- Branch: main
- HEAD: b2ad3f9274acf2cccc8d0dc251b3535d9c63d063
- Base/start: 9048bf12a4771ad11976c90e78f8f7a9ce410df2 (merge base with origin/main)
- Commits reviewed: 8 task commits (3 new in this delta); board-only commits (verify, heartbeat) skipped

Summary: 0 P0, 0 P1, 0 P2, 0 P3 open (CR-1 and CR-2 from the first round are resolved)

## Resolution of earlier findings

- [x] **CR-1 | LAUNCHER.md misdescribes device revocation and omits that refresh-token reuse revokes the device** (P2, Integration) - Resolved.
    - File: `docs/LAUNCHER.md:92-100`
    - The text now states that sending a rotated refresh token again revokes the whole device, tells clients to refresh one at a time (serialized when a launcher and its widget share a device) and to store the new pair before using it, and that revocation stops both the access and the refresh token at once. The location is named Settings > Security (heading "Devices"). This matches `DeviceTokenService.revoke` (device row deleted, access tokens looked up on it), the `refreshDeviceToken` description in `api/openapi.yaml`, and the web settings page. No other part of LAUNCHER.md was changed.

- [x] **CR-2 | `overdue` flag and `date` come from a different clock read than the task filters** (P3, Correctness) - Resolved.
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/domain/DashboardSummaryService.kt:143-149`
    - Tasks of the OVERDUE query are mapped to `TodayTask(task, true)` and tasks of the TODAY query to `TodayTask(task, false)` before `distinctBy { it.task.id }`, so the flag always follows the filter that selected the task and the order (overdue first) is unchanged. Deduplication keeps the first, i.e. overdue, entry if a task were returned by both queries across midnight. The `checkNotNull(dueDate)` call is gone, removing a potential exception path. The response's `date` still comes from the summary's own clock read; that is the documented "today" of the response and no longer produces contradictory items. KDoc of `TodayTask` was updated. No regression found: `today` is still used for the events window and the response date.

## Integration tests against the acceptance criteria

Checked statically in `DashboardSummaryWebTests.kt`, `DashboardSummaryPartialFailureWebTests.kt` and `DashboardSummaryAuthWebTests.kt` (MockMvc against Postgres, like the other modules):

- Each section's contents and counts: Today tasks (overdue first, then due today; undated, future, done and tickler tasks excluded; `overdue` flags `true, true, false, false`; item fields; no note contents), today's events (local-day window, all-day and recurring included, cancelled excluded, order by start, no description in the body), habits (due/done counts, archived and not-due excluded), Inbox (open Inbox task count; unread mail 0 without accounts and summed over INBOX-role folders of two accounts with a non-inbox folder excluded), Upcoming (now to midnight seven local days ahead, earlier-today and cancelled excluded), Waiting For overdue (only open WAITING tasks due before today).
- Time-zone boundary: 22:59:59Z vs 23:00:00Z in Europe/Zurich flips `date`, the `overdue` flag, `waitingOverdue` and today's events; the same instant with the owner's zone set to UTC stays on the earlier day; the Upcoming window end follows the zone too.
- Limit: default 5 with full totals in every part, `limit=2`, `limit=0`, `limit=50`, totals beyond one task-service page (205 items), and 400 Problem Details for 51, -1, 1000 and a non-number.
- Sections: all four by default, `sections=today,inbox` with the others null, trimming and duplicates, 400 Problem Details for an unknown name and for empty values.
- 401: anonymous request, missing credentials and an invalid bearer token; a real device bearer token obtained through `/api/v1/auth/token` reads the summary.
- Partial failure: failing mail source (and an account whose folders cannot be read) marks only `unreadMail` unavailable; failing calendar and habit sources mark today's events, habits and upcoming unavailable while task parts still load; HTTP 200 throughout and the exception message never reaches the response body.

Test data is fictitious (example.com/example.test addresses, invented names). The tests seed mail data through the mail repositories, which is acceptable test setup and does not affect the production module boundary. `DashboardSummaryAuthWebTests` clears `app_user`, following the pattern of the existing auth tests.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None open. CR-1 resolved (see above).

## P3 Low

None open. CR-2 resolved (see above).

## Review conclusion

No material issues found. Both earlier findings are resolved without regressions, and the new integration tests cover every item the acceptance criteria list for them. Execution evidence of the tests and `.taskcheck` remains the parent worker's responsibility; this review did not run Gradle.
