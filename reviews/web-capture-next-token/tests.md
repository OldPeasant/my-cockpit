# Test Report

Date: 2026-11-29

Task: web-capture-next-token - Web capture: preview the >next token

Scope: task commits c7c9d635cdd30bf4b19dd947e44a16f3b42dde35..001647d386b1ee61d60cb9111fc439181f6e4abb (one implementation commit 001647d38, given by the parent worker; HEAD = 001647d386b1ee61d60cb9111fc439181f6e4abb on branch main). Production files: `web/src/app/features/capture/capture-dialog.{ts,html,scss}`, `web/src/locale/messages.xlf`, `web/src/locale/messages.de.xlf`. Uncommitted at measurement time: only the test-writer's edit of `capture-dialog.spec.ts`.

Requirements:
- `tasks/web-capture-next-token.md` acceptance criteria
- SPEC.md §4.5 capture syntax as summarized in the generated `CapturePreviewResponse` doc (`>next` puts the task on the NEXT list)
- `docs/ARCHITECTURE.md` "Coverage"; parent worker instructions

## Test files changed

- `web/src/app/features/capture/capture-dialog.spec.ts`

## Tests added or updated

Count: 7 new test cases (in addition to the 4 the implementation commit added).

- preview: `shows the Next chip as text in place of Inbox, followed by the other tokens` (NEXT combined with project, context and due date; no Inbox, no Waiting chip)
- preview: `switches the chip back to Inbox when >next is removed`
- save: `Shift+Enter names the list of each saved capture in its feedback` (keep-open path: NEXT then INBOX feedback, dialog stays open)
- `savedMessage` (direct unit tests of the exported function): `NEXT`, `WAITING`, `INBOX` via `it.each` (3 cases), and `keeps the title verbatim, also with token-like characters`

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: with `>next` the preview shows a "Next" chip (text) instead of "Inbox" | `shows a Next chip instead of Inbox for a >next token`, `shows the Next chip as text in place of Inbox, followed by the other tokens`, `switches the chip back to Inbox when >next is removed` | `npx ng test --watch=false --include src/app/features/capture/capture-dialog.spec.ts` (in `web/`) | Pass |
| AC1: German chip text "Nächste" | translation unit `capture.next` present in `messages.de.xlf` (inspected); no German-locale unit test exists in the project | none | Not run: unit tests run in the source locale; `npm run build:de` belongs to the parent's validation |
| AC1: saved task lands in Next Actions | server-side behavior (`gtd-capture-next-token`); the web client only sends the text, response list is mocked | none | Not testable in the web unit suite |
| AC1: "Saved" feedback names the list | `names Next Actions in the saved feedback when the task landed there`, `names Waiting for in the saved feedback when the task landed there`, `Shift+Enter names the list of each saved capture in its feedback`, existing Inbox feedback test, `savedMessage` cases | same focused command | Pass |
| AC2: syntax hint lists `>next` next to `^name` | `lists >next next to ^name in the syntax hint` | same focused command | Pass |
| AC3: new strings in `messages.xlf` / `messages.de.xlf` | inspected diff: `capture.next`, `capture.savedNext`, `capture.savedWaiting`, updated `capture.syntaxHint`, `capture.saved` all have German targets | none (inspection) | Not run as a test: `npm run build:de` would fail on a missing target |
| AC3: unit tests cover chip and saved-to text | all of the above | same focused command | Pass |
| AC3: `cd web && npm run check` passes | none | none | Not run: parent worker runs it in parallel (instruction) |

## Focused test execution

Command:

`cd web && npx ng test --watch=false --include src/app/features/capture/capture-dialog.spec.ts`

Result:

Pass (1 file, 82 tests passed). Also `npx prettier --check` and `npx eslint` on the spec file: clean.

## Full test execution

Command:

`cd web && npm run check`

Result:

Not run: the parent worker runs it in parallel, as instructed.

## .taskcheck

Result:

Not run: parent worker's responsibility for this task (instructed not to run the full check).

## Bugs found

None. No production defect was found for the reviewed scope.

## Coverage

Status: verified (for the capture dialog files; xlf and scss are not executable and are excluded).

