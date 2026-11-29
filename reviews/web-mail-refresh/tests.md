# Test Report

Date: 2026-11-29

Task: web-mail-refresh - Web mail: Refresh button and automatic check of stale folders

Scope: task commits on top of base 731fa62e9a9c1c4fc64879978eff5a91b381a730, measured at HEAD
61d31713ce779113defe3044a8db17fc0eb053b4 (`git diff 731fa62e9..HEAD -- web`). The parent named the
task commits df5286949 and 1532e951a; after a rebase they are b54b08976 and 53a3e8b91. The code is
the same: `git diff 1532e951a..HEAD` only touches `reviews/web-mail-refresh/review.md` and
`tasks/web-mail-refresh.md`. The working tree is clean apart from the three test files below.

Requirements:
- `tasks/web-mail-refresh.md` acceptance criteria 1-4
- `api/openapi.yaml` `POST /api/v1/mail/folders/{id}/sync` and `POST /api/v1/mail/inboxes/sync` (200/202, `MailInboxesSyncResponse.failures`)
- `docs/ARCHITECTURE.md` "Coverage", AGENTS.md project notes
- Parent instructions (test locations, run command, no Gradle)

## Test files changed

- `web/src/app/features/mail/list/mail-list-page.spec.ts` (new describe block "refresh (checking against the mail server)"; the `folder()` helper takes an optional `lastSyncedAt`; new `secondsAgo()` helper)
- `web/src/app/features/mail/list/mail-list-sync.spec.ts` (new)
- `web/src/app/features/mail/list/mail.service.spec.ts` (new describe block "checking folders against the mail server")

## Tests added or updated

Count: 44 (23 in mail-list-page.spec.ts, 14 in mail-list-sync.spec.ts, 7 in mail.service.spec.ts). No existing test was changed. The `folder()` helper change is backwards compatible: `lastSyncedAt` stays undefined, which reads as "never checked".

## Requirement coverage

Command for all rows (from `web/`): `npx ng test --watch=false --include='src/app/features/mail/list/*.spec.ts'`

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 Refresh button: icon, accessible name and tooltip "Refresh" | page: "the button / is an icon button named and titled Refresh, enabled while nothing is checked" | as above | Pass |
| AC1 disabled and spinning while the check runs, enabled after it | page: "is disabled and spinning while the check runs, and enabled again after it" (also checks aria-busy, and that a second click starts no second check); sync: "ignores a second refresh while one runs" | as above | Pass |
| AC1 folder sync for a folder, all-Inboxes sync for "All inboxes" | page: "checks folder inbox-1 / proj-1 with the folder sync", "checks every Inbox at once for All inboxes"; service: "posts the folder sync silently: 200 is done", "posts the all-Inboxes sync silently and returns its failures" | as above | Pass |
| AC1 reload after success, keeping cursor, selection (where messages still exist) and scroll position | page: "reloads the list keeping the cursor, the selection where it still exists and the scroll position", "reloads All inboxes after the check", "does not reload the list of another folder opened meanwhile"; sync: "reloads the list when the check finished on the shown folder" | as above | Pass |
| AC1 202: list stays as it is, change event reloads it | page: "202 (still running): shows the list as it is, and the change event reloads it"; sync: "does not reload on 202, nor when another list is shown by then"; service: both "reads a 202 ... as still running" tests | as above | Pass |
| AC2 stale folder (older than 60 s or unknown) checked once in the background, cached list visible meanwhile | page: "checks a folder checked 2 minutes ago / never checked once, in the background, showing the cached list meanwhile" (a folders reload does not start it again); sync: 60 s boundary it.each (exactly 60 s: no check, 60 s + 1 ms: check), "treats an unreadable lastSyncedAt as unknown", "waits for the folders before deciding, then checks once", "does not check a folder it does not know" | as above | Pass |
| AC2 not for fresh folders | page: "does not check a folder checked less than 60 s ago", "an Inbox (live via IDLE) is checked only when it is stale too" | as above | Pass |
| AC2 "All inboxes" only when some Inbox is stale | page: "All inboxes: checks when some Inbox is stale", "All inboxes: no check when every Inbox is fresh, however old the other folders are"; sync: "an Inbox found by its reserved name counts too", "no check when every Inbox is fresh, or without accounts" | as above | Pass |
| AC2 opening another folder checks that one (once per opened list) | page: "checks again when another folder is opened, and when the first is opened again" | as above | Pass |
| AC2 a stale folder opened while the previous folder's check still runs is checked | page: "checks a stale folder opened while the check of the previous one still runs" | as above | Fail (TW-1) |
| AC2 no check while a search is shown | page: "no check while a search is shown; it runs once the search is cleared"; sync: "does not check while searching, and checks once the search ends" | as above | Pass |
| AC3 failure shows the server reason (ApiError userMessage), cached list stays | page: "failures / shows the server reason and keeps the cached list", "says the folder could not be checked on an error without a server reason", "the automatic check ... shows the server reason when it fails and keeps the cached list"; sync: "shows the ApiError reason, else a generic message, and ends running"; service: both "rejects a failed ... sync with the ApiError, without a toast" | as above | Pass |
| AC3 "All inboxes": failed accounts named by email address with detail | page: "All inboxes: names the accounts that failed by email address, with the reason", "reports failed accounts also while other checks still run (202)"; sync: "names an account it does not know generically"; service: "reads a response without failures (or without a body) as none failed" | as above | Pass |
| AC4 `cd web && npm run check` passes | not run as a whole: its `test:ci` step runs the full suite, which fails on TW-1 (see Full test execution); lint was run separately | see below | Not run: would fail on TW-1 until the production fix |

