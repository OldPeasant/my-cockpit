# Test Report

Date: 2026-11-29

Task: web-capture-icon - Web: tray-with-arrow icon for the Capture button

Scope: `git diff 0815606615b1b46c5eea20027d50e633f90cec67..21b546d6c` (task commit 21b546d6c, rebased
unchanged as d8ec0fc8bf88f34422cc6458ec820d7b6dd067bc on top of an `assume` commit; `git diff 21b546d6c
d8ec0fc8b -- web` is empty). Production file changed: `web/src/app/shell/shell.html`. Test file changed by
the task: `web/src/app/shell/shell.spec.ts`. Uncommitted at measurement time: only the test additions below
in `web/src/app/shell/shell.spec.ts` (plus the parallel code-review report).

Requirements:
- `tasks/web-capture-icon.md` acceptance criteria
- `docs/ARCHITECTURE.md` "Coverage"
- `AGENTS.md` project notes

## Test files changed

- `web/src/app/shell/shell.spec.ts`

## Tests added or updated

Count: 2 added by the test-writer (the task commit itself added 1 test and renamed 1).

- `renders exactly one icon, before the label, sized by the 24-unit viewBox like the old one`: exactly one
  SVG in the button, `viewBox="0 0 24 24"` as before, a single path, no inline `fill`/`width`/`height`
  (so color and size still come from the button styles in light and dark theme), and the icon precedes the
  "Capture" label span in document order.
- `keeps the Capture text, and so the accessible name, in the compact layout`: with the compact
  breakpoint active, the button still shows the `move_to_inbox` aria-hidden icon, still contains the text
  "Capture" (its accessible name) and still opens the capture dialog on click.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: Capture button shows the Material move_to_inbox inline SVG, aria-hidden, instead of the "+" | `shows the move_to_inbox icon on the Capture button and keeps its accessible name`; `renders exactly one icon, before the label, ...` | `npx ng test --watch=false --include src/app/shell/shell.spec.ts` (in web/) | Pass |
| AC1: text "Capture" and the Q hint stay | `shows the move_to_inbox icon ...` | same | Pass |
| AC1: sized and colored as now (no inline size/fill, same 24-unit viewBox, same `.capture svg` CSS rule applies) | `renders exactly one icon, before the label, ...` | same | Pass (DOM-level only; visual look not rendered) |
| AC1: narrow screens keep an accessible name | `keeps the Capture text, and so the accessible name, in the compact layout` | same | Pass (DOM-level; `shell.scss` only hides `.hint` below 600px, the label stays) |
| AC1: looks right in light and dark theme and on narrow screens (visual) | none | none | Not testable in Vitest/jsdom: no layout or paint; needs a manual or browser screenshot check |
| AC2: other "+" capture entry points use the same icon | none needed | `grep -rln "CAPTURE_DIALOG\|openCapture\|CaptureDialog" web/src/app` | Not applicable: only the shell button opens the dialog with an icon; the command palette entry (`features/search/commands-palette.provider.ts`) is a text item; `features/new` and `features/dashboard` have no capture opener |
| AC3: Vitest test asserts new icon and accessible name | `shows the move_to_inbox icon ...` | `npx ng test --watch=false --include src/app/shell/shell.spec.ts` | Pass |
| AC3: `cd web && npm run check` passes | whole web suite, lint, typecheck, build | `npm run check` (in web/) | Pass (exit 0; 202 files / 5186 tests passed; only pre-existing budget warnings) |

## Focused test execution

Command:

`npx ng test --watch=false --include src/app/shell/shell.spec.ts` (working directory `web/`)

Result:

Pass: 1 file, 29 tests passed.

## Full test execution

Command:

`npm run check` (working directory `web/`; api:check, lint, e2e:typecheck, test:ci, ng build)

Result:

Pass (exit 0). Also `npm run coverage` ran the full web suite: 202 files, 5186 tests passed.

## .taskcheck

Result:

Not run: `scripts/check.sh` also runs the server and Android Gradle builds, and the parent instructed not
to run Gradle. The web part of it (`npm run check`) passed; the parent runs `.taskcheck`.

## Bugs found

None.

Note for the parent (not a defect in behavior): the doc comment in `web/src/app/shell/shell-tokens.ts`
lines 6-7 still says the shell opens capture "from the '+' button". It is a stale comment only.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured from `web/coverage/web/lcov.info` (source-mapped `DA` records of
`shell.html`). Changed lines 115-120: line 115 (HTML comment), 118 and 119 (attribute value and tag end)
have no executable mapping; the mapped lines 116, 117 and 120 have 47 hits each: 3/3 (100%). Changed-branch
coverage: not measured (the change adds no branches).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-capture-icon; base
  0815606615b1b46c5eea20027d50e633f90cec67; measured HEAD d8ec0fc8bf88f34422cc6458ec820d7b6dd067bc (same web
  diff as task commit 21b546d6c, supplied by the parent); file scope from `git diff --name-only` of that range.
- Source/test snapshot identifier (including uncommitted inputs): sha256 `shell.html`
  f8cbb4dc461208db9b3971930ee4f417e98376df8f57404f3d033c5842cd773b, `shell.spec.ts` (with the 2 new tests)
  aa0e9803cfffb49c1e6326189d58892308adf54f83410dad5b5f352f0573d3bd, `shell.ts`
  333a0d2b35c8be8134d3d42fecf40e0c1a5ac78b084bc4a5ba490badee3afdc7.
- Exact included files; renamed/deleted/excluded files and reasons: included `web/src/app/shell/shell.html`;
  `shell.ts` (unchanged, renders the template) shown for context only; `shell.spec.ts` excluded as test code.
  No renames or deletions.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with
  `@vitest/coverage-v8` 5.0.5; `npm run coverage` in `web/`; full web suite.
- Run start/completion time and exit status: 2026-11-29T13:46:00Z to 13:47:23Z, exit 0.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-summary.json`
  (sha256 52af7f431b153c0935790b3ee23970c373ba1450bd349152a2a4261770d8aeba), `web/coverage/web/lcov.info`
  (sha256 848e3b10c9e50531751a8b26b27f2c9393de76be906127def6fa4d8bfa9f4a28), `coverage-final.json`.
- Evidence outputs are fresh and inputs stayed unchanged: report files written 2026-11-29 14:47:23 +0100
  by this run (Vitest rewrites `coverage/`); source hashes identical before and after the run.
- Final run after latest test additions and production fixes: yes (no production fixes were made).

Values below use covered/total (percentage).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/shell/shell.html` | 94/94 (100%) | 6/6 (100%) | 7/7 (100%) | 66/66 (100%) |

Aggregate over the scope equals the single file above; no files missing or unmeasured.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| none | none | none |

## Unable to test

- Visual appearance in light and dark theme and on narrow screens (AC1): jsdom does not lay out or paint.
  The tests assert the DOM preconditions (same viewBox, no inline size or color, same `.capture svg` styling
  path, label kept in compact layout). A visual check in a browser is a possible follow-up for the parent.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found.
