# Code Review

Date: 2026-11-29

Task: and-gtd-add-fab-label - Android lists: one labelled Add FAB, capture moves to the app bar

Scope: round 2. Committed changes of the task, `git diff a947c4e2..c4d9d7017`, with a focus on the delta since round 1 (`git diff f120257a7..c4d9d7017`: the test-writer's tests in 29bdcdcb6 and the fixer's `FabClearanceTest.kt` changes in c4d9d7017). The delta changes no production code or resources. Production code is identical to round 1 (3ac2a489f, f120257a7), and that review's checks still apply. Uncommitted work of the test-writer running at the same time is not part of this review. Gradle was not run, as instructed. Test results are taken from the helper reports and checked against the test code.

Requirements:
- tasks/and-gtd-add-fab-label.md (acceptance criteria and recorded assumption)
- AGENTS.md project notes (lint, i18n, conventions)
- reviews/and-gtd-add-fab-label/fixes.md and tests.md (claims checked against the code)
- Existing code conventions: CockpitShell.kt (withOwnFab rule, fabClearance), NotesScreen.kt and ContactsScreen.kt (own extended FABs), NextScreen.kt (`AddToList(TaskList.NEXT, modifier) { NextContent(...) }`)

Git range:
- Branch: main
- HEAD: c4d9d7017edfd71bcdaf7aa5724708288fa08fd4
- Base/start: a947c4e2240fbcf4c624b107e3be70928e3cda3d
- Commits reviewed: 5 (6e4dd27bf touches only the task file. 29bdcdcb6 and c4d9d7017 also add helper reports)

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## Round-1 findings

- **CR-1 (P1, Tests): resolved.** `AddToListFabInAppTest` launches the real Hilt `MainActivity` and opens Next, Waiting, Scheduled and Someday from More, so the real list screens run instead of `PlaceholderScreen`. On each list it asserts:
    - exactly one `TaskCreateTags.FAB` node, with the full content description;
    - the visible label text drawn inside that node (unmerged tree, because M3's extended FAB clears its text semantics);
    - zero `CaptureButtonTags.FAB` nodes;
    - exactly one `CaptureButtonTags.ACTION` node.

  A second test checks that the Add FAB sits 16 dp from the bottom and end edges and is 56 dp high, so there is no stacking offset. Inbox and the move back to Dashboard check that the capture FAB returns and no Add button is left. `TaskCreateContentTest` adds the visible labels and descriptions in English and German (`@Config(qualifiers = "de")`), a count of one FAB node, and the corner placement under an incoming 72 dp clearance. Any of these regressions now fails a test: an icon-only FAB with the same description (label assertion), a second FAB or a capture FAB (count assertions), or a stacking offset (placement assertions).
- **CR-2 (P2, Tests): resolved.** In `FabClearanceTest`, the Someday and Next tests now render the content the way production does (`AddToList(list, modifier) { ...Content(...) }`, matching `NextScreen.kt:82`) on the real `CockpitDestination.Someday` and `CockpitDestination.Next` routes. They assert that no capture FAB is there, then measure the Undo snackbar action and the last row (or the last row's action) against the `TaskCreateTags.FAB` bounds. The test names now say "its Add FAB". The helpers take the FAB tag as a parameter, and its default (the capture FAB) leaves the Today and Projects tests unchanged.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Checked without findings

- The delta touches only test files (`AddToListFabInAppTest.kt` is new, `TaskCreateContentTest.kt` and `FabClearanceTest.kt` changed) and review reports. Production code, resources, build files and dependencies are unchanged.
- No existing test was deleted, skipped or weakened. The two renamed `FabClearanceTest` cases now test a stricter, production-faithful layout. The default-argument helpers keep the other clearance tests the same.
- Test data is fictitious (`access-fictitious` and `refresh-fictitious` tokens, generated UUIDs, "Someday N" titles). No secrets, no logging.
- The in-app test follows the existing Hilt Robolectric pattern: `HiltAndroidRule` comes before the compose rule in a `RuleChain`, the test WorkManager is initialized, and the scenario is closed in `@After`.
- Production checks from round 1 still hold:
    - criterion 1: `withOwnFab` includes the four lists, and the app-bar capture action keeps its badge;
    - criterion 2: `ExtendedFloatingActionButton` with the Add icon, a per-list label, the full content description and `BottomEnd` with 16 dp padding; it stays extended, like Notes and Contacts, which matches the recorded assumption;
    - criterion 3: `AddFabClearance` is removed, and the content gets `ShellFabClearance` (72 dp) through `LocalFabClearance`;
    - criterion 4: the other destinations are unchanged.
- Criterion 5: the tests named above cover the four lists and another screen. Whether `./gradlew ktlintCheck testDebugUnitTest lintDebug` passes on c4d9d7017 was not run in this review. The parent must record that evidence.

## Review conclusion

No material issues found.
