# Test Report

Date: 2026-12-16

Task: web-high-prio-badge - Web high prio badge and capture preview

Scope: task commit 456e83e54 on base 3c6016909be23a8eac503ff3b949efece3b7a785 (`git diff 3c6016909..456e83e54`). HEAD at measurement was 9ac73a66c66df21c00a02411709cf04f3d3acf02, which only adds `reviews/web-high-prio-badge/review.md` on top of the task commit (no code change). Uncommitted inputs: only the test files listed below.

Requirements:
- `tasks/web-high-prio-badge.md` acceptance criteria and recorded assumption (0 days reads "High prio · today" / "Hohe Priorität · seit heute"; the task row shows the badge only when `highPrioSince` is set)
- SPEC.md §5.3 "High prio display", §4.5 (via the task text)
- docs/ARCHITECTURE.md "Coverage"; existing spec conventions in `web/src`

## Test files changed

- `web/src/app/features/gtd/ui/high-prio-badge.spec.ts`
- `web/src/app/features/gtd/ui/task-row.spec.ts`
- `web/src/app/features/gtd/task-detail/task-detail.spec.ts`
- `web/src/app/features/gtd/lists/list-pages.spec.ts`
- `web/src/app/features/gtd/projects/projects-pages.spec.ts`

## Tests added or updated

Count: 13 added (existing tests of the implementer kept unchanged)

