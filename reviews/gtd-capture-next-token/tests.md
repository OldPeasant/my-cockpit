# Test Report

Date: 2026-11-29

Task: gtd-capture-next-token - Capture syntax >next: straight to Next Actions (server)

Scope: task commit range `3c1e1bca7a3298f3b41ecaf9ed462a62943760a9..7b82aa297d121e1dc7f77d580be13e0cb5d151c8`
(one task commit `7b82aa297` on branch `main`, HEAD = `7b82aa297d121e1dc7f77d580be13e0cb5d151c8`). Uncommitted
inputs at measurement time: only the two test files changed by this report (hashes below) and this report.

Requirements:
- `tasks/gtd-capture-next-token.md` acceptance criteria
- SPEC.md section 4.5 (capture syntax, as referenced by the task)
- docs/ARCHITECTURE.md "Coverage"; AGENTS.md test conventions

## Test files changed

- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/CaptureParserEdgeCaseTests.kt` (12 tests added)
- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/CaptureEdgeCaseWebTests.kt` (5 tests added)

Reviewed, not changed: the task's own tests in `CaptureParserTests.kt` (4 tests) and `CaptureWebTests.kt` (1 test).
They match the criteria: case-insensitivity, removal from the title, trailing punctuation, the near misses
`a > b`, `->`, `>>`, `>nextweek`, the first-list-token-wins rule in both orders, title-line-only parsing, a
title line of only tokens taking the next line, and create (201, NEXT, stored list NEXT) plus idempotent repeat
(200) plus preview `list = NEXT` through the API.

## Tests added or updated

Count: 17

`CaptureParserEdgeCaseTests`:
- `next mid-sentence leaves its punctuation in its place` (`Call >next, then pay`, mixed case `>nExT?!`)
- `next after a tab or leading whitespace is a token`
- `bare greater-than signs, punctuation only and near misses of next stay as text` (`>`, `>.`, `>!`, `>>next`,
  `>next>`, `>nexts`, `>nex`, `>next_`, `>next-up`, `>next:x`, `(>next)`, `>ne`)
- `an unrecognized greater-than token before next does not block it`
- `waiting without a name before next still wins and next stays text` (`^waiting` sets no waiting-for but still
  takes the list slot)
- `next before a waiting name keeps the name as text in the title`
- `next combines with project, contexts and due date`
- `a title line of next and a waiting token that stays text is not skipped`
- `a title line of only next with no further line leaves an empty title on the next list`
- `next after a blank first line is still on the title line`
- `a cut title on the next list keeps the cleaned line without next in the notes`
- `plain never parses next`

`CaptureEdgeCaseWebTests`:
- `next with project and due date creates a next action that is not waiting` (no `waitingSince`/`waitingForText`)
- `next is plain text when the syntax is not parsed` (`parse: false` -> INBOX, title verbatim)
- `next alone has no title, capture is rejected and preview shows the next list` (preview 200 with empty title and
  NEXT; capture 400 Problem Details on `text`; no task stored)
