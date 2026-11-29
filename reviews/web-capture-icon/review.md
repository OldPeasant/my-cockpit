# Code Review

Date: 2026-11-29

Task: web-capture-icon - Web: tray-with-arrow icon for the Capture button

Scope: committed task diff 0815606615b1..89a5749c1 restricted to web/ (web/src/app/shell/shell.html, web/src/app/shell/shell.spec.ts, web/src/app/shell/shell-tokens.ts); round 2, focus on the delta since round 1 (revision 21b546d6c): two added Vitest tests in shell.spec.ts and a doc comment fix in shell-tokens.ts

Requirements:
- tasks/web-capture-icon.md acceptance criteria and recorded assumption
- AGENTS.md project notes (conventions, feature folders, lint)
- Android reference: android/app/src/main/java/ch/sonensei/cockpit/capture/entry/CaptureButton.kt (Icons.Outlined.MoveToInbox)
- Existing shell styling in web/src/app/shell/shell.scss
- Parent instructions for round 2 (keep CR-1; no Gradle)

Git range:
- Branch: main
- HEAD: 89a5749c1f36484f8bb98584530acd604f4f0b6e
- Base/start: 0815606615b1b46c5eea20027d50e633f90cec67
- Commits reviewed: 2 code commits (b34d4ddf4, 89a5749c1); the other commits in the range only touch tasks/
- Uncommitted changes: none in web/

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## Verification notes

- Criterion 1: the "+" path in the top-bar Capture button is replaced by the Material outlined
  "move_to_inbox" path (24x24 viewBox, matching Android's Icons.Outlined.MoveToInbox). The svg keeps
  `aria-hidden="true"`. Size and color are unchanged because shell.scss styles shell svgs (20px,
  `fill: currentColor`) and `.capture svg` keeps the same margin; no theme-specific color was added,
  so light and dark themes follow the button text color as before. The "Capture" text and the `Q`
  keycap remain; below 600px only `.hint` is hidden, so the visible "Capture" text keeps providing
  the accessible name.
- Criterion 2: the shell button (`openCapture()` in shell.ts) is the only UI control that opens the
  capture dialog; the New page has no capture "+"; the mail folder tree "+" is a feature Add control
  and correctly keeps its "+". No change needed, consistent with the recorded assumption.
- Criterion 3: the round-1 test asserts the `data-icon` marker, `aria-hidden`, the new path data,
  the `Q` hint, the text-based accessible name and the absence of an overriding aria-label.
- Round-2 delta:
  - New test "renders exactly one icon, before the label, ..." checks a single svg with one path,
    the 24-unit viewBox, no inline fill/width/height (so styling keeps coming from the stylesheet),
    and that the icon precedes the "Capture" label in document order. Assertions are on rendered
    DOM, not implementation internals; the label lookup tolerates the Material button's wrapper span.
  - New test "keeps the Capture text, and so the accessible name, in the compact layout" uses the
    existing `setup(true)` helper (BreakpointObserver match, the below-900px layout) and checks the
    icon, the text and that clicking still opens capture once. It does not exercise the CSS 600px
    media query (not observable in jsdom); the stylesheet itself only hides `.hint`, which I
    confirmed by reading shell.scss. Acceptable for a unit test.
  - shell-tokens.ts: the `CaptureDialog` doc comment now says "Capture button" instead of "'+'
    button"; accurate, no behavior change.
- Reviewer run: `npx ng test --watch=false --include src/app/shell/shell.spec.ts` (in web/) ->
  1 file, 29 tests passed. The full `npm run check` result is recorded by the test-writer in
  reviews/web-capture-icon/tests.md (exit 0, 202 files / 5186 tests); I did not re-run it.
- No e2e selector references the old path or the capture svg.

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

- [ ] **CR-1 | Unused `capture-icon` class on the svg**
    - File: `web/src/app/shell/shell.html:116`
    - Category: Quality
    - Problem: the svg gets `class="capture-icon"`, but no style in shell.scss (or elsewhere) and no
      test uses that class; styling still comes from `.capture svg`, and the tests locate the icon
      via `data-icon` or `button.capture svg`.
    - Why it matters: a dangling class suggests styling that does not exist and may mislead later
      edits.
    - Suggested fix: drop the class, or use it in shell.scss in place of `.capture svg`. (Parent has
      accepted this finding without a fix.)

## Review conclusion

No material issues found.
