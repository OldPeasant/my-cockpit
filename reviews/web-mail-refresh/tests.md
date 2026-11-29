# Test Report

Date: 2026-11-29

Task: web-mail-refresh - Web mail: Refresh button and automatic check of stale folders

Scope: round 2, final code. Base 731fa62e9a9c1c4fc64879978eff5a91b381a730; task commits 4b6200073
(implementation), c959b20cf (format), 8561902cd (tests round 1), 425154cf9 (fixes for review findings).
The parent named the fix commit 1e010c012; `git diff 1e010c012 425154cf9` only touches
`tasks/web-mail-refresh.md`, so the code is the same. During this round HEAD moved to
47c8b9132ce4bcd01c7270e696477c42f3b49ce3 ("code review round 2"), which only changes
`reviews/web-mail-refresh/review.md`; the measured code is identical. Scope command:
`git diff --name-only 731fa62e9..HEAD -- web/src`. Working tree clean (no test files changed in this round).

Requirements:
- `tasks/web-mail-refresh.md` acceptance criteria 1-4 and the three recorded assumptions (failures and spinning
  for the automatic check, All inboxes interpretation, no reload/report for a list no longer shown, Refresh
  disabled during search)
- `reviews/web-mail-refresh/fixes.md` (CR-1/TW-1 queued check, CR-2 reload vs refresh, CR-3 disabled during
  search, CR-4 aria-disabled and focus)
- `api/openapi.yaml` folder sync and all-Inboxes sync (200/202, failures)
- `docs/ARCHITECTURE.md` "Coverage"; parent instructions (no Gradle, edit tests only)

## Test files changed

- None in round 2. The task's test files (changed in round 1 and by the fixer) are
  `web/src/app/features/mail/list/mail-list-page.spec.ts`, `web/src/app/features/mail/list/mail-list-sync.spec.ts`
  and `web/src/app/features/mail/list/mail.service.spec.ts`.

## Tests added or updated

Count: 0 in round 2. I reviewed the fixer's test changes against the final code and found no real gap
for the four behaviours the parent named (details below), so I added nothing, to keep the parallel review fresh.

Round 1 added 44 tests; the fixer added 13 (page: keeps focus while busy, disabled during search,
loads a failed list anew, no failure report for a list no longer shown, drops the waiting check of a left list;
sync: queued check runs when the running one ends, waiting check dropped on search, no second check of a
reopened list, reload instead of refresh in 3 cases, no reload of a search, no failure report for a list no
longer shown). The fixer changed the round-1 assertions on native `disabled` while running to the `busy()`
helper (aria-disabled true and native disabled false). That follows the changed requirement (CR-4) and is
stricter, not weaker.

Review of the final behaviour against the tests:

- Queued automatic check (`mail-list-sync.ts` 73-93, `finally` 59-65): page "checks a stale folder opened while
  the check of the previous one still runs" (the round-1 TW-1 regression test, unchanged, now passes) and "drops
  the waiting check of a list left before the running check ended"; sync "a stale list opened while another
  check runs is checked when that one ends" (also asserts the old result does not reload the new list), "drops
  the waiting check when a search is shown, and decides again once it ends", "does not check a list again that
  is reopened while its own check runs".
- Reload vs refresh (`reloadList`, 101-105): sync it.each "loads the list anew after the check when it has not
  loaded yet / could not be loaded / shows an error after a later failure" (reload once, refresh never) and
  "reloads the list when the check finished on the shown folder" (refresh once with a loaded list; would fail if
  reload were always used); page "loads a list that could not be loaded anew after the check" (first page
  requested again without cursor, error gone).
- Refresh disabled during search: page "is disabled while a search is shown, and enabled again once it is
  cleared" (native disabled, click starts no sync, after clearing a click syncs); the page `refresh()` guard is
  branch-covered.
- aria-disabled while running, keeping focus: page "is busy (aria-disabled, still focusable) and spinning while
  the check runs, and enabled again after it" (second click ignored) and "keeps the keyboard focus on the button
  while the check runs" (focus stays through the click and after a 202).

## Requirement coverage

