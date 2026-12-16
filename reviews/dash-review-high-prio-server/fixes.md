# Fix Report

Date: 2026-12-16

Task: dash-review-high-prio-server - Server: high prio dashboard section and weekly review block

Scope: current task, findings CR-1 and CR-3 of reviews/dash-review-high-prio-server/review.md (CR-2 is handled by the test-writer)

## Fixed findings

### CR-1 - Dashboard summary response never contains the highPrio section

Files changed:
- `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/api/DashboardSummaryDtos.kt`
- `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/domain/DashboardSummaryService.kt`

Problem:
`DashboardSummaryResponse.of(summary)` did not map `summary.highPrio`, so the response always had `"highPrio": null`. The `= null` defaults on both the response and the domain class let this compile silently.

Fix:
Added `highPrio = summary.highPrio?.let { part -> TaskPartResponse.of(part.map { TodayTask(it, it.isOverdue(summary.date)) }) }` to `DashboardSummaryResponse.of`, which now uses the previously unused `Task.isOverdue` helper (assumption #3: overdue is computed from dueDate before the summary date). Removed the `= null` defaults on `DashboardSummaryResponse.highPrio` and `DashboardSummary.highPrio`, so a missing mapping is a compile error. The only constructors of both classes (`DashboardSummaryService.summary()` and `DashboardSummaryResponse.of`) already pass the argument by name; no test constructs either class (checked with grep over server/src). The OpenAPI schema is unaffected (the property stays nullable and not required).

Validation:
- Static check only: the code was re-read after the edit and grep confirmed no other constructor call sites. Gradle not run (see below).

### CR-3 - Normalization can push a layout over maxItems

Files changed:
- `server/src/main/kotlin/ch/sonensei/cockpit/core/settings/infra/DashboardSettings.kt`

Problem:
`withHighPrio` appended `highPrio` to a 50-entry layout, producing 51 entries; the stored value then failed `TextList.parse` on the next read and silently fell back to the default layout.

Fix:
Introduced the shared constant `DashboardSettings.MAX_WIDGETS = 50`, used as the `maxItems` of the `dashboardWidgets` TextList, and `withHighPrio` now returns the layout unchanged when it already has `MAX_WIDGETS` or more entries (clients append missing widgets anyway). KDoc updated accordingly. The generic `TextList.parse` order was left as it is to keep the change minimal.

Validation:
- Static check only (code re-read). Gradle not run (see below).

## Not fixed

### CR-2 - No tests for the highPrio section, highPrioSince and the review block

Status:
Out of scope for this fixer run

Reason:
The parent assigned the tests for CR-2 to the test-writer, which is running in parallel. No tests were written here.

## Validation summary

Focused tests:
- Not run: the parent reported that another helper is running Gradle in server/ and asked not to run Gradle (build directory clash). Validation is left to the parent.

Full test suite:
- Not run (same reason).

Lint/type-check/build:
- Not run (same reason). Edits use tabs per server/.editorconfig (ktlint_official); new lines are at most 139 columns with tabs counted as 4.

`.taskcheck`:
- Not run (same reason).

Remaining unresolved findings:
1 (CR-2, assigned to the test-writer)

## Final status

Fixes completed for CR-1 and CR-3; validation (compile, ktlint, tests, .taskcheck) is left to the parent worker. CR-2 remains with the test-writer.
