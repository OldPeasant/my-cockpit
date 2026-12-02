# Test Report

Date: 2026-12-02

Task: review-next-all - Weekly review: show all Next actions (stale ones first)

Scope: task commits as given by the parent, `git diff 135fe6b99..9a5d50263` (base
135fe6b99e55a527af2a83871e5bef236011adba). While testing, the parent rebased the task onto
origin/main: the same commits are now 46e58f30a..405ce804e on top of merge base
4259aad883947f69c3f614d1aa617abbc9ca2b34, plus 8fc33e982 (review report only). Measured HEAD
8fc33e98235ba1d68d8da0ff7c003fced76fd6fd. `git diff 9a5d50263 HEAD -- server android web SPEC.md api`
is empty, so the production code measured is identical to the reviewed task code.

Requirements:
- `tasks/review-next-all.md` acceptance criteria and its recorded assumption (endpoint renamed to
  `GET /review/steps/next-actions`, items `{task, stale}`, `olderThanDays` = stale threshold)
- SPEC.md §8.6 step 6 (as changed by the task)
- docs/ARCHITECTURE.md "Coverage", AGENTS.md

## Test files changed

- `server/src/test/kotlin/ch/sonensei/cockpit/review/WeeklyReviewEdgeCaseTests.kt`
- `web/src/app/features/review/steps/step-lists.spec.ts`
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewDecisionsViewModelTest.kt`
- `android/app/src/test/java/ch/sonensei/cockpit/review/ReviewActionStepsTest.kt`

## Tests added or updated

Count: 12 added (2 server, 3 web, 3 Android view model, 4 Android Compose); no existing test changed.

Server (`WeeklyReviewEdgeCaseTests`):
- `stale next actions ignore the list position, the others follow the Next list's position order`:
  tasks created in one order and positioned in another; stale ones come first by last change
  (ties by id), regardless of position; the fresh ones follow by list position, and that order equals
  the Next list (`GET /api/v1/tasks?list=NEXT`). The implementation's existing tests only used
  creation order, which coincides with position order.
- `each next action carries its full task with id and version`: response shape `{task:{id, list,
  version, updatedAt}, stale}` the clients rely on for If-Match.

Web (`step-lists.spec.ts`, "Next actions (step 6)"):
- `completes only once on a double click and disables only that action while it runs`
- `can complete the action again after a failed Done`
- `shows the server order and marks every stale action, also after a fresh one`

Android (`ReviewDecisionsViewModelTest`):
- `next actions - a failed or offline done keeps the action, frees it and says why`
- `next actions - done on an action changed elsewhere reloads the step` (412 -> ITEM_CHANGED, reload)
- `next actions - done is busy while saved and ignores a second tap or another choice`

