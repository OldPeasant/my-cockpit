# Test Report

Date: 2026-11-30

Task: and-cal-open-event-inapp (Android: events from search, linked items and contacts open in the app, not the browser)

Scope: task commits `git log 7c196c6a3143a2ba5016fc1e9ee1ce4d07edd38a..8715566f75e725d35a75ac93ff3d8c85c9925337` (base supplied by the parent worker), Android only (`android/app`). Production code is unchanged since 1dc43a41e; the later commits add tests and reports only. The first round was measured at 5de5a4915 (rewritten as 747959ec2). This report is updated for revision 8715566f7. The delta `git diff 747959ec2..8715566f7` changes only one test file, `notes/NoteEditorLinksRouteInAppTest.kt`, plus the review reports. No uncommitted test inputs.

## Delta review at 8715566f7 (NoteEditorLinksRouteInAppTest)

Why it changed: the full suite showed `a linked item without an Android screen keeps the note open` failing. The test used an EVENT link as its "item without an Android screen". This task adds EVENT to `SearchItemTypes.inApp` (`search/SearchModels.kt:83`), so an EVENT link is now `SearchTarget.InApp` and the note editor opens it. The test's premise was no longer true. The failure was an expected result of the requested behavior change, not a production defect.

The change: the fixture `toEvent` (EVENT, "/calendar/...") becomes `toBookmark` (BOOKMARK id 3, "Airline", "/bookmarks/..."). It is used in the panel-content test, the "keeps the note open" test and the two `returnsMany` link lists. No assertion was removed or weakened. The test count is unchanged.

Static check of correctness:
- BOOKMARK is not in `SearchItemTypes.inApp`, and `linkedItemTarget` (`core/links/LinkedItemsPanel.kt:114`) gives InApp unconditionally only for TASK. With the server null (`tokenStore.login(..., null)`), `searchTarget` returns `SearchTarget.Screen`. This matches the fixture's doc comment ("a Screen target").
- `NoteEditorScreen.kt:252` ignores `Screen` and `Web` targets, so the note stays open. The test checks exactly this: the VIEW is shown, the note body is visible, and `repo.get(packing.id)` is never called. If a server were known, BOOKMARK would become a Web target, which opens the browser from the panel itself. The note would still stay open, so the test also holds in that case.
- No other test file uses EVENT as a type without a screen. A grep for that phrase and for `LinkedItem(... "EVENT")` across `android/app/src/test` found no other place that needs the same change.
- Run by the parent worker: `android/gradlew -p android ktlintCheck testDebugUnitTest --tests '*NoteEditorLinksRouteInAppTest'` gave BUILD SUCCESSFUL. I did not run Gradle myself, as instructed, because the parent's full suite was running.

Is a test for "EVENT from the note links panel opens in-app" missing? No new test was added in this round. The note-to-event path is the composition of three steps, and each one is tested:
1. EVENT link maps to `SearchTarget.InApp`: LinkedItemsPanelTest (`linkedItemTarget` with and without a server).
2. The note editor shows any InApp target via `SearchItemScreen` and closes back to the note: NoteEditorLinksRouteInAppTest, with a NOTE link (open in place, back arrow, system back).
3. `SearchItemScreen` "EVENT" opens `EventEditorRoute`, and closing it returns to the opener: SearchRouteInAppTest (success and 404).

An end-to-end Compose test (a note links to an event, the event editor opens, closing it shows the note) would make the AC1/AC2 evidence for the linked-items place direct. It would need `@BindValue` fakes for `EventEditRepository` (and probably `EventExtrasRepository`), or a MockWebServer graph as in SearchRouteInAppTest. I did not add it because Gradle could not be run in this round to compile and check it. It stays listed as an optional gap below (same as round 1).

Requirements:
- tasks/and-cal-open-event-inapp.md acceptance criteria and its two recorded assumptions (editor shown on top of the opening screen via SearchItemScreen; a master opened by id has no occurrence, an override opens its occurrence)
- Parent worker instructions (test list 1 to 3)
- Existing test conventions (EventEditorViewModelEdgeCasesTest, EventEditRepositoryTest, SearchRouteInAppTest)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/EventEditorViewModelOpenTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/EventEditRepositoryTest.kt` (2 tests added)
- `android/app/src/test/java/ch/sonensei/cockpit/search/SearchRouteInAppTest.kt` (2 tests added; the fake server now also answers the searched event and the calendar list, switchable to 404)

Updated by the implementer before this report (run together with the above): SearchModelsTest, ContactsScreensTest, LinkedItemsPanelTest, SearchRouteInAppTest (bookmark cases).

Updated by the parent worker in 8715566f7 (reviewed in this round): `android/app/src/test/java/ch/sonensei/cockpit/notes/NoteEditorLinksRouteInAppTest.kt`. Its "item without an Android screen" fixture changed from EVENT to BOOKMARK. See "Delta review at 8715566f7".

## Tests added or updated

Count: 16 (12 in EventEditorViewModelOpenTest, 2 in EventEditRepositoryTest, 2 in SearchRouteInAppTest)

EventEditorViewModelOpenTest:
- `a single event opens with its form and its calendars, and is saved without a scope`
- `a series master opens the series - no scope prompt, a change and a delete are for all its occurrences` (renamed by the parent: the original name contained a colon, which Kotlin rejects in a JVM method name)
- `an override opens its occurrence of the series and asks for the scope, as in the calendar view`
- `an event that is gone shows the load failure in the editor` (404)
- `an event without access shows the load failure` (403)
- `offline, the event shows the offline message`
- `calendars that can't be loaded fail the open too` (offline and 500)
- `a reload after a failed open opens the event again`
- `after a create or an edit in the calendar view, a reload no longer opens the earlier event` (create, edit and close reset openedId)
- `an override stands for its occurrence of the series` (asOccurrence)
- `a single event and a series master stand for themselves, without an occurrence` (asOccurrence)
- `an event with a series but without a recurrence id is not treated as an override` (asOccurrence, plus all-day dates)

