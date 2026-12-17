# Code Review

Date: 2026-12-17

Task: and-high-prio-dash-review - Android: High prio dashboard widget and weekly review block

Scope: `git diff e1ccd5e72..HEAD -- android docs` (launcher `screen=highPrio`, dashboard High prio widget, weekly review step 6 High prio block). Reviewed by reading only; Gradle was not run, as instructed.

Requirements:
- tasks/and-high-prio-dash-review.md (acceptance criteria and recorded assumptions)
- SPEC.md §8.6 (step 6), §8.7 (High prio widget), §5.2/§5.3 (high prio rules and display)
- AGENTS.md project notes, docs/LAUNCHER.md
- Web reference: web/src/app/features/review/steps/high-prio-block.ts, web/src/app/features/dashboard (dashboard-data.ts, dashboard-page.html)
- Server contract: server/.../gtd/api/TaskController.kt (PATCH /tasks/{id}), PatchBodies.kt, TaskDtos.kt; api/openapi.yaml getDashboardSummary

Git range:
- Branch: main
- HEAD: 0674f4f129f753c9b8e8afead0407e965776bb09
- Base/start: e1ccd5e72806641d11dcd486483db74c82f780c7
- Commits reviewed: 7 (5 code commits: 29889be20, 7874598c8, 190d547d6, 98fd50b7f, 0674f4f12; 2 board commits). History was rewritten during the review (the merge commit 5543c0918 is gone), but the reviewed file content matches the current HEAD. No uncommitted changes.

Summary: 0 P0, 2 P1, 1 P2, 2 P3

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | Review "Unflag" sends every TaskPatchRequest field as null: the server rejects it with 400**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/review/ReviewActions.kt:93`
    - Category: Integration
    - Problem: `unflag` calls the generated `TasksApi.updateTask(task.id, TaskPatchRequest(highPrio = false), ...)`. The generated client serializes with `Serializer.kotlinxSerializationJson` (`encodeDefaults = true`, `explicitNulls` left at its default of true; nothing in `android/app/src` overrides it), so the body contains every field of `TaskPatchRequest`, with `null` for all but `highPrio`. The server's `TaskController.parsePatch` reads which fields were sent from the raw body. Its `NOT_NULLABLE = setOf("title", "position", "contextIds", "highPrio")` makes `parsePatch` (`PatchBodies.kt:55-56`) throw a 400 "must not be null" for `title`, `position` and `contextIds`. As a result, Unflag always fails with "action failed" against the real server. The repository already documents this pitfall and works around it in `gtd/inbox/InboxRepository.kt:41-52`: "The generated client sends every field of `TaskPatchRequest`, and a `null` there clears the field". The ViewModel tests mock `ReviewActions`, so they can't catch it.
    - Why it matters: Criterion 2 ("keep / unflag / done per task") isn't met for unflag. If the server's not-null validation is ever relaxed, the same request would silently clear notes, due date, project, contexts, waiting-for and recurrence (data loss).
    - Suggested fix: Send a hand-built body that contains only `{"highPrio": false}`. One way is to reuse the `JsonObject` PATCH approach (`InboxTaskPatchApi` or an equivalent small review-local Retrofit interface), as `InboxActions` does for its flag change. Add a `ReviewActionsTest` (MockWebServer) case that checks the exact request body and the `If-Match` header.

- [ ] **CR-2 | No tests for the step 6 High prio block (load, keep, unflag, done, UI)**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/review/ReviewViewModel.kt:455`, `android/app/src/main/java/ch/sonensei/cockpit/review/ReviewActionSteps.kt:295`, `android/app/src/main/java/ch/sonensei/cockpit/review/ReviewActions.kt:78`
    - Category: Tests
    - Problem: Criterion 4 asks for "tests for section (list, empty, failure) and review block". The review test changes only adapt existing tests to `nextActionsStep()` with an empty high-prio list (`nextLoad(...)` in ReviewDecisionsViewModelTest) and add the UNFLAGGED decision text to ReviewActionStepsTest. No tests cover any of the following:
        - `keepHighPrio`, `unflagHighPrio` or `completeHighPrio`;
        - `leaveHighPrio` and the `decidedHighPrio` filtering on reload;
        - a done, someday or delete in the list removing the task from the block;
        - the unflag success path updating the next action's version and `highPrioSince`;
        - the failure or conflict path of the block;
        - the block's rendering (heading, rows with badge, empty text "No high-prio tasks.", busy state);
        - `ReviewActions.nextActionsStep()` mapping `highPrio` (including dropping items without `highPrioSince` and a missing field);
        - `ReviewActions.unflag()`.
    - Why it matters: The criterion is unmet, and CR-1 shows the untested path is broken.
    - Suggested fix: Add ViewModel tests for keep, unflag (ok, failed, 412 reload) and done in the block, plus the cross-effects between block and list. Add a Compose test of `NextActionsStep` with a non-empty and an empty `highPrio`. Add `ReviewActionsTest` MockWebServer cases for `nextActionsStep()` and `unflag()`.

