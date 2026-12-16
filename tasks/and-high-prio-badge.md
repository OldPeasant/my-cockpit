---
title: Android high prio badge
status: in_progress
owner: dell26/agent-1
deps: [gtd-high-prio, and-context-inline, and-high-prio-sort]
prio: 2
parent: and-high-prio
lease_until: 2026-12-16T15:01:18Z
---
## Goal
Part of `and-high-prio` (Android: high prio badge, toggle, sorting and hint), which was split.
Goal: A high-prio task shows its badge in every Android task view (SPEC.md §5.3 "High prio display"), matching the web.

## Acceptance criteria
- [ ] A high-prio task shows an icon plus the text "High prio" / "Hohe Priorität" and its age ("High prio · 12 days"), not color only, in every task list (Inbox, Next, Today, Waiting, Scheduled, Tickler), project detail and task detail
- [ ] Strings in English and German resources
- [ ] Robolectric/Compose tests for the badge (shown/hidden, label, age); `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass

## Notes
- Work done on `and-high-prio` before the split is on `origin/wip/and-high-prio` (if it exists): merge it first if your part builds on it.
- ASSUMPTION (2026-12-16 15:43+0100 by dell26/agent-1): Badge sits under the task title (icon + 'High prio · N days', 'today' for day 0, error color); age = calendar days between highPrioSince in the device zone and today; web has no badge yet to copy, so this format defines it