Metric: whole-file coverage of task-changed production files, from the focused capture-dialog spec only (pre-existing tests in that spec count too).
Changed-line coverage: measured from `coverage-final.json` statement maps intersected with added/modified lines of the task diff. `capture-dialog.ts` changed executable lines 192, 241-248: all hit (192: 47 hits; `savedMessage` 28 calls); the `switch` at line 241 has all 3 cases hit (NEXT 4, WAITING 2, default 22). `capture-dialog.html` changed lines 88-89 (`@else if (p.list === 'NEXT')` and the chip) and 104-108 (hint): all hit (line 89: 3 hits). Line 15 (import) is not executable.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-capture-next-token; base c7c9d635cdd30bf4b19dd947e44a16f3b42dde35; HEAD 001647d386b1ee61d60cb9111fc439181f6e4abb; ownership from the parent worker's prompt and `git diff --stat c7c9d635c 001647d38`, which matches the task's touches.
- Source/test snapshot identifier (including uncommitted inputs): sha256 `capture-dialog.ts` 39a6403a2a0440885fdf09279eb00ec18423fded6bceb892ab21835fc01d873a, `capture-dialog.html` 264275a88ecabb5d37f7b0a97fed4b7853bb26456149c5b1b1ff85a37b11cee0, `capture-dialog.spec.ts` (with new tests) bf31169383fa963550675348c88fa83ce0876387e4eebd84f4c37a28ac67e476; identical before and after the run.
- Exact included files; renamed/deleted/excluded files and reasons: included `web/src/app/features/capture/capture-dialog.ts`, `web/src/app/features/capture/capture-dialog.html` (source-mapped template). Excluded: `capture-dialog.scss` (style only, one colour rule), `web/src/locale/messages.xlf`, `web/src/locale/messages.de.xlf` (translation data, not executable). No renames or deletions.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with `@vitest/coverage-v8` 5.0.5; `npm run coverage -- --include src/app/features/capture/capture-dialog.spec.ts` in `web/`; only the capture-dialog spec.
- Run start/completion time and exit status: started 2026-11-29 12:00:21 +01:00, reports written 12:00:23 +01:00; exit status 0, 82 tests passed.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` (sha256 b20ff935337f55fcf44ccff05b2ec1962f0cf0a2e9cc1dda194e7adb7e5f2cff), `web/coverage/web/coverage-summary.json` (sha256 4317edb23135d8601890c28376cffe2679735ed32b5d9cc37c29597b5b9312dc), `web/coverage/web/lcov.info`.
- Evidence outputs are fresh and inputs stayed unchanged: report files are timestamped by this run (12:00:23) and Vitest rewrites `coverage/`; source hashes unchanged after the run.
- Final run after latest test additions and production fixes: yes (all test additions included; no production fixes were made).

Values below use covered/total (percentage).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/capture/capture-dialog.ts` | 115/115 (100%) | 72/73 (98.63%) | 33/33 (100%) | 93/93 (100%) |
| `web/src/app/features/capture/capture-dialog.html` | 180/181 (99.44%) | 35/36 (97.22%) | 14/14 (100%) | 115/115 (100%) |
| Aggregate (summed counters, both files) | 295/296 (99.66%) | 107/109 (98.17%) | 47/47 (100%) | 208/208 (100%) |

Excluded from the aggregate: `capture-dialog.scss`, `messages.xlf`, `messages.de.xlf` (not executable). No scoped executable file is unmeasured.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `capture-dialog.ts:175` binary-expr branch 1 (`job.result()?.id ?? []` fallback) | attachment id collection, not changed by this task | Left uncovered: outside task scope |
| `capture-dialog.html:133/144` `@case ('cancelled')` file status | attachment upload status, not changed by this task | Left uncovered: outside task scope |

## Unable to test

- German rendering of the chip and messages ("Nächste", "In Nächste Aktionen erfasst: ...") is not exercised by unit tests (they run in the source locale). Translations were checked by inspection; `npm run build:de` / `npm run check` by the parent validates completeness. No follow-up needed beyond that.
- That the saved task actually lands in Next Actions is server behavior (dependency task `gtd-capture-next-token`); the web tests mock the capture response. An end-to-end check against the real server was not run (not requested; slow suites are outside this scope).

## Summary

Tests and task-scoped coverage are sufficient; no production defects found.
