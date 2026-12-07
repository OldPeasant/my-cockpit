# Code Review

Date: 2026-12-07

Task: and-next-row-project - Android Next/Today rows show the task's project

Scope: implementation commit a75e0811 on top of the claim commit c29c118a (`git diff c29c118a..a75e0811`), Android only: `gtd/next/TaskListUi.kt`, `gtd/next/NextViewModel.kt`, `gtd/next/NextScreen.kt`, `gtd/today/TodayViewModel.kt`, `gtd/today/TodayScreen.kt`. Tests are written in parallel by the test-writer and are not part of this commit. Static review only (Gradle was not run, at the parent's request, to avoid a build directory clash).

Requirements:
- tasks/and-next-row-project.md (acceptance criteria and notes)
- AGENTS.md project notes and conventions (ktlint_official style, feature folders, task touches)
- Existing code conventions in `gtd/next` and `gtd/today`

Git range:
- Branch: main
- HEAD: a75e0811023bff224b72a778d771733d963b578f
- Base/start: c29c118a8577a882b24532c3fe588da9e342b658
- Commits reviewed: 1

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Criteria check

1. Project in the Next details line, before contexts and estimate; none without a project: `TaskRow` resolves `task.projectId` through the title map and renders it between the due text and the contexts/estimate text (`TaskListUi.kt:134`, `:184-196`). A task with `projectId == null` or an uncached project yields `project == null`, no Text is emitted, and the supporting slot is omitted when nothing else is shown either (`:171`). `NextScreen.kt` passes `state.projectTitles`. Met in code.
2. Today uses the same row: `TodayScreen.kt:133` passes `state.projectTitles`; `TodayViewModel` now combines a project title flow from `ProjectRepository.observe()` (already a Hilt-bound dependency used by `NextViewModel`). The flow starts with an empty map (`onStart`), so the Today lists do not wait for the projects. The internal test constructor defaults the flow to `emptyFlow()`, so existing tests keep compiling and behaving as before. Met in code.
3. Long title ellipsised, line stays one line: the project Text has `maxLines = 1`, `TextOverflow.Ellipsis` and `Modifier.weight(1f, fill = false)` inside the Row. Row measures unweighted children (due, details) first and gives the weighted project only the remaining width, so the project shrinks before contexts/estimate do. Details Text is also `maxLines = 1`. Met in code; runtime layout evidence is expected from the test-writer's Compose test.
4. Current title / uncached project: both view models derive the map from the observed project cache (Next: `References.projectTitles` from `projects.observe()` of all statuses, not only the active filter list; Today: same repository flow), so a rename in the cache recomposes the rows. A missing id maps to `null`, so no placeholder id is shown. Met in code.
5. Tests and checks: not part of this commit (test-writer works in parallel); the parent must record the test and `scripts/check.sh` evidence.

Other checks: the change stays within the task's `touches`; no new dependencies, strings or API changes; the project label is not a separate tap target (the row's `opensTask` click still applies), matching the task notes; the longest changed lines (`TodayScreen.kt:133`, `TaskListUi.kt:183`) are under the ktlint_official 140-column limit by count. Other row composables (`LiveTaskRow`, project task list, New screen) are untouched, which matches the scope (Next and Today only).

## Review conclusion

No material issues found.
