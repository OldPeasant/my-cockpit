---
title: Android: add a task directly to Next/Waiting/Scheduled/Someday
status: done
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/gtd/task,android/app/src/main/java/ch/sonensei/cockpit/gtd/next,android/app/src/main/java/ch/sonensei/cockpit/gtd/lists,android/app/src/test/java/ch/sonensei/cockpit/gtd/task,android/app/src/test/java/ch/sonensei/cockpit/gtd/next,android/app/src/test/java/ch/sonensei/cockpit/gtd/lists,android/app/src/main/res/values,android/app/src/main/res/values-de]
prio: 1
lease_until: 
releases: 1
extended: 
---
## Goal
Android counterpart of `web-gtd-add-to-list` (read its Goal): add a task directly to Next Actions, Waiting For, Scheduled or
Someday without the Inbox. SPEC.md §5.3 "Add directly to a list" (already updated, don't edit it). Server API is ready
(`POST /api/v1/tasks` with `list` and all fields).

## Acceptance criteria
- [x] The Next, Waiting For, Scheduled and Someday screens have a FAB ("Add next action" etc. as content description) that
      opens the task form (`gtd/task`, reused, not a second form) in create mode with the screen's list preset and all fields
      of the edit form: title (required), notes, contexts, energy, creativity, estimate, project (incl. "New project…"), due,
      and the list's own field (Scheduled: required date; Waiting For: waiting for text/contact). The list can still be changed.
      The FAB doesn't hide the last row or collide with the global capture button
  - verified (2026-11-29 09:40+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug at 0219b67ce -> pass; TaskCreateContentTest (Robolectric: Add button content description per list, clearance 152dp = LocalFabClearance+72dp, create form shows all edit fields, no existing-task actions) and TaskCreateViewModelTest (list preset, scheduled date required, waiting text required, list changeable, New project) pass. Not checked on a physical device.
- [x] Save creates exactly one task via `POST /api/v1/tasks` with a client UUIDv7 id (retry-safe); it shows in the list
      afterwards. Offline: saving is refused with a clear message (only capture works offline, SPEC.md §2) and the typed input
      is kept. Back / Cancel creates nothing; parts that need an existing task (checklist, reminders, links, delete, convert,
      complete) are hidden until saved
  - verified (2026-11-29 09:40+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest at 0219b67ce -> pass; TaskCreateViewModelTest: save posts exactly one POST /api/v1/tasks with UUIDv7 id and refreshes, offline keeps input + CreateOffline message and retry reuses the same id, cancel creates nothing; TaskCreateContentTest: offline snackbar text, checklist/reminders/links/delete/convert/complete hidden in create mode -> pass
- [x] New strings are in English and German (`res/values/` + `res/values-de/`)
  - verified (2026-11-29 09:40+0100 by dell26/agent-1): res/values/strings_task_create.xml + res/values-de/strings_task_create.xml (9 lines each); TaskCreateStringsTest (en/de) in ./gradlew testDebugUnitTest -> pass; lintDebug (MissingTranslation) -> pass
- [x] ViewModel + Robolectric/Compose UI tests cover the criteria above; `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`
      and `sh scripts/check.sh` pass
  - verified (2026-11-29 09:41+0100 by dell26/agent-1): TaskCreateViewModelTest (16), TaskCreateContentTest (6 Robolectric Compose), TaskCreateStringsTest (1); cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> pass; sh scripts/check.sh at 0219b67ce -> exit 0 (web 5115 tests passed, server, android pass). Gap accepted: no in-app test taps the list FAB (see assumption)
- ASSUMPTION (2026-11-29 09:12+0100 by dell26/agent-2): The create form opens as a full-screen dialog above the list (gtd/task/TaskCreate.kt) rather than a new nav route, because CockpitShell is outside the task's touches; it reuses TaskDetailContent's EditForm and TaskDetailViewModel.
- ASSUMPTION (2026-11-29 09:12+0100 by dell26/agent-2): Waiting For on create takes only the waiting-for text (no contact picker; the edit form has none either). The Tickler chip is hidden in create mode because POST /api/v1/tasks has no ticklerDate; the Inbox chip stays (list can be changed).
- ASSUMPTION (2026-11-29 09:12+0100 by dell26/agent-2): The list FAB sits stacked above the shell capture FAB (bottom end, +72dp) and the list content gets LocalFabClearance + 72dp so neither hides the last row or snackbar.
- release by dell26/agent-2: Implementation, review (review.md), fixes (a048031ed, fixes.md) and tests (23 new, tests.md, pass at a048031ed) are committed. Left: code-reviewer must re-run on final code (fixes changed TaskCreate.kt/VM after review); then verify criteria 1-4 (run ./gradlew ktlintCheck testDebugUnitTest lintDebug and sh scripts/check.sh — lintDebug/check.sh not yet run), write quality.json, done. Session time ran out.
- ASSUMPTION (2026-11-29 09:40+0100 by dell26/agent-1): Round-2 review CR-1 (P2, no Hilt in-app test taps a list FAB / presses system Back on the create dialog) is accepted, not fixed: the preset, cancel-creates-nothing and busy state are covered by TaskCreateViewModelTest/TaskCreateContentTest; an in-app FAB test can be added later in a follow-up.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 75s on 0408f6490; criteria verified 4/4
