# Test Report

Date: 2026-11-30

Task: and-cal-open-event-inapp (Android: events from search, linked items and contacts open in the app, not the browser)

Scope: task commits `git log 7c196c6a3143a2ba5016fc1e9ee1ce4d07edd38a..1dc43a41e` (base supplied by the parent worker; HEAD 1dc43a41e on main), Android only (`android/app`). Uncommitted inputs: the three test files listed below (hashes in "Coverage").

Requirements:
- tasks/and-cal-open-event-inapp.md acceptance criteria and its two recorded assumptions (editor shown on top of the opening screen via SearchItemScreen; a master opened by id has no occurrence, an override opens its occurrence)
- Parent worker instructions (test list 1 to 3)
- Existing test conventions (EventEditorViewModelEdgeCasesTest, EventEditRepositoryTest, SearchRouteInAppTest)

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/EventEditorViewModelOpenTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/calendar/edit/EventEditRepositoryTest.kt` (2 tests added)
- `android/app/src/test/java/ch/sonensei/cockpit/search/SearchRouteInAppTest.kt` (2 tests added; the fake server now also answers the searched event and the calendar list, switchable to 404)

## Tests added or updated

Count: 16 (12 in EventEditorViewModelOpenTest, 2 in EventEditRepositoryTest, 2 in SearchRouteInAppTest)

EventEditorViewModelOpenTest:
- `a single event opens with its form and its calendars, and is saved without a scope`
- `a series master opens the series: no scope prompt, a change and a delete are for all its occurrences`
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
- `an event opens in the calendar's event editor and closing it returns to the results` (SearchItemScreen EVENT -> EventEditorRoute, editor shows the event's title, no browser, editor close -> onClose -> search results)
- `an event that can't be loaded shows the editor's message, not the browser, and closes back to the results`

All of these reference `open`, `calendars()`, `recurrenceId` or `asOccurrence`, which do not exist at the base commit, or expect the editor where the base opened the browser, so they fail (or do not compile) on the base.

## Requirement coverage

None of the tests below could be run by me: every Gradle invocation (`./gradlew ktlintFormat`, also with `-p`) was refused by the sandbox permission system in this helper session. The parent worker must run them.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 event from search opens the event editor, never the browser | SearchRouteInAppTest: `an event opens in the calendar's event editor...`, `an event with a deep link does not open the browser`; SearchModelsTest (updated by implementer) | `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.search.*'` | Not run: Gradle denied for the helper |
| AC1 linked-items panel and contact events in-app | LinkedItemsPanelTest, ContactsScreensTest (updated by implementer) | same, with `--tests 'ch.sonensei.cockpit.core.links.LinkedItemsPanelTest' --tests 'ch.sonensei.cockpit.contacts.ContactsScreensTest'` | Not run: Gradle denied for the helper |
| AC2 closing the editor returns to the opening screen | SearchRouteInAppTest: both new event tests (close -> results) | as above | Not run: Gradle denied for the helper |
| AC3 recurring event opens the series / the occurrence | EventEditorViewModelOpenTest: master, override, asOccurrence tests; EventEditRepositoryTest override test | `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.calendar.edit.EventEditorViewModelOpenTest' --tests 'ch.sonensei.cockpit.calendar.edit.EventEditRepositoryTest'` | Not run: Gradle denied for the helper |
| AC4 an event that cannot be loaded shows an in-app error | EventEditorViewModelOpenTest: 404, 403, offline, calendars failure, reload; SearchRouteInAppTest: can't-be-loaded test | as above | Not run: Gradle denied for the helper |
| AC5 other types unchanged, remaining Web cases unchanged | SearchRouteInAppTest bookmark/browser tests, SearchModelsTest (implementer) | as above | Not run: Gradle denied for the helper |
| AC6 tests for target choice and open-by-id; ktlintCheck testDebugUnitTest lintDebug; check.sh | all of the above | `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`; `sh scripts/check.sh` | Not run: Gradle denied for the helper |

## Focused test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.calendar.edit.EventEditorViewModelOpenTest' --tests 'ch.sonensei.cockpit.calendar.edit.EventEditRepositoryTest' --tests 'ch.sonensei.cockpit.search.SearchRouteInAppTest' --tests 'ch.sonensei.cockpit.search.SearchModelsTest' --tests 'ch.sonensei.cockpit.contacts.ContactsScreensTest' --tests 'ch.sonensei.cockpit.core.links.LinkedItemsPanelTest'`

