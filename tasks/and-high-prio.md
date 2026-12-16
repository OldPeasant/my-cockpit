---
title: Android: high prio badge, toggle, sorting and hint
status: in_progress
owner: dell26/agent-1
deps: [gtd-high-prio, and-context-inline]
touches: [android/app/src/main/java/ch/sonensei/cockpit/gtd,android/app/src/main/java/ch/sonensei/cockpit/capture,android/app/src/main/res,android/app/src/test/java/ch/sonensei/cockpit/gtd,android/app/src/test/java/ch/sonensei/cockpit/capture]
prio: 2
lease_until: 2026-12-16T14:35:14Z
---
## Goal
High prio in the Android task views (SPEC.md §5.3 "High prio display", §5.2 "High prio", §4.5 `!!`), matching the web.

## Acceptance criteria
- [ ] Toggle in task detail / task create and in Inbox processing
- [ ] A high-prio task shows an icon plus the text "High prio" / "Hohe Priorität" and its age, not color only, in every
  task list, project detail and task detail
- [ ] Inbox, Next Actions, Today, Waiting For, Scheduled and Tickler list open high-prio tasks first (oldest
  `highPrioSince` first), then "New today", then the rest; filters still apply. Project detail keeps its manual order
- [ ] The more-than-3 hint (SPEC.md §5.2) as a non-blocking snackbar
- [ ] Room cache stores `highPrioSince` (schema version bump with migration or the cache's existing
  destructive-fallback policy); cached lists sort the same way offline
- [ ] `CaptureSyntax` preview recognises `!!`
- [ ] Unit/Robolectric tests for sorting, badge, toggle, hint, `!!`;
  `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
