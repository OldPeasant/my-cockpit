---
title: Note editor: cursor invisible in dark theme
status: done
owner: dell26/agent-1
deps: []
touches: [web/src/app/features/notes/editor]
prio: 2
lease_until: 
---
## Goal
In the dark theme the text cursor is invisible in the web note editor (the CodeMirror body; the title
field is fine). Cause: `web/src/app/features/notes/editor/markdown-editor.scss` sets
`app-markdown-editor .cm-content { caret-color: var(--app-accent) }`, but CodeMirror's base theme rule
`.ͼ2 .cm-content { caret-color: black }` (the editor is always in CodeMirror's light mode) has a higher
specificity and wins, so the caret is black on the dark background. Light theme shows it (black).
Same kind of fix as the placeholder rule in that file (`.cm-editor .cm-placeholder`).

## Acceptance criteria
- [x] The note editor's caret uses `var(--app-accent)` in both light and dark theme, i.e. our rule
      outweighs CodeMirror's base theme (e.g. `.cm-editor .cm-content { caret-color: ... }`), without
      `!important`. Check the other CodeMirror base-theme colors the editor relies on in dark mode
      (selection background, active-line/selection-match, autocomplete popup, focused outline) and fix
      any that are likewise unreadable on the dark background; leave readable ones unchanged.
  - verified (2026-11-29 12:29+0100 by dell26/agent-1): markdown-editor.scss: caret rule now 'app-markdown-editor .cm-editor .cm-content' (0,2,1) > CodeMirror '.ͼ2 .cm-content' (0,2,0), no !important; checked base theme in node_modules/@codemirror/view+autocomplete against markdown-editor.ts extensions: no drawSelection/activeLine/selectionMatches (native selection), autocomplete popup + selected option + focus outline already overridden (vitest asserts each) -> only the caret needed fixing; browser: dark caret rgb(171,199,255)=accent
- [x] Verified in a real browser against `npm start` in dark theme (OS dark preference or the app's
      theme setting): the caret is visible in the note body and selection is readable; light theme unchanged.
  - verified (2026-11-29 12:27+0100 by dell26/agent-1): npm start (ng serve :4200, proxied to the e2e stack kept on :8080, E2E_KEEP=1 npm run e2e) + a temporary Playwright spec (chromium, colorScheme dark/light, real API login session): note body caret-color dark = rgb(171,199,255) = --app-accent (body bg rgb(18,19,22)), light = rgb(0,92,187) = --app-accent; Shift+Home native selection screenshot in dark shows light text on blue highlight (readable); focused outline none -> 2 passed
- [x] A Vitest test asserts the computed `caret-color` of `.cm-content` is the accent color, not
      black (or, if jsdom can't compute it, a test that the overriding rule is present, with the reason);
      `cd web && npm run check` passes.
  - verified (2026-11-29 12:29+0100 by dell26/agent-1): markdown-editor.spec.ts: computed caretColor of .cm-content == var(--app-accent) (jsdom honours specificity: test fails with the old selector, passes with the fix; plus probe/placeholder/outline/autocomplete override tests, 27 passed); cd web && npm run check -> 202 files / 5183 tests passed, lint + build ok
- done by dell26/agent-1: `sh scripts/check.sh` passed in 78s on dd82b8ef6; criteria verified 3/3
