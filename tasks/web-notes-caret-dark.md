---
title: Note editor: cursor invisible in dark theme
status: in_progress
owner: dell26/agent-1
deps: []
touches: [web/src/app/features/notes/editor]
prio: 2
lease_until: 2026-11-29T11:44:21Z
---
## Goal
In the dark theme the text cursor is invisible in the web note editor (the CodeMirror body; the title
field is fine). Cause: `web/src/app/features/notes/editor/markdown-editor.scss` sets
`app-markdown-editor .cm-content { caret-color: var(--app-accent) }`, but CodeMirror's base theme rule
`.ͼ2 .cm-content { caret-color: black }` (the editor is always in CodeMirror's light mode) has a higher
specificity and wins, so the caret is black on the dark background. Light theme shows it (black).
Same kind of fix as the placeholder rule in that file (`.cm-editor .cm-placeholder`).

## Acceptance criteria
- [ ] The note editor's caret uses `var(--app-accent)` in both light and dark theme, i.e. our rule
      outweighs CodeMirror's base theme (e.g. `.cm-editor .cm-content { caret-color: ... }`), without
      `!important`. Check the other CodeMirror base-theme colors the editor relies on in dark mode
      (selection background, active-line/selection-match, autocomplete popup, focused outline) and fix
      any that are likewise unreadable on the dark background; leave readable ones unchanged.
- [ ] Verified in a real browser against `npm start` in dark theme (OS dark preference or the app's
      theme setting): the caret is visible in the note body and selection is readable; light theme unchanged.
- [ ] A Vitest test asserts the computed `caret-color` of `.cm-content` is the accent color, not
      black (or, if jsdom can't compute it, a test that the overriding rule is present, with the reason);
      `cd web && npm run check` passes.
