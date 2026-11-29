# Test Report

Date: 2026-11-29

Task: and-capture-next-token - Android capture: parse and preview the >next token

Scope: task base `4f1512d7837831ec84cf6c3bf59f37c7c76a90e2`; task commit `95da8a5895bd9052bc9e694c02e6eb1e5342472a`,
rebased by the parent during this run to `cc04a2574ac242674246cc6ae01270161c54d8ff` (HEAD at measurement).
`git diff --stat 95da8a589 cc04a2574 -- android` is empty, so the Android content is identical. Commits between base and
HEAD other than the task commit only touch `tasks/`. Uncommitted inputs: the two test files listed below (this report
and `reviews/and-capture-next-token/review.md`, written by the code-reviewer, are not code).

Requirements:
- `tasks/and-capture-next-token.md` acceptance criteria
- SPEC.md section 4.5 (via the server reference `CaptureParser.kt` and `CaptureParserTests.kt`, cases compared one by one)
- AGENTS.md, docs/ARCHITECTURE.md "Coverage"

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/capture/share/ShareNextTokenActivityTest.kt` (new)
- `android/app/src/test/java/ch/sonensei/cockpit/capture/share/CaptureSyntaxTest.kt` (one test added)

## Tests added or updated

Count: 5

- `ShareNextTokenActivityTest`, real `ShareActivity` with Hilt graph and Room queue (the close-toast path of
  `ShareActivity` was not exercised by the parent's tests, only `savedMessage()` and `SavedAndClearedToast` in isolation):
  - `saving a next capture closes the sheet with a Next Actions toast and queues the text as typed`
  - `save and add another names Next Actions, the next plain capture is confirmed for the Inbox again` (checks that
    `lastSavedNext` does not leak into the following capture)
  - `a waiting token before next keeps the Inbox labels, the first list token wins` (end to end through the sheet)
  - `a shared page saved to read later with next is confirmed as read later`
- `CaptureSyntaxTest`: `next splits on ASCII whitespace only, a bare greater-than sign is text, and next combines with
  other tokens` (port-specific: U+00A0 before `>next` stays text like on the server's `\s`, tab separates, `>`/`>.`/`>!`
  stay text, `>next!` keeps the punctuation, `>next` combined with project/context/due, a text of only `>next` has an
  empty title but `hasTokens`).

Existing task tests reviewed: the four `>next` cases in `CaptureSyntaxTest` match the server's four `CaptureParserTests`
cases input for input (the server's `extraNotes` assertion has no counterpart because `CapturePreview` has no notes field).

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: `CaptureSyntax` handles `>next` like the server; `CaptureSyntaxTest` mirrors `CaptureParserTests` | `CaptureSyntaxTest` (4 parent next cases + 1 added edge-case test) | `./gradlew testDebugUnitTest --tests '*CaptureSyntaxTest'` (with the focused set below) | Pass (31 tests) |
| AC2: Next/Naechste chip instead of Inbox chip | `CaptureNextTokenSheetTest` (heading/chip/save label, German, shared page), `ShareNextTokenActivityTest` first test | focused command below | Pass |
| AC2: "Saved" toast names Next Actions | `CaptureNextTokenSheetTest.the saved toast...`, `ShareNextTokenActivityTest` (close toast, add-another toast, read later and waiting keep their toasts) | focused command below | Pass |
| AC2: offline `>next` capture queued, lands in NEXT after sync (fake server) | `CaptureNextTokenQueueTest` | focused command below | Pass |
| AC3: any in-app syntax hint lists `>next`; strings in values + values-de | No syntax hint exists in the app (`grep -rn "#project\|!today\|\^name\|@context" app/src/main/res/` finds nothing). The four new strings exist in both locales and are asserted in English and German by `CaptureNextTokenSheetTest` | focused command below | Pass (strings); hint part not applicable |
| AC4: `ktlintCheck testDebugUnitTest lintDebug` and `sh scripts/check.sh` | ktlintCheck and full `testDebugUnitTest` (via coverage run) | see below | ktlintCheck Pass; unit tests Pass; lintDebug and check.sh Not run: left to the parent (Gradle in the same clone, see below) |

## Focused test execution

Command:

`cd android && ./gradlew testDebugUnitTest --tests '*ShareNextTokenActivityTest' --tests '*CaptureSyntaxTest' --tests '*CaptureNextToken*' -q`

Result:

Pass: ShareNextTokenActivityTest 4/4, CaptureSyntaxTest 31/31, CaptureNextTokenSheetTest 5/5, CaptureNextTokenQueueTest 1/1
(JUnit XML in `android/app/build/test-results/testDebugUnitTest/`).

`cd android && ./gradlew ktlintCheck -q` -> Pass (no output).

## Full test execution

Command:

`cd android && ./gradlew createDebugUnitTestCoverageReport -q` (runs the whole Android unit suite with coverage)

Result:

Pass: exit 0, 484 suites, 5843 tests, 0 failures, 0 errors, 0 skipped.

## .taskcheck

Result:

Not run: `sh scripts/check.sh` also runs the server and web suites and Android lint; the parent runs it before `done`
(avoids a second Gradle build in the same clone in parallel with the parent).

## Bugs found

None.

Observation (not a defect, no fix required): in `CaptureSheet.kt:423` the `Checklist` arm of the Inbox segment's icon is
practically unreachable. `toNext` for the Inbox segment is only true while the Inbox is selected, and
`SegmentedButtonDefaults.Icon` shows its content only for an unselected segment (the selected one shows the check mark).
Harmless; the reviewer may decide whether to simplify.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured. Method: added lines from `git diff -U0 4f1512d78..cc04a2574 -- android/app/src/main/java/ch/sonensei/cockpit/capture/share/`
intersected with JaCoCo `<line>` entries (executable lines only) of the same report. Result: 38/38 changed executable
lines covered (100%); branches on changed lines 57/58 (98.3%), the one missed branch is `CaptureSheet.kt:423` (see above).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-capture-next-token; base
  `4f1512d7837831ec84cf6c3bf59f37c7c76a90e2` (from the parent); measured HEAD `cc04a2574ac242674246cc6ae01270161c54d8ff`
  (rebase of task commit `95da8a589`, identical Android diff); scope from `git diff --name-only` of the task commit.
- Source/test snapshot identifier (including uncommitted inputs): HEAD `cc04a2574` plus
  `ShareNextTokenActivityTest.kt` sha256 `55c45677f73591a4a8d208c2e56bbba54deea6427ce3c6098e7635d0a14f75f0` and
  `CaptureSyntaxTest.kt` sha256 `03361b839090a769f0260f98a3ba42a7f80be81507f74ff54478e2a9bd2f1318`.
- Exact included files: `android/app/src/main/java/ch/sonensei/cockpit/capture/share/{CaptureSheet,CaptureSyntax,ShareActivity,ShareViewModel}.kt`.
  Excluded: `android/app/src/main/res/values/strings_share.xml` and `values-de/strings_share.xml` (resources, not
  instrumentable; asserted by tests instead). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`;
  `./gradlew createDebugUnitTestCoverageReport -q` in `android/`; the full debug unit suite.
