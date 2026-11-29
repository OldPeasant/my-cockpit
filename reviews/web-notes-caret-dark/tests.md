# Test Report

Date: 2026-11-29

Task: web-notes-caret-dark - Note editor: cursor invisible in dark theme

Scope: base 3f27235ac0fb1e987506e0ed20ad0b68b223e0ad (`git merge-base HEAD origin/main`) to task commit
d2dcde987988f2e3b1fb1df9e742575e4bbf24c7 (HEAD, branch main), plus the uncommitted test additions of this
report in `web/src/app/features/notes/editor/markdown-editor.spec.ts`. Production change in scope:
`web/src/app/features/notes/editor/markdown-editor.scss` (caret-color rule moved to `.cm-editor .cm-content`).
Task ownership established from the parent's commit list and `git show d2dcde987`.

Requirements:
- `tasks/web-notes-caret-dark.md` acceptance criteria 1 to 3
- Parent instructions (selection is native: no drawSelection / highlightActiveLine / selectionMatches)

## Test files changed

- `web/src/app/features/notes/editor/markdown-editor.spec.ts`

## Tests added or updated

Count: 4 added (plus the Host test component now passes `placeholder="Write something"`, which has no effect on
the other tests: their documents are never empty).

New `describe("overrides of CodeMirror's light base theme (dark-theme contrast)")`:

