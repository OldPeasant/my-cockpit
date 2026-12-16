# Test Report

Date: 2026-12-16

Task: and-high-prio-capture - Android capture preview recognises `!!`

Scope: `git diff b893c593391d89ac52bacb3420d363f2efa92016..aadb4cfef45a7452ba5bc2e61451f0d327e5e4f7` on branch `main`.
Task-owned commits (supplied by the parent worker, confirmed against `git log`): d9431f974 (implementation plus
first parser tests), aadb4cfef (tests from an earlier test-writer run that stopped before writing its report).
No uncommitted source or test changes; only `reviews/and-high-prio-capture/` is untracked.

Requirements:
- tasks/and-high-prio-capture.md (acceptance criteria)
- SPEC.md §4.5 (capture syntax), §5.2 (high prio), via the code review's parity notes with the server `CaptureParser`
- reviews/and-high-prio-capture/review.md finding CR-1 (missing UI test for the preview chip)
- docs/ARCHITECTURE.md "Coverage"

## Test files changed

- `android/app/src/test/java/ch/sonensei/cockpit/capture/share/CaptureSyntaxTest.kt` (in commits d9431f974 and aadb4cfef)
- `android/app/src/test/java/ch/sonensei/cockpit/capture/share/CaptureHighPrioSheetTest.kt` (new, in commit aadb4cfef)

This run reviewed those tests and changed no test file: the existing tests already cover every acceptance
criterion and CR-1, and all of them pass.

## Tests added or updated

Count: 0 in this run. The task commits contain 16 high-prio tests: 12 in `CaptureSyntaxTest` and 4 in `CaptureHighPrioSheetTest`.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| Preview shows high prio for a standalone `!!` (start, middle, end of the title, after a tab, alone) | `CaptureSyntaxTest`: `a standalone double bang is high prio and is removed from the title`, `a double bang after a tab is high prio like after a space`; `CaptureHighPrioSheetTest`: `a standalone double bang shows the high prio chip, text without it shows none`, `the high prio chip shows next to the other token chips`, `the German chip says Hohe Prioritaet` | `cd android && ./gradlew testDebugUnitTest --tests '*capture.share*'` | Pass |
| `!!` inside a word is not a token (`Wow!! that works`, `Call!!`, `a!!b`, `!!now`, `!!!`, `!!!!`, `!!today`, `!!.`, non-breaking space) | `a double bang inside a word or with more characters is text`, `a double bang followed by punctuation is not the standalone token and stays as text`, `a double bang glued to a date or keyword is neither a due date nor high prio`, `a double bang after a non-breaking space is text, as on the server`; sheet: chip absent for `Call the plumber!!` | same | Pass |
| The token is removed from the title preview like other tokens; a title line of only tokens takes the next line; later lines are not parsed | `a standalone double bang is high prio and is removed from the title`, `high prio on later lines is not parsed, a title line of only the token takes the next line`, `a title line of only a double bang and a date takes the next non-blank line`, `a double bang on a later line is not parsed` | same | Pass |
| `!!` combines with other tokens and does not take the due-date slot | `high prio combines with the other tokens and does not take the due date slot`, `a double bang and a due date work together in either order, the first date still wins`, `a double bang combines with the list tokens` | same | Pass |
| CR-1: the sheet shows the `PREVIEW_HIGH_PRIO` chip for `!!`, none without it, hidden in Read later mode | `CaptureHighPrioSheetTest` (4 tests) | same | Pass |
| Unit tests; `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` passes | whole Android unit suite | `cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug` | Pass |
| `sh scripts/check.sh` passes | whole repository check | `sh scripts/check.sh` | Not run: left to the parent worker (it runs it before `tasks.py done`, and `done` runs it again on the merged result) |

Note on CR-1: the review suggested `Wow!! that works` for the chip-absent case. The sheet test uses the equivalent
in-word case `Call the plumber!!`; `Wow!! that works` itself is asserted at the parser level (`highPrio` false,
`hasTokens` false, so no preview row is rendered). No extra test was added for this.

## Focused test execution

Command:

`cd android && ./gradlew testDebugUnitTest --tests '*capture.share*'`

Result:

Pass. BUILD SUCCESSFUL, `:app:testDebugUnitTest` executed (not up-to-date), 2026-12-16 19:53:23 to 19:53:43 +01:00.
16 suites, 223 tests, 0 failures, 0 errors, 0 skipped; among them `CaptureSyntaxTest` 43/43 and
`CaptureHighPrioSheetTest` 4/4.

## Full test execution

Command:

`cd android && ./gradlew ktlintCheck testDebugUnitTest lintDebug`

Result:

