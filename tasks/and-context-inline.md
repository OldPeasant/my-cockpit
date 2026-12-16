---
title: Android: create a context inline from the context pickers
status: done
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/gtd/task,android/app/src/main/java/ch/sonensei/cockpit/gtd/inbox,android/app/src/main/java/ch/sonensei/cockpit/gtd/data,android/app/src/main/res,android/app/src/test,SPEC.md,docs/PARITY.md]
prio: 2
lease_until: 
releases: 1
extended: 
---
## Goal
On Android you can only pick contexts that already exist, and capture's `@foo` ignores unknown names
(`CaptureParser.kt:41-46`), so a context that doesn't exist yet can't be created from the phone at all. Add
**"New context…"** to the Android context pickers so a missing context can be created where it is needed, the same
way the task detail screen already creates a project inline (`gtd/task/TaskDetailViewModel.kt` `createProject`).
Full context management (rename, delete, reorder, color) stays web-only (owner decision 2026-12-16; see SPEC.md §9.2,
`docs/PARITY.md`).

Pickers in scope: task detail / task create (`gtd/task/TaskDetailScreen.kt`, contexts `FormGroup`) and Inbox
processing (`gtd/inbox/InboxScreen.kt`, contexts `ChipRow`). The server endpoint `POST /api/v1/contexts`
(`createContext`, 409 on a duplicate name regardless of case) and the generated Android client already exist; no
server or API change.

## Acceptance criteria
- [x] Both pickers show a **New context…** chip after the existing contexts (also when there are none yet). It opens
  a name field/dialog; confirm stays disabled while the trimmed name is blank. A leading `@` in the input is accepted
  and handled consistently with how the web stores context names
  - verified (2026-12-16 13:59+0100 by dell26/agent-2): NewContextPickersScreenTest (Robolectric, cd android && ./gradlew testDebugUnitTest) -> chip after contexts in both pickers incl. zero contexts; confirm disabled for blank/@-only; 8 passed
- [x] Confirming calls `createContext`; on success the new context is selected on the current task/item (in the
  draft for task detail/create, in the processing state for Inbox) and appears in the picker right away; the cached
  context list (`ContextRepository`) is refreshed so Next Actions filters and other screens show it
  - verified (2026-12-16 13:59+0100 by dell26/agent-2): ContextCreationRepositoryTest + TaskDetail/InboxNewContextViewModelTest (gradlew testDebugUnitTest, MockWebServer+Room) -> success selects in draft/clarification and reloads context cache; 13+11+9 passed
- [x] If the name matches an existing context case-insensitively (locally or the server's 409), no duplicate is
  created: the existing context is selected instead. Other failures (offline, 5xx) show an error and keep the typed
  name so the user can retry; nothing is selected
  - verified (2026-12-16 13:59+0100 by dell26/agent-2): same suites -> local case-insensitive and 409 duplicates select existing; offline/5xx/4xx/unreadable keep name, show error, select nothing; all passed
- [x] No rename/delete/reorder/color UI is added on Android
  - verified (2026-12-16 13:18+0100 by dell26/agent-2): git diff 6d19d6fbb..HEAD -- android | grep -i 'rename|delete|reorder|color' -> only a doc comment and the error text color; no context rename/delete/reorder/color UI added
- [x] SPEC.md §9.2 and `docs/PARITY.md` say: context management stays web-only, except creating a context inline
  from the Android pickers
  - verified (2026-12-16 13:18+0100 by dell26/agent-2): git diff SPEC.md docs/PARITY.md -> SPEC §9.2 and PARITY.md item 2 say context management stays web-only except creating a context inline from the Android pickers
- [x] Unit tests (ViewModel/repository) cover: blank name disabled, success selects + refreshes, duplicate (local and
  409) selects existing, network failure keeps input; a Compose/Robolectric test shows the chip in both pickers.
  `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-16 13:59+0100 by dell26/agent-2): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport -> exit 0 (41 task tests pass); sh scripts/check.sh run by tasks.py done on merged result

## Notes
- Owner's request (2026-12-16): Android should be able to create contexts where they're used; full management stays
  on the web.
- Strings in English and German, like the other Android strings.
- ASSUMPTION (2026-12-16 13:17+0100 by dell26/agent-2): New context names are stored trimmed and exactly as typed (a leading @ kept), like the web's settings form; a local duplicate check ignores case and a leading @ (like capture's @name), the server's 409 is resolved by reloading contexts and selecting the existing one. A 5xx is treated like offline (error, name kept).
- release by dell26/agent-2: All criteria verified, quality evidence (tests/review/fixes/quality.json) committed and rebased on main. Only 'python tasks.py done and-context-inline' is left: the first attempt REFUSED because .taskcheck exceeded 900s while the machine load average was ~10 (parallel agents); change is Android-only. Just rerun done.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 450s on e3b45ba08; criteria verified 6/6
