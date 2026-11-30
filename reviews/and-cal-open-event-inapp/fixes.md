# Fix Report

Date: 2026-11-30

Task: and-cal-open-event-inapp - Android: events from search, linked items and contacts open in the app, not the browser

Scope: current task; findings CR-1, CR-2, CR-3 from reviews/and-cal-open-event-inapp/review.md

## Fixed findings

### CR-1 - No tests for the open-by-id path (P1)

Files changed (tests only, added at 5de5a4915; `git diff 1dc43a41e..5de5a4915 -- android`):
- `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/EventEditorViewModelOpenTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/EventEditRepositoryTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/search/SearchRouteInAppTest.kt`

Problem:
Nothing exercised `EventEditorViewModel.open()`, `reload()` after a failed open, `asOccurrence()`, `EventEditRepository.calendars()` and the `recurrenceId` mapping, or that an EVENT search hit shows the in-app editor and closes back to the results.

Fix:
No production code change. The fixer verified by reading the diff that the added tests cover every gap named in CR-1:
- EventEditorViewModelOpenTest: open of a single event (form, calendars, save with no scope), a series master (no scope prompt, update and delete for the whole series), an override (series flag, master fetched, scope prompt, update with THIS); load failures for 404, 403, offline event load and failing calendar load; a reload after a failed open loads the event again; create, edit and close clear the remembered id so a later reload does not reopen the earlier event; `asOccurrence` for override, single event or master, a series id without recurrence id, and all-day dates.
- EventEditRepositoryTest: `seriesId`/`recurrenceId` mapping and its absence; `calendars()` parsing, request path and method, 403 and offline.
- SearchRouteInAppTest (MainActivity shell against MockWebServer): tapping an EVENT hit requests the event, shows the editor and no browser, and closing returns to the results; a load failure shows the editor message, no form, no browser, and closes back to the results.
The delta code review at 5de5a4915 confirms CR-1 resolved.

Validation:
- `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests EventEditorViewModelOpenTest --tests EventEditRepositoryTest --tests SearchRouteInAppTest --tests SearchModelsTest --tests ContactsScreensTest --tests LinkedItemsPanelTest` - Pass (BUILD SUCCESSFUL, run by the parent worker; the fixer did not run Gradle because a check was running)

## Not fixed

### CR-2 - The event is fetched twice on every open (P3)

Status:
Accepted without change

Reason:
Low-severity efficiency issue (a second identical GET on open); behaviour is correct and the review marks it optional and non-blocking. Changing the load path would widen the diff after review for no functional gain.

### CR-3 - Recorded assumption said the app bar reads Calendar, which only holds for the search route (P3)

Status:
Accepted without change

Reason:
No code change was required. The task file already carries a corrected assumption stating the app bar title reads Calendar only for events opened from search, as the review notes.

## Validation summary

Focused tests:
- The parent worker's ktlintCheck plus testDebugUnitTest run on the six test classes listed above - BUILD SUCCESSFUL

Full test suite:
- Not run by the fixer (a check was running in parallel; Gradle runs must not overlap)

Lint/type-check/build:
- ktlintCheck included in the focused run above - Pass

`.taskcheck`:
- Not run by the fixer; run by the parent worker

Remaining unresolved findings:
0 blocking (CR-2 and CR-3 are P3, accepted without change)

## Final status

No valid findings required code changes.