Android (`ReviewActionStepsTest`, Robolectric Compose):
- `next actions - a row being saved disables done and the other choices, other rows stay enabled`
- `next actions - a stale row without a change date shows no date line`
- `in German a stale next action is marked and done is offered`
- `in German the empty next actions step says there are none`

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1 SPEC.md §8.6 step 6 wording | not a behavior; checked by reading SPEC.md lines 520-521 in the diff | `git diff 135fe6b99..HEAD -- SPEC.md` | Pass (text says all open Next actions, stale > 30 days first and marked, done / keep / someday / delete) |
| AC2 server: every open Next action, not in a tickler | `WeeklyReviewWebTests.next actions are every open Next task, stale ones first and flagged, the others in list order`; `WeeklyReviewEdgeCaseTests.tasks in a tickler are left out of the task steps until their date`, `tasks and projects in the Trash or done are left out of every step` | `cd server && ./gradlew test --tests 'ch.sonensei.cockpit.review.*'` | Pass |
| AC2 server ordering: stale first (least recently changed), then list order | above, plus new `stale next actions ignore the list position, the others follow the Next list's position order`, `waiting for and stale next actions collect every page and sort across pages` | same | Pass |
| AC2 server `stale` flag and 30-day boundary | `a next action is stale only after more than the given days without a change` (exactly 30 days not stale, 30 days + 1 s stale), web test above, new `each next action carries its full task with id and version` | same | Pass |
| AC2 olderThanDays validation | `olderThanDays must be a number`, web test (0 and 3651 rejected) | same | Pass |
| AC2 openapi.yaml and web client regenerated | `npm run api:check` inside `scripts/check.sh` | `sh scripts/check.sh` | Pass ("src/app/api/generated is up to date") |
| AC3 web: all next actions listed, stale ones marked with "unchanged since" date | `loads every next action and marks the stale ones`, new `shows the server order and marks every stale action, also after a fresh one` | `npm --prefix web run test:ci -- --include src/app/features/review` | Pass |
| AC3 web: Done completes the task (If-Match), Keep / Someday / Delete | `done completes the action with If-Match and removes it`, `keeps the action when completing it fails`, new `completes only once on a double click ...`, new `can complete the action again after a failed Done`, existing keep/someday/delete tests | same | Pass |
| AC3 web: empty text "No next actions." | `Next actions shared behavior > shows an empty state` | same | Pass |
| AC3 web: German strings | not covered by unit tests; `messages.de.xlf` contains targets for `review.next.done`, `review.next.staleFlag`, `review.next.unchangedSince`, `review.next.completed`, `review.next.empty` (diff inspected); `build:de` would fail on a missing one, which `npm run check` does not run | n/a | Not run: no German web build executed by this helper |
| AC4 Android: all next actions with stale flag from the server | `ReviewActionsTest.projects map status and version, next actions ask for 30 days and keep the stale flag and order` | `cd android && ./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*'` | Pass |
| AC4 Android: stale row marked, Done / Keep / Someday / Delete | `next actions - a stale row is marked, and done, keep, someday or delete decide it`, new `a stale row without a change date shows no date line`, new `a row being saved disables done ...` | same | Pass |
| AC4 Android: Done completes the task, failures handled | `next actions - done completes the task and removes it`, new `a failed or offline done keeps the action ...`, new `done on an action changed elsewhere reloads the step`, new `done is busy while saved ...` | same | Pass |
| AC4 Android: strings in values/ and values-de/, empty text | `every review string has a German translation ...`, `each step has its own empty text` (English), new `in German a stale next action is marked and done is offered`, new `in German the empty next actions step says there are none` | same | Pass |
| AC5 `sh scripts/check.sh` passes | whole check | `sh scripts/check.sh` | Fail: unrelated date-bound web test `inbox-page.spec.ts` "S asks for a date, Enter schedules" (see .taskcheck) |

## Focused test execution

Command:

`cd server && ./gradlew test --tests 'ch.sonensei.cockpit.review.*'` (then again with `jacocoTestReport ktlintCheck`)

Result:

Pass - 84 tests, 0 failures, 0 skipped (from `build/test-results/test/TEST-ch.sonensei.cockpit.review.*.xml`); ktlintCheck passed.

Command:

`npm --prefix web run test:ci -- --include src/app/features/review`

Result:

Pass - 7 files, 114 tests. `npx prettier --check` initially flagged the new spec code; it was
formatted with `npx prettier --write` (test file only); `npx eslint` on the spec reported nothing.

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*'`

Result:

Pass - 196 tests, 0 failures, 0 skipped (from `app/build/test-results/testDebugUnitTest/TEST-ch.sonensei.cockpit.review.*.xml`); ktlintCheck passed.

## Full test execution

Command:

`sh scripts/check.sh`

Result:

Fail (exit 1), for a reason outside this task. Run 2026-12-02 07:19 to 07:24 +01:00 on HEAD
8fc33e982 plus the new tests:
- tfp completion gate tests: 22 passed;
- server (ktlint + full test suite): passed;
- web: api:check ("src/app/api/generated is up to date"), lint ("All files pass linting") passed;
  unit tests 5247 passed, 1 failed: `src/app/features/gtd/inbox/inbox-page.spec.ts` >
  "S asks for a date, Enter schedules" (`callsOf(moveTask)[0]` undefined at line 249). It fails
  the same way when run alone (`npm --prefix web run test:ci -- --include src/app/features/gtd/inbox/inbox-page.spec.ts`
  -> 78 passed, 1 failed). The test hardcodes the date `2026-12-01`, which is in the past since
  today (2026-12-02), so the inbox no longer schedules it. The spec was last changed by
  5356871fc (task web-gtd-tickler-chip) and is not touched by review-next-all; this is a date-bound
  test on main, not a defect of this task;