EventEditRepositoryTest:
- `an override is loaded with its series and the original start of its occurrence` (recurrenceId mapping)
- `the calendars are listed for an event opened by id, and their failures reported` (calendars(): GET path, mapping, 403, no connection)

SearchRouteInAppTest (Hilt + Robolectric, real graph against MockWebServer):
- `an event opens in the calendar's event editor and closing it returns to the results`
- `an event that can't be loaded shows the editor's message, not the browser, and closes back to the results`

These tests call `open`, `calendars()`, `recurrenceId` or `asOccurrence`, none of which exist at the base commit, or expect the editor where the base opened the browser. On the base commit they would not compile or would fail. The base was not executed to confirm this.

## Requirement coverage

Command F (run by the parent worker at 5de5a4915 after `./gradlew ktlintFormat`):
`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests ch.sonensei.cockpit.calendar.edit.EventEditorViewModelOpenTest --tests ch.sonensei.cockpit.calendar.edit.EventEditRepositoryTest --tests ch.sonensei.cockpit.search.SearchRouteInAppTest --tests ch.sonensei.cockpit.search.SearchModelsTest --tests ch.sonensei.cockpit.contacts.ContactsScreensTest --tests ch.sonensei.cockpit.core.links.LinkedItemsPanelTest`

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 event from search opens the event editor, never the browser | SearchRouteInAppTest: `an event opens in the calendar's event editor...`, `an event with a deep link does not open the browser`; SearchModelsTest | Command F | Pass |
| AC1 linked-items panel and contact events open in-app | LinkedItemsPanelTest, ContactsScreensTest (target choice) | Command F | Pass |
| AC2 closing the editor returns to the opening screen | SearchRouteInAppTest: both new event tests (close returns to results) | Command F | Pass (search path; panel and contact paths share SearchItemScreen but are not exercised end to end) |
| AC3 recurring event opens the series / the occurrence | EventEditorViewModelOpenTest master, override and asOccurrence tests; EventEditRepositoryTest override test | Command F | Pass |
| AC4 an event that cannot be loaded shows an in-app error | EventEditorViewModelOpenTest 404, 403, offline, calendars failure, reload; SearchRouteInAppTest can't-be-loaded test | Command F | Pass |
| AC5 other types unchanged, remaining Web cases unchanged | SearchRouteInAppTest bookmark/browser tests, SearchModelsTest | Command F | Pass |
| AC5 (note links panel) a type without an Android screen keeps the note open; EVENT no longer is such a type | NoteEditorLinksRouteInAppTest `a linked item without an Android screen keeps the note open` (BOOKMARK since 8715566f7) | `android/gradlew -p android ktlintCheck testDebugUnitTest --tests '*NoteEditorLinksRouteInAppTest'` (parent, at 8715566f7) | Pass |
| AC6 tests for target choice and open-by-id; ktlintCheck testDebugUnitTest lintDebug; check.sh | all of the above | Command F; `sh scripts/check.sh` | Focused part: Pass. Full suite, lintDebug and check.sh: Not run by me; the parent's check.sh run was still in progress when this report was written |

## Focused test execution

Command:

Command F above (run by the parent worker; the helper sandbox refuses Gradle).

Result:

Pass (BUILD SUCCESSFUL, all selected tests pass, ktlintCheck clean) at 5de5a4915. One fix was needed first: the colon in a test name (see above). It was a test-side error, not a production defect.

Round 2 (8715566f7): `android/gradlew -p android ktlintCheck testDebugUnitTest --tests '*NoteEditorLinksRouteInAppTest'` (parent worker) gave Pass (BUILD SUCCESSFUL). The test file had failed in the parent's full suite before 8715566f7, because its premise (EVENT has no Android screen) was invalidated by the task itself.

## Full test execution

Command:

`sh scripts/check.sh` (parent worker)

Result:

Not run by me. The parent's run was still in progress when this report was written; the parent records the result.

At 8715566f7 the parent is rerunning the full Android suite (`ktlintCheck testDebugUnitTest`). I did not run Gradle in parallel, as instructed. The parent records the result.

