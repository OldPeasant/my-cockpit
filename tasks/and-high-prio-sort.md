---
title: Android high prio data, cache and list order
status: done
owner: dell26/agent-1
deps: [gtd-high-prio, and-context-inline]
prio: 2
parent: and-high-prio
lease_until: 
---
## Goal
Part of `and-high-prio` (Android: high prio badge, toggle, sorting and hint), which was split.
Goal: Android GTD model and Room cache carry `highPrioSince`; every task list view sorts open high-prio tasks first (SPEC.md §5.3). Implementation is already committed on wip/and-high-prio (commit "android: highPrioSince in GTD model/cache (v4), high-prio-first sorting"): `GtdTask.highPrioSince`/`highPrio`, `CachedTaskEntity.highPrioSince` (DB version 4, destructive fallback), mappers, `gtd/data/HighPrio.kt` (`highPrioFirst`, `HIGH_PRIO_HINT_THRESHOLD`), applied in Next (`newTodayFirst`), Today sections, Inbox queue, Waiting/Scheduled/Tickler orders. Remaining: tests and the quality gate.

## Acceptance criteria
- [x] Inbox, Next Actions, Today, Waiting For, Scheduled and Tickler list open high-prio tasks first (oldest `highPrioSince` first), then "New today", then the rest; filters still apply. Project detail keeps its manual order
  - verified (2026-12-16 15:31+0100 by dell26/agent-1): HighPrioListViewModelsTest, NextViewModelHighPrioTest (incl. context filter), TodayViewModelHighPrioTest, InboxViewModelHighPrioTest, HighPrioTest via ./gradlew testDebugUnitTest -> pass; project detail order path (TaskLists.kt position sort) untouched, checked by code review
- [x] Room cache stores `highPrioSince` (schema version bump with migration or the cache's existing destructive-fallback policy); cached lists sort the same way offline
  - verified (2026-12-16 15:31+0100 by dell26/agent-1): GtdCacheDatabase version 4 + exported schema 4.json, destructive fallback; HighPrioCacheTest (in-memory Room + MockWebServer round trip, offline rows sort same) via ./gradlew testDebugUnitTest -> pass
- [x] Unit/Robolectric tests for sorting, mapping and cache round trip; `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-16 15:31+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> pass; sh scripts/check.sh -> all checks passed

## Notes
- Work done on `and-high-prio` before the split is on `origin/wip/and-high-prio` (if it exists): merge it first if your part builds on it.
- ASSUMPTION (2026-12-16 15:20+0100 by dell26/agent-1): Today: high-prio tasks sort first within each section (Overdue, Due, Scheduled) rather than being pulled above all sections; keeps the section structure, SPEC §5.3 says lists sort high-prio first
- done by dell26/agent-1: `sh scripts/check.sh` passed in 80s on aa65eb0c8; criteria verified 3/3