Command for all rows (from `web/`, run as `npm --prefix web run test:ci -- --include='src/app/features/mail/list/*.spec.ts'`,
which is `ng test --watch=false --include='src/app/features/mail/list/*.spec.ts'`):

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 button: icon, accessible name and tooltip "Refresh" | page "is an icon button named and titled Refresh, enabled while nothing is checked" | as above | Pass |
| AC1 spinning and busy while the check runs (aria-disabled, focus kept), enabled after | page "is busy (aria-disabled, still focusable) and spinning ...", "keeps the keyboard focus on the button while the check runs"; sync "ignores a second refresh while one runs" | as above | Pass |
| AC1 folder sync per folder, all-Inboxes sync for "All inboxes" | page "checks folder inbox-1 / proj-1 with the folder sync", "checks every Inbox at once for All inboxes"; service sync tests | as above | Pass |
| AC1 reload after success keeping cursor, selection and scroll; a failed or unloaded list loads anew | page "reloads the list keeping the cursor, the selection where it still exists and the scroll position", "loads a list that could not be loaded anew after the check"; sync reload/refresh tests | as above | Pass |
| AC1 202: list as is, change event reloads | page "202 (still running): shows the list as it is, and the change event reloads it"; sync "does not reload on 202 ..."; service 202 tests | as above | Pass |
| AC2 stale (more than 60 s or unknown) checked once in background, cached list shown | page automatic-check tests; sync 60 s boundary it.each, unreadable timestamp, waits for folders | as above | Pass |
| AC2 not for fresh folders; Inbox only when stale; All inboxes only when some Inbox is stale | page "does not check a folder checked less than 60 s ago", Inbox and All inboxes tests; sync All inboxes tests | as above | Pass |
| AC2 stale list opened while another check runs is checked once that ends (TW-1 / CR-1) | page "checks a stale folder opened while the check of the previous one still runs", "drops the waiting check of a list left ..."; sync queued-check tests | as above | Pass |
| AC2 no check while a search is shown; Refresh disabled during search | page "no check while a search is shown; it runs once the search is cleared", "is disabled while a search is shown ..."; sync "does not check while searching ...", "drops the waiting check when a search is shown ...", "does not reload a search shown when the check ends" | as above | Pass |
| AC3 failure shows the server reason, cached list stays; All inboxes names failed accounts | page failures tests; sync "shows the ApiError reason, else a generic message ...", "names an account it does not know generically"; service rejection tests | as above | Pass |
| Assumption: a check for a list no longer shown neither reloads nor reports | page "does not report the failure of a check for a list no longer shown", "does not reload the list of another folder opened meanwhile"; sync "reports no failure of a check for a list no longer shown" | as above | Pass |
| AC4 Vitest tests cover the listed cases; `cd web && npm run check` passes | all of the above; parts of `npm run check` run separately: `npm run lint`, `npm run test:ci` (full). `api:check`, `e2e:typecheck` and `ng build` not run by me (the fixer reports a full `npm run check` run on this code in fixes.md) | `npm run lint`, `npm run test:ci` | Pass (lint, full tests); rest Not run by me: the parent runs the full check |

## Focused test execution

Command:

`npm --prefix web run test:ci -- --include='src/app/features/mail/list/*.spec.ts'` (equals `npx ng test --watch=false --include='src/app/features/mail/list/*.spec.ts'` from `web/`)

Result:

Pass: 10 files, 601 tests passed (2026-11-29T17:24:59Z).

Lint and format:

- `npm --prefix web run lint` (`ng lint --max-warnings=0`) -> "All files pass linting."
- `prettier --check web/src/app/features/mail/list` -> "All matched files use Prettier code style!"

## Full test execution

Command:

`npm --prefix web run test:ci` (`ng test --watch=false`), and the full suite again inside `npm run coverage`

Result:

Pass: 203 files, 5243 tests passed, exit 0 (finished 2026-11-29T17:28:03Z). The coverage run also passed
all 203 files and 5243 tests.

## .taskcheck

Result:

Not run: `sh scripts/check.sh` runs Gradle for server and android, and the parent told me not to run Gradle.
Its web part (lint and unit tests) passed above.

## Bugs found

None in round 2. TW-1 from round 1 (automatic check of a stale folder skipped while another folder's check
runs) is fixed in 425154cf9: its regression test passes unchanged.

## Coverage

Status: verified (fresh run of the project command on the final code, exit 0).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured separately with `.tmp/wmr-changed-lines-r2.cjs` on the provider's
source-mapped `coverage-final.json`: statements and branches whose start line is a line added in
`git diff -U0 731fa62e9..HEAD` for the five files. Result: 65/65 executable changed lines covered, 75/77
changed branches covered. The two missed branches are not task behaviour gaps (see the gap table).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-mail-refresh; base
  731fa62e9a9c1c4fc64879978eff5a91b381a730 (from the parent); measured code at 425154cf9dbd7c58ec0be71ca8abee781c94d569,
  code-identical to the named 1e010c012 and to the later HEAD 47c8b9132 (both differ only in tasks/ or reviews/);
  scope from `git diff --name-only 731fa62e9..HEAD -- web/src`.
- Source/test snapshot identifier (including uncommitted inputs): no uncommitted inputs. sha256 before and after
  the runs: mail-list-sync.ts 72c502d836068613005b8cbe3725dd716b4e92afbac5e050825556490212b14f, mail-list-page.ts
  387bf271e1168cbd6e64126125befa458f2443d511bc0838db8eba3c3adf35a0, mail-list-page.html
  98ff214e1e3016bff1a9429a8e1c25addfcc93a6d4ebfa759827185bc6ab14b1, mail-list-page.spec.ts
  701cb7573b5476a90b9fd5c54854ef4ee03372ed5a2be4bff7b4b13285960c1b, mail-list-sync.spec.ts
  ade62f8cbf98904866ccaada00a001570ef24f91e4c06879853fc76a0353c9c2, mail.service.spec.ts
  77c0424094ed4d45a646dbf1c571bce1f03594c650b2ffb1265fecba7396f631.