## Focused test execution

Command (from `web/`):

`npx ng test --watch=false --include='src/app/features/mail/list/*.spec.ts'`

Result:

Fail: 10 files, 588 tests, 587 passed, 1 failed (TW-1, "checks a stale folder opened while the check of the previous one still runs"). All other new and existing tests in the folder pass.

Lint and format of the touched files:

- `npx ng lint --max-warnings=0` -> "All files pass linting."
- `npx prettier --check` on the three spec files -> pass, after `prettier --write` on mail-list-page.spec.ts

## Full test execution

Command (from `web/`):

`npm run coverage` (the whole web Vitest suite with coverage, 2026-11-29T17:14:08Z to 17:15:13Z)

Result:

Fail (exit 1): 203 files, 5230 tests, 5229 passed, 1 failed (TW-1 only). Vitest wrote no coverage report for this failed run.

## .taskcheck

Result:

Not run: `sh scripts/check.sh` runs Gradle for server and android, and the parent told me not to run Gradle. The web part of it (`npm run test:ci`) would currently fail on TW-1, as the full run above shows.

## Bugs found

### Automatic check of a stale folder is skipped while another folder's check runs

Finding ID:

`TW-1`

Test:

`MailListPage > refresh (checking against the mail server) > the automatic check when a list is opened > checks a stale folder opened while the check of the previous one still runs` (web/src/app/features/mail/list/mail-list-page.spec.ts)

Production source:

`web/src/app/features/mail/list/mail-list-sync.ts:32` (`if (this.running()) return;` in `refresh`), reached from `checkIfStale` at line 70, which sets `autoChecked = key` (line 68) before calling `refresh`

Requirement:

AC2: "Opening a folder (or All inboxes) whose lastSyncedAt is older than 60 s (or unknown) starts the same check in the background once".

Expected behavior:

Open stale folder Projects: its check starts. Then open stale folder Archive before that check ends. Archive should be checked once, right away or as soon as the running check ends.

Actual behavior:

`checkIfStale('arch-1')` marks Archive as checked and calls `refresh('arch-1')`. That returns at once because the Projects check is still running. The Projects check then ends without reloading the list, since the shown scope is now Archive. Archive is never checked: `mail.syncs` is `['proj-1']` instead of `['proj-1', 'arch-1']`. The server wait can last up to 15 s, so clicking quickly through stale folders hits this. The code-reviewer reported the same defect as its P1 in `reviews/web-mail-refresh/review.md`, so this test can serve as its regression test.

Severity:

Medium

Fix required:

`Yes — production code must be fixed by the parent worker / fixer.`

## Coverage

