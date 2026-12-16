---
title: Android capture preview recognises `!!`
status: done
owner: dell26/agent-1
deps: [gtd-high-prio, and-context-inline]
prio: 2
parent: and-high-prio
lease_until: 
---
## Goal
Part of `and-high-prio` (Android: high prio badge, toggle, sorting and hint), which was split.
Goal: `CaptureSyntax` (android capture/share) recognises the standalone `!!` token as high prio (SPEC.md §4.5), like the server and web.

## Acceptance criteria
- [x] Preview shows high prio for a standalone `!!` token; `!!` inside a word is not a token; the token is removed from the title preview like other tokens
  - verified (2026-12-16 19:59+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest --tests '*capture.share*' -> 223 passed, 0 failed; CaptureSyntaxTest (43: standalone !! at start/middle/end/tab/alone sets highPrio and is removed from title; Wow!!, Call!!, a!!b, !!!, !!now, !!. stay text) and CaptureHighPrioSheetTest (4, Robolectric Compose: High prio chip shown for 'Call the plumber !!', absent for 'Call the plumber!!')
- [x] Unit tests; `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-12-16 20:04+0100 by dell26/agent-1): unit tests in CaptureSyntaxTest + CaptureHighPrioSheetTest; cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> exit 0, 6185 tests 0 failures; sh scripts/check.sh at 466120922 -> exit 0, all checks passed

## Notes
- Work done on `and-high-prio` before the split is on `origin/wip/and-high-prio` (if it exists): merge it first if your part builds on it.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 75s on 33544d864; criteria verified 2/2
