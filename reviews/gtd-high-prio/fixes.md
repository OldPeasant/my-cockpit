# Fix Report

Date: 2026-12-16

Task: gtd-high-prio - Server: high prio flag on tasks (model, API, rules, !! capture, backup)

Scope: current task. The round 1 code review (`reviews/gtd-high-prio/review.md`, first version in commit f59330015) reported two P2 test-gap findings, CR-1 and CR-2, and no P0, P1 or P3 findings. Both are test gaps around behavior that was already implemented correctly, so no production code needed to change. The test-writer closed them in commit 20ecceaaf (after the rebase: d41b07446, same code diff, only task files differ). This fixer verified the added tests statically against the findings and changed no code. No production or test file was modified by this fixer.

## Fixed findings

### CR-1 — `!!` parsing has no CaptureParser unit tests for its edge cases

Files changed (by the test-writer in 20ecceaaf, not by this fixer):
- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/CaptureParserHighPrioTests.kt` (new)
- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/HighPrioEdgeCaseWebTests.kt` (new, capture section)

Problem:
The `!!` branch of `CaptureParser` was only exercised by one web test. The boundaries of the standalone token were untested: `!!!` and `!!,` staying text, `!!` glued to a word staying text, `!!` alone on the title line, `!!` combined with `>next`, `^waiting` and `#project`, and `!!` on a later line not setting the flag.

Fix:
Resolved by the tests in 20ecceaaf. Verified by reading `CaptureParserHighPrioTests`, which calls `CaptureParser.parse` and `CaptureParser.plain` directly and asserts the full `ParsedCapture` (title, due date, high prio, notes) for each case named in the finding:
- `!!` at the start, middle and end of the title, and after a tab, sets the flag and is removed;
- `!!!` and `!!!!` stay text and do not set the flag;
- `!!` glued to a word (`a!!b`, `Call the bank!!`, `!!x`) stays text;
- `!!.`, `!!,` and `!!?` stay text;
- `!!today` and `!!2026-03-05` are neither a due date nor high prio;
- `!!` with a due date in either order, and the first date still wins over a later one;
- a repeated `!!` is removed each time;
- `!!` combined with `#garden`, `@phone`, `>next`, and with `^Anna` (WAITING);
- `!!` alone on the title line makes the next line the title (also with `!today` and a blank line);
- `!!` alone gives an empty title with the flag set;
- `!!` on a later line stays in the notes and does not set the flag;
- `plain()` keeps `!!` as text and never sets the flag.

`HighPrioEdgeCaseWebTests` adds the endpoint view: preview always carries `highPrio`, `!!` alone on the first line in preview and capture, a capture of only `!!` returns 400 on `text` and creates nothing, `parse:false` keeps `!!` as text, and `!!` with `^Anna` creates a high-prio WAITING task. The delta code review (`reviews/gtd-high-prio/review.md`, "Resolution of round 1 findings") confirms CR-1 closed.

Validation:
- `./server/gradlew -p server ktlintCheck test --tests CaptureParserHighPrioTests --tests HighPrioEdgeCaseWebTests --tests HighPrioWebTests --tests GtdBackupContributorTests` — Pass (run by the parent worker)
- `./server/gradlew -p server check` — Pass, exit 0 (run by the parent worker)

### CR-2 — The 400 rejection of highPrio on SOMEDAY/tickler tasks is only partly tested

Files changed (by the test-writer in 20ecceaaf, not by this fixer):
- `server/src/test/kotlin/ch/sonensei/cockpit/gtd/HighPrioEdgeCaseWebTests.kt` (new, validation section)

Problem:
Only create on SOMEDAY with `highPrio:true` was tested, asserting nothing but `isBadRequest()`. PATCH `highPrio:true` on a SOMEDAY task and on a ticklered task, the Problem Details shape with a `highPrio` field error, and the allowed `highPrio:false` path were not tested.

Fix:
Resolved by the tests in 20ecceaaf. Verified by reading `HighPrioEdgeCaseWebTests`, whose `isProblem` helper asserts the status, the `application/problem+json` content type and a non-empty `errors` entry for each named field:
- PATCH `{"highPrio":true}` on a SOMEDAY task returns 400 problem+json with a `highPrio` field error; the flag stays false and the version is unchanged;
- PATCH `{"highPrio":true}` on a task moved into a tickler (`ticklerDate` 2026-03-10) returns the same 400; the flag stays false; PATCH `{"highPrio":false}` on that task returns 200;
- create on SOMEDAY with `highPrio:true` returns 400 problem+json with a `highPrio` field error and creates no row; create on SOMEDAY with `highPrio:false` succeeds.

The finding also suggested a title-only PATCH on such a task. That case is not tested. The delta review judged this not a gap: the check in `TaskService` (around line 437) looks at the stored flag, and `move()` clears the flag whenever a task goes to SOMEDAY or into a tickler, so an unrelated PATCH cannot trip it. This fixer agrees; the `highPrio:false` PATCH on the ticklered task already shows that a PATCH which does not set the flag is accepted. The delta code review confirms CR-2 closed.

Validation:
- `./server/gradlew -p server ktlintCheck test --tests CaptureParserHighPrioTests --tests HighPrioEdgeCaseWebTests --tests HighPrioWebTests --tests GtdBackupContributorTests` — Pass (run by the parent worker)
- `./server/gradlew -p server check` — Pass, exit 0 (run by the parent worker)

## Not fixed

None.

## Validation summary

Focused tests:
- `./server/gradlew -p server ktlintCheck test --tests CaptureParserHighPrioTests --tests HighPrioEdgeCaseWebTests --tests HighPrioWebTests --tests GtdBackupContributorTests` — Pass (run by the parent worker; this fixer did not run Gradle because a check was running in the same clone)

Full test suite:
- `./server/gradlew -p server check` — Pass, exit 0 (run by the parent worker)

Lint/type-check/build:
- ktlintCheck is part of both commands above — Pass

`.taskcheck`:
- Not run by this fixer (a check was already running in this clone; the parent worker runs `.taskcheck` before `done`)

Remaining unresolved findings:
0

## Final status

No valid findings required code changes. Both P2 findings (CR-1, CR-2) were test gaps and are resolved by the tests added in 20ecceaaf; the parent's validation passed.
