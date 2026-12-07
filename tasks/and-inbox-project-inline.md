---
title: Android inbox: choose the project inline, default None
status: done
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox,android/app/src/test/java/ch/sonensei/cockpit/gtd/inbox,android/app/src/main/res/values/strings_inbox.xml,android/app/src/main/res/values-de/strings_inbox.xml]
prio: 2
lease_until: 
---
## Goal
Processing an Inbox item on Android: choosing a project for a next action is indirect ("To project", then a chip,
then confirm) and the picker preselects the first active project when the item has none
(`InboxViewModel.kt:248`), so an item lands in the wrong project too easily. The project becomes an inline
clarification attribute, like contexts/energy/estimate, with no preselected project the user did not name.

## Acceptance criteria
- [x] The processing mode shows a "Project" chip row among the inline attributes: **None**, the active projects, and
  **+ New project…** (tapping it shows a name field). Exactly one is selected
  - verified (2026-12-07 07:53+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest (full, BUILD SUCCESSFUL) -> InboxScreenTest 'the project row offers none, the active projects and a new one, none selected by default' and 'a new project shows a name field...' pass
- [x] The default is **None**. The only exception: an item captured with `#project` (its `projectId` set, project
  active) starts with that project selected. The first project in the list is never selected by default
  - verified (2026-12-07 07:53+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest (full, BUILD SUCCESSFUL) -> InboxViewModelTest 'the project starts as none, the first project is never chosen for the user', 'an item captured with an active project starts with that project', 'an item whose project is not active starts with none' pass
- [x] "Next" moves the item to Next Actions under the selected project (none for None). Waiting, Schedule and Someday
  keep the selected project as well. Choosing None for an item that has a project clears it (the move request keeps
  an omitted `projectId`, so clearing needs the task PATCH with `projectId: null`, e.g. via `Clarification`)
  - verified (2026-12-07 07:53+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest (full, BUILD SUCCESSFUL) -> InboxRepositoryTest 'next under an existing project patches the project first...', 'waiting, schedule and someday keep the chosen project...', 'choosing none for an item with a project clears it with projectId null' pass (mock server asserts PATCH bodies)
- [x] With **+ New project…**, the actions that use the project stay disabled until the name isn't blank; the project
  is created on the action (a retry after a failed move reuses it, as `createdProjects` does today). A project without a
  next step (new or stalled) gets the item as its next step, as "To project" does today
  - verified (2026-12-07 07:53+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest (full, BUILD SUCCESSFUL) -> InboxViewModelTest 'a new project without a name disables the actions that use the project', InboxRepositoryTest 'next with a new project creates it once, also when the move is retried, and makes it the next step' pass
- [x] The separate "To project" action button and its prompt panel are removed. Choosing a project and "Next" takes two
  taps
  - verified (2026-12-07 07:53+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest (full, BUILD SUCCESSFUL) -> InboxScreenTest 'there is no to project action any more', 'choosing a project and next takes two taps' pass
- [x] New strings are in English and German (`res/values/` + `res/values-de/`)
  - verified (2026-12-07 07:53+0100 by dell26/agent-1): grep inbox_project res/values/strings_inbox.xml + res/values-de/strings_inbox.xml -> Project/None/+ New project…/Project name and Projekt/Keines/+ Neues Projekt…/Projektname; ./gradlew lintDebug BUILD SUCCESSFUL
- [x] Unit/Compose tests cover the default (None, captured `#project`), Next/Waiting/Someday/Schedule with and without
  a project, clearing a captured project, new project (blank name disabled, retry reuses it);
  `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-07 07:52+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> BUILD SUCCESSFUL (HEAD eddbadd0e+reports); InboxViewModelTest/InboxRepositoryTest/InboxScreenTest/InboxActionsTest cover default None + captured #project, next/waiting/schedule/someday with/without project, clearing (projectId null), new project blank-disabled + retry reuse; check.sh run by done

## Notes
- Owner's request (2026-12-07): "Everything should be direct and straight forward, and no dangerous defaults."
- The web gets the same change in `web-inbox-project-inline`; keep the behavior identical.
- Ordering the action buttons: "To project" disappears from the "Act" group (`ACTION_GROUPS` in `InboxScreen.kt`).
- ASSUMPTION (2026-12-07 07:29+0100 by dell26/agent-1): Android: the chosen project applies only to Next/Waiting/Schedule/Someday (they set or clear it via the task PATCH before moving); Done/Tickler keep the item's current project, Trash/Reference/Calendar save nothing. Only Next makes the item the next step of a stalled project.
- ASSUMPTION (2026-12-07 07:30+0100 by dell26/agent-1): Android: an item whose projectId points to a non-active project starts with None, and Next/Waiting/Schedule/Someday then clear that project (None is what the user saw selected).
- ASSUMPTION (2026-12-07 07:40+0100 by dell26/agent-1): SPEC.md §5.3 still lists the 'To project' action; per the owner's request (2026-12-07) Android replaces it with the inline Project row. SPEC.md itself is left for the web twin task or a human to update.
- ASSUMPTION (2026-12-07 07:45+0100 by dell26/agent-1): Android: review P3 CR-1 deferred - if the chosen project is completed/dropped elsewhere while the item is open, no chip shows selected but the action still files under it; rare concurrent edge case, not fixed in this task
- done by dell26/agent-1: `sh scripts/check.sh` passed in 103s on bd1991e66; criteria verified 7/7
