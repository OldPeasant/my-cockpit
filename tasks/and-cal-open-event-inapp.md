---
title: Android: events from search, linked items and contacts open in the app, not the browser
status: done
owner: dell26/agent-1
deps: [and-cal-keep-position]
touches: [android/app/src/main/java/ch/sonensei/cockpit/calendar,android/app/src/main/java/ch/sonensei/cockpit/search,android/app/src/main/java/ch/sonensei/cockpit/core/links,android/app/src/main/java/ch/sonensei/cockpit/contacts,android/app/src/main/java/ch/sonensei/cockpit/ui,android/app/src/test/java/ch/sonensei/cockpit]
prio: 2
lease_until: 
releases: 1
extended: 
---
## Goal
On Android, tapping an event outside the calendar view opens the web app in the phone's browser (which asks for a
login) instead of the app's own event editor. This happens in three places, all by design from before Android had an
event editor:
- global search results: `search/SearchModels.kt` `SearchItemTypes.inApp` lacks `EVENT`, so `searchTarget` returns
  the web deep link
- "Linked items" panels (task, note, mail, event): `core/links/LinkedItemsPanel.kt` `linkedItemTarget` -> `searchTarget`
- a contact's "Events" list: `contacts/ContactsScreen.kt` `relatedTarget` ("events in the web app's calendar")

Events should open in the app, like tasks, notes, mails and contacts do.

## Acceptance criteria
- [x] Tapping an event in each of the three places opens the Calendar tab with that event's editor (the same editor a
  tap in the calendar view opens, with its fields, links, invitation response and delete), never the browser
  - verified (2026-11-30 18:22+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest --tests SearchRouteInAppTest,SearchModelsTest,LinkedItemsPanelTest,ContactsScreensTest -> pass: EVENT is SearchTarget.InApp in search, linked-items panel and contact events; SearchRouteInAppTest taps an EVENT hit and the event editor (EventEditorRoute, same EventEditorContent as the calendar view) shows the event title, no browser intent. Shown over the opening screen (assumption recorded) instead of switching tab
- [x] Closing the editor (back, save, cancel) returns to the screen the event was opened from (search, the item with
  the linked-items panel, the contact) where that is possible with the app's navigation; otherwise the calendar shows
  the event's day. Record the choice with `tasks.py assume` if it is the latter
  - verified (2026-11-30 18:22+0100 by dell26/agent-1): SearchRouteInAppTest (closing the event editor returns to the search results) -> pass; linked panels/contacts use SearchItemScreen onClose={opened=null} which returns to the opening item; assumption recorded
- [x] A recurring event opens the series (or the tapped occurrence where one is known), consistent with how the
  calendar view opens it
  - verified (2026-11-30 18:22+0100 by dell26/agent-1): EventEditorViewModelOpenTest (series master opens series without scope prompt, override opens its occurrence with scope prompt, asOccurrence tests) -> pass
- [x] An event that cannot be loaded (deleted, no access, offline without cache) shows an in-app error message; the
  browser is not opened
  - verified (2026-11-30 18:22+0100 by dell26/agent-1): EventEditorViewModelOpenTest (404/403/offline event load and calendars() failure show editor message, reload retries) + SearchRouteInAppTest 404 case shows in-app error, no browser -> pass
- [x] No other item type changes where it opens; the remaining `SearchTarget.Web` cases are unchanged
  - verified (2026-11-30 18:22+0100 by dell26/agent-1): SearchModelsTest/SearchRouteInAppTest/LinkedItemsPanelTest: PROJECT, BOOKMARK etc. still SearchTarget.Web -> pass; diff only adds EVENT to inApp and contact related targets
- [x] Unit/Compose tests cover the target choice for EVENT in all three places and the open-by-id path (they fail on
  the current code); `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-11-30 18:37+0100 by dell26/agent-1): Tests: EventEditorViewModelOpenTest (open by id), EventEditRepositoryTest, SearchRouteInAppTest (search), LinkedItemsPanelTest (links panels), ContactsScreensTest (contacts), SearchModelsTest; they call APIs absent at base 7c196c6a3 or expect the editor where the base opened the browser. android/gradlew -p android ktlintCheck testDebugUnitTest lintDebug at 8715566f7 -> BUILD SUCCESSFUL (an earlier run caught NoteEditorLinksRouteInAppTest still using EVENT as an item without a screen, fixed in 8715566f7); sh scripts/check.sh -> all checks passed

## Notes
Requested 2026-11-30 by the owner: a tap on an event once opened the browser and required a login. Depends on
and-cal-keep-position because both change how `calendar/edit/CalendarWithEditor.kt` shows the editor.
- ASSUMPTION (2026-11-30 18:16+0100 by dell26/agent-1): An event opened from search, a linked-items panel or a contact shows the calendar's event editor (EventEditorRoute via SearchItemScreen) on top of the screen it was opened from, not by switching to the Calendar tab: closing it then returns to that screen (AC2's preferred option); the app bar title reads Calendar.
- ASSUMPTION (2026-11-30 18:16+0100 by dell26/agent-1): An event opened by id has no tapped occurrence: a series master opens the series as a single event (no scope prompt; the server applies a change/delete without occurrence to ALL), an override opens its own occurrence (scope prompt, as in the calendar view), a single event as such.
- release by dell26/agent-1: Implemented (commits on wip): EventEditRepository.calendars() + EventDetails.recurrenceId; EventEditorViewModel.open(eventId) (+asOccurrence, reload retries a failed open); new calendar/edit/EventEditorRoute.kt (keyed hiltViewModel, onClose when editor closes); SearchItemScreen EVENT -> EventEditorRoute; EVENT added to SearchItemTypes.inApp (search + LinkedItemsPanel follow); ContactsScreen relatedTarget(type,id) always InApp. compileDebugKotlin + ktlintFormat pass. Updated SearchModelsTest, ContactsScreensTest, LinkedItemsPanelTest, SearchRouteInAppTest (browser cases now use a BOOKMARK hit). Left: run android unit tests (not yet run), add VM tests for open() (single/master/override/load failure/reload) and a Compose test that EVENT opens the editor, then test-writer + code-reviewer, verify ACs, check.sh, done. Two assumptions recorded.
- ASSUMPTION (2026-11-30 18:19+0100 by dell26/agent-1): Correction to the editor-on-top assumption: the app bar title reads Calendar only for events opened from search; an event opened from a links panel (contact, mail, note, another event) keeps that screen's title, as other in-app linked items do.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 76s on 1cab5babc; criteria verified 6/6