Pass. Exit 0, BUILD SUCCESSFUL in 3m 55s (2026-12-16 19:54:02 to 19:57:58 +01:00). `testDebugUnitTest` and
`lintDebug` executed; `ktlintCheck` was up to date (its inputs unchanged since its last successful run).
519 suites, 6185 tests, 0 failures, 0 errors, 0 skipped.

## .taskcheck

Result:

Not run by the test-writer (`sh scripts/check.sh` covers server, web and Android; the parent worker runs it as part
of its final validation). The Android part of it was run above and passed.

## Bugs found

None.

## Coverage

Status: verified

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: 10/10 executable changed lines covered (CaptureSyntax.kt lines 45, 48, 83, 91, 92, 93, 124;
CaptureSheet.kt lines 333, 334, 335), with 0 missed branches on those lines (20/20 branches on lines 48, 91 and 333;
line 48 is the whole `hasTokens` expression, so its branch counter includes the pre-existing conditions). Method:
added lines from `git diff -U0 b893c5933 d9431f974 -- android/app/src/main` intersected with the JaCoCo XML
`line` elements (`mi`/`ci`/`mb`/`cb`) of the same report; imports, constants, KDoc and the parameter declaration
have no `line` element and are not counted.

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: and-high-prio-capture; base
  b893c593391d89ac52bacb3420d363f2efa92016; measured HEAD aadb4cfef45a7452ba5bc2e61451f0d327e5e4f7; commits
  d9431f974 and aadb4cfef supplied by the parent and matching `git log b893c5933..HEAD`.
- Source/test snapshot identifier (including uncommitted inputs): HEAD aadb4cfef, clean worktree for source and tests.
  sha256: CaptureSyntax.kt cdd9e304...9a23, CaptureSheet.kt ac12c73a...31fb, CaptureSyntaxTest.kt b04d84d3...9d98,
  CaptureHighPrioSheetTest.kt 095b4a59...bce2; identical before and after the runs.
- Exact included files: `android/app/src/main/java/ch/sonensei/cockpit/capture/share/CaptureSyntax.kt`,
  `android/app/src/main/java/ch/sonensei/cockpit/capture/share/CaptureSheet.kt` (the whole output of
  `git diff --name-only b893c5933..HEAD -- android/app/src/main`). No renamed, deleted or excluded files.
- Provider/version, command, working directory, and test selection: JaCoCo via AGP `enableUnitTestCoverage`;
  `./gradlew createDebugUnitTestCoverageReport` in `android/`, run right after the full `testDebugUnitTest` above
  (all 6185 Android unit tests), whose execution data it reports.
- Run start/completion time and exit status: 2026-12-16 19:58:05 to 19:58:08 +01:00, exit 0, report task executed.
- Generated report paths and report hashes/run identifier: `android/app/build/reports/coverage/test/debug/report.xml`
  (mtime 2026-12-16 19:58:08, sha256 ec16693e07c0c0f6466aa59f5090be249184f6226ebec6ba2dc89bd3ad134ab1).
- Evidence outputs are fresh and inputs stayed unchanged: yes (test task executed in this session, report rewritten
  at 19:58:08, file hashes unchanged).
- Final run after latest test additions and production fixes: yes for HEAD aadb4cfef; no fixer changes exist yet.

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.

| Changed file | Statements (JaCoCo instructions) | Branches | Functions (methods) | Lines |
|---|---:|---:|---:|---:|
| `android/app/src/main/java/ch/sonensei/cockpit/capture/share/CaptureSyntax.kt` | 711/711 (100.0%) | 83/83 (100.0%) | 32/32 (100.0%) | 93/93 (100.0%) |
| `android/app/src/main/java/ch/sonensei/cockpit/capture/share/CaptureSheet.kt` | 3030/3050 (99.3%) | 116/119 (97.5%) | 47/48 (97.9%) | 288/289 (99.7%) |
| Aggregate (summed counters, both files, none excluded or unmeasured) | 3741/3761 (99.5%) | 199/202 (98.5%) | 79/80 (98.8%) | 381/382 (99.7%) |

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `CaptureSheet.kt`: 117, 138, 147, 184, 428, 485, 492 (partial lines: a default `onDestinationChange` lambda, scrim/sheet tap-gesture lambdas, `state.url.orEmpty()` null branch, an icon branch, a `when` fallthrough) | Pre-existing sheet code, not changed by this task | Left uncovered: outside the task scope; all task-changed lines in this file are covered |

## Unable to test

- `sh scripts/check.sh` (the second criterion's repository-wide part) was not run here; the parent worker must run
  it. No other behavior was left untested.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found. The existing tests from commits
d9431f974 and aadb4cfef cover all acceptance criteria and CR-1; this run changed no test file.