- web build and the android part did not run because the script stops at the first failure.
  Android review tests and ktlintCheck passed in the focused run above.

## .taskcheck

Result:

Fail, same run as "Full test execution" (`.taskcheck` is `sh scripts/check.sh`): one unrelated,
date-bound web test outside the task (`inbox-page.spec.ts`, hardcoded `2026-12-01`). AC5 cannot pass
until that test is fixed on main or in a separate task.

## Bugs found

None. No test exposed a production defect.

## Coverage

Status: verified for the task-changed production files of all three parts (focused test selection per part).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured for the server and Android (JaCoCo XML `line` elements with `ci > 0`
intersected with added/modified lines of `git diff -U0 135fe6b99..HEAD`); not measured for web (only
whole-file numbers from lcov/istanbul).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: review-next-all;
  base 135fe6b99e55a527af2a83871e5bef236011adba (from the parent); task commits ed140521b..9a5d50263,
  rebased during testing to 46e58f30a..405ce804e (production code identical, checked with
  `git diff 9a5d50263 HEAD`); measured HEAD 8fc33e98235ba1d68d8da0ff7c003fced76fd6fd.
- Source/test snapshot identifier (including uncommitted inputs): production code = HEAD; uncommitted
  test files (git blob hashes): WeeklyReviewEdgeCaseTests.kt 578746cfc4e47a7f7e2cafaa9db1a8fcfc10669a,
  step-lists.spec.ts cca634cdc4d4ffe8fa9defc5e5e3570de886effd, ReviewActionStepsTest.kt
  3f86d2ce59ca7875b1add4a9495322c02ee396e8, ReviewDecisionsViewModelTest.kt
  55a7eaead13a460a8b806e8f049b336f09bc6ebf.
- Exact included files: server `review/api/WeeklyReviewController.kt`, `review/api/WeeklyReviewDtos.kt`,
  `review/domain/ReviewDataService.kt`; web `features/review/steps/next-actions-step.ts`; Android
  `review/ReviewActionSteps.kt`, `review/ReviewActions.kt`, `review/ReviewScreen.kt`,
  `review/ReviewViewModel.kt`. Excluded: `web/src/app/api/generated/**` and `api/openapi.yaml`
  (generated), `web/src/locale/*.xlf` and Android `strings_review.xml` (resources, no executable
  code; covered by the translation tests above), `SPEC.md` (documentation). The renamed generated
  file `get-review-stale-next-actions.ts -> get-review-next-actions.ts` is excluded as generated.
  No scoped file was missing from a report.
- Provider/version, command, working directory, and test selection:
  server: JaCoCo (Gradle `jacoco` plugin), `./gradlew test --tests 'ch.sonensei.cockpit.review.*' jacocoTestReport ktlintCheck` in `server/`;
  web: Vitest 5.0.5 + `@vitest/coverage-v8`, `npm --prefix web run coverage -- --include src/app/features/review`;
  Android: JaCoCo via AGP, `./gradlew testDebugUnitTest --tests 'ch.sonensei.cockpit.review.*' createDebugUnitTestCoverageReport` in `android/`.
- Run start/completion time and exit status: all on 2026-12-02 between 07:15 and 07:19 +01:00, each
  exit 0 (Gradle quiet mode printed no failure; web "114 passed"). The Android report was written
  07:18:02 from the review test run that finished 07:17:45 with the same inputs (Gradle up-to-date).
- Generated report paths and report hashes/run identifier (sha256):
  `server/build/reports/jacoco/test/jacocoTestReport.xml` 66744a8ca4778ed06a4da37730716097c67a1cc4aaf3e3efbbadece37773d10a;
  `web/coverage/web/coverage-final.json` 150147afc987dcb6a0a7298ec8a149bd58997d7ab6f597c7f4b6d0fb43ba7630 (line/function/branch counts from `web/coverage/web/lcov.info`);
  `android/app/build/reports/coverage/test/debug/report.xml` a7b7dc280c10421ced9a929c0d8871afe11e27958a3e4638765a5a030a1c2deb.
- Evidence outputs are fresh and inputs stayed unchanged: yes; every report was produced after the
  last test edit (the web spec was formatted before the coverage run), and the parent's rebase did not
  change any production or test content of the task.