- `preview with next and waiting shows the first list token and keeps the other as text`
- `a greater-than sign that is not next keeps the capture in the inbox`

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: `>next` (case-insensitive) sets list NEXT and is removed from the title | `CaptureParserTests`: `next puts the task on the next list, case-insensitive`; `CaptureParserEdgeCaseTests`: `next mid-sentence leaves its punctuation in its place`, `next after a tab or leading whitespace is a token`, `next combines with project, contexts and due date` | `./gradlew test --tests '*Capture*'` (in `server/`) | Pass |
| AC1: same token rules (start of line or after whitespace, trailing punctuation stays text) | `next mid-sentence leaves its punctuation in its place`, `next after a tab or leading whitespace is a token`, `CaptureParserTests`: `a greater-than sign followed by anything else stays text` (`x>next`), edge `bare greater-than signs, ...` (`(>next)`) | same | Pass |
| AC1: `>` followed by anything else stays text (`a > b`, `->`, `>>`, `>nextweek`) | `a greater-than sign followed by anything else stays text`, `bare greater-than signs, punctuation only and near misses of next stay as text`, `an unrecognized greater-than token before next does not block it`, web `a greater-than sign that is not next keeps the capture in the inbox` | same | Pass |
| AC1: only the title line is parsed | `next on later lines is not parsed, a title line of only tokens takes the next line`, `next after a blank first line is still on the title line` | same | Pass |
| AC1: with `^` and `>next` the first list token wins, the other stays text | `with waiting and next the first list token wins`, `waiting without a name before next still wins and next stays text`, `next before a waiting name keeps the name as text in the title`, web `preview with next and waiting shows the first list token and keeps the other as text` | same | Pass |
| AC1: a title line of only tokens takes the next line as title | `next on later lines is not parsed, ...`, `a title line of next and a waiting token that stays text is not skipped`, `a title line of only next with no further line leaves an empty title on the next list`, web `next alone has no title, ...` | same | Pass |
| AC2: `POST /api/v1/capture` creates the task in NEXT, idempotency by id unchanged | `CaptureWebTests`: `next creates the task in next actions, idempotently, and preview shows it`; edge web `next with project and due date creates a next action that is not waiting`, `next is plain text when the syntax is not parsed` | same | Pass |
| AC2: preview returns `list = NEXT` | `next creates the task in next actions, idempotently, and preview shows it`, `next alone has no title, ...`, `preview with next and waiting ...` | same | Pass |
| AC2: OpenAPI descriptions name the token and value; `api/openapi.yaml` regenerated | Existing `OpenApiContractTest`: `api openapi yaml matches the generated contract` (compares the committed `api/openapi.yaml` with the contract generated from the server annotations) | `./gradlew check jacocoTestReport` (in `server/`) | Pass |
| AC2: `web/src/app/api/generated/` regenerated | Existing web check step that regenerates the client and reports "src/app/api/generated is up to date" | `sh scripts/check.sh` (web part) | Pass |
| AC3: unit tests in `CaptureParserTests` plus controller/service test; `./gradlew check` passes | all of the above | `./gradlew check jacocoTestReport` (in `server/`) | Pass |
| AC3: `sh scripts/check.sh` passes | whole project check | `sh scripts/check.sh` | Pass |

## Focused test execution

Command:

`./gradlew test --tests '*Capture*' --console=plain` (working directory `server/`)

Result:

Pass. JUnit XML: CaptureParserTests 24, CaptureParserEdgeCaseTests 40, CaptureWebTests 18, CaptureEdgeCaseWebTests 30,
CaptureSideEffectWebTests 3 = 115 tests, 0 failures, 0 errors, 0 skipped.

## Full test execution

Command:

`./gradlew check jacocoTestReport --console=plain -q` (working directory `server/`; ktlint + all server tests + JaCoCo)

Result:

Pass. Exit 0; summed JUnit XML: 5343 tests, 0 failures, 0 errors, 0 skipped. ktlint reported nothing.

## .taskcheck

Result:

Pass. `sh scripts/check.sh` (all parts: tfp, server, web, android), started 2026-11-29 about 08:49 +01:00 on the
same snapshot, exit 0, ended with "all checks passed". tfp gate tests: 22 OK; server `./gradlew --quiet check`:
green; web: "src/app/api/generated is up to date", eslint clean, Vitest 200 files / 5023 tests passed, build ok;
android: ktlintCheck, testDebugUnitTest, lintDebug green.

## Bugs found

None. Every new test passed against the task commit; no behavior contradicting the acceptance criteria was found.

## Coverage

