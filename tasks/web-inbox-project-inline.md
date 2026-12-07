---
title: Web inbox: choose the project inline, default None
status: done
owner: dell26/agent-1
deps: []
touches: [web/src/app/features/gtd/inbox]
prio: 2
lease_until: 
---
## Goal
Same as `and-inbox-project-inline`, on the web: when processing an Inbox item, the project is chosen inline (default
None) instead of through a separate "To project" action that preselects the first open project
(`web/src/app/features/gtd/inbox/inbox-page.ts:190-196`).

## Acceptance criteria
- [x] The processing mode shows a project choice among the inline attributes: **None**, the open (ACTIVE) projects, and
  **New project…** (shows a name field). Exactly one is selected
  - verified (2026-12-07 08:23+0100 by dell26/agent-1): cd web && npx ng test --watch=false --include=src/app/features/gtd/inbox -> 112 passed; 'needs a title for a new project and offers only active projects' asserts options None/New project… (+ active projects), one select value, name field shown for New project…
- [x] The default is **None**. The only exception: an item captured with `#project` (its `projectId` set, project
  open) starts with that project selected. The first project is never selected by default
  - verified (2026-12-07 08:29+0100 by dell26/agent-1): cd web && npx ng test --watch=false --include=src/app/features/gtd/inbox -> 144 passed; tests: default None, captured open #project preselected, inactive captured project not preselected (None), captured project kept while projects not loaded, next item resets to None
- [x] "Next" moves the item to Next Actions under the selected project (none for None). Waiting, Schedule and Someday
  keep the selected project as well. Choosing None for an item that has a project clears it (the move request keeps an
  omitted `projectId`, so clearing needs the task PATCH with `projectId: null`)
  - verified (2026-12-07 08:29+0100 by dell26/agent-1): same run (144 passed): 'inline project' tests: Next/Waiting/Schedule/Someday PATCH {projectId} then move without projectId; None sends no projectId; None on captured project PATCHes projectId:null; Done/Tickler keep the project
- [x] With **New project…**, the actions that use the project stay disabled until the name isn't blank; the project is
  created on the action (a retry after a failed move reuses it, as `createdProjects` does today). A stalled project
  gets the item as its next step, as "To project" does today
  - verified (2026-12-07 08:29+0100 by dell26/agent-1): same run (144 passed): blank/whitespace new-project name disables Next/Waiting/Schedule/Someday buttons, keys and prompt confirm; New project created on the action (trimmed), retry after failed move reuses it (createProject called once); stalled project gets setNextStep
- [x] The separate "To project" action (button, keyboard shortcut if any, prompt) is removed; help/shortcut texts that
  mention it are updated
  - verified (2026-12-07 08:23+0100 by dell26/agent-1): grep 'To project|inbox.action.project' web/src web/e2e -> none left; inbox-actions.spec maps key p to null; xlf units removed (en+de); phase1 e2e uses the inline select + N; ng test inbox -> 112 passed
- [x] Unit tests cover the default (None, captured `#project`), Next/Waiting/Someday/Schedule with and without a
  project, clearing a captured project, new project (blank name disabled, retry reuses it);
  `cd web && npm run check` and `sh scripts/check.sh` pass
  - verified (2026-12-07 08:32+0100 by dell26/agent-1): unit tests cover all listed cases (inbox spec 144 passed, see 2-4); cd web && npm run coverage -> 5279 passed; sh scripts/check.sh (includes npm run check) -> all checks passed (web 5279 tests)

## Notes
- Owner's request (2026-12-07): "Everything should be direct and straight forward, and no dangerous defaults."
- Keep the behavior identical to the Android task `and-inbox-project-inline`.
- ASSUMPTION (2026-12-07 08:22+0100 by dell26/agent-1): Project choice is a <select> (None, open projects, New project…) in the inline attributes; it is applied by Next/Waiting/Schedule/Someday via the task PATCH (move keeps omitted projectId); Done/Tickler/Reference/Calendar/Trash keep the item's project, as on Android (usesProject).
- ASSUMPTION (2026-12-07 08:22+0100 by dell26/agent-1): After a failed move the item keeps its inline project choice when it comes straight back (same item stays current), otherwise the created project is preselected; either way a retry with the same name reuses the created project instead of creating another.
- ASSUMPTION (2026-12-07 08:28+0100 by dell26/agent-1): SPEC.md §5.3 still lists 'To project' as an Inbox action (review CR-2); SPEC.md is outside this task's touches, so it is left for the owner/spec update — the Android task made the same change.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 79s on 84d8412b5; criteria verified 6/6
