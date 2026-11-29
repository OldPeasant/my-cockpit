# Code Review

Date: 2026-11-29

Task: and-gtd-add-fab-label - Android lists: one labelled Add FAB, capture moves to the app bar

Scope: committed changes of the task, `git diff a947c4e2..HEAD` (code identical to the commits 85b735ed0 and 5d46efd85 the parent named; after a rebase they are 3ac2a489f and f120257a7, plus the assume commit 6e4dd27bf touching only `tasks/`). Uncommitted work of the concurrently running test-writer is not part of this review.

Requirements:
- tasks/and-gtd-add-fab-label.md (acceptance criteria and recorded assumption)
- AGENTS.md project notes (lint, i18n, conventions)
- Existing code conventions: CockpitShell.kt (withOwnFab rule, fabClearance), NotesScreen.kt, ContactsScreen.kt, MailScreen.kt, HabitsScreen.kt, FilesScreen.kt (own extended FABs)

Git range:
- Branch: main
- HEAD: f120257a778149cc08f31d6e31ff18cea0b206cd
- Base/start: a947c4e2240fbcf4c624b107e3be70928e3cda3d
- Commits reviewed: 3 (one of them touches only the task file)

Summary: 0 P0, 1 P1, 1 P2, 0 P3

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | No test shows the four real lists with exactly one FAB, the labelled Add button**
    - File: `android/app/src/test/java/ch/sonensei/cockpit/gtd/task/TaskCreateContentTest.kt:104`, `android/app/src/test/java/ch/sonensei/cockpit/capture/entry/CaptureButtonTest.kt:123`
    - Category: Tests
    - Problem: Criterion 5 requires tests showing that each of Next, Waiting, Scheduled and Someday has exactly one FAB (the labelled Add button) and the capture action in the app bar. The committed tests only cover parts of this:
        - `CaptureButtonTest` and `FabClearanceTest` add the four destinations to `OWN_FAB`, so they check that the capture FAB is gone and the app-bar action is there. But in these Robolectric shells `NextScreen`, `WaitingScreen`, `SomedayScreen` and `ScheduledScreen` render `PlaceholderScreen`, because the activity is not a Hilt activity (`NextScreen.kt:69-73`). So no Add FAB is ever composed in them.
        - `TaskCreateContentTest` tests `AddToListFrame` on its own. It checks only the content descriptions and the clearance value. Nothing checks that the visible text labels ("Next action", "Waiting for", "Scheduled", "Someday", or the German ones) are shown, that the button is an extended FAB, or that no second FAB node exists next to it.
      If someone switches back to an icon-only `FloatingActionButton` that has the same content description, or adds back a stacking offset or a second FAB, every committed test still passes.
    - Why it matters: An acceptance criterion's required test coverage is missing, and so is the main visible change of the task (the text label).
    - Suggested fix: Add a test that places each of the four list contents inside the real shell frame (`CockpitShellFrame` with `AddToListFrame` and that list's content, on that destination's route). On each list, assert one `TaskCreateTags.FAB` node, zero `CaptureButtonTags.FAB` nodes, one `CaptureButtonTags.ACTION` node, and the visible label text (`onNodeWithText`, also once with the German locale). The test-writer running now may already add this; check its result.

## P2 Medium

- [ ] **CR-2 | The "on Next in the shell" clearance tests now test a layout production no longer uses, and nothing checks rows and snackbars against the Add FAB**
    - File: `android/app/src/test/java/ch/sonensei/cockpit/ui/FabClearanceTest.kt:136`, `android/app/src/test/java/ch/sonensei/cockpit/ui/FabClearanceTest.kt:176`
    - Category: Tests
    - Problem: These tests render `SomedayContent` and `NextContent` on `CockpitDestination.start` (Dashboard), under the shell's capture FAB. After this task, Next and Someday never show that FAB. Their real bottom-end button is the Add FAB from `AddToListFrame`, and no test measures it. For criterion 3 ("the last row and snackbars are not hidden behind the FAB"), the only evidence is `assertEquals(72.dp, clearance)` in `TaskCreateContentTest`. The code itself is correct: `AddToListFrame` provides `ShellFabClearance` (72 dp), and the FAB is 56 dp plus 16 dp padding, the same geometry as the shell's Scaffold FAB. But no test checks the real layout.
    - Why it matters: The test names claim to cover Next and Someday as they appear in the shell, which is misleading. A future change to the Add FAB's size or padding (for example a larger extended FAB) could hide the Undo action or the last row with no test failing.
    - Suggested fix: Add bounds tests like the existing ones, for `AddToListFrame` wrapping `NextContent` or `SomedayContent` (with an Undo snackbar and 30 rows). Assert that neither the Undo action nor the last row's action overlaps the `TaskCreateTags.FAB` bounds. Either rename the existing two tests to say they cover the content under the shell FAB, or point them at a destination that still has it.

## P3 Low

None.

## Checked without findings

- Criterion 1: `CockpitDestination.withOwnFab` now includes Next, Waiting, Scheduled and Someday. `CockpitShellFrame` derives `showsFab` and the app-bar `CaptureButton(AppBarAction)` from this set (`CockpitShell.kt:106,159`), so the pending badge comes with it. `fabClearance()` gives 0 dp to these routes.
- Criterion 2: `ExtendedFloatingActionButton` uses the Add icon, the per-list text from `addToListFabText` and the old full string as `semantics { contentDescription }`. It sits at `Alignment.BottomEnd` with `padding(16.dp)`, identical to Notes, Contacts, Mail and Habits. None of those extended FABs collapse on scroll (none sets `expanded`), so staying extended matches them, as the recorded assumption says.
- Accessibility: the visible label is contained in the spoken name in both languages ("Add next action" / "Next action", "Nächste Aktion hinzufügen" / "Nächste Aktion", "Geplante Aufgabe hinzufügen" / "Geplant", and so on). The icon's description is null, so nothing is announced twice.
- German strings: the labels match the existing nav labels (`nav_waiting` "Warten auf", `nav_scheduled` "Geplant", `nav_someday` "Irgendwann"). Both locales have all four keys, and `TaskCreateStringsTest` lists them.
- Criterion 3: `AddFabClearance` is removed. The content of all four lists (`NextScreen.kt:218,235`, `ListUi.kt:96,112`) takes its list padding and snackbar padding from `LocalFabClearance`, which is now 72 dp inside `AddToListFrame`. WaitingScreen has nothing outside the `AddToList` content.
- Criterion 4: other destinations are unchanged. They still get the capture FAB and `ShellFabClearance`, and the `OWN_FAB` test sets enumerate every destination.
- No androidTest, sharedTest (Phase3Demo) or e2e code references the old icon-only Add FAB, its stacking offset or the capture FAB on these four lists.
- No secrets, no logging, no dependency or build-file changes.

## Review conclusion

Material issues found; fix before completing the task.
