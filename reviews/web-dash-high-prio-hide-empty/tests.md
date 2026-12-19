# Test Report

Date: 2026-12-19

Task: web-dash-high-prio-hide-empty - Web: hide the High prio dashboard widget when empty

Scope: base `42832bb96397b05adc0c0f9467fedb3989e671d9` (claim commit) .. implementation commit
`0730476abb526dd8cc51e9a284c5cf97469f23da`, rebased by the parent to
`a60e0733b4b4749f23a0fe1739b29975977d8b5d` (HEAD at measurement; `git diff 0730476ab a60e0733b -- web`
is empty, so the production code is identical). Commits between base and HEAD other than the
implementation only touch `tasks/`. Uncommitted input: the updated test file
`web/src/app/features/dashboard/dashboard-page.spec.ts` (sha256 `aa4c4572...f886d3a`).

Requirements:
- `tasks/web-dash-high-prio-hide-empty.md` acceptance criteria
- SPEC.md §8.7 (as referenced by the task), `docs/ARCHITECTURE.md` "Coverage"
- Parent instructions (update the 6 broken tests, add tests for empty/loading/failure/customize/refresh)

## Test files changed

- `web/src/app/features/dashboard/dashboard-page.spec.ts`

## Tests added or updated

Count: 16 (6 updated, 10 added; the "says so when there are no high-prio tasks" test was replaced)

Updated to the new behavior:
- `shows every widget by default, each loading its own data without toasting errors` (High prio not rendered while loading)
- `moves a widget down from the customize panel; the first one cannot move up` (High prio flushed non-empty; asserts panel slot order, DOM order and PATCH body)
- `shows the default layout when the settings fail, without letting it be changed` (8 widgets while loading, 9 in default order once High prio has a task)
- `High prio widget > is shown right after Today by default when it has tasks`
- `High prio widget > shows a failure with a retry when %s` (3 cases; also asserts heading shown on error and widget hidden while the retry loads)
- `High prio widget > adds the widget, shown, to a stored layout saved before it existed` (asserts the summary loads, widget appears once it has tasks)

Added:
- `is not rendered at all when there are no high-prio tasks; the others keep their order` (no section, no heading id, grid has exactly 8 children, no "No high-prio tasks" / "High prio" text)
- `is not rendered while it loads, with no spinner of its own`
- `is not rendered when the server answers an empty list` (replaces the "No high-prio tasks" test)
- `disappears when a retry after a failure finds no high-prio tasks`
- `stays listed and checked in the customize panel while it is empty`
- `keeps its stored position when another widget moves while it is empty`
- `can be moved while empty; the new position is saved and used once it has tasks`
- `appears when a task is flagged elsewhere and disappears when it is unflagged` (TASK change events, real 300 ms debounce waited out)
- `appears and disappears after an SSE resync reloads the dashboard`
- `stays on screen when a reload after a change event fails`

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: 0 tasks -> widget not rendered (no heading/card/grid slot), others keep order | `is not rendered at all when there are no high-prio tasks; the others keep their order`, `is not rendered when the server answers an empty list`, `shows every widget by default...` | `cd web && npx ng test --watch=false --include src/app/features/dashboard` | Pass |
| AC1: "No high-prio tasks" text and `dashboard.highPrioNone` (en + de) removed | text asserted absent in the empty test; i18n units removed in diff (verified by reading the commit; `npm run check` builds with the locales) | `cd web && npm run check` | Pass |
| AC2: >= 1 task unchanged (list, order, badge, "N more", opens task) | existing `lists open high-prio tasks with title link, list name and age badge, in server order`, `shows five tasks and how many more there are`, `is shown right after Today by default when it has tasks` | `npx ng test --watch=false --include src/app/features/dashboard` | Pass |
| AC3: not shown while loading, no spinner | `is not rendered while it loads, with no spinner of its own`, `shows every widget by default...`, `shows the default layout when the settings fail...`, retry step in `shows a failure with a retry when %s` | same | Pass |
| AC3: load failure shows error with retry | `shows a failure with a retry when %s` (3 cases), `disappears when a retry after a failure finds no high-prio tasks` | same | Pass |
| AC4: customize panel lists High prio while empty; stored position kept | `stays listed and checked in the customize panel while it is empty`, `keeps its stored position when another widget moves while it is empty`, `can be moved while empty; the new position is saved and used once it has tasks`, `moves a widget down from the customize panel...` | same | Pass |
| AC5: appears/disappears on data refresh | `appears when a task is flagged elsewhere and disappears when it is unflagged`, `appears and disappears after an SSE resync reloads the dashboard`, `can be moved while empty; ...`, `stays on screen when a reload after a change event fails` | same | Pass |
| AC6: tests for empty/non-empty/loading/failure; `npm run check` and `sh scripts/check.sh` pass | all of the above | `cd web && npm run check`; `sh scripts/check.sh` | Pass |

## Focused test execution

Command:

`cd web && npx ng test --watch=false --include src/app/features/dashboard`