Status: verified (server part, whole-file JaCoCo).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured for `CaptureParser.kt` by intersecting the JaCoCo per-line entries with the added
or modified lines of the task diff (lines 56, 57, 74, 91, 92, 94, 95, 96, 97, 99, 122 are executable; 90 and 93
are part of the `when` expression and carry no own counters): 11/11 lines covered, 0 missed instructions, branches
on those lines 12/12 covered. The changes in `CaptureController.kt`, `CaptureDtos.kt` and `CaptureService.kt` are
annotation description strings and KDoc only (no executable lines), so their changed-line coverage is N/A.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: `gtd-capture-next-token`; base
  `3c1e1bca7a3298f3b41ecaf9ed462a62943760a9` (supplied by the parent, the task's claim commit); measured HEAD
  `7b82aa297d121e1dc7f77d580be13e0cb5d151c8`; the single task commit `7b82aa297` supplied by the parent and
  confirmed with `git diff --name-only 3c1e1bca..7b82aa29 -- server/src/main web/src android/app/src/main`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD `7b82aa29` with no production changes in the
  working tree; uncommitted test files `CaptureParserEdgeCaseTests.kt` sha256
  `a18a165cad9d61af171afc50e644937739522ba32ddf3392a05316b13ee18352`, `CaptureEdgeCaseWebTests.kt` sha256
  `4bc6b928ed327e0c0062593180e96c3a00f8368a35ddda359ca80370fc30e503` (same hashes before and after the run).
- Exact included files; renamed/deleted/excluded files and reasons: included
  `server/src/main/kotlin/ch/sonensei/cockpit/gtd/domain/CaptureParser.kt`, `.../gtd/domain/CaptureService.kt`,
  `.../gtd/api/CaptureController.kt`, `.../gtd/api/CaptureDtos.kt`. Excluded:
  `web/src/app/api/generated/models/capture-preview-response.ts` (generated client, comment-only change) and
  `api/openapi.yaml` (generated spec, not executable). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via the Gradle `jacoco` plugin (version
  as configured in `server/build.gradle.kts`); `./gradlew check jacocoTestReport --console=plain -q` in `server/`;
  full server test suite.
- Run start/completion time and exit status: 2026-11-29T08:45:10+01:00 to 2026-11-29T08:48:57+01:00, exit 0.
- Generated report paths and report hashes/run identifier: `server/build/reports/jacoco/test/jacocoTestReport.xml`
  (written 2026-11-29 08:48:53 +01:00, sha256 `0992f01078734687bb3cb0783f0f1ecb78db944266bd2a3ac0585f503890a4f4`).
- Evidence outputs are fresh and inputs stayed unchanged: the report was rewritten during this run (timestamp inside
  the run window); Gradle reran the tests because the test sources had changed; test file hashes identical before
  and after.
- Final run after latest test additions and production fixes: yes (no production fixes were made; all 17 added tests
  were in the measured snapshot).

Values below use covered/total (percentage); JaCoCo instruction counters are reported as statements.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `server/src/main/kotlin/ch/sonensei/cockpit/gtd/domain/CaptureParser.kt` | 741/741 (100%) | 69/69 (100%) | 26/26 (100%) | 103/103 (100%) |
| `server/src/main/kotlin/ch/sonensei/cockpit/gtd/domain/CaptureService.kt` | 505/509 (99.2%) | 33/34 (97.1%) | 14/15 (93.3%) | 49/49 (100%) |
| `server/src/main/kotlin/ch/sonensei/cockpit/gtd/api/CaptureController.kt` | 88/100 (88.0%) | 5/8 (62.5%) | 3/3 (100%) | 20/20 (100%) |
| `server/src/main/kotlin/ch/sonensei/cockpit/gtd/api/CaptureDtos.kt` | 240/261 (92.0%) | 7/8 (87.5%) | 22/26 (84.6%) | 48/48 (100%) |
| Aggregate (4 files, summed counters) | 1574/1611 (97.7%) | 114/119 (95.8%) | 65/70 (92.9%) | 220/220 (100%) |

Not measured: none. Excluded: the generated `capture-preview-response.ts` and `api/openapi.yaml` (see above).

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `CaptureService.kt:22`, `:98` (default-argument and companion synthetic code), `:58` (1 of 6 branches: no FILE resolver registered) | Pre-existing, not changed by this task; the missing branch only applies when the files module is absent | Left uncovered: outside task scope, not reachable in the application context |
| `CaptureController.kt:69` (concurrent insert race fallback: capture without id, or race with an id), `:99` (`checkNotNull` failure branch, unreachable after bean validation) | Pre-existing controller paths, not changed by this task | Left uncovered: outside task scope |
| `CaptureDtos.kt:25`, `:27`, `:30`, `:32`, `:34` (data class default arguments / synthetic constructors) | Pre-existing DTO plumbing, not changed by this task (task change is description text only) | Left uncovered: not meaningful behavior |

## Unable to test

- Nothing within the task scope. Web preview and Android offline parser for `>next` are separate tasks (`web-capture-next-token`,
  `and-capture-next-token`) and not in this scope.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. 17 tests added (12 parser edge cases,
5 API edge cases); focused capture suites and the full server `check` pass; `CaptureParser.kt` is fully covered,
including every changed line and branch.