## .taskcheck

Result:

Not run by me (same as above: parent's `sh scripts/check.sh` was in progress).

## Bugs found

None. No production defect was found by the executed tests or by reading the code.

Observation for the reviewer (not a defect against a criterion): `open()` loads the event twice (once to decide single/master/override, then again in `load()`), so each open by id costs one extra GET. For an override, the master is also fetched. Functionally harmless.

## Coverage

Status: unavailable. `cd android && ./gradlew createDebugUnitTestCoverageReport` (docs/ARCHITECTURE.md "Coverage") was not run. The helper sandbox refuses every Gradle command. The parent worker's session (30 minutes) did not leave time for the full-suite coverage run. No fresh or partial coverage output exists, and no earlier numbers are substituted.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-cal-open-event-inapp; base 7c196c6a3143a2ba5016fc1e9ee1ce4d07edd38a; HEAD 5de5a4915; scope from `git diff --stat 7c196c6a3..HEAD` as supplied by the parent.
- Source/test snapshot identifier (including uncommitted inputs): commit 5de5a4915; test files committed (sha256 EventEditorViewModelOpenTest.kt ced03608...9d83, EventEditRepositoryTest.kt 6d20c579...a004, SearchRouteInAppTest.kt 3fb59285...1707).
- Exact included files: `android/app/src/main/java/ch/sonensei/cockpit/calendar/edit/EventEditRepository.kt`, `.../calendar/edit/EventEditorRoute.kt`, `.../calendar/edit/EventEditorViewModel.kt`, `.../contacts/ContactsScreen.kt`, `.../search/SearchItemScreen.kt`, `.../search/SearchModels.kt`. Nothing renamed or deleted; none excluded.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP; `./gradlew createDebugUnitTestCoverageReport` in `android/`; not executed.
- Run start/completion time and exit status: not run.
- Generated report paths and report hashes/run identifier: none.
- Evidence outputs are fresh and inputs stayed unchanged: not applicable, no run.
- Final run after latest test additions and production fixes: no coverage run; reason as above. At 8715566f7 only a test file changed (NoteEditorLinksRouteInAppTest.kt, sha256 a8d0f13d...2181), so the production scope is the same. Coverage is still not measured.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `calendar/edit/EventEditRepository.kt` | N/A (not measured) | N/A | N/A | N/A |
| `calendar/edit/EventEditorRoute.kt` | N/A (not measured) | N/A | N/A | N/A |
| `calendar/edit/EventEditorViewModel.kt` | N/A (not measured) | N/A | N/A | N/A |
| `contacts/ContactsScreen.kt` | N/A (not measured) | N/A | N/A | N/A |
| `search/SearchItemScreen.kt` | N/A (not measured) | N/A | N/A | N/A |
| `search/SearchModels.kt` | N/A (not measured) | N/A | N/A | N/A |

Significant gaps seen by reading the tests against the changed code:

| File and location | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `EventEditorRoute.kt` (whole file) | editor shown for the id, onClose when it closes | Covered only through SearchRouteInAppTest (open success and failure, close via the editor's close button). There is no isolated Compose test with an injected view model. Save and delete closing the route are not exercised through the route; they are covered at the view-model level only |
| `EventEditorRoute.kt` rememberSaveable `started` guard and keyed hiltViewModel | open is not repeated after recreation; an event opened from another event's links panel gets its own editor | Not tested: needs an activity-recreation or nested-open test; low risk |
| `ContactsScreen.kt` relatedTarget and the contact's Events row | contact event opens in the editor and returns to the contact | Target choice covered by ContactsScreensTest; the end-to-end path (contact, then editor, then back to contact) is not exercised |
| `core/links` via `SearchModels.kt` inApp set | linked-items panel event opens in the editor and returns to the item | Target choice covered by LinkedItemsPanelTest. Not exercised end to end: in round 2 no note, link, event editor and back test was added. Each step of that path is tested separately (see "Delta review at 8715566f7"). Optional follow-up |
| `EventEditorViewModel.kt` open() cancellation | a second open() while the first is loading | Not tested; `job?.cancel()` handles it; low risk |

## Unable to test

- Coverage measurement: see "Coverage" for the reason; follow-up is a `createDebugUnitTestCoverageReport` run when time allows.
- Full suite and check.sh: run by the parent; the result was pending when this report was written.
- Linked-items-panel and contact paths end to end: only target choice is tested. Both render through the same SearchItemScreen path that the new SearchRouteInAppTest tests cover. Optional follow-up.

## Summary

Tests added and focused validation passed; no production defects found. The focused tests (16 new plus the 4 updated classes) and ktlintCheck pass at 5de5a4915. At 8715566f7 the NoteEditorLinksRouteInAppTest change was reviewed statically. It is correct: BOOKMARK is a valid type without an Android screen, and no assertion was weakened. The parent's focused run of it passes. No test was added in this round. Task-scoped coverage was not measured, for the reason stated under "Coverage", so coverage is not verified. The remaining gaps are listed above and judged low risk. The full suite and check.sh results are recorded by the parent worker.
