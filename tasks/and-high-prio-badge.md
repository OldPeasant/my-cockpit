---
title: Android high prio badge
status: done
owner: dell26/agent-1
deps: [gtd-high-prio, and-context-inline, and-high-prio-sort]
prio: 2
parent: and-high-prio
lease_until: 
---
## Goal
Part of `and-high-prio` (Android: high prio badge, toggle, sorting and hint), which was split.
Goal: A high-prio task shows its badge in every Android task view (SPEC.md §5.3 "High prio display"), matching the web.

## Acceptance criteria
- [x] A high-prio task shows an icon plus the text "High prio" / "Hohe Priorität" and its age ("High prio · 12 days"), not color only, in every task list (Inbox, Next, Today, Waiting, Scheduled, Tickler), project detail and task detail
  - verified (2026-12-16 15:57+0100 by dell26/agent-1): HighPrioBadgeScreensTest (Robolectric) renders Inbox row+processing card, Next, Today, Waiting, Scheduled, Tickler, Someday, project detail, task detail: badge 'High prio · 12 days' with icon on flagged task, absent on normal task -> pass (./gradlew testDebugUnitTest --tests ...)
- [x] Strings in English and German resources
  - verified (2026-12-16 15:57+0100 by dell26/agent-1): res/values{,-de}/strings_high_prio.xml; HighPrioBadgeTest @Config(qualifiers=de) asserts 'Hohe Priorität · 12 Tage'/'1 Tag'/'heute' + key parity test -> pass
- [x] Robolectric/Compose tests for the badge (shown/hidden, label, age); `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-16 15:57+0100 by dell26/agent-1): 34 new tests (HighPrioBadgeTest, HighPrioAgeTest, HighPrioBadgeScreensTest) -> pass; cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> 6169 tests 0 failures, lint pass; sh scripts/check.sh -> all checks passed

## Notes
- Work done on `and-high-prio` before the split is on `origin/wip/and-high-prio` (if it exists): merge it first if your part builds on it.
- ASSUMPTION (2026-12-16 15:43+0100 by dell26/agent-1): Badge sits under the task title (icon + 'High prio · N days', 'today' for day 0, error color); age = calendar days between highPrioSince in the device zone and today; web has no badge yet to copy, so this format defines it
- done by dell26/agent-1: `sh scripts/check.sh` passed in 78s on 9077b8cc3; criteria verified 3/3
