# Fix Report

Date: 2026-11-29

Task: and-gtd-add-fab-label - Android lists: one labelled Add FAB, capture moves to the app bar

Scope: current task, findings CR-1 and CR-2 of `reviews/and-gtd-add-fab-label/review.md` (base a947c4e2240fbcf4c624b107e3be70928e3cda3d, HEAD 29bdcdcb6). Test files only; no production code changed.

## Fixed findings

### CR-1 - No test shows the four real lists with exactly one FAB, the labelled Add button

Files changed:
- None by the fixer. Resolved by the test-writer's committed tests (commit 29bdcdcb6), verified here.

Problem:
No test composed the real Next, Waiting, Scheduled and Someday screens and checked one labelled Add FAB, no capture FAB and the app-bar capture action; the visible label was not asserted anywhere.

Fix:
Verified that the test-writer's tests cover every point the finding asks for, so nothing was added:
- `AddToListFabInAppTest` (Hilt + Robolectric, real `MainActivity`, real shell and list screens, opened from More): on each of the four lists `TaskCreateTags.FAB` count 1 with the full content description and the visible label drawn inside it, `CaptureButtonTags.FAB` count 0, `CaptureButtonTags.ACTION` count 1; the Add button sits 16 dp from the bottom and end edges and is 56 dp high (no stacking); Inbox and Dashboard keep the capture FAB and have no Add button.
- `TaskCreateContentTest`: visible label and description per list in English, the same in German (`@Config(qualifiers = "de")`), exactly one FAB node, and the 16 dp corner placement regardless of the incoming clearance.
An icon-only FAB with the same description would fail the visible-label assertions; a second FAB or a capture FAB would fail the count assertions; a stacking offset would fail the placement assertions.

Validation:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*AddToList*' --tests '*TaskCreate*' --tests '*FabClearanceTest'` - Pass (AddToListFabInAppTest 4/4, TaskCreateContentTest 9/9)

### CR-2 - The "on Next in the shell" clearance tests test a layout production no longer uses

Files changed:
- `android/app/src/test/java/ch/sonensei/cockpit/ui/FabClearanceTest.kt`

Problem:
Two tests claimed to cover Next and Someday in the shell but drew `NextContent` / `SomedayContent` on the Dashboard route under the shell's capture FAB, which these lists no longer show. Nothing measured rows and snackbars against the Add FAB.

Fix:
Both tests now compose the content as `NextScreen` / `SomedayScreen` do (inside `AddToList` for that list) on the real Next / Someday route, assert that the capture FAB is absent there, and measure the Undo snackbar action and the last row (Next) or the last row's action (Someday) against the `TaskCreateTags.FAB` bounds. Renamed to "... under its Add FAB" / "... above its Add FAB". The helpers `assertTextAboveFab`, `assertLastRowAboveFab` and `fabBounds` take the FAB tag as a parameter (default: the capture FAB, so the Today and Projects tests are unchanged). This also adds the optional bounds check the reviewer suggested.

Validation:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*AddToList*' --tests '*TaskCreate*' --tests '*FabClearanceTest'` - Pass (FabClearanceTest 8/8, including the two renamed tests)

## Not fixed

None.

## Validation summary

Focused tests:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests '*AddToList*' --tests '*TaskCreate*' --tests '*FabClearanceTest'` - Pass, exit 0; result files written 2026-11-29T13:14Z: AddToListFabInAppTest 4, TaskCreateContentTest 9, TaskCreateStringsTest 1, TaskCreateViewModelTest 16, FabClearanceTest 8; 0 failures, 0 errors, 0 skipped. ktlintCheck passed.

Full test suite:
- Not run by the fixer (only one test file changed; the test-writer ran the full Android unit suite on the same production code: 5893 tests, 0 failures).

Lint/type-check/build:
- ktlintCheck - Pass (in the focused command). lintDebug not run by the fixer (no production or resource change).

`.taskcheck`:
- Not run (left to the parent worker's final validation and `tasks.py done`).

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
