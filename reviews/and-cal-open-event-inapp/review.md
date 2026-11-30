# Code Review

Date: 2026-11-30

Task: and-cal-open-event-inapp - Android: events from search, linked items and contacts open in the app, not the browser

Scope: final revision 5de5a4915. Production code reviewed earlier at `git diff 7c196c6a3..1dc43a41e -- android`; this round is a delta review of `git diff 1dc43a41e..5de5a4915 -- android` (test-only: EventEditorViewModelOpenTest.kt new, EventEditRepositoryTest.kt, SearchRouteInAppTest.kt). Static review; Gradle not run by the reviewer. The parent worker reports `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests EventEditorViewModelOpenTest --tests EventEditRepositoryTest --tests SearchRouteInAppTest --tests SearchModelsTest --tests ContactsScreensTest --tests LinkedItemsPanelTest -> BUILD SUCCESSFUL`.

Requirements:
- tasks/and-cal-open-event-inapp.md (acceptance criteria and its recorded assumptions, including the corrected title assumption)
- AGENTS.md project notes, docs/ARCHITECTURE.md conventions
- Existing code: CalendarWithEditor / EventEditorScreen / EventEditRepository, CockpitShell search routes, server CalendarEventController (scope defaults)

Git range:
- Branch: main
- HEAD: 5de5a4915
- Base/start: 7c196c6a3143a2ba5016fc1e9ee1ce4d07edd38a
- Commits reviewed: production commits up to 1dc43a41e (cd5fdd729, eafd61a0f, a06af860f, merge 716aa8de8, 1dc43a41e) plus the test and report commits 1dc43a41e..5de5a4915 (8060a08c2, 8c1b7d93e, 5e4942821, ab3e219e5, 5de5a4915). `git diff --stat 1dc43a41e..5de5a4915 -- android/app/src/main` is empty: no production code changed since the first review.

Summary: 0 P0, 0 P1, 0 P2, 2 P3

Verified as correct (no finding), production code:
- `SearchItemTypes.inApp` now contains EVENT; `searchTarget` (search results) and `linkedItemTarget` (all linked-items panels) therefore return `InApp("EVENT", id)`. Every `SearchTarget.InApp` consumer routes non-TASK types to `SearchItemScreen`, which now maps EVENT to `EventEditorRoute`. The shell title for an EVENT item route is Calendar.
- No other type changed its target; tests that used EVENT for the browser paths were moved to PROJECT/BOOKMARK rather than deleted.
- `relatedTarget(type, id)` is `InApp` for all types; the unused `server` lookup was removed.
- `EventEditorViewModel.open(id)`: cancels the previous job, loads calendars and the event, on failure keeps the editor open with LOAD_FAILED/LOAD_OFFLINE and Retry (AC4); save is impossible without a form. `reload()` re-runs `open()` while no occurrence is known. `openedId` is cleared in `create`, `edit` and `reset`.
- `asOccurrence()`: an override becomes an in-series occurrence (scope prompt, master fetched); a master or single event is sent without scope, which the server treats as ALL for a master. Matches the recorded assumption.
- `EventEditorRoute`: keyed `hiltViewModel`, `rememberSaveable(id)` start guard, `onClose` once the editor resets.

Verified as correct (no finding), delta tests:
- EventEditorViewModelOpenTest covers all open cases named in CR-1 with meaningful behavioural assertions, not just state flags: single event (form, calendars, save sent with `null` scope and version 4), series master (no `series` flag, WEEKLY repeat, no scope prompt, update and delete addressed with `null` scope and version 7), override (`series` true, rule taken from the master which is fetched, scope prompt offered, update sent with THIS and version 3), 404 / 403 / offline event load, offline and 500 calendar load, reload after a failed open (event loaded on retry, calendars requested twice), and that `create`, `edit` and `close` clear the remembered id so a later reload does not reopen the earlier event (verified by exact `repo.event` call counts). `asOccurrence` is unit-tested for override, single/master, a series id without recurrence id, and all-day dates.
- EventEditRepositoryTest adds the `seriesId`/`recurrenceId` mapping (and its absence) and `calendars()` parsing, request path/method, 403 and offline.
- SearchRouteInAppTest drives the real MainActivity shell against MockWebServer: tapping the EVENT hit requests `/api/v1/calendar/events/{id}`, shows the editor title "Planning meeting", hides the results, starts no browser; tapping close returns to the results with the hit still present (AC1, AC2 for the search path). The 404 variant shows `EventEditorTags.MESSAGE`, no form, no browser, and closes back to the results (AC4).
- Together with the existing SearchModelsTest, LinkedItemsPanelTest and ContactsScreensTest target-choice tests (EVENT in all three places), AC6 is covered. These tests would fail on the pre-task code (EVENT was a Web target, `open()`, `asOccurrence`, `calendars()` and `recurrenceId` did not exist).

## P0 Critical

None.

## P1 High

None.

- [x] **CR-1 | No tests for the open-by-id path (resolved)**
    - File: `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/EventEditorViewModelOpenTest.kt:1`
    - Category: Tests
    - Problem (first review, 1dc43a41e): nothing exercised `EventEditorViewModel.open()`, `reload()` after a failed open, `asOccurrence()`, `EventEditRepository.calendars()`/`recurrenceId`, or that `SearchItemScreen("EVENT", id)` shows the editor and closes back.
    - Resolution: covered at 5de5a4915 by EventEditorViewModelOpenTest (12 tests), two new EventEditRepositoryTest cases, and two new SearchRouteInAppTest Compose cases (editor shown and closed back to results; load failure message, no browser). Assertions check request addressing (scope, version), messages, form content and navigation, as suggested. Remaining minor gap, not a finding: the nested route from a contact, mail or note links panel is covered only at the target-choice level, which shares the same `SearchItemScreen` / `EventEditorRoute` code exercised by the search case.

## P2 Medium

None.

## P3 Low

- [ ] **CR-2 | The event is fetched twice on every open**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/calendar/edit/EventEditorViewModel.kt:282`
    - Category: Quality
    - Problem: `open()` calls `repository.event(eventId)` to build the occurrence, then `load()` calls `repository.event(edited.eventId)` again for the same id (line 523), so each open costs two identical GETs plus the calendar list (and the master for an override). Unchanged at 5de5a4915.
    - Why it matters: Doubles latency and traffic on mobile networks and widens the window in which the two reads can disagree.
    - Suggested fix: Optional: pass the already loaded `EventDetails` into the form build for the non-generated case, or accept and document the extra request.

- [ ] **CR-3 | Recorded assumption said the app bar reads Calendar, which only holds for the search route**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/contacts/ContactsScreen.kt:207`
    - Category: Quality
    - Problem: The first assumption stated "the app bar title reads Calendar"; events opened inline from a contact, mail, note or another event keep that host's title.
    - Why it matters: Humans review assumptions; an inaccurate one may be confirmed on a wrong premise.
    - Suggested fix: Record a corrected assumption. Status at 5de5a4915: the task file now carries a correction assumption ("the app bar title reads Calendar only for events opened from search ..."), so no further action is needed; no code change was required.

## Review conclusion

No material issues found. CR-1 (P1) is resolved by the added tests; CR-2 and CR-3 are P3 and non-blocking (CR-3 already addressed by the corrected assumption).
