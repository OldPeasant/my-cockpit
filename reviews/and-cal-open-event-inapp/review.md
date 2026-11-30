# Code Review

Date: 2026-11-30

Task: and-cal-open-event-inapp - Android: events from search, linked items and contacts open in the app, not the browser

Scope: final revision 8715566f7. Production code reviewed earlier at `git diff 7c196c6a3..1dc43a41e -- android`; the test commits up to 5de5a4915 (rewritten to 747959ec2 with the same patch) were reviewed in the previous round. This round is a delta review of `git diff 747959ec2..8715566f7`: the only code change is the test file `android/app/src/test/java/ch/sonensei/cockpit/notes/NoteEditorLinksRouteInAppTest.kt`; the other changed files are the reports under `reviews/and-cal-open-event-inapp/`. Static review; Gradle not run by the reviewer. The parent worker reports `cd android && ./gradlew ktlintCheck testDebugUnitTest --tests NoteEditorLinksRouteInAppTest -> BUILD SUCCESSFUL` and runs the full suite separately.

Requirements:
- tasks/and-cal-open-event-inapp.md (acceptance criteria and its recorded assumptions, including the corrected title assumption)
- AGENTS.md project notes, docs/ARCHITECTURE.md conventions
- Existing code: CalendarWithEditor / EventEditorScreen / EventEditRepository, CockpitShell search routes, SearchItemScreen, NoteEditorScreen links panel, server CalendarEventController (scope defaults)

Git range:
- Branch: main
- HEAD: 8715566f7
- Base/start: 7c196c6a3143a2ba5016fc1e9ee1ce4d07edd38a
- Commits reviewed: production commits up to 1dc43a41e (cd5fdd729, eafd61a0f, a06af860f, merge 716aa8de8, 1dc43a41e), the test and report commits up to 747959ec2 (previous rounds), and in this round ebadd919d (reports only) and 8715566f7 (test only). `git diff --stat 747959ec2..8715566f7` shows no file under `android/app/src/main`: no production code changed since the previous review.

Summary: 0 P0, 0 P1, 0 P2, 2 P3

Verified as correct (no finding), production code:
- `SearchItemTypes.inApp` now contains EVENT; `searchTarget` (search results) and `linkedItemTarget` (all linked-items panels) therefore return `InApp("EVENT", id)`. Every `SearchTarget.InApp` consumer routes non-TASK types to `SearchItemScreen`, which now maps EVENT to `EventEditorRoute`. The shell title for an EVENT item route is Calendar.
- No other type changed its target; tests that used EVENT for the browser paths were moved to PROJECT/BOOKMARK rather than deleted.
- `relatedTarget(type, id)` is `InApp` for all types; the unused `server` lookup was removed.
- `EventEditorViewModel.open(id)`: cancels the previous job, loads calendars and the event, on failure keeps the editor open with LOAD_FAILED/LOAD_OFFLINE and Retry (AC4); save is impossible without a form. `reload()` re-runs `open()` while no occurrence is known. `openedId` is cleared in `create`, `edit` and `reset`.
- `asOccurrence()`: an override becomes an in-series occurrence (scope prompt, master fetched); a master or single event is sent without scope, which the server treats as ALL for a master. Matches the recorded assumption.
- `EventEditorRoute`: keyed `hiltViewModel`, `rememberSaveable(id)` start guard, `onClose` once the editor resets.

Verified as correct (no finding), note links panel opening events in-app (behaviour change without code change in `notes/`):
- `notes/NoteEditorScreen.kt:242-254`: the links panel's `open` handles `SearchTarget.InApp` by saving pending changes (`viewModel.saveNow()`) and setting `opened = "TYPE:id"`; lines 164-171 then show `SearchItemScreen(type, id, onClose = { opened = null })` in place of the note with a `BackHandler` that also returns to the note. Since EVENT is now in `SearchItemTypes.inApp`, a linked event in a note opens `EventEditorRoute` there, and close/back/save return to the note.
- This is exactly what the task asks for: the Goal names the "Linked items" panels of task, note, mail and event as one of the three places; AC1 requires the event editor instead of the browser there, and AC2 prefers returning to "the item with the linked-items panel", which this path does. Before the task an EVENT link in a note was a Web/Screen target that the note editor ignored (`is SearchTarget.Screen, is SearchTarget.Web -> Unit`), so the change also removes a dead tap. It is consistent with the recorded assumptions (editor shown over the opening screen; title of the host kept, per the correction assumption). Unsaved note changes are flushed before leaving, as for other in-app link types.
- No production file under `notes/` changed, so the task's `touches` are respected; the behaviour follows from the shared `SearchItemTypes.inApp` set, as the task's Goal describes for `linkedItemTarget`.

