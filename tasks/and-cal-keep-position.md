---
title: Android calendar: closing an entry keeps the scroll position (no jump to today)
status: in_progress
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/calendar,android/app/src/test/java/ch/sonensei/cockpit/calendar]
prio: 2
lease_until: 2026-11-30T17:11:41Z
---
## Goal
On Android, opening a calendar entry and closing it again (back, save, cancel, delete) brings the calendar back to
today instead of where the user was. The user then has to scroll far to open a neighbouring entry. Closing an entry
should return the calendar to exactly where it was.

Likely cause, to be confirmed: `CalendarWithEditor` (`calendar/edit/CalendarWithEditor.kt`) shows the event editor
(and a birthday's contact) *instead of* `CalendarRoute` with `if (...) { ...; return }`. So the calendar leaves the
composition, and its `remember`/`rememberSaveable` state is lost: the agenda's `LazyListState` and `positionedFrom`,
the day/week grid's `ScrollState` and `positionedFor`, and `PeriodPager`'s `base`/`PagerState`. When it comes back, it
is positioned again from scratch. Possible fixes: keep the calendar in the composition under the editor, or hold its
state in a `SaveableStateHolder` / `rememberSaveableStateHolder` (`SaveableStateProvider`). Also check that
`CalendarViewModel.refresh()` (run when the calendar is shown again) does not reset `anchor` or the agenda range.

## Acceptance criteria
- [ ] Agenda: scroll down to a later day (including days loaded by infinite scroll), open an entry, close it (back
  and save): the agenda shows the same entries at the same scroll position, not today
- [ ] Day, week and month view: go to another period (arrows or swipe), scroll the day/week grid to another hour, open
  an entry, close it: the same period and the same vertical position are shown
- [ ] The same holds for a new event made with long press or the add button and then saved or cancelled, and for a
  birthday entry that opens its contact and goes back
- [ ] Unchanged: opening the Calendar tab from the bottom bar or the start still opens at today (agenda at today,
  day/week/month at today's period); the Today button still goes to today; a saved change still shows after closing
  the editor (reload keeps working)
- [ ] Compose tests cover the open/close round trip for agenda and at least one grid view (they fail on the current
  code); `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass

## Notes
Requested 2026-11-30 by the owner (calendar usability on the phone).
- ASSUMPTION (2026-11-30 17:41+0100 by dell26/agent-1): The calendar views' saved state is kept in a SaveableStateHolder while the editor/contact replaces them (instead of keeping them composed underneath), so the existing resume-refresh still reloads after closing; PeriodPager's base and PagerState are now rememberSaveable so the grid page keys stay stable across the round trip.
