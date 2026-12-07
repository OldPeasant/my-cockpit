# Code Review

Date: 2026-12-07

Task: and-next-row-project - Android Next/Today rows show the task's project

Scope: whole task `git diff c29c118a..7704e952` (final revision 7704e95280307cd7717a0962dd97caf3b959d8c9). Round 1 reviewed the implementation commit a75e0811, rebased unchanged as 2fb9bd3b (identical `git patch-id --stable` 443e3406 for the android diff). Round 2 reviewed the test-only commit 7704e952. Android only: `gtd/next/TaskListUi.kt`, `gtd/next/NextViewModel.kt`, `gtd/next/NextScreen.kt`, `gtd/today/TodayViewModel.kt`, `gtd/today/TodayScreen.kt`, plus three new test files. Static review only (Gradle was not run, at the parent's request, to avoid a build directory clash; the test-writer reports `./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` green).

Requirements:
- tasks/and-next-row-project.md (acceptance criteria, notes and the recorded assumption)
- AGENTS.md project notes and conventions (ktlint_official style, feature folders, task touches)
- Existing code conventions in `gtd/next` and `gtd/today` and their tests

Git range:
- Branch: main
- HEAD: 7704e95280307cd7717a0962dd97caf3b959d8c9
- Base/start: c29c118a8577a882b24532c3fe588da9e342b658
- Commits reviewed: 4 (4bfb1ba5 assume, 2fb9bd3b implementation, 463699c2 round-1 review report, 7704e952 tests); no uncommitted changes

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Criteria check (round 1, implementation)

1. Project in the Next details line, before contexts and estimate; none without a project: `TaskRow` resolves `task.projectId` through the title map and renders it between the due text and the contexts/estimate text (`TaskListUi.kt:134`, `:184-196`). A task with `projectId == null` or an uncached project yields `project == null`, no Text is emitted, and the supporting slot is omitted when nothing else is shown either (`:171`). `NextScreen.kt` passes `state.projectTitles`. Met in code.
2. Today uses the same row: `TodayScreen.kt:133` passes `state.projectTitles`; `TodayViewModel` now combines a project title flow from `ProjectRepository.observe()` (already a Hilt-bound dependency used by `NextViewModel`). The flow starts with an empty map (`onStart`), so the Today lists do not wait for the projects. The internal test constructor defaults the flow to `emptyFlow()`, so existing tests keep compiling and behaving as before. Met in code.
3. Long title ellipsised, line stays one line: the project Text has `maxLines = 1`, `TextOverflow.Ellipsis` and `Modifier.weight(1f, fill = false)` inside the Row. Row measures unweighted children (due, details) first and gives the weighted project only the remaining width, so the project shrinks before contexts/estimate do. Details Text is also `maxLines = 1`. Met in code.
4. Current title / uncached project: both view models derive the map from the observed project cache (Next: `References.projectTitles` from `projects.observe()` of all statuses, not only the active filter list; Today: same repository flow), so a rename in the cache recomposes the rows. A missing id maps to `null`, so no placeholder id is shown. Met in code.
5. Tests and checks: covered in round 2 below.

Other checks: the change stays within the task's `touches`; no new dependencies, strings or API changes; the project label is not a separate tap target (the row's `opensTask` click still applies), matching the task notes; the longest changed lines are under the ktlint_official 140-column limit. Other row composables (`LiveTaskRow`, project task list, New screen) are untouched, which matches the scope (Next and Today only).

## Round 2: test delta (commit 7704e952)

Reviewed statically: `NextRowProjectTest.kt` (Compose, 8 tests), `NextViewModelProjectTitlesTest.kt` (5 tests), `TodayProjectTitlesTest.kt` (view model + Compose, 5 tests) and `reviews/and-next-row-project/tests.md`. `git diff 2fb9bd3b 7704e952 -- android/app/src/main` is empty, so production code is unchanged since round 1 and the round-1 conclusions still hold for the final revision.

- The tests use only existing production API: `TaskListTags.project`/`row`/`complete` (`TaskListUi.kt:55`, `:63`), the internal `NextViewModel`/`TodayViewModel` constructors with the optional `projects` flow (`NextViewModel.kt:167-172`, `TodayViewModel.kt:70-75`), `NextContent`/`NextCallbacks`, `TodayContent`/`TodayCallbacks`. Files sit in the task's test touches; no existing test was changed or weakened.
- Criterion 1: row with project (text, project left of details, same line), without project, project-only details line, project next to the due text, checkbox still completes the task. Assertions are behavioral (semantics text and bounds), not implementation details.
- Criterion 2: Today rows show the project, none for a task without or with an uncached project, and a rename flows from the repository through `TodayViewModel` into the rendered row.
- Criterion 3: the long-title test checks one line, `maxLines = 1` with `TextOverflow.Ellipsis`, the project box narrower than its intrinsic width, the details text not cut and inside the row on the same line. Using the box width instead of `isLineEllipsized` is justified in tests.md (Robolectric text shaping) and still fails if the weight/ellipsis behavior regresses (details would be cut or pushed out).
- Criterion 4: rename updates (view model and row, Next and Today), project removed from cache loses its title, uncached id renders no id text, titles exist for on-hold/completed projects as per the recorded assumption while the filter list stays active-only.
- Criterion 5: the test set covers with project, without project and a long title; tests.md records the full android check, `sh scripts/check.sh` and changed-line coverage 25/25 lines, 16/16 branches. Fixture data is fictitious; mocks only stub repositories and do not hide the behavior under test.

No findings in the test delta.

## Review conclusion

No material issues found.
