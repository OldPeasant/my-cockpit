# Code Review

Date: 2026-12-16

Task: dash-review-high-prio-server - Server: high prio dashboard section and weekly review block

Scope: re-review of the final code, `git diff 3b18c902a..a4fef6a97 -- server api web docs` (task commits 5276a6fed, da0c0c26d, c972c7c7c, 3c5d78e23, a4fef6a97; ebb2bc878 only added this report). It confirms the fixes for the earlier findings CR-1 to CR-3 and checks for new issues. Static review only. Gradle was not run because a test-writer was using the server build directory at the same time.

Requirements:
- tasks/dash-review-high-prio-server.md (acceptance criteria and the three recorded assumptions)
- docs/LAUNCHER.md "High prio" (launcher contract)
- SPEC.md §5.2 "High prio", §8.6 step 6, §8.7 "High prio widget"
- docs/ARCHITECTURE.md, AGENTS.md project notes
- earlier review and reviews/dash-review-high-prio-server/fixes.md

Git range:
- Branch: main
- HEAD: a4fef6a97696fbf492a00d4661aaf0eb450bb821
- Base/start: 3b18c902a037634137bca0853fdf2cde3a392bce
- Commits reviewed: 5 (code-bearing; plus delta review of a4fef6a97)

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Verification of earlier findings

- CR-1 (highPrio not mapped in the response): fixed. `DashboardSummaryResponse.of` now maps `summary.highPrio` with `TodayTask(it, it.isOverdue(summary.date))`, so `overdue` follows assumption #3. The `= null` defaults on `DashboardSummaryResponse.highPrio` and `DashboardSummary.highPrio` were removed, so the compiler now reports a missing mapping as an error.
- CR-2 (missing tests): fixed. New tests:
    - DashboardHighPrioWebTests: ordering across lists, tie on the flag instant ordered by id, completed and deleted excluded, empty available part, limit/total, `sections=highPrio`, all five sections by default, `highPrioSince` on today/waitingOverdue items, unflag through PATCH.
    - DashboardHighPrioServiceTests: paging, partial failure marks only the highPrio part unavailable, section not read when not requested.
    - WeeklyReviewHighPrioWebTests: ordering, separation from the stale/next list, exclusion, empty array, unflag through PATCH.
    - DashboardWidgetsHighPrioTests and DashboardSettingsWebTests: layout default, migration after today, after a hidden today, without today, an existing hidden entry, write then read, the 50-entry limit.

  These tests were not run in this review; their results come from the test-writer and the parent.
- CR-3 (normalization exceeding maxItems): fixed. `withHighPrio` leaves a layout that already has `MAX_WIDGETS` entries unchanged, and `MAX_WIDGETS` is the TextList `maxItems`. Normalization can therefore never produce a list that fails `parse` on the next read.

## Other checks

- Both high-prio reads use `TaskService.list(TaskFilter())`, which defaults to `completed = false`, through each service's paging `collect`. They filter on `isHighPrio` (`highPrioSince != null`) and sort by `highPrioSince`, then by id. Because the filter keeps only flagged tasks, the sort key is never null. This matches assumption #2 and the "oldest flag first" requirement.
- `DashboardSection.HIGH_PRIO("highPrio")` makes `sections=highPrio` valid. The part uses the same `part(...)`/`limited(limit)` handling for availability and failures as the other task parts. Every `DashboardTaskResponse` carries `highPrioSince`.
- Review step NEXT_ACTIONS returns `highPrio` as `TaskResponse` items, separate from `items`. Unflagging is documented as the existing PATCH, and no new endpoint was added.
- `api/openapi.yaml` and the generated web models (`dashboard-summary-response.ts`, `dashboard-task-response.ts`, `review-next-action-list-response.ts`, `get-dashboard-summary.ts`) match the DTOs and controller descriptions.
- The docs/LAUNCHER.md "planned" markers were removed for the server part only. The Android open-screen target is still described as planned, which is correct.
- The diff adds no secrets and no logging of task contents. The failure log in `part()` logs only the exception type.

## Delta review of a4fef6a97

Scope: `git diff ebb2bc878 a4fef6a97 -- server`. The commit touches only test files (and adds reviews/dash-review-high-prio-server/tests.md); no production code, API or migration changed.

- DashboardHighPrioWebTests.kt and WeeklyReviewHighPrioWebTests.kt: ktlint line wrapping of call chains only. The assertions are unchanged.
- DashboardWidgetsHighPrioTests.kt: new test for a layout of 49 entries containing `today`. Checked against `DashboardSettings.withHighPrio` (server/src/main/kotlin/ch/sonensei/cockpit/core/settings/infra/DashboardSettings.kt:46): 49 is below `MAX_WIDGETS` (50), so `highPrio` is inserted at index 1 after `today`, giving exactly 50 entries; parsing that result again returns it unchanged because the 50-entry guard applies and the list already contains `highPrio`. The test asserts behavior (size, position, idempotence) and complements the existing 50-entry test, covering both sides of the boundary.
- No new findings. Gradle was not run in this delta review (a project check was running); test results come from the test-writer report and the parent.

## Review conclusion

No material issues found.
