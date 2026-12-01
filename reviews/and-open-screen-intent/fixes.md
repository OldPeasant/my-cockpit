# Fix Report

Date: 2026-12-01

Task: and-open-screen-intent - Android: exported intent to open Today/Inbox/Upcoming/Waiting from other apps

Scope: current task; findings CR-1 and CR-2 from reviews/and-open-screen-intent/review.md

## Fixed findings

### CR-1 - "upcoming" restores the Calendar tab's saved back stack instead of opening Calendar above the start screen

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/ui/CockpitShell.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/launcher/LauncherShellTest.kt`

Problem:
`openAboveStart` sent the bottom-bar target Calendar through `navigateToTopLevel`, which sets `restoreState = true`. A screen saved on top of the Calendar tab (or currently open on top of Calendar) was restored, so `upcoming` could land on that screen and Back did not return to the start screen.

Fix:
`openAboveStart` now opens all four targets the same way: `navigate(route) { popUpTo(start) { saveState = true }; launchSingleTop = true }`, never restoring a saved tab stack. `navigateToTopLevel` (normal tab switching) is unchanged. Two regression tests in LauncherShellTest:
- Calendar tab with Notes on top, switch to the Dashboard tab (Calendar stack saved), request `upcoming`: Calendar is the current route and shown, the Calendar tab is selected, Back goes to the start screen with nothing below it.
- Calendar tab with Notes open on top (current), request `upcoming`: same assertions.

Both new tests were confirmed to fail with the previous `openAboveStart` (temporarily restored: "5 tests completed, 2 failed") and pass with the fix.

Validation:
- `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.LauncherShellTest'` with the old code - Fail (2 new tests, as expected)
- `cd android && ./gradlew ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' --tests 'ch.sonensei.cockpit.ui.*' --tests 'ch.sonensei.cockpit.reminders.*'` - Pass

### CR-2 - `extras.keySet()` is outside the runCatching guard

Files changed:
- `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt`

Problem:
`extras.keySet()` unparcels the bundle and can throw `BadParcelableException` on API 29-32 for an extra of an unknown class, crashing MainActivity through the exported intent.

Fix:
The key set is now read inside `runCatching`; a failure makes `parse` return null (request ignored). No unit test for the unparcel failure was added: Robolectric does not reproduce a lazily unparcelled bundle with an unknown class without heavy setup; the existing ScreenOpenRequests parse tests still pass.

Validation:
- `cd android && ./gradlew ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' --tests 'ch.sonensei.cockpit.ui.*' --tests 'ch.sonensei.cockpit.reminders.*'` - Pass

## Not fixed

None.

## Validation summary

Focused tests:
- `cd android && ./gradlew ktlintFormat ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.launcher.*' --tests 'ch.sonensei.cockpit.ui.*' --tests 'ch.sonensei.cockpit.reminders.*'` - BUILD SUCCESSFUL (rerun after restoring the fix: ktlintCheck plus the same tests, BUILD SUCCESSFUL)

Full test suite:
- Not run (parent requested the focused scope within the time budget)

Lint/type-check/build:
- `./gradlew ktlintCheck` - Pass (ktlintFormat made no further changes needed)

`.taskcheck`:
- Not run (left to the parent worker)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
