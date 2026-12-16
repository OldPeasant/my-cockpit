# Code Review

Date: 2026-12-16

Task: dash-review-high-prio-server - Server: high prio dashboard section and weekly review block

Scope: `git diff 7a254c220..72e0de6b0` (task commits 7bbb769d3 and 72e0de6b0, which are e55cbe340 and 6f466c190 on the current branch after rebase; `git diff 72e0de6b0 HEAD` touches only `tasks/` files). Static review only, Gradle was not run (another helper was using the build directory).

Requirements:
- tasks/dash-review-high-prio-server.md (acceptance criteria and the three recorded assumptions)
- docs/LAUNCHER.md "High prio" (launcher contract)
- SPEC.md §5.2 "High prio", §8.6 step 6, §8.7 "High prio widget"
- docs/ARCHITECTURE.md, AGENTS.md project notes

Git range:
- Branch: main
- HEAD: 6f466c190
- Base/start: 7a254c2206fa985b0f1ec7d564d9aaa0e1d55689
- Commits reviewed: 2

Summary: 0 P0, 2 P1, 0 P2, 1 P3

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Dashboard summary response never contains the highPrio section**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/dashboard/api/DashboardSummaryDtos.kt:35-54`
    - Category: Correctness
    - Problem: `DashboardSummaryService.summary()` computes `DashboardSummary.highPrio`, but `DashboardSummaryResponse.of(summary)` never maps it. The mapping ends with `waitingOverdue = ...` (line 53). Because `DashboardSummaryResponse.highPrio` has the default value `= null` (line 32), this compiles and the response always has `"highPrio": null`, also for `sections=highPrio` and for the default (all sections). The private helper `Task.isOverdue(today)` (line 216) was clearly meant for this mapping (assumption #3: highPrio items compute `overdue` from dueDate before the summary date), but nothing calls it. The compiler only reports it as an unused private function.
    - Why it matters: The main part of acceptance criterion 1 and the docs/LAUNCHER.md "High prio" contract (`highPrio.items`, `total`, `available`) is not met, and the docs now say the server part is done. The launcher and web clients get null where they expect a task part.
    - Suggested fix: Add `highPrio = summary.highPrio?.let { part -> TaskPartResponse.of(part.map { TodayTask(it, it.isOverdue(summary.date)) }) }` to `of()`. Remove the `= null` defaults on `DashboardSummaryResponse.highPrio` and `DashboardSummary.highPrio` so the compiler catches a missing mapping. Then add the web test from CR-2.

- [ ] **CR-2 | No tests for the dashboard highPrio section, highPrioSince on items, or the review High prio block**
    - File: `server/src/test/kotlin/ch/sonensei/cockpit/dashboard/` and `server/src/test/kotlin/ch/sonensei/cockpit/review/` (no changes in the reviewed range; `grep highPrio` finds nothing in either folder)
    - Category: Tests
    - Problem: Criterion 5 asks for tests of ordering (oldest flag first), excluded completed and deleted tasks, the empty case, and layout default and migration. The diff only changes `core/settings/DashboardSettingsWebTests.kt` (layout migration and a hidden highPrio entry). Nothing tests `GET /api/v1/dashboard/summary` with `highPrio` (section content, `limit`/`total`, `sections=highPrio` accepted, `available: false` on failure, `highPrioSince` on `today.tasks`/`waitingOverdue` items). Nothing tests `GET /api/v1/reviews/.../steps/next-actions` `highPrio` (ordering, completed and deleted excluded, tasks from non-Next lists included, empty list). There is also no unit test of `DashboardSettings.withHighPrio` for an empty layout, a layout without Today, or one that already has `highPrio:hidden`.
    - Why it matters: A required criterion is not covered, and the missing coverage is why CR-1 shipped unnoticed.
    - Suggested fix: Add web tests (DashboardSummaryWebTests, WeeklyReviewWebTests) that create flagged tasks with different `highPrioSince` values in several lists, plus a completed and a deleted flagged task. Assert order, exclusion, `total`/`limit`, the empty part, and `highPrioSince` on Today items. Add a failure case to DashboardSummaryPartialFailureWebTests/ServiceTests and unit cases for `withHighPrio`.

## P2 Medium

None.

## P3 Low

- [ ] **CR-3 | Normalization can push a layout over maxItems; the stored layout is then silently reset**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/core/settings/domain/SettingDefinition.kt:115-121`, `server/src/main/kotlin/ch/sonensei/cockpit/core/settings/infra/DashboardSettings.kt:42-46`
    - Category: Correctness
    - Problem: `TextList.parse` checks `list.size > maxItems` before it applies `normalize`. A 50-entry `dashboardWidgets` value without `highPrio` is accepted and stored with 51 entries. On the next read `parse` rejects the 51-entry list, and `SettingsService.valueOf` falls back to the default (empty), so the user's layout is lost without an error.
    - Why it matters: Unlikely with today's number of widgets, but it means silent data loss for a stored setting, and the generic `normalize` hook invites the same problem for other settings.
    - Suggested fix: Check the size (and distinctness) after `normalize`, or have `withHighPrio` leave a full list unchanged.

## Review conclusion

Material issues found; fix before completing the task.

Notes on verified items: the review block (`ReviewDataService.highPrio`, controller and DTO) reads open, non-deleted, non-tickler tasks of any list through `TaskService.list(TaskFilter())` and sorts by `highPrioSince`, then id, as specified. Unflagging is documented as `PATCH /api/v1/tasks/{id}` with `highPrio: false`. `highPrioSince` is mapped on every `DashboardTaskResponse`. The layout migration matches assumption #1. The generated `api/openapi.yaml` and web models match the DTOs. The LAUNCHER.md edits match the intended contract, but they describe behavior that CR-1 currently breaks.