Result:

Pass (3 files, 108 tests). Before the test updates, the 6 tests listed above failed against the new
production code, as the parent reported; the new tests express required behavior that the pre-fix
template (`@for (id of visible())`) did not meet.

## Full test execution

Command:

`cd web && npm run check` (lint, unit tests, build)

Result:

Pass (exit 0; "All files pass linting."; 207 test files, 5452 tests passed; only pre-existing SCSS budget warnings in other features)

## .taskcheck

Result:

Pass (`sh scripts/check.sh` -> "== all checks passed", exit 0)

## Bugs found

None. No production defect was found for the acceptance criteria.

Observation (not a defect against the criteria, for the parent to judge): if every widget except
High prio is hidden and High prio is empty (or loading), `visible()` is non-empty but `rendered()` is
empty, so the dashboard shows a blank grid: neither widgets nor the "All widgets are hidden." /
"Choose widgets" hint (`dashboard-page.html` line 69 checks `visible().length`). The spec/task does
not define this case; no test was added for it.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not separately computed with a diff intersection tool. By inspection of the
per-file report, both scoped files have 0 uncovered statements/lines, so every executable changed
line is covered; the only uncovered branch on a line in the changed `highPrio` block is `174[1]`
(context line, unchanged).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: `web-dash-high-prio-hide-empty`; base `42832bb96397b05adc0c0f9467fedb3989e671d9`; measured HEAD `a60e0733b4b4749f23a0fe1739b29975977d8b5d`; task-owned implementation commit `0730476ab` (rebased as `a60e0733b`, identical `web/` content), files from `git show --stat` and parent instructions.
- Source/test snapshot identifier (including uncommitted inputs): HEAD `a60e0733b` + modified `dashboard-page.spec.ts` sha256 `aa4c457257f8e6aa6bedcb3be1e398b61795e092f21116091faa43203f886d3a`; `dashboard-page.ts` sha256 `dc8d61a4a70de6264223103d3257dea46d3fdb22031edd6417d4e0ca2d1cc46a`; `dashboard-page.html` sha256 `8e84cea0613d6316b5ee7c2268153f7986e07aea0e569aa56b98aadf76417d13`.
- Exact included files; renamed/deleted/excluded files and reasons: included `web/src/app/features/dashboard/dashboard-page.ts`, `web/src/app/features/dashboard/dashboard-page.html`. Excluded `web/src/locale/messages.xlf`, `web/src/locale/messages.de.xlf` (translation data, not executable). No renames or deletions.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 + `@vitest/coverage-v8` 5.0.5; `npm run coverage` in `web/`; full web unit suite.
- Run start/completion time and exit status: run 1 2026-12-19T14:48:05Z - 14:49:19Z (207 files / 5452 tests passed); run 2 (final, used for the numbers) completed 2026-12-19T14:50:47Z, exit 0.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` sha256 `621b843b8bc3b97dc2b0b6374220de94e71808a0b07f39719072b140555b9256` (mtime 2026-12-19T14:50:47Z), `web/coverage/web/coverage-summary.json`.
- Evidence outputs are fresh and inputs stayed unchanged: report mtime equals the run completion; the spec hash was identical before and after the run.
- Final run after latest test additions and production fixes: yes (no production fixes were made).

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/dashboard/dashboard-page.ts` | 44/44 (100%) | 21/22 (95.45%) | 20/20 (100%) | 35/35 (100%) |
| `web/src/app/features/dashboard/dashboard-page.html` | 351/351 (100%) | 78/91 (85.71%) | 7/7 (100%) | 216/216 (100%) |
| Aggregate (summed counters, both files; locale files excluded) | 395/395 (100%) | 99/113 (87.61%) | 27/27 (100%) | 251/251 (100%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `dashboard-page.ts:62` branch 0 | v8 artifact on the `@Component` decorator metadata (`providers`), unchanged code | Non-material, no test |
| `dashboard-page.html:174[1]` (`@if (prio.status === 'ready')` else) | Type-narrowing guard inside the outer ready branch; unreachable (outer `@if` already excludes loading/error) | Non-material, no test |
| `dashboard-page.html:111[1]`, `114[1]`, `195[1]`, `221[1]`, `251[1]`, `278[1]`, `287[1]`, `301[1]`, `335[1]`, `349[0]`, `359[1]`, `371[1]` | `@switch` default and the same unreachable ready guards of other widgets; pre-existing, outside this task | Non-material, outside task scope |

## Unable to test

- Visual absence of a grid gap (CSS layout) is checked only structurally (the grid has exactly the
  rendered widgets as children); no browser/visual test was run. Playwright is not part of this
  criterion's evidence and was not run.
- The en/de i18n unit removal is verified by reading the diff and by the passing build, not by a
  dedicated test.

## Summary

Tests added and all validation passed. No production defects found; one undefined edge case
(only High prio visible and empty -> blank dashboard without the "all hidden" hint) is noted for the
parent to decide on.
