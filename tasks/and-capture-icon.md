---
title: Android: tray-with-arrow icon for the Capture button
status: done
owner: dell26/agent-1
deps: []
touches: [android/app/src/main/java/ch/sonensei/cockpit/capture]
prio: 2
lease_until: 
---
## Goal
Make the Android Capture button recognisable on every screen. Today it shows a plain "+" (both as the
shell FAB and as the app-bar action on screens with their own FAB), which looks like every screen's
"Add" button. Decision by the owner (2026-11-29): use Material "Move to inbox" (tray with arrow,
`Icons.Outlined.MoveToInbox`) as the capture icon; placement stays as it is (FAB where the screen has
none of its own, app-bar action otherwise). The web gets the same icon in web-capture-icon.

## Acceptance criteria
- [x] `CaptureButton` (`capture/entry/CaptureButton.kt`) shows `Icons.Outlined.MoveToInbox` instead of
      `Icons.Outlined.Add` in both placements (FAB and app-bar action); the pending-count badge, content
      description ("Capture to Inbox" / pending plural) and test tags stay unchanged.
  - verified (2026-11-29 13:59+0100 by dell26/agent-1): CaptureButton.kt draws Icons.Outlined.MoveToInbox via CaptureIcon in both placements; tags/badge/descriptions unchanged; ./gradlew testDebugUnitTest --tests '*CaptureButton*' -> CaptureButtonTest 14/14, CaptureButtonFlowTest 3/3 pass (placement icon, real-shell icon, badge/description tests)
- [x] No other capture entry point in the app still uses a "+" for capture (check e.g. the share/quick
      capture entries, dashboard, widgets or tiles if any); screens' own Add buttons keep their "+".
  - verified (2026-11-29 13:59+0100 by dell26/agent-1): grep Icons.*Add over android main + read CaptureWidget.kt, manifest QS tile, res/xml/shortcuts.xml, share sheet, CockpitShell -> widget/tile/shortcut use ic_capture_inbox (inbox, no plus), only CaptureButton in shell; remaining Add icons are screens' own add buttons (confirmed by test-writer and code-reviewer)
- [x] Compose tests assert the capture icon in both placements (e.g. via a test tag or semantics on the
      icon); `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` passes.
  - verified (2026-11-29 13:59+0100 by dell26/agent-1): CaptureButtonTest 'both placements show the move-to-inbox icon' + real CockpitShell test via CaptureIconKey semantics; cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug -> exit 0; sh scripts/check.sh -> all checks passed
- ASSUMPTION (2026-11-29 13:49+0100 by dell26/agent-1): Widget, quick-settings tile and app shortcut keep their existing inbox drawable (ic_capture_inbox, no plus); they were not switched to the move-to-inbox vector because res/ is outside this task's touches and the criterion only forbids a plus.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 79s on 526b69813; criteria verified 3/3
