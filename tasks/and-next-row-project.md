---
title: Android Next/Today rows show the task's project
status: done
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/gtd/next,android/app/src/main/java/ch/sonensei/cockpit/gtd/today,android/app/src/test/java/ch/sonensei/cockpit/gtd/next,android/app/src/test/java/ch/sonensei/cockpit/gtd/today,android/app/src/main/res/values/strings_next_today.xml,android/app/src/main/res/values-de/strings_next_today.xml]
prio: 2
lease_until: 
---
## Goal
Android Next Actions rows show contexts and the estimate (`TaskRow` in `gtd/next/TaskListUi.kt`) but not the project,
so the user can't see at a glance which project a next action belongs to.

## Acceptance criteria
- [x] A task row in Next Actions shows the title of the task's project in its details line, before the contexts and
  the estimate (e.g. `Website relaunch   @computer   15 min`); a task without a project shows no project
  - verified (2026-12-07 08:11+0100 by dell26/agent-1): ./gradlew testDebugUnitTest --tests *NextRowProjectTest (with project: title before contexts+estimate on one line; without project: none) -> pass
- [x] Today shows the project the same way (it uses the same `TaskRow`)
  - verified (2026-12-07 08:11+0100 by dell26/agent-1): ./gradlew testDebugUnitTest --tests *TodayProjectTitlesTest (TodayContent rows with/without/uncached project, via TodayViewModel) -> pass
- [x] A long project title is shortened (ellipsis) without pushing the contexts/estimate out of view: the details line
  stays one line
  - verified (2026-12-07 08:11+0100 by dell26/agent-1): NextRowProjectTest 'long project title is ellipsized on one line while contexts and estimate stay in view' (Robolectric: project box narrower than full title, maxLines 1 Ellipsis, contexts/estimate full width same line) -> pass
- [x] The project's title is current: renaming a project updates the rows; a task whose project is not in the local
  cache shows no project (no placeholder id)
  - verified (2026-12-07 08:11+0100 by dell26/agent-1): NextViewModelProjectTitlesTest + TodayProjectTitlesTest + NextRowProjectTest rename/uncached cases (rename updates row, removed/uncached project shows nothing, no id) -> pass
- [x] Unit/Compose tests cover a row with project, without project, and a long title;
  `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-07 08:11+0100 by dell26/agent-1): test-writer: cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> BUILD SUCCESSFUL; sh scripts/check.sh -> all checks passed; 18 new tests; changed-line coverage 25/25 lines 16/16 branches

## Notes
- Owner's request (2026-12-07): "when I look at next actions, it might be convenient to directly see the project of a
  next action, similar to context".
- Tapping the row still opens the task; the project label is not a separate tap target.
- ASSUMPTION (2026-12-07 07:56+0100 by dell26/agent-1): Project title on Next/Today rows uses all cached projects (any status, ProjectRepository.observe) so a task in a Someday/completed project still shows it; the project text shrinks/ellipsizes first, contexts/estimate keep their width
- done by dell26/agent-1: `sh scripts/check.sh` passed in 309s on 5063cb16e; criteria verified 5/5
