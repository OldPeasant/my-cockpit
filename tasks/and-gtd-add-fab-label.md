---
title: Android lists: one labelled Add FAB, capture moves to the app bar
status: done
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/gtd/task,android/app/src/main/java/ch/sonensei/cockpit/ui,android/app/src/main/res]
prio: 2
lease_until: 
---
## Goal
On Android, Next, Waiting For, Scheduled and Someday now show two identical "+" FABs stacked at the
bottom right: the list's "Add" button (and-gtd-add-to-list, `gtd/task/TaskCreate.kt`, stacked +72dp above
the shell's capture FAB) and the shell's capture button. The user cannot tell which is which. Follow the
shell's existing rule instead ("never a second FAB next to a screen's own", `CockpitShell.kt`), as Notes,
Mail, Calendar, Files and Contacts already do: the capture button moves to the top app bar, and the list's
Add button becomes the only FAB, with a visible label.

## Acceptance criteria
- [x] `CockpitDestination.withOwnFab` includes Next, Waiting, Scheduled and Someday: on these screens the
      shell shows the capture button as the app-bar action (with its pending badge) and no capture FAB.
  - verified (2026-11-29 14:15+0100 by dell26/agent-1): ./gradlew testDebugUnitTest --tests '*AddToListFabInAppTest' --tests '*CaptureButtonTest' (Hilt MainActivity, real shell): on Next/Waiting/Scheduled/Someday CaptureButtonTags.FAB count 0, ACTION count 1 (badge-bearing app-bar action) -> passed
- [x] The list's Add button is an `ExtendedFloatingActionButton` with the Add icon and a visible text
      label per list (e.g. "Next action", "Waiting for", "Scheduled", "Someday", German translations in
      `values-de`; keep the existing full "Add next action" etc. as content description), placed like the
      other screens' own FABs (no stacking offset). It collapses to icon-only while the list is scrolled
      down, if that matches the other extended FABs in the app (Notes/Contacts); otherwise stays extended.
  - verified (2026-11-29 14:15+0100 by dell26/agent-1): ./gradlew testDebugUnitTest --tests '*AddToListFabInAppTest' --tests '*TaskCreateContentTest' --tests '*TaskCreateStringsTest' -> passed: ExtendedFloatingActionButton with visible label per list (en + de qualifier), full 'Add next action' etc. as content description, 16dp from the corner (no stacking); stays extended like Notes/Contacts (they never collapse, recorded assumption)
- [x] The extra stacking clearance (`AddFabClearance`) is removed: list content and snackbars use the
      normal FAB clearance, so the last row and snackbars are not hidden behind the FAB.
  - verified (2026-11-29 14:15+0100 by dell26/agent-1): AddFabClearance removed (grep finds none); ./gradlew testDebugUnitTest --tests '*FabClearanceTest' --tests '*TaskCreateContentTest' -> passed: content gets 72dp (one FAB), Undo snackbar and last row of Next/Someday lie above the Add FAB bounds
- [x] Other screens are unchanged (Inbox, Dashboard etc. still show the capture FAB).
  - verified (2026-11-29 14:15+0100 by dell26/agent-1): ./gradlew testDebugUnitTest --tests '*CaptureButtonTest' --tests '*AddToListFabInAppTest' -> passed: every other destination (Inbox, Dashboard, ...) shows exactly one capture FAB and no app-bar capture, Waiting->Dashboard restores the FAB
- [x] Compose/unit tests cover: on each of the four lists exactly one FAB (the labelled Add button) and
      the capture action in the app bar; on another screen the capture FAB as before;
      `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` passes.
  - verified (2026-11-29 14:39+0100 by dell26/agent-1): test-writer round 2 on HEAD 30fa98ea0: cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug createDebugUnitTestCoverageReport -> exit 0, 5893 tests 0 failures (AddToListFabInAppTest 4: four real lists have one labelled Add FAB, no capture FAB, app-bar capture action; Inbox/Dashboard keep capture FAB), lint 0 errors 0 warnings
- ASSUMPTION (2026-11-29 14:03+0100 by dell26/agent-1): Add FAB stays extended (no collapse on scroll): Notes and Contacts extended FABs never collapse, so per the criterion the lists match them. Labels: Next action/Waiting for/Scheduled/Someday, de: Nächste Aktion/Warten auf/Geplant/Irgendwann.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 83s on f5bce0bab; criteria verified 5/5