- Run start/completion time and exit status: 2026-11-29T11:01:51+01:00 to 11:05:26+01:00, exit 0.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`,
  sha256 `ffea6848f9aceec8ae7bd2a07709ad2eb4e50104d9d8b7b40dce35b285304e2b`, mtime 2026-11-29T11:05:26+01:00.
- Evidence outputs are fresh and inputs stayed unchanged: report mtime lies inside the run window; HEAD and both test
  file hashes were identical before and after the run.
- Final run after latest test additions and production fixes: yes (no production fixes so far; if the fixer changes code,
  this coverage is stale).

Values below use covered/total (percentage); JaCoCo "statements" are reported as instructions.

| Changed file | Statements (instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `capture/share/CaptureSheet.kt` | 3003/3023 (99.3%) | 114/117 (97.4%) | 47/48 (97.9%) | 285/286 (99.7%) |
| `capture/share/CaptureSyntax.kt` | 672/672 (100%) | 77/77 (100%) | 31/31 (100%) | 88/88 (100%) |
| `capture/share/ShareActivity.kt` | 566/570 (99.3%) | 6/6 (100%) | 14/15 (93.3%) | 44/44 (100%) |
| `capture/share/ShareViewModel.kt` | 1569/1584 (99.1%) | 113/115 (98.3%) | 53/53 (100%) | 150/155 (96.8%) |
| Aggregate (summed counters, 4 files; resources excluded as above) | 5810/5849 (99.3%) | 310/315 (98.4%) | 145/147 (98.6%) | 567/573 (99.0%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `CaptureSheet.kt:423` (1 branch) | Checklist icon for an unselected Inbox segment with `>next` | Practically unreachable (see observation); no test |
| `CaptureSheet.kt:115,136,145,182,480,487` | Pre-existing (default lambda, tap-gesture lambdas, URL fallback, error-message arms) | Not task code; no test |
| `ShareActivity.kt:31` | Pre-existing injected field accessor | Not task code |
| `ShareViewModel.kt:213-216,253-254,263-264,273` | Pre-existing save error branches and file-name lookup | Not task code |

## Unable to test

- AC3 "in-app syntax hint lists `>next`": the app has no syntax hint, so there is nothing to test; no follow-up from the
  test side.
- `lintDebug` and `sh scripts/check.sh` were not run by the test-writer; the parent must run them for AC4.

## Summary

Tests added and all validation passed. Tests and task-scoped coverage are sufficient; no production defects found.