Result:

Not run: the sandbox refused every Gradle command from this helper. The new code was checked by reading only (signatures of `open`, `calendars`, `delete`, `create`, `EventDetails`, `Occurrence`, `inSeries`, `EventEditorTags`, the JSON shapes used by EventEditRepositoryTest and EventExtrasRepositoryTest). Run `./gradlew ktlintFormat` first; formatting was not applied by a tool.

## Full test execution

Command:

`cd android && ./gradlew testDebugUnitTest`

Result:

Not run (Gradle denied for the helper).

## .taskcheck

Result:

Not run (needs Gradle, denied for the helper).

## Bugs found

None found by reading. No production defect could be confirmed by execution because no test could be run.

Observation for the reviewer (not a defect against a criterion): `open()` loads the event twice (once to decide single/master/override, then again in `load()`), so each open by id costs one extra GET; for an override also the master is fetched. Harmless functionally.

## Coverage

Status: unavailable. The coverage command `cd android && ./gradlew createDebugUnitTestCoverageReport` (docs/ARCHITECTURE.md "Coverage") could not be run: Gradle is refused for this helper session. No fresh or partial output exists; no earlier numbers are substituted.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-cal-open-event-inapp; base 7c196c6a3143a2ba5016fc1e9ee1ce4d07edd38a; HEAD 1dc43a41e; scope from `git diff --stat 7c196c6a3..HEAD` as supplied by the parent.
- Source/test snapshot identifier (including uncommitted inputs): HEAD 1dc43a41e plus sha256 EventEditorViewModelOpenTest.kt e50ffd20...c40d, EventEditRepositoryTest.kt 6d20c579...a004, SearchRouteInAppTest.kt 3fb59285...1707 (pre-ktlintFormat).
- Exact included files: `android/app/src/main/java/ch/sonensei/cockpit/calendar/edit/EventEditRepository.kt`, `.../calendar/edit/EventEditorRoute.kt`, `.../calendar/edit/EventEditorViewModel.kt`, `.../contacts/ContactsScreen.kt`, `.../search/SearchItemScreen.kt`, `.../search/SearchModels.kt`. Nothing renamed or deleted; none excluded.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP; `./gradlew createDebugUnitTestCoverageReport` in `android/`; not executed.
- Run start/completion time and exit status: not run.
- Generated report paths and report hashes/run identifier: none.
- Evidence outputs are fresh and inputs stayed unchanged: not applicable, no run.
- Final run after latest test additions and production fixes: no, Gradle unavailable to the helper.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `calendar/edit/EventEditRepository.kt` | N/A (not measured) | N/A | N/A | N/A |
| `calendar/edit/EventEditorRoute.kt` | N/A (not measured) | N/A | N/A | N/A |
| `calendar/edit/EventEditorViewModel.kt` | N/A (not measured) | N/A | N/A | N/A |
| `contacts/ContactsScreen.kt` | N/A (not measured) | N/A | N/A | N/A |
| `search/SearchItemScreen.kt` | N/A (not measured) | N/A | N/A | N/A |
| `search/SearchModels.kt` | N/A (not measured) | N/A | N/A | N/A |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `EventEditorRoute.kt` keyed hiltViewModel and rememberSaveable `started` guard across recreation | open is not repeated after a configuration change | Not tested: needs an activity recreation test; low risk. Route itself exercised by the SearchRouteInAppTest event tests |
| all six files | numeric coverage | Follow-up: parent runs `cd android && ./gradlew createDebugUnitTestCoverageReport` and reads `android/app/build/reports/coverage/test/debug/report.xml` for these files |

## Unable to test

- Running any test, ktlint, lint, coverage or `.taskcheck`: Gradle refused for the helper; the parent worker must run the focused command above, `./gradlew ktlintFormat` first, then the full suite and coverage. Follow-up needed.
- Opening from a linked-items panel and from a contact's events at the Compose/Hilt level: only the target choice is unit-tested (implementer's LinkedItemsPanelTest and ContactsScreensTest); both render through the same SearchItemScreen path that the new SearchRouteInAppTest tests cover. No follow-up required unless the reviewer wants an end-to-end check.

## Summary

Meaningful task behavior remains untested and requires follow-up: 16 tests were added, but none (nor the 4 implementer-updated test classes) could be executed or measured in this helper session because Gradle is refused by the sandbox. No production defects were found by reading the code.
