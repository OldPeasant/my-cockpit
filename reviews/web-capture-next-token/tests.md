# Test Report

Date: 2026-11-29

Task: web-capture-next-token - Web capture: preview the >next token

Scope: round 2, final code. Task commits c7c9d635cdd30bf4b19dd947e44a16f3b42dde35..27329fcba413bf6bceb366afabfbae3c5b790233 on branch main (HEAD = 27329fcba413bf6bceb366afabfbae3c5b790233). Code commits: 24687ee37 (implementation), a7ddc005a (round-1 tests), 27329fcba (fixes CR-1..3 from `reviews/web-capture-next-token/fixes.md`: button label follows the previewed list, "Next actions" casing, German quotes). Production files: `web/src/app/features/capture/capture-dialog.{ts,html,scss}`, `web/src/locale/messages.xlf`, `web/src/locale/messages.de.xlf`. Working tree at measurement: no uncommitted source or test changes (only the parent's unrelated edit of `reviews/web-capture-next-token/review.md`).

Requirements:
- `tasks/web-capture-next-token.md` acceptance criteria
- `reviews/web-capture-next-token/review.md` findings CR-1..3 and `fixes.md` (what the fix commit promises)
- `docs/ARCHITECTURE.md` "Coverage"; parent worker instructions (add tests only for a real gap)

## Test files changed

None in round 2. The fix commit 27329fcba already updated `web/src/app/features/capture/capture-dialog.spec.ts`; this round reviewed those tests and found no remaining gap.

## Tests added or updated

Count: 0 (round 2).

Reviewed tests that cover the fix commit:
- `labels the save button with the Inbox while the preview is pending or failed` (new in 27329fcba): label stays "Save to Inbox" before the debounce and after a 500 preview response.
- Button label assertions added to `shows a Next chip instead of Inbox for a >next token` ("Save to Next actions"), the Waiting preview test ("Save to Waiting for") and `switches the chip back to Inbox when >next is removed` ("Save to Inbox").
- Casing: `names Next actions in the saved feedback when the task landed there`, `Shift+Enter names the list of each saved capture in its feedback`, `savedMessage` cases, and `lists >next next to ^name in the syntax hint` (now also checks "for Next actions.").
- Read later precedence over the list label was not given a new test. Read later is offered only for a single URL, and a text with `>next` or `^name` is not a single URL, so the two conditions cannot both hold. The existing Read later tests still pass.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: with `>next` the preview shows a "Next" text chip instead of "Inbox" | `shows a Next chip instead of Inbox for a >next token`, `shows the Next chip as text in place of Inbox, followed by the other tokens`, `switches the chip back to Inbox when >next is removed` | `npm --prefix web test -- --watch=false --include src/app/features/capture/capture-dialog.spec.ts` (runs `ng test` in `web/`) | Pass |
| AC1: German chip text "Nächste" | translation unit `capture.next` in `messages.de.xlf` (inspected); unit tests run in the source locale | none | Not run: no German-locale unit test in the project; `npm run check` builds the locales |
| AC1: saved task lands in Next Actions | server behavior (dependency `gtd-capture-next-token`); web tests mock the capture response | none | Not testable in the web unit suite |
| AC1: "Saved" feedback names the list | `names Next actions in the saved feedback when the task landed there`, `names Waiting for in the saved feedback when the task landed there`, `Shift+Enter names the list of each saved capture in its feedback`, `savedMessage` (NEXT, WAITING, INBOX, verbatim title) | same focused command | Pass |
| CR-1 fix: primary button names the previewed list | `shows a Next chip instead of Inbox for a >next token`, Waiting preview test, `switches the chip back to Inbox when >next is removed`, `labels the save button with the Inbox while the preview is pending or failed` | same focused command | Pass |
| CR-2 fix: "Next actions" casing | saved-feedback tests, `savedMessage` cases, syntax hint test | same focused command | Pass |
| CR-3 fix: German quotes for Waiting for | inspected `messages.de.xlf`: `capture.savedWaiting` and `capture.saveWaiting` targets use „Warten auf“ | none (inspection) | Not run as a test: translation data |
| AC2: syntax hint lists `>next` next to `^name` | `lists >next next to ^name in the syntax hint` | same focused command | Pass |
| AC3: new strings in `messages.xlf` / `messages.de.xlf` | inspected: `capture.next`, `capture.saveNext`, `capture.saveWaiting`, `capture.savedNext`, `capture.savedWaiting`, `capture.syntaxHint` all have German targets | none (inspection) | Not run as a test |
| AC3: unit tests cover chip and saved-to text | all of the above | same focused command | Pass |
| AC3: `cd web && npm run check` passes | none | none | Not run: parent worker instructed not to run it |

## Focused test execution

Command:

`npm --prefix web test -- --watch=false --include src/app/features/capture/capture-dialog.spec.ts` (equivalent to `cd web && npx ng test --watch=false --include src/app/features/capture/capture-dialog.spec.ts`; compound `cd` commands are not permitted in this environment)

Result:

Pass (1 file, 83 tests passed, started 2026-11-29 12:03:52 +01:00).

## Full test execution

Command:

`cd web && npm run check`

Result:

Not run: the parent worker instructed not to run it.

## .taskcheck

Result:

Not run: the parent worker's responsibility (instructed not to run the full check).

## Bugs found

None. No production defect was found in the final code.

## Coverage

Status: verified for the executable capture dialog files. The xlf files and the scss file are not executable and are excluded.

Metric: whole-file coverage of task-changed production files, from the focused capture-dialog spec only (older tests in that spec count too).
Changed-line coverage: lcov `DA` lines (source-mapped by v8) intersected with the added lines of `git diff -U0 c7c9d635c 27329fcba`. `capture-dialog.ts`: 5/5 changed executable lines hit (added lines 15, 47-49, 166-167, 194, 241-252; the rest are imports, comments or not instrumented). `capture-dialog.html`: 3/3 changed executable lines hit (added lines 88-89, 106-107, 204-207). Changed-branch coverage was not computed separately. All branch misses in these files are on unchanged lines (see below).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-capture-next-token; base c7c9d635cdd30bf4b19dd947e44a16f3b42dde35; HEAD 27329fcba413bf6bceb366afabfbae3c5b790233; ownership from the parent worker's prompt and `git log c7c9d635c..27329fcba` (task commits only, plus tasks/heartbeat commits), and the file list matches the task's touches.
- Source/test snapshot identifier (including uncommitted inputs): committed tree 27329fcba with no uncommitted source or test changes; sha256 `capture-dialog.ts` fa9c73d4395d2871d3df0c8ed232f480aba71a817ed537dbb1413973d5fec50e, `capture-dialog.html` 7e1e8ed824ffd27ac487a66d6e7109da6a20880f43b765aeb0ff557822d451bf, `capture-dialog.spec.ts` 4caba1975fd9e33bba1d4857d27400600aa1a2a30a3ebf9b1fba7e4d982cf7a8.
- Exact included files; renamed/deleted/excluded files and reasons: included `web/src/app/features/capture/capture-dialog.ts` and `web/src/app/features/capture/capture-dialog.html` (source-mapped template). Excluded: `capture-dialog.scss` (one colour rule, not executable), `web/src/locale/messages.xlf`, `web/src/locale/messages.de.xlf` (translation data). No renames or deletions.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with `@vitest/coverage-v8` (v8); `npm --prefix web run coverage -- --include src/app/features/capture/capture-dialog.spec.ts` (the `coverage` script runs in `web/`); only the capture-dialog spec.
- Run start/completion time and exit status: started 2026-11-29 12:04:00 +01:00, reports written 12:04:01 +01:00; exit status 0, 83 tests passed.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` (sha256 6de15bcde702127463075fa0550b605bbc2890c4310e9b3ac97d5373a10ac0dc), `web/coverage/web/coverage-summary.json` (sha256 52644b01d764c7375e60e1e875269138710e71c00338abbc7f35d332eabdfc44), `web/coverage/web/lcov.info`.
- Evidence outputs are fresh and inputs stayed unchanged: the report files have this run's timestamp (12:04:01), Vitest rewrites `coverage/`, and the working tree had no source or test changes before or after the run.
- Final run after latest test additions and production fixes: yes. It measures the final code commit 27329fcba, including the CR-1..3 fixes. Round 2 added no tests.

Values below use covered/total (percentage).

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/capture/capture-dialog.ts` | 115/115 (100%) | 72/73 (98.63%) | 33/33 (100%) | 93/93 (100%) |
| `web/src/app/features/capture/capture-dialog.html` | 184/185 (99.46%) | 35/36 (97.22%) | 14/14 (100%) | 117/117 (100%) |
| Aggregate (summed counters, both files) | 299/300 (99.67%) | 107/109 (98.17%) | 47/47 (100%) | 210/210 (100%) |

Excluded from the aggregate: `capture-dialog.scss`, `messages.xlf`, `messages.de.xlf` (not executable). Every executable file in scope was measured.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `capture-dialog.ts:177` binary-expr branch 1 (`job.result()?.id ?? []` fallback) | attachment id collection; this task did not change it | Left uncovered: outside task scope |
| `capture-dialog.html:133` cond-expr branch 0 and statement at line 144 (attachment upload status rendering) | attachment upload status; this task did not change it | Left uncovered: outside task scope |

## Unable to test

- German rendering of the chip, button label and messages ("Nächste", "In Nächste Aktionen speichern", „Warten auf“) is not covered by unit tests, because they run in the source locale. The translations were checked by reading the file. The parent's `npm run check` (locale build) checks that every unit has a translation. No other follow-up is needed.
- Whether the saved task actually lands in Next Actions is server behavior (dependency `gtd-capture-next-token`). The web tests mock the capture response. No end-to-end run against the real server was done (not requested).

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. No additional tests were needed for the final code in round 2.
