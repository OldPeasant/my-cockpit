---
title: Android high prio toggle and more-than-3 hint
status: in_progress
owner: dell26/agent-1
deps: [gtd-high-prio, and-context-inline, and-high-prio-sort]
prio: 2
parent: and-high-prio
lease_until: 2026-12-16T19:30:04Z
---
## Goal
Part of `and-high-prio` (Android: high prio badge, toggle, sorting and hint), which was split.
Goal: The user can set and clear high prio on Android (SPEC.md §5.2, §5.3), matching the web.

## Acceptance criteria
- [ ] Toggle in task detail / task create and in Inbox processing; it sends `highPrio` to the server (If-Match as usual)
- [ ] When setting the flag makes more than 3 open high-prio tasks, a non-blocking snackbar hint ("You now have 4 high-prio tasks. Are they all really above everything else?", German too)
- [ ] Unit/Robolectric tests for toggle and hint; `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass

## Notes
- Work done on `and-high-prio` before the split is on `origin/wip/and-high-prio` (if it exists): merge it first if your part builds on it.
- ASSUMPTION (2026-12-16 20:12+0100 by dell26/agent-1): Android counts open high-prio tasks for the >3 hint via GET /api/v1/dashboard/summary?sections=highPrio&limit=1 (total); a failed count shows no hint. The create form shows the hint snackbar before it closes (Back closes at once).
