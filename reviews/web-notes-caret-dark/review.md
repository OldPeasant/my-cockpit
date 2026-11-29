# Code Review

Date: 2026-11-29

Task: web-notes-caret-dark - Note editor: cursor invisible in dark theme

Scope: `git diff 3f27235ac0fb1e987506e0ed20ad0b68b223e0ad..d2dcde987988f2e3b1fb1df9e742575e4bbf24c7` (caret rule in `web/src/app/features/notes/editor/markdown-editor.scss`, one test in `markdown-editor.spec.ts`), reviewed against acceptance criteria 1 and 3 as the parent asked. Criterion 2 (manual browser check) was not part of this review. A delta review of c9096b1ff (test-writer tests) follows at the end; the final reviewed revision is c9096b1ff.

Requirements:
- tasks/web-notes-caret-dark.md, acceptance criteria 1 and 3
- AGENTS.md project notes (lint, no suppression, feature folder scope)
- CodeMirror sources in web/node_modules/@codemirror (view and autocomplete base themes)
- web/src/theme/_theme.scss (color-scheme handling)

Git range:
- Branch: main
- HEAD: d2dcde987988f2e3b1fb1df9e742575e4bbf24c7 (initial review), c9096b1ff (delta review)
- Base/start: 3f27235ac0fb1e987506e0ed20ad0b68b223e0ad (merge-base with origin/main)
- Commits reviewed: 1, plus 1 in the delta review

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None.

## P3 Low

None.

## Verification notes

Criterion 1, caret:
- CodeMirror's base theme has `"&light .cm-content": { caretColor: "black" }` (`@codemirror/view/dist/index.js:6921`), which compiles to `.ͼ2 .cm-content` with specificity (0,2,0). The old rule `app-markdown-editor .cm-content` had (0,1,1) and lost. The new rule `app-markdown-editor .cm-editor .cm-content` has (0,2,1) and wins. It does not use `!important`, and it follows the same pattern as the existing `.cm-editor .cm-placeholder` rule.
- The editor does not use `drawSelection()`, so the caret is the native one and `caret-color` is what controls it. The `caretColor: transparent !important` rules from drawSelection (`index.js:9696-9706`) are not active.
- I checked the cascade in jsdom 30.1.3 (the test environment) with a node one-liner: the old selector gives `rgb(0, 0, 0)` against `.ͼ2 .cm-content`, and the new selector wins. jsdom applies specificity (`computed-style.js` uses `@bramus/specificity`), and style-mod writes CodeMirror's rules to a `<style>` element in `document.head` (adopted sheets are only used when there is no head), so jsdom sees them. That makes the new test a real regression test: it would fail with the old selector.

Criterion 1, other base-theme colors, checked against the extensions in `markdown-editor.ts` (history, keymap, markdown, syntaxHighlighting with a custom style, lineWrapping, placeholder, contentAttributes, inline link marks, autocompletion with `icons: false`, update listener, DOM event handlers):
- Selection background: `drawSelection` is not used, so `.cm-selectionBackground` (`#d9d9d9` / `#d7d4f0`) is never drawn. The browser draws a native selection, and `_theme.scss` sets `color-scheme: light dark` / `light` / `dark`, so the native highlight follows the active theme. Nothing to change.
- Active line and selection match: `highlightActiveLine` and `highlightSelectionMatches` are not used. No `.cm-activeLine` or `.cm-selectionMatch` elements are created. Nothing to change.
- Autocomplete popup: CodeMirror styles it with `.ͼ2 .cm-tooltip` (bg `#f5f5f5`, (0,2,0)) and `.ͼ2 .cm-tooltip-autocomplete ul li[aria-selected]` (`#17c`/white, (0,3,2)), plus the `-disabled` variant (`#777`, (0,3,2)). The existing rules `app-markdown-editor .cm-tooltip.cm-tooltip-autocomplete` (0,2,1) and `... > ul > li[aria-selected]` (0,3,3) beat all three with theme tokens. Tooltips mount inside `view.dom` by default, so the `app-markdown-editor` scope reaches them. Already readable, so correctly left unchanged.
- Focus outline: the base `.ͼ1.cm-focused { outline: 1px dotted #212121 }` (0,2,0) is overridden by the existing `app-markdown-editor .cm-editor.cm-focused { outline: none }` (0,2,1). No dark outline shows on the dark background, and this behavior predates the task. Unchanged, which is correct.
- Other base-theme colors (`.cm-specialChar`, gutters, panels, `.cm-cursor`, snippet fields) belong to extensions this editor does not load.

Criterion 3, test:
- `markdown-editor.spec.ts:139-144` reads `getComputedStyle(view().contentDOM).caretColor` and expects `var(--app-accent)`. jsdom does not resolve custom properties, so it returns the declared value, and that value can only come from our rule. Its first assertion (not black) is already implied by the `toBe` but does no harm.
- `npm run check` was not run in this review, because the parent asked for no full check. The parent must record that evidence.

## Delta review of c9096b1ff

Scope: `git diff d2dcde987 c9096b1ff -- web/src` (test-writer tests only, `web/src/app/features/notes/editor/markdown-editor.spec.ts`, +73 lines). Final reviewed revision: c9096b1ff. No production code changed in this delta.

Delta summary: 0 P0, 0 P1, 0 P2, 0 P3

Checks:
- Correctness: each new expectation matches a rule in `markdown-editor.scss`: placeholder `var(--app-fg-muted)` (line 40), `outline: none` on the focused editor (line 14), popup `color: var(--app-fg)` and selected option `var(--mat-sys-on-secondary-container)` (lines 50-67). jsdom returns custom-property values unresolved, so a `var(...)` result can only come from our rules; the exact-color assertions are meaningful and would fail if the base theme won. The background checks are only negative (not the base-theme `#f5f5f5` / `#17c`), and the spec comment explains why (jsdom does not expand a `background` shorthand containing `var()`). That is a known jsdom limit, documented in place; acceptable.
- The probe test pins the jsdom assumption the other tests rely on (specificity beats source order), using a (0,2,0) vs (0,1,1) selector pair analogous to the base-theme vs host-scoped rules, and it removes its injected style and element in `finally`, so it does not leak into other tests.
- Host template change: adding `placeholder="Write something"` to the shared test host does not affect the other tests (all 27 pass).
- Flakiness: async waits use `vi.waitFor` (focus class, popup with 2 options) instead of fixed delays; no timers or real network. Low flake risk.
- Conventions: fictitious test data (`Book hotel`, a UUIDv7-shaped id); Vitest and TestBed style consistent with the rest of the spec.

Validation run in this delta review: `cd web && npx ng test --watch=false --include src/app/features/notes/editor/markdown-editor.spec.ts` -> 1 file, 27 tests passed.

## Review conclusion

No material issues found.