Status: partial. These are fresh numbers from a full-suite coverage run that left out exactly one test, the failing TW-1 test, using a name filter. The project's own `npm run coverage` failed on TW-1 and wrote no report (see Full test execution). Treat the numbers as diagnostic until a fresh run after the production fix.

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured. I took statements and branches from the provider's source-mapped `coverage-final.json` whose start line is a line added by `git diff -U0 731fa62e9..HEAD`, using script `.tmp/changed-lines.cjs`. Result: 48/48 executable changed lines covered, 49/50 changed branches covered. The one missed branch is `mail-list-page.ts:58 #0`, an `if` the compiler emits for the `@Component` decorator metadata, not task behavior.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: web-mail-refresh. Base 731fa62e9a9c1c4fc64879978eff5a91b381a730 and task commits come from the parent. HEAD is 61d31713ce779113defe3044a8db17fc0eb053b4, with the rebased task commits b54b08976 and 53a3e8b91. Scope is `git diff --name-only 731fa62e9..HEAD -- web/src`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD 61d31713c plus three uncommitted test files, sha256: mail-list-page.spec.ts 7c1af124c14fcc0c2c988dd965f4d5ca97aab7296dada244817bc0c24c4b476a, mail-list-sync.spec.ts 2eb2855ac164edac112a97edb46c237a7ddfa75a96e9046daec3aa9a57d871f7, mail.service.spec.ts 77c0424094ed4d45a646dbf1c571bce1f03594c650b2ffb1265fecba7396f631. The hashes and HEAD were the same before and after the run.
- Exact included files; renamed/deleted/excluded files and reasons: included are mail-folders-store.ts, mail-list-page.ts, mail-list-sync.ts, mail-testing.ts (test double, but not a spec) and mail.service.ts, all in `web/src/app/features/mail/list/`. Excluded: mail-list-page.html (the template is not instrumented by v8; its behavior is covered by the page tests), mail-list-refresh.scss (style) and `web/src/locale/messages*.xlf` (translations). No renames or deletions.
- Provider/version, command, working directory, and test selection: Vitest ^5.0.0 (runner 5.0.5) with @vitest/coverage-v8 ^5.0.5 via the Angular unit-test builder. Run from `web/`: `npx ng test --watch=false --coverage --coverage-reporters=text-summary --coverage-reporters=json-summary --coverage-reporters=json --coverage-include=` once for each of the five files above, plus `'--filter=^(?!.*previous one still runs)'`. Selection: all 203 spec files, with only the TW-1 test left out.
- Run start/completion time and exit status: 2026-11-29T17:15:28Z to 17:16:34Z, exit 0. 203 files passed, 5229 tests passed, 1 skipped by the filter.
- Generated report paths and report hashes/run identifier: `web/coverage/web/coverage-final.json` sha256 eed59948aeda2b5f0dbbfa52a06dcfc97f8c4e40aad5743301438f01d142b682, `web/coverage/web/coverage-summary.json` sha256 1858f2842ebc170b3126ead36fe06f02c5c59f69930a4933059db97ad72e5cf3. The run created the directory: it did not exist after the failed run before it.
- Evidence outputs are fresh and inputs stayed unchanged: yes. The report was written at 18:16 local time (17:16Z) by this run, and the hashes match before and after.
- Final run after latest test additions and production fixes: yes for the latest test additions. No production fix has been made yet; after the TW-1 fix, coverage must be measured again.

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `web/src/app/features/mail/list/mail-list-sync.ts` | 45/45 (100%) | 43/43 (100%) | 8/8 (100%) | 34/34 (100%) |
| `web/src/app/features/mail/list/mail.service.ts` | 51/51 (100%) | 37/38 (97.36%) | 20/20 (100%) | 45/45 (100%) |
| `web/src/app/features/mail/list/mail-list-page.ts` | 300/301 (99.66%) | 205/213 (96.24%) | 74/75 (98.66%) | 253/253 (100%) |
| `web/src/app/features/mail/list/mail-folders-store.ts` | 113/113 (100%) | 79/80 (98.75%) | 45/45 (100%) | 92/92 (100%) |
| `web/src/app/features/mail/list/mail-testing.ts` | 35/39 (89.74%) | 15/16 (93.75%) | 21/23 (91.3%) | 30/32 (93.75%) |
| Aggregate (summed counters, these 5 files) | 544/549 (99.08%) | 379/390 (97.17%) | 168/171 (98.24%) | 454/456 (99.56%) |

Not in the aggregate: mail-list-page.html, mail-list-refresh.scss and the locale files (see exclusions above).

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `mail-list-page.ts:58` branch #0 | Decorator metadata `if` emitted by the compiler on the `providers` line | Not task behavior; left uncovered |
| `mail-list-page.ts:116,120,127,138,441,480,539,560` | Code from before this task (not changed by it) | Out of task scope; left uncovered |
| `mail.service.ts:223` branch #1 | Code from before this task (`list`), not the new `syncFolder`/`syncInboxes` (lines 154-165, fully covered) | Out of task scope |
| `mail-folders-store.ts:47` branch #1 | Code from before this task (`accountById`); the new `inboxOf` (171-180) is fully covered | Out of task scope |
| `mail-testing.ts:111,139,140` | Default arrow functions of the test double, from before this task; the new `syncFolder`/`syncInboxes` are covered | Test double; left uncovered |

## Unable to test

- The spinning animation itself (CSS keyframes in mail-list-refresh.scss). jsdom has no layout or animation, so the tests check the `.spinning` class instead. A browser check would need the Playwright e2e suite, which is outside the scope the parent gave me. No follow-up needed beyond the parent's own judgement.
- Scroll position: jsdom has no layout, so the tests stand in `document.body.scrollTop` for the shell's scroll container, as the existing scroll tests do. They show the reload does not reset it; they cannot show the position looks right in a real browser.
- The real server answers (202 with a later change event) were tested against the OpenAPI contract with HttpTestingController and the FakeEvents double, not against a running server.

## Summary

Tests added; production defects were discovered and must be passed to the `fixer` before task completion. TW-1 (the automatic check of a stale folder is skipped while another folder's check is still running) is the same defect as the code-reviewer's P1. Everything else in AC1-AC3 is covered and passes, and the changed lines are fully covered. Measure coverage again and run `npm run check` after the fix.
