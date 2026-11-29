---
title: Android capture: parse and preview the >next token
status: in_progress
owner: dell26/agent-1
deps: [gtd-capture-next-token,and-gtd-add-to-list]
touches: [android/app/src/main/java/ch/sonensei/cockpit/capture/share,android/app/src/test/java/ch/sonensei/cockpit/capture,android/app/src/main/res/values/strings_share.xml,android/app/src/main/res/values-de/strings_share.xml]
prio: 2
lease_until: 2026-11-29T10:14:13Z
---
## Goal
The Android capture sheet parses the new `>next` token of `gtd-capture-next-token` (SPEC.md §4.5, already updated) offline in
its Kotlin port (`capture/share/CaptureSyntax.kt`, mirrors the server's `CaptureParser`) and shows it as a chip. The server
parses the text again on upload, so queued captures go to NEXT anyway; this task keeps the preview truthful.

## Acceptance criteria
- [ ] `CaptureSyntax` handles `>next` exactly like the server (same cases as the server's `CaptureParserTests`: case-insensitive,
      `a > b`/`->`/`>nextweek` stay text, first list token wins against `^`); `CaptureSyntaxTest` mirrors those cases
- [ ] The capture sheet shows a "Next" / "Nächste" chip instead of the Inbox chip; the "Saved" toast names Next Actions;
      offline capture with `>next` is queued and lands in NEXT after sync (queue test with a fake server/MockWebServer)
- [ ] Any in-app syntax hint lists `>next`; new strings in `res/values/` + `res/values-de/`
- [ ] `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` pass
