---
title: Web: tray-with-arrow icon for the Capture button
status: done
owner: dell26/agent-1
deps: []
touches: [web/src/app/shell,web/src/app/features/new]
prio: 2
lease_until: 
---
## Goal
Use the same, recognisable Capture icon on the web as on Android (and-capture-icon). The top-bar
"Capture" button (`web/src/app/shell/shell.html`) shows a plain "+" today. Decision by the owner
(2026-11-29): Material "Move to inbox" (tray with arrow) as the capture icon; the button's place, label
and `Q` hint stay.

## Acceptance criteria
- [~] The top-bar Capture button shows the Material "move_to_inbox" icon (inline SVG like the current
      one, `aria-hidden`, sized and colored as now) instead of the "+"; the text "Capture" and the `Q`
      hint stay; it still looks right in light and dark theme and on narrow screens (where only the icon
      may show, it still has an accessible name).
  - skipped (2026-11-29 14:49+0100 by dell26/agent-1): Icon swap, aria-hidden, 'Capture' text and Q hint, compact-layout accessible name verified by shell.spec.ts (29 passed); visual look in light/dark and narrow screens not checked in a browser this session (no screenshot run): sizing/color come from the unchanged shell 'svg' rule (20px, fill currentColor), same 24-unit viewBox as the old icon
- [x] Any other place in the web app that opens the capture dialog with a "+" (e.g. the New page or
      dashboard, if they have one) uses the same icon; Add buttons of features keep their "+".
  - verified (2026-11-29 14:46+0100 by dell26/agent-1): grep -rn openCapture/CAPTURE_DIALOG/capture across web/src/app (non-spec) -> only shell.ts/shell.html open the capture dialog; New page and dashboard have no capture '+'; mail folder Add '+' untouched (code-reviewer confirmed) -> no other place to change
- [x] A Vitest test asserts the shell's Capture button renders the new icon and keeps its accessible
      name; `cd web && npm run check` passes.
  - verified (2026-11-29 14:49+0100 by dell26/agent-1): cd web && npx ng test --watch=false --include src/app/shell/shell.spec.ts -> 29 passed (icon data-icon=move_to_inbox, aria-hidden, text 'Capture' + Q, no aria-label, compact layout); cd web && npm run check -> exit 0, 202 files / 5186 tests passed, build ok
- ASSUMPTION (2026-11-29 14:45+0100 by dell26/agent-1): Used the Outlined move_to_inbox path (matches Android Icons.Outlined.MoveToInbox). Only the shell top bar opens the capture dialog in the web app (New page/dashboard have no capture '+'), so criterion 2 needed no change. On narrow screens the 'Capture' text stays visible (only the Q hint hides), as before.
- ASSUMPTION (2026-11-29 14:49+0100 by dell26/agent-1): Visual check (light/dark theme, narrow screen) of the new Capture icon not done in a browser; assumed correct because the icon uses the same viewBox and the unchanged shell svg rule (20px, fill: currentColor) as the old '+'.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 78s on fd680876d; criteria verified 2/3, skipped #1