- Exact included files; renamed/deleted/excluded files and reasons: included mail-folders-store.ts,
  mail-list-page.ts, mail-list-sync.ts, mail-testing.ts (test double, not a spec) and mail.service.ts in
  `web/src/app/features/mail/list/`. Excluded: mail-list-page.html (template, not instrumented by v8; covered
  by the page tests), mail-list-refresh.scss (style) and `web/src/locale/messages.xlf`, `messages.de.xlf`
  (translations). No renames or deletions. All five included files are present in the report.
- Provider/version, command, working directory, and test selection: Vitest 5.0.5 with @vitest/coverage-v8 5.0.5
  through the Angular unit-test builder; `npm --prefix web run coverage` (the script runs in `web/`:
  `ng test --watch=false --coverage` with text-summary, json-summary, json and lcov reporters); all 203 spec files.
- Run start/completion time and exit status: 2026-11-29T17:25:08Z to 17:26:14Z, exit 0; 5243 tests passed.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` sha256
  6b350e4a6dd419a384524c5a9694bc6a0d7cde4ef42cebecc0f2b44d74e0ec88, `web/coverage/web/coverage-summary.json`
  sha256 dee21782f6a19315cf89776ef9a8241e71c56f78d655abe3038460d142036505 (both written 18:26 local, 17:26Z, by this run;
  the round-1 hashes differ).
- Evidence outputs are fresh and inputs stayed unchanged: yes (Vitest rewrites `coverage/`; file hashes equal
  before and after; HEAD moved only by a reviews-only commit).
- Final run after latest test additions and production fixes: yes. It ran after the fix commit and the fixer's
  tests; this round added no tests.

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/mail/list/mail-list-sync.ts` | 68/68 (100%) | 65/66 (98.48%) | 11/11 (100%) | 50/50 (100%) |
| `web/src/app/features/mail/list/mail.service.ts` | 51/51 (100%) | 37/38 (97.36%) | 20/20 (100%) | 45/45 (100%) |
| `web/src/app/features/mail/list/mail-list-page.ts` | 302/303 (99.66%) | 209/217 (96.31%) | 74/75 (98.66%) | 254/254 (100%) |
| `web/src/app/features/mail/list/mail-folders-store.ts` | 113/113 (100%) | 79/80 (98.75%) | 45/45 (100%) | 92/92 (100%) |
| `web/src/app/features/mail/list/mail-testing.ts` | 35/39 (89.74%) | 15/16 (93.75%) | 21/23 (91.3%) | 30/32 (93.75%) |
| Aggregate (summed counters, these 5 files) | 569/574 (99.13%) | 405/417 (97.12%) | 171/174 (98.28%) | 471/473 (99.58%) |

Not in the aggregate: mail-list-page.html, mail-list-refresh.scss and the two locale files (excluded above).
No scoped file is missing from the report.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `mail-list-sync.ts:49` branch #1 | The fall-through after `if (!this.shows(folderId)) return;` on success | Provider artifact: the branch has an empty source location in the v8-to-istanbul mapping, and line 50 right after it runs 23 times in this report, so the path is executed (tests such as "reloads the list when the check finished on the shown folder" go through it). No test added |
| `mail-list-page.ts:58` branch #0 | Decorator metadata `if` emitted by the compiler on the `providers` line | Not task behaviour; left uncovered |
| `mail-list-page.ts:116,120,127,138,445,484,543,564` | Code from before this task (line numbers shifted by the fix) | Out of task scope |
| `mail.service.ts:223` branch #1 | Code from before this task (`list`); the new `syncFolder`/`syncInboxes` are fully covered | Out of task scope |
| `mail-folders-store.ts:47` branch #1 | Code from before this task (`accountById`); the new `inboxOf` is fully covered | Out of task scope |
| `mail-testing.ts:111,139,140` | Default arrow functions of the test double from before this task | Test double; left uncovered |

## Unable to test

- The spinning animation and the reduced-motion rule (`animation: none`, dimmed icon) in mail-list-refresh.scss:
  jsdom has no layout, animation or media queries; the tests check the `.spinning` class. A browser check would
  need Playwright, outside the given scope. No follow-up needed beyond the parent's judgement.
- Scroll position in a real browser: the tests use `document.body.scrollTop` as the existing scroll tests do.
- Real server answers (202 followed by a change event) are tested against the OpenAPI contract with
  HttpTestingController and the FakeEvents double, not a running server.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. The final code (queued automatic
check, reload vs refresh, Refresh disabled during search, aria-disabled while running with focus kept) is
covered by the round-1 and fixer tests; no tests were added in round 2. The focused run (601), the full web suite
(5243), lint and prettier pass; every executable changed line is covered.
