# Code Review

Date: 2026-11-30

Task: and-cal-open-event-inapp - Android: events from search, linked items and contacts open in the app, not the browser

Scope: `git diff 7c196c6a3..1dc43a41e -- android` (task commits on HEAD; static review, Gradle not run because a test-writer was running it in parallel)

Requirements:
- tasks/and-cal-open-event-inapp.md (acceptance criteria and its two recorded assumptions)
- AGENTS.md project notes, docs/ARCHITECTURE.md conventions
- Existing code: CalendarWithEditor / EventEditorScreen / EventEditRepository, CockpitShell search routes, server CalendarEventController (scope defaults)

Git range:
- Branch: main
- HEAD: 1dc43a41effd3fa7a322094576f1f53c104d3fa6
- Base/start: 7c196c6a3143a2ba5016fc1e9ee1ce4d07edd38a
- Commits reviewed: 5 (cd5fdd729, eafd61a0f, a06af860f, merge 716aa8de8, 1dc43a41e)

Summary: 0 P0, 1 P1, 0 P2, 2 P3

Verified as correct (no finding):
- `SearchItemTypes.inApp` now contains EVENT; `searchTarget` (search results) and `linkedItemTarget` (all linked-items panels) therefore return `InApp("EVENT", id)`. Every `SearchTarget.InApp` consumer (SearchScreen via the shell `SearchRoutes.item`, TaskDetailScreen `openItem`, NoteEditorScreen, MailReadScreen, ContactDetailRoute, EventEditorContent, FilesScreen, ProjectsScreen) routes non-TASK types to `SearchItemScreen`, which now maps EVENT to `EventEditorRoute`. The shell title for an EVENT item route is Calendar (`OpenItemRequest("EVENT").destination`).
- No other type changed its target: the only change to `searchTarget` inputs is the added EVENT; PROJECT, JOURNAL_ENTRY, BOOKMARK, FILE, FOLDER still go to Web or Screen as before, and the tests that used EVENT for the browser paths were moved to PROJECT/BOOKMARK rather than deleted.
- `relatedTarget(type, id)` is `InApp` for all types; the now unused `server` lookup and imports were removed.
- `EventEditorViewModel.open(id)`: cancels the previous job, loads calendars and the event, on any failure keeps the editor open with LOAD_FAILED/LOAD_OFFLINE and a Retry (no browser, AC4). Save is impossible in that state (`form == null`), so a failed open can never turn into a create. `reload()` re-runs `open()` while no occurrence is known, otherwise behaves as before. `openedId` is cleared in `create`, `edit` and `reset`.
- The `load()` call from inside the `open()` coroutine cancels `job` (the running open coroutine) and replaces it; there is no suspension point afterwards, so the new load job runs as intended.
- `asOccurrence()`: an override (seriesId and recurrenceId set) becomes a non-generated in-series occurrence, so `load()` fetches it plus its master and save/delete ask for a scope, as a tap in the calendar does; a master or single event becomes a plain occurrence, sent without scope, which the server treats as ALL for a master (CalendarEventController doc: "For a series master `scope` defaults to ALL"). This matches the recorded assumption.
- `EventEditorRoute`: keyed `hiltViewModel` keeps nested editors (an event opened from another event's links panel) apart from each other and from the Calendar screen's unkeyed editor; `rememberSaveable(id)` `started` prevents a reopen on configuration change; `onClose` fires once the editor resets (back via EventEditorContent's BackHandler, close, save, delete).

## P0 Critical

None.

## P1 High

- [ ] **CR-1 | No tests for the open-by-id path (open, asOccurrence, reload after failed open, EventEditorRoute, SearchItemScreen EVENT)**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/calendar/edit/EventEditorViewModel.kt:273`
    - Category: Tests
    - Problem: The reviewed commits change only target-choice tests (SearchModelsTest, LinkedItemsPanelTest, ContactsScreensTest, SearchRouteInAppTest). Nothing exercises `EventEditorViewModel.open()` (single event, series master, override, calendars or event load failure, offline), `reload()` retrying a failed open, `EventDetails.asOccurrence()`, `EventEditRepository.calendars()`/`recurrenceId` mapping, or that `SearchItemScreen("EVENT", id)` / `EventEditorRoute` shows the editor and calls `onClose` when it closes. The new SearchRouteInAppTest case only asserts that no browser starts, not that the editor appears.
    - Why it matters: AC6 explicitly requires tests for "the open-by-id path"; AC3 (override vs master scope behaviour) and AC4 (in-app error, retry) are unverified without them.
    - Suggested fix: Add EventEditorViewModel tests with a fake repository for the five open cases and reload-after-failure (assert `series`, form, message and the request addressing of a later save/delete), a unit test of `asOccurrence`, and a Compose test that `SearchItemScreen("EVENT", id)` (or EventEditorRoute with a fake view model) shows `EventEditorTags.EDITOR` and invokes `onClose` after close. The parallel test-writer run may already cover this; re-check its additions.

## P2 Medium

None.

## P3 Low

- [ ] **CR-2 | The event is fetched twice on every open**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/calendar/edit/EventEditorViewModel.kt:282`
    - Category: Quality
    - Problem: `open()` calls `repository.event(eventId)` to build the occurrence, then `load()` calls `repository.event(edited.eventId)` again for the same id (line 523), so each open costs two identical GETs plus the calendar list (and the master for an override).
    - Why it matters: Doubles latency and traffic on mobile networks and widens the window in which the two reads can disagree.
    - Suggested fix: Optional: pass the already loaded `EventDetails` into the form build for the non-generated case, or accept and document the extra request.

- [ ] **CR-3 | Recorded assumption says the app bar reads Calendar, which only holds for the search route**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/contacts/ContactsScreen.kt:207`
    - Category: Quality
    - Problem: The first assumption in the task file states "the app bar title reads Calendar". That is true for the shell `SearchRoutes.ITEM` route (search results, task linked items), but events opened inline from a contact, a mail, a note, or another event's links panel render inside that host's destination, so the title stays Contacts / Mail / Notes / Calendar respectively.
    - Why it matters: Humans review assumptions; an inaccurate one may be confirmed on a wrong premise.
    - Suggested fix: The parent worker can record a corrected assumption line (the title is that of the screen the event was opened from, except for the search route). No code change needed.

## Review conclusion

Material issues found; fix before completing the task. (CR-1: tests for the open-by-id path required by AC6; the production code itself showed no correctness defects in this static review.)