Verified as correct (no finding), delta test change:
- `NoteEditorLinksRouteInAppTest` replaces the EVENT link with a BOOKMARK link (`toBookmark`) as the "item that does not open in place" fixture, in all five uses (setUp, panel listing, keep-note-open click, the two `returnsMany` reload tests). BOOKMARK is not in `SearchItemTypes.inApp` (`search/SearchModels.kt:83`), so `linkedItemTarget` yields `SearchTarget.Screen` (no server in the test) or `SearchTarget.Web`, both of which the note editor ignores; the test `a linked item without an Android screen keeps the note open` therefore still exercises the non-in-app branch it was written for. With EVENT the click would now open the event editor and the note view would disappear, which explains the reported full-suite failure; the fix is the correct one (adjust the fixture, not weaken the assertions). No assertion was removed or loosened.
- No other test still uses EVENT as a non-in-app linked item: `grep` for EVENT `LinkedItem`/`SearchHit` fixtures in `android/app/src/test` finds only `LinkedItemsPanelTest.kt:291` (asserts the new InApp target) and search-group fixtures in `LinkedItemsViewModelTest.kt` (search results, not target choice).
- Remaining minor gap, not a finding: no Compose test taps an EVENT link inside the note editor and checks the event editor appears and closes back to the note. The note path uses the same `SearchItemScreen` / `EventEditorRoute` code exercised end to end by `SearchRouteInAppTest`, and target choice is covered by `LinkedItemsPanelTest`; the AC6 wording ("target choice for EVENT in all three places and the open-by-id path") is met.
- Naming nit, not a finding: the fixture comment and test name say "without an Android screen", while BOOKMARK has an Android list screen (`bookmarks/`) and the target is `SearchTarget.Screen(Bookmarks)`. What is tested is "an item that does not open in place of the note"; the wording was equally loose with EVENT before, so no change is required by this task.

Verified as correct (no finding), earlier delta tests (unchanged in this round):
- EventEditorViewModelOpenTest covers single event, series master, override, 404 / 403 / offline event load, offline and 500 calendar load, reload after a failed open, and that `create`, `edit` and `close` clear the remembered id; `asOccurrence` is unit-tested. EventEditRepositoryTest covers `seriesId`/`recurrenceId` mapping and `calendars()`. SearchRouteInAppTest drives the real shell: EVENT hit opens the editor, close returns to the results, 404 shows the in-app message without a browser.

## P0 Critical

None.

## P1 High

None.

- [x] **CR-1 | No tests for the open-by-id path (resolved)**
    - File: `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/EventEditorViewModelOpenTest.kt:1`
    - Category: Tests
    - Problem (first review, 1dc43a41e): nothing exercised `EventEditorViewModel.open()`, `reload()` after a failed open, `asOccurrence()`, `EventEditRepository.calendars()`/`recurrenceId`, or that `SearchItemScreen("EVENT", id)` shows the editor and closes back.
    - Resolution: covered since 5de5a4915 (now 747959ec2, unchanged at 8715566f7) by EventEditorViewModelOpenTest (12 tests), two new EventEditRepositoryTest cases, and two new SearchRouteInAppTest Compose cases. Status unchanged in this round.

## P2 Medium

None.

## P3 Low

- [ ] **CR-2 | The event is fetched twice on every open**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/calendar/edit/EventEditorViewModel.kt:282`
    - Category: Quality
    - Problem: `open()` calls `repository.event(eventId)` to build the occurrence, then `load()` calls `repository.event(edited.eventId)` again for the same id (line 523), so each open costs two identical GETs plus the calendar list (and the master for an override). Unchanged at 8715566f7.
    - Why it matters: Doubles latency and traffic on mobile networks and widens the window in which the two reads can disagree.
    - Suggested fix: Optional: pass the already loaded `EventDetails` into the form build for the non-generated case, or accept and document the extra request.

- [x] **CR-3 | Recorded assumption said the app bar reads Calendar, which only holds for the search route (addressed)**
    - File: `android/app/src/main/java/ch/sonensei/cockpit/contacts/ContactsScreen.kt:207`
    - Category: Quality
    - Problem: The first assumption stated "the app bar title reads Calendar"; events opened inline from a contact, mail, note or another event keep that host's title.
    - Why it matters: Humans review assumptions; an inaccurate one may be confirmed on a wrong premise.
    - Suggested fix: Record a corrected assumption. Status: the task file carries the correction assumption ("the app bar title reads Calendar only for events opened from search ..."), which also covers the note links panel path reviewed above; no code change required.

## Review conclusion

No material issues found. The delta (8715566f7) is a correct, test-only fixture adjustment that keeps the non-in-app branch of the note links panel under test, and the note panel now opening events in-app is the behaviour the task's Goal and AC1/AC2 require. CR-1 (P1) remains resolved; CR-2 is P3 and non-blocking; CR-3 is addressed by the corrected assumption.