- Final run after latest test additions and production fixes: yes (no production fixes were made).

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.
Server/Android "Statements" are JaCoCo instructions.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `server/.../review/api/WeeklyReviewController.kt` | 252/252 (100.0%) | 12/12 (100.0%) | 16/16 (100.0%) | 31/31 (100.0%) |
| `server/.../review/api/WeeklyReviewDtos.kt` | 269/287 (93.7%) | 2/4 (50.0%) | 36/36 (100.0%) | 57/57 (100.0%) |
| `server/.../review/domain/ReviewDataService.kt` | 362/387 (93.5%) | 9/12 (75.0%) | 27/29 (93.1%) | 47/48 (97.9%) |
| `web/.../review/steps/next-actions-step.ts` | 79/79 (100.0%) | 14/15 (93.3%) | 15/15 (100.0%) | 50/50 (100.0%) |
| `android/.../review/ReviewActionSteps.kt` | 3371/3409 (98.9%) | 119/137 (86.9%) | 65/66 (98.5%) | 208/209 (99.5%) |
| `android/.../review/ReviewActions.kt` | 789/803 (98.3%) | 10/10 (100.0%) | 47/48 (97.9%) | 70/71 (98.6%) |
| `android/.../review/ReviewScreen.kt` | 2728/2819 (96.8%) | 100/106 (94.3%) | 73/100 (73.0%) | 277/279 (99.3%) |
| `android/.../review/ReviewViewModel.kt` | 3658/3683 (99.3%) | 160/176 (90.9%) | 123/123 (100.0%) | 317/320 (99.1%) |

Aggregates (summed counters; the generated web client, resources and SPEC.md are excluded as above):
server 3 files: instructions 883/926 (95.4%), branches 23/28 (82.1%), methods 79/81 (97.5%),
lines 135/136 (99.3%); Android 4 files: instructions 10546/10714 (98.4%), branches 389/429 (90.7%),
methods 308/337 (91.4%), lines 872/879 (99.2%); web 1 file as in the table.

Changed-line coverage: server 17/18 changed executable lines covered (ReviewDataService.kt line 59
uncovered, see below); Android 18/18 changed executable lines covered, no changed line with a missed branch.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `server/.../ReviewDataService.kt:59` | Kotlin's synthetic `nextActions$default` (default argument); the controller always passes `olderThanDays` | Justified gap: no caller uses the default |
| `server/.../ReviewDataService.kt:61` (1 of 2 branches) | `checkNotNull(updatedAt)` null branch; persisted tasks always have `updatedAt` | Justified gap: defensive, unreachable |
| `server/.../WeeklyReviewDtos.kt` (2 of 4 branches) | pre-existing compiler-generated branches; all lines covered | Justified gap: not task behavior |
| `web/.../next-actions-step.ts:97` (1 of 15 branches) | compiler-emitted branch on the class declaration (Angular factory) | Justified gap: not source logic |
| `android/.../ReviewActionSteps.kt:239`, `ReviewActions.kt:41`, `ReviewScreen.kt:68,357`, `ReviewViewModel.kt:314,315,503` | pre-existing lines outside the task's changes (503 is the `else -> it` of `removeItem` for non-item steps) | Justified gap: outside the task's changed lines |

## Unable to test

- German web build (`npm run build:de`) was not run; the German targets were checked only by
  reading the `messages.de.xlf` diff. Follow-up: the parent may run `npm --prefix web run build:de`
  if it wants execution evidence for AC3's German strings.
- Playwright e2e for the review wizard was not run (not named by the criteria). A grep over
  `web/e2e`, `web/src`, `android/app/src` and `server/src` for the removed names and texts
  ("stale-next-actions", "StaleNextActions", "No stale next actions", "last changed") finds no
  remaining use (only an unrelated comment in `gtd/data/list-store.ts`).

## Summary

Tests added; all task-scoped tests pass and task-scoped coverage is sufficient; no production
defects found in this task. The full check (`sh scripts/check.sh`) fails on one unrelated,
date-bound web test (`web/src/app/features/gtd/inbox/inbox-page.spec.ts`, "S asks for a date, Enter
schedules", hardcoded date `2026-12-01` now in the past); the parent must resolve or escalate that
before AC5 can be verified.
