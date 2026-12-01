# Fix Report

Date: 2026-12-01

Task: dash-summary-api - Dashboard summary endpoint for external clients (launcher)

Scope: findings CR-1 and CR-2 of `reviews/dash-summary-api/review.md`

## Fixed findings

### CR-1 - LAUNCHER.md misdescribes device revocation and omits that refresh-token reuse revokes the device

Files changed:
- `docs/LAUNCHER.md` (section "Server: dashboard summary for third-party clients" > "Get a device token" only)

Problem:
The doc said a revoked device's access token keeps working for up to 15 minutes, did not mention that
sending an already rotated refresh token revokes the device, and placed the device list at
"Settings > Devices".

Fix:
Verified against the code first: `DeviceTokenService.revoke` deletes the device row and
`DeviceTokenService.authenticate` looks access tokens up on that row, so both tokens stop working at
once; the `refreshDeviceToken` description in `api/openapi.yaml` states that reusing a rotated refresh
token revokes the device; the web app lists devices in Settings > Security under the heading "Devices"
(`web/src/app/features/settings/security/security-settings.html`). The doc now says revocation
invalidates both tokens at once, warns that reusing a rotated refresh token revokes the whole device,
advises to refresh once per expiry, one at a time (serialized when a launcher and widget share a
device) and to store the new pair before using it, and names the location as Settings > Security
(heading "Devices"). The Android part of LAUNCHER.md was not touched.

Validation:
- Manual re-read of the edited section against `DeviceTokenService.kt` and `api/openapi.yaml` - Pass

### CR-2 - overdue flag and date come from a different clock read than the task filters

Files changed:
- `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/domain/DashboardSummaryService.kt`

Problem:
The `overdue` flag of a Today task was computed by comparing its due date with the summary's own
`today`, while `TaskService` evaluates the OVERDUE/TODAY filters with its own clock read, so across
the owner's midnight a task returned by the OVERDUE query could get `overdue: false`.

Fix:
Tasks from the OVERDUE query are mapped to `TodayTask(task, true)` and tasks from the TODAY query to
`TodayTask(task, false)` before deduplication by task id (overdue first, as before). The flag now
follows the filter that selected the task. KDoc of `TodayTask` updated accordingly. No API or output
change on a normal day.

Validation:
- `cd server && ./gradlew ktlintFormat test --tests 'ch.sonensei.cockpit.dashboard.*'` - Pass
  (DashboardSummaryWebTests 17, DashboardSummaryPartialFailureWebTests 3, DashboardSummaryAuthWebTests 2;
  0 failures, 0 errors; ktlintFormat produced no further changes)

## Not fixed

None.

## Validation summary

Focused tests:
- `cd server && ./gradlew ktlintFormat test --tests 'ch.sonensei.cockpit.dashboard.*'` - Pass, 22 tests, 0 failures

Full test suite:
- Not run by the fixer (left to the parent worker's `.taskcheck` run)

Lint/type-check/build:
- `ktlintFormat` ran as part of the command above; Kotlin compiled for the test run - Pass

`.taskcheck`:
- Not run (the parent worker runs it before completing the task)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