## P2 Medium

- [ ] **CR-3 | DashboardRepository High prio loading is untested**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/dashboard/DashboardRepository.kt:353`
    - Category: Tests
    - Problem: Only the constructor wiring was added to DashboardRepositoryTest. The screen tests use ready-made `WidgetData.HighPrio` and `WidgetError.FAILED` states, so none of the following has a test:
        - the request (`sections=highPrio`, `limit=50`);
        - the mapping of `list` to `TaskList`;
        - skipping items without `highPrioSince`;
        - `available=false` or a missing `highPrio` section turning into a failure;
        - a 400 from an older server.
    - Why it matters: The widget's "failure" behavior named in criterion 4 is only checked at the rendering level. A regression in the repository mapping would go unnoticed.
    - Suggested fix: Add DashboardRepositoryTest cases (MockWebServer) for an ok list, `available=false`, a missing section, an item without `highPrioSince`, and a 400 answer.

## P3 Low

- [ ] **CR-4 | `ReviewActions.nextActions()` is now production-dead**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/review/ReviewActions.kt:70`
    - Category: Quality
    - Problem: The ViewModel now loads step 6 only through `nextActionsStep()`. `nextActions()` is kept as a wrapper that only `ReviewActionsTest` calls (lines 130 and 164), so those tests exercise the wrapper rather than the method production uses.
    - Why it matters: It leaves dead API surface, and the tests give a misleading sense of coverage.
    - Suggested fix: Remove `nextActions()` and point the existing ReviewActionsTest cases at `nextActionsStep()`.

- [ ] **CR-5 | Hard-to-read nested update in `unflagHighPrio`**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/review/ReviewViewModel.kt:461`
    - Category: Quality
    - Problem: The success branch nests `state.update`, `copy`, `map`, `map` and `if`. The formatter split `if (t.id == task.id)` across three lines (lines 466-480).
    - Why it matters: This is the one place that keeps the list's version in step with the block's write, so it should be easy to read.
    - Suggested fix: Extract a small private helper, for example one that replaces a next action by id with a transformed copy, and call it from `unflagHighPrio`.

## Review conclusion

Material issues found; fix before completing the task.

The other parts look correct against the criteria and the web reference:
- Launcher: `HIGH_PRIO("highPrio", Next)` has tests in ScreenOpenRequestsTest and LauncherShellTest, and LAUNCHER.md drops its "planned" markers.
- Dashboard widget: placed after Today in the default order; stored layouts get it appended through `parseSlots`, like the web. Rows show title, list label and the reused `HighPrioBadge` (new id/since overload), and a tap opens the task. The empty state is "No high-prio tasks", `available=false` counts as a failure (recorded assumption), and the "more" line appears when `total` exceeds the shown rows.
- Step 6 structure: the block comes first, then the existing list, with one shared load and shared busy guarding per task id.