- high-prio-badge.spec.ts: "uses the plural from 2 days on and never a negative age"; "updates the age when today changes and hides again when the flag time is cleared" (null and empty string); "defaults today to the local date of the browser"; German: "renders the German label in the badge"; German: "matches the targets in messages.de.xlf" (reads the real xlf file, so the hard-coded German test translations cannot drift from the shipped ones; also checks `capture.highPrio` = "Hohe Priorität").
- task-row.spec.ts: "shows no badge for a leftover flag time without the flag, nor a flag without its time"; "counts the badge age to the today of the row and shows the text, not only a color".
- task-detail.spec.ts (describe "high prio badge"): icon + text + age (12 days); shown for a done task (1 day); no badge without the flag; badge appears and disappears when the flag changes elsewhere (change event reload).
- list-pages.spec.ts (Logbook): "shows the high prio badge with its age on a done high prio task" (only on the flagged row).
- projects-pages.spec.ts (detail): "shows the high prio badge with its age on a high prio task of the project".

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: icon plus text "High prio" and age, not color only | HighPrioBadge "shows an icon plus the text label...", "updates the age when today changes...", "defaults today..."; TaskRow "counts the badge age to the today of the row..." | focused `ng test` command below | Pass |
| AC1: German "Hohe Priorität" | HighPrioBadge "in German" (label, rendered badge, xlf targets); `messages-de.spec.ts` (xlf consistency) | focused `ng test` command below | Pass |
| AC1: every task list (shared task row) | TaskRow "shows the high prio badge with its age first...", "shows no high prio badge while the flag is off", "shows no badge for a leftover flag time..." | focused `ng test` command below | Pass |
| AC1: project detail | Projects views detail "shows the high prio badge with its age on a high prio task of the project" | focused `ng test` command below | Pass |
| AC1: task detail | TaskDetail "high prio badge" (4 tests) | focused `ng test` command below | Pass |
| AC1: Logbook | GTD list pages Logbook "shows the high prio badge with its age on a done high prio task"; TaskRow done-task case | focused `ng test` command below | Pass |
| AC2: capture preview shows `!!` from CapturePreviewResponse.highPrio | CaptureDialog "shows !! as a high prio token after the list, and none without the flag" (implementer's test, reviewed, kept) | focused `ng test` command below | Pass |
| AC3: unit tests for badge label, age 0/1/n days, de translation | HighPrioBadge "words the age for 0, 1 and n days", "counts calendar days...", "uses the plural from 2 days on...", German tests | focused `ng test` command below | Pass |
| AC3: `cd web && npm run check` and `sh scripts/check.sh` pass | none (parent runs them) | not run by test-writer | Not run: the parent worker runs the full check (it includes Gradle, which this helper was told not to run); the full web unit suite did run and pass under `npm run coverage` |
| AC1 visual quality / frontend-design use | none | none | Not testable by unit tests (visual design and process requirement) |

## Focused test execution

Command (from `web/`):

`npx ng test --watch=false --include src/app/features/gtd/ui/high-prio-badge.spec.ts --include src/app/features/gtd/ui/task-row.spec.ts --include src/app/features/gtd/task-detail/task-detail.spec.ts --include src/app/features/capture/capture-dialog.spec.ts --include src/app/features/gtd/lists/list-pages.spec.ts --include src/app/features/gtd/projects/projects-pages.spec.ts --include src/locale/messages-de.spec.ts`

Result:

Pass - 7 files, 379 tests passed.

Lint of the changed spec files: `npx prettier --check` (after `--write` on high-prio-badge.spec.ts) and `npx eslint` on the 5 files -> clean.

## Full test execution

Command:

`cd web && npm run coverage` (the whole web Vitest suite with coverage)

Result:

Pass - 204 files, 5299 tests passed, exit 0.

Server and Android suites: not run (no server or Android change in this task; Gradle not run by instruction).

## .taskcheck

Result:

Not run by the test-writer (`scripts/check.sh` runs Gradle; the parent worker runs it before `done`).

## Bugs found

None.

Observation (not a defect): `task-detail.html` renders `app-high-prio-badge` when `task()?.highPrio` is true, while `task-row.html` requires both `highPrio` and `highPrioSince`. If the server ever sent `highPrio: true` without `highPrioSince`, task detail would render an empty badge host (the badge itself shows nothing without `since`), so nothing visible differs. Left to the parent/reviewer.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: `high-prio-badge.ts` is a new file, so its changed-line coverage equals its whole-file line coverage (20/20). The `.ts` changes in `task-row.ts`, `task-detail.ts` and `index.ts` are imports, component `imports` arrays, a doc comment and a re-export only: no executable changed lines. Template (`.html`) changes are not instrumented by the v8 provider; their behavior is covered by the DOM tests listed above, but no line counters exist for them.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-high-prio-badge; base 3c6016909be23a8eac503ff3b949efece3b7a785; HEAD 9ac73a66c66df21c00a02411709cf04f3d3acf02; task commit 456e83e54 given by the parent and confirmed by `git log 3c6016909..HEAD` (456e83e54 code, 9ac73a66c review report only).
- Source/test snapshot identifier (including uncommitted inputs): `git diff | sha256sum` = 8a0ef037140eb272a56e8fa6e2f138b8c9c459a6d2b7c0ebe0eb8cb7179ceece (the 5 test files), identical before and after the run; production file sha256 checked with `sha256sum -c` after the run: all OK (high-prio-badge.ts 6e06130c..., task-row.ts 53fb9baf..., task-detail.ts bdf233c0...).
- Exact included files: `web/src/app/features/gtd/ui/high-prio-badge.ts`, `web/src/app/features/gtd/ui/task-row.ts`, `web/src/app/features/gtd/task-detail/task-detail.ts`. Excluded: `web/src/app/features/gtd/ui/index.ts` (pure re-export barrel, not present in the v8 report: no executable statements); `.html` templates, `.scss` and `web/src/locale/*.xlf` (not instrumented by the provider; xlf checked by `messages-de.spec.ts` and the new xlf target test); `*.spec.ts` (tests). No renamed or deleted files.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with `@vitest/coverage-v8` via `@angular/build:unit-test`, `npm run coverage`, working directory `web/`, whole web suite.
- Run start/completion time and exit status: started 2026-12-16 20:46:06 +01:00, reports written 20:47:00 +01:00, exit 0.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` sha256 41aa2ab4bb678b1f3cf9fd9d55c047cfbfe63186326ab06ae65c3f11b6f44a03; `web/coverage/web/coverage-summary.json` sha256 f6f79492c799c908c2fbf2f7a064f2e4abbc0fe1e70855dccb34e1de46cf2fbc; `lcov.info`.
- Evidence outputs are fresh and inputs stayed unchanged: yes (report mtimes 20:46:59-20:47:00, after the run start; snapshot hashes unchanged).
- Final run after latest test additions and production fixes: yes for the test additions; no production fixes were made. If the fixer changes production code later, this coverage is stale.

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/gtd/ui/high-prio-badge.ts` | 26/26 (100%) | 19/19 (100%) | 4/4 (100%) | 20/20 (100%) |
| `web/src/app/features/gtd/ui/task-row.ts` | 38/38 (100%) | 24/25 (96.00%) | 11/11 (100%) | 30/30 (100%) |
| `web/src/app/features/gtd/task-detail/task-detail.ts` | 401/406 (98.77%) | 248/266 (93.23%) | 77/77 (100%) | 333/333 (100%) |
| Aggregate (3 measured files; index.ts and templates excluded as above) | 465/470 (98.94%) | 291/310 (93.87%) | 92/92 (100%) | 383/383 (100%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `task-row.ts:28` branch 0 (class declaration) | compiler-emitted class/decorator branch, no task behavior | Justified gap: not reachable behavior |
| `task-detail.ts` statements 391, 446, 540, 555, 618 and 17 branches (203, 218, 250, 261, 293, 332, 370, 391, 395, 446, 520, 540, 555, 560, 618, 622, 106) | pre-existing task-detail logic (save/load/recurrence paths); this task changed only the import list of this file | Justified gap: outside this task's changed behavior; the new badge in the template is covered by 4 TaskDetail tests |

## Unable to test

- Visual appearance (M3 tertiary-container pill, icon look) and use of the frontend-design skill: not unit-testable; no follow-up from the test side.
- `npm run check` / `sh scripts/check.sh`: not run by this helper (Gradle excluded by instruction); the parent worker must run them for AC3.
- Template line coverage: the v8 provider does not instrument Angular templates; covered behaviorally only.

## Summary

Tests added and all validation passed (focused suite and full web unit suite with coverage); no production defects found. `npm run check` and `.taskcheck` remain for the parent worker.
