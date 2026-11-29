---
title: Android capture: parse and preview the >next token
status: done
owner: dell26/agent-1
deps: [gtd-capture-next-token,and-gtd-add-to-list]
touches: [android/app/src/main/java/ch/sonensei/cockpit/capture/share,android/app/src/test/java/ch/sonensei/cockpit/capture,android/app/src/main/res/values/strings_share.xml,android/app/src/main/res/values-de/strings_share.xml]
prio: 2
lease_until: 
---
## Goal
The Android capture sheet parses the new `>next` token of `gtd-capture-next-token` (SPEC.md §4.5, already updated) offline in
its Kotlin port (`capture/share/CaptureSyntax.kt`, mirrors the server's `CaptureParser`) and shows it as a chip. The server
parses the text again on upload, so queued captures go to NEXT anyway; this task keeps the preview truthful.

## Acceptance criteria
- [x] `CaptureSyntax` handles `>next` exactly like the server (same cases as the server's `CaptureParserTests`: case-insensitive,
      `a > b`/`->`/`>nextweek` stay text, first list token wins against `^`); `CaptureSyntaxTest` mirrors those cases
  - verified (2026-11-29 10:59+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest --tests '*CaptureSyntaxTest' -> 30 tests, 0 failures; 4 new cases mirror server CaptureParserTests >next cases (case-insensitive, >Next. punctuation, a > b/->/>>/>nextweek/x>next/>next-thing stay text, ^ vs >next first wins, later lines)
- [x] The capture sheet shows a "Next" / "Nächste" chip instead of the Inbox chip; the "Saved" toast names Next Actions;
      offline capture with `>next` is queued and lands in NEXT after sync (queue test with a fake server/MockWebServer)
  - verified (2026-11-29 11:00+0100 by dell26/agent-1): cd android && ./gradlew testDebugUnitTest --tests '*CaptureNextToken*' --tests '*CaptureSheet*' --tests '*ShareViewModel*' --tests '*ShareAddAnother*' -> pass; CaptureNextTokenSheetTest (5: Next heading+chip+save label replace Inbox, German Nächste, toast 'Saved to Next Actions') and CaptureNextTokenQueueTest (MockWebServer fake server parsing text: offline '>next' capture queued, after sendAll lands in NEXT)
- [x] Any in-app syntax hint lists `>next`; new strings in `res/values/` + `res/values-de/`
  - verified (2026-11-29 10:59+0100 by dell26/agent-1): grep res/values*: android has no capture syntax hint (only placeholder); new strings share_heading_next/share_save_next/share_saved_next/share_preview_next in values/ and values-de/strings_share.xml; CaptureNextTokenSheetTest German qualifier test passes
- [x] `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
  - verified (2026-11-29 11:09+0100 by dell26/agent-1): cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> pass (full suite incl. 5843 tests per test-writer run); sh scripts/check.sh at 8583d78 -> all checks passed
- ASSUMPTION (2026-11-29 10:59+0100 by dell26/agent-1): Android had no in-app capture syntax hint, so none was added; >next shows as a Next heading (Inbox heading/segment relabelled, Checklist icon like the Next nav item), a Next preview chip, 'Save to Next Actions' button and 'Saved to Next Actions' toast; read-later ignores the token
- done by dell26/agent-1: `sh scripts/check.sh` passed in 77s on cee838912; criteria verified 4/4
