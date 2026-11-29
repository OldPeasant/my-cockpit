# Code Review

Date: 2026-11-29

Task: web-capture-icon - Web: tray-with-arrow icon for the Capture button

Scope: committed task diff 0815606615b1..21b546d6c (web/src/app/shell/shell.html, web/src/app/shell/shell.spec.ts)

Requirements:
- tasks/web-capture-icon.md acceptance criteria and recorded assumption
- AGENTS.md project notes (conventions, feature folders, lint)
- Android reference: android/app/src/main/java/ch/sonensei/cockpit/capture/entry/CaptureButton.kt (Icons.Outlined.MoveToInbox)
- Existing shell styling in web/src/app/shell/shell.scss

Git range:
- Branch: main
- HEAD: 21b546d6c
- Base/start: 0815606615b1b46c5eea20027d50e633f90cec67
- Commits reviewed: 1

Summary: 0 P0, 0 P1, 0 P2, 1 P3

## Verification notes

- Criterion 1: the "+" path in the top-bar Capture button is replaced by the Material outlined
  "move_to_inbox" path (24x24 viewBox, matching the outlined glyph used by Android's
  Icons.Outlined.MoveToInbox). The svg keeps `aria-hidden="true"`. Size and color are unchanged
  because shell.scss styles all shell svgs (20px, `fill: currentColor`) and `.capture svg` adds the
  same margin as before; no theme-specific color was introduced, so light and dark themes follow the
  button's text color as before. The "Capture" text and the `Q` keycap remain; on narrow screens
  (max-width 599.98px) only `.hint` is hidden, so the visible "Capture" text keeps providing the
  accessible name.
- Criterion 2: the only UI control that opens the capture dialog is the shell button
  (`openCapture()` in shell.ts); the Q / Ctrl+Shift+Space shortcuts and the command palette item
  "New task" (features/search/commands-palette.provider.ts) have no icon. The New page
  (features/new) has no capture "+" button. The remaining "+" path in
  features/mail/list/mail-folder-tree.ts is a feature Add control (new folder) and correctly keeps
  its "+". No change was needed, consistent with the recorded assumption.
- Criterion 3: the new Vitest test asserts the `data-icon` marker, `aria-hidden`, the new path data,
  the `Q` hint and that the button's text content (its accessible name source) is "Capture" plus
  the hint with no overriding aria-label. The renamed existing test still covers opening capture
  via the button. No e2e selector references the old path or the capture svg.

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
      test uses that class; styling still comes from `.capture svg`, and the test locates the icon
      via `data-icon`.
    - Why it matters: a dangling class suggests styling that does not exist and may mislead later
      edits.
    - Suggested fix: drop the class, or use it in shell.scss in place of `.capture svg`.

## Review conclusion

No material issues found.