- `relies on jsdom resolving the cascade by specificity, not source order`: a probe with a later, lower-specificity
  rule shows jsdom picks the higher-specificity one. This proves the computed-style assertions (including the
  parent's caret test) would fail if our rule lost to CodeMirror's `.ͼ2 ...` base theme rule.
- `shows the placeholder in the muted theme color, not the base theme gray`: computed `color` of `.cm-placeholder`
  is `var(--app-fg-muted)` (base theme: rgb(136, 136, 136)).
- `draws no dark dotted focus outline around the focused editor`: after `view.focus()` and `cm-focused`, computed
  `outline-style` is `none` (base theme: `1px dotted #212121`).
- `draws the link autocomplete popup and its selected option in theme colors`: the real `[[` popup with two options;
  popup `color` is `var(--app-fg)`, selected option `color` is `var(--mat-sys-on-secondary-container)` (base theme:
  white), unselected option keeps `var(--app-fg)`; popup and selected backgrounds are not the base theme's
  rgb(245, 245, 245) / rgb(17, 119, 204).

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: caret uses `var(--app-accent)`, outweighing the base theme without `!important` | parent's `draws the caret in the accent color, outweighing CodeMirror's black base-theme caret`; `relies on jsdom resolving the cascade by specificity, not source order` | `cd web && npx ng test --watch=false --include src/app/features/notes/editor/markdown-editor.spec.ts` | Pass |
| AC1: other base-theme colors checked (autocomplete popup, focused outline, placeholder) still overridden | the placeholder, focus outline and autocomplete tests above | same | Pass |
| AC1: selection background / active-line / selection-match | none: the editor does not load drawSelection, highlightActiveLine or selectionMatches, so the base theme's `.cm-selectionBackground` rules have no element to apply to; the browser's native selection is used | n/a | Not testable in jsdom (no rendering of native selection); belongs to the browser check of AC2 |
| AC2: verified in a real browser against `npm start` | none | n/a | Not run: outside this helper's scope (parent's manual/browser verification) |
| AC3: Vitest test asserts computed `caret-color` is the accent, not black | parent's caret test, made trustworthy by the specificity probe | same as above | Pass |
| AC3: `cd web && npm run check` passes | none | n/a | Not run: parent asked not to run the full check; `npx eslint --max-warnings=0` on the spec file passed |

## Focused test execution

Command:

`cd web && npx ng test --watch=false --include src/app/features/notes/editor/markdown-editor.spec.ts`

Result:

Pass (27 tests, 1 file). Also `cd web && npx eslint --max-warnings=0 src/app/features/notes/editor/markdown-editor.spec.ts`: Pass;
`npx prettier --write` applied to the spec.

## Full test execution

Command:

`cd web && npm run check`

Result:

Not run (parent instruction: do not run the full check).

## .taskcheck

Result:

Not run (parent instruction).

## Bugs found

None. Inspection of the stylesheets jsdom sees confirmed every base-theme rule touching the editor's visible colors
in light mode is outweighed by a rule in `markdown-editor.scss`:
`.ͼ2 .cm-content { caret-color: black }` (0,2,0) vs `app-markdown-editor .cm-editor .cm-content` (0,2,1);
`.ͼ1 .cm-placeholder` vs `app-markdown-editor .cm-editor .cm-placeholder`;
`.ͼ1.cm-focused { outline }` vs `app-markdown-editor .cm-editor.cm-focused`;
`.ͼ2 .cm-tooltip` vs `app-markdown-editor .cm-tooltip.cm-tooltip-autocomplete`;
`.ͼ2 .cm-tooltip-autocomplete ul li[aria-selected]` (0,3,2) vs
`app-markdown-editor .cm-tooltip.cm-tooltip-autocomplete > ul > li[aria-selected]` (0,3,3), a narrow margin worth
knowing about if that selector is ever shortened (the new autocomplete test would then fail on the `color` check).

## Coverage

Status: not applicable. The only production file in scope is a SCSS stylesheet; the configured provider
(`@vitest/coverage-v8` via `npm run coverage`) instruments JavaScript/TypeScript only and cannot report statement,
branch, function or line counters for CSS. No coverage run was made and no numbers are reported.

Metric: whole-file coverage of task-changed production files (N/A for SCSS).
Changed-line coverage: not measured (not measurable for SCSS with the existing tooling).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-notes-caret-dark; base
  3f27235ac0fb1e987506e0ed20ad0b68b223e0ad; HEAD d2dcde987988f2e3b1fb1df9e742575e4bbf24c7; task commit d2dcde987
  named by the parent and confirmed with `git show`.
- Source/test snapshot identifier (including uncommitted inputs): sha256 of markdown-editor.spec.ts
  79bb5bb9b8cb537064b4c2c00479752d6810718c70d9e982b8327a77abca3edd; markdown-editor.scss
  033ffba8cb1d52212f54529ea437361d3a9b130bf361646fa55d5766554ffae0 (unchanged from HEAD).
- Exact included files; renamed/deleted/excluded files and reasons: `web/src/app/features/notes/editor/markdown-editor.scss`
  (excluded from measurement: stylesheet, not instrumentable); the spec file is a test file.
- Provider/version, command, working directory, and test selection: none run (see Status).
- Run start/completion time and exit status: n/a.
- Generated report paths and report hashes/run identifier: n/a.
- Evidence outputs are fresh and inputs stayed unchanged: n/a; focused test run at 2026-11-29 12:27 on the snapshot above.
- Final run after latest test additions and production fixes: yes for the focused tests; no production fixes made.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/notes/editor/markdown-editor.scss` | N/A | N/A | N/A | N/A |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `markdown-editor.scss` (all rules) | base-theme overrides readable in dark mode | behavior covered through jsdom computed styles by the tests listed above |
| `markdown-editor.scss` `background` shorthands of the autocomplete popup and selected option | dark popup background | jsdom cannot expand `background: var(...)` (reports transparent), so only "not the base theme color" is asserted; exact background is left to the browser check (AC2) |

## Unable to test

- Real rendering in dark theme (caret visibility, native selection readability): needs a browser (AC2); the parent
  must verify it against `npm start`.
- Exact computed background colors set through the `background` shorthand with `var()`: jsdom limitation, see above.

Note: the working tree also contains `web/e2e/zz-caret-tmp/` and `reviews/web-notes-caret-dark/review.md`, which
were not created by this helper.

## Summary

Tests added and all validation passed (focused spec and lint); task-scoped coverage is not applicable for a
stylesheet-only change; no production defects found.
