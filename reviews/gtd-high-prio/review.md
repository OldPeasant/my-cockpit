# Code Review

Date: 2026-12-16

Task: gtd-high-prio - Server: high prio flag on tasks (model, API, rules, !! capture, backup)

Scope: all task commits of gtd-high-prio up to the final revision 20ecceaaf3a2cb241ea15162200047d16e7a899f. Round 1 reviewed the production code: dbec41990 and b75170cd7, which were 747879fc1 and 27d8fb211 before the rebase, on base 5fdcb907f. This round is a delta review of 20ecceaaf (`git diff 6305bb790 20ecceaaf`). That commit only adds tests: `CaptureParserHighPrioTests.kt` and `HighPrioEdgeCaseWebTests.kt` are new, `backup/GtdBackupContributorTests.kt` is extended, and `reviews/gtd-high-prio/tests.md` is added. No production code changed after round 1, so the round 1 findings on production code still apply to the final code. Both rounds are static reviews. Gradle was not run, at the parent's request. The parent reports that `./server/gradlew -p server ktlintCheck test --tests CaptureParserHighPrioTests --tests HighPrioEdgeCaseWebTests --tests HighPrioWebTests --tests GtdBackupContributorTests` passed and ktlint is clean.

Requirements:
- tasks/gtd-high-prio.md acceptance criteria and recorded assumptions (highPrio optional in OpenAPI; highPrio=true on SOMEDAY/tickler task rejected with 400)
- SPEC.md §4.5 (`!!` capture token), §5.1 data model (`high_prio_since`), §5.2 "High prio"
- docs/ARCHITECTURE.md and AGENTS.md project notes (Flyway naming, generated API files, backup round-trip)

Git range:
- Branch: main
- HEAD: 20ecceaaf3a2cb241ea15162200047d16e7a899f
- Base/start: 5fdcb907f6cf1cc5ddfc0015e59e1cde35227839
- Commits reviewed: 3 code/test commits (dbec41990, b75170cd7, 20ecceaaf), plus verify commits that touch only the task file and the review commit 6305bb790

Summary: 0 P0, 0 P1, 0 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

None. The round 1 findings CR-1 and CR-2 are closed by 20ecceaaf (see below).

## P3 Low

None.

## Resolution of round 1 findings

- **CR-1 (`!!` parsing had no CaptureParser unit tests): closed.** `CaptureParserHighPrioTests` tests `CaptureParser.parse` and `plain` directly and checks the full `ParsedCapture` where that is practical. It covers every case listed in CR-1:
    - `!!` at the start, middle and end of the title, and after a tab;
    - `!!!` and `!!!!` stay text;
    - `!!` glued to a word (`bank!!`, `a!!b`, `!!x`) stays text;
    - `!!.`, `!!,` and `!!?` stay text;
    - `!!today` is neither a due date nor high prio;
    - `!!` combined with a due date in either order, and the first date still wins;
    - a repeated `!!` is removed each time;
    - `!!` combined with `#project`, `@context`, `>next` and `^waiting`;
    - `!!` alone on the title line, so the next line becomes the title (also with `!today` and a blank line);
    - `!!` alone gives an empty title;
    - `!!` on a later line stays in the notes;
    - `plain()` keeps the `!!` text.

  The web tests also check the preview and capture endpoints for the title-line case, the empty title (400 on `text`, nothing created), `parse:false`, and the waiting token.
- **CR-2 (400 rejection only partly tested): closed.** `HighPrioEdgeCaseWebTests` covers these cases:
    - PATCH `highPrio:true` on a SOMEDAY task returns 400 problem+json with a `highPrio` field error, and neither the flag nor the version changes;
    - the same PATCH on a task in a tickler is refused the same way, and PATCH `highPrio:false` on that task returns 200;
    - create on SOMEDAY with the flag returns 400 problem+json with a `highPrio` error and creates no row, while create with `highPrio:false` succeeds.

  Not tested: a title-only PATCH on a SOMEDAY task. This is not a gap. The check at `TaskService.kt:437` looks at the stored state (`highPrioSince != null`), and `move()` (`TaskService.kt:206`) clears the flag whenever a task goes to SOMEDAY or into a tickler. So an unrelated PATCH cannot trip the check.

## Review of the added tests (verified, no finding)

- The assertions match the code. Examples:
    - a refused move into a past tickler keeps `highPrioSince`, because the clear and the validation run in one transaction that rolls back;
    - moves to NEXT, WAITING and SCHEDULED keep the original time after the clock advances;
    - complete and uncomplete keep the flag;
    - flagging and unflagging a done task is allowed;
    - the next FIXED occurrence starts without the flag;
    - `highPrioSince` in a PATCH is refused as read-only, and a non-boolean `highPrio` is refused;
    - the ETag increments, and a stale If-Match returns 412 and leaves the flag set.
- `HighPrioEdgeCaseWebTests` resets the time zone and the clock and deletes task rows in `@BeforeEach`, the same way as the existing GTD web tests. Test data is fictitious.
- Backup tests:
    - the export keeps microsecond precision, on a done task as well;
    - an unset value is absent or null in the export;
    - restore puts the exact values back, with rows ordered by id;
    - a `tasks.jsonl` line without `highPrioSince` (a backup made before this feature) restores with a null value.

  The `task(...)` helper now inserts 26 columns with 26 placeholders, so the count matches the extended schema.
- No existing test was weakened, skipped or deleted. The diff to `GtdBackupContributorTests` only adds lines, apart from the extended insert in the helper.

## Note on scope

The hand-off mentioned showing "High prio since" in the task's Markdown rendering. This was never built. No acceptance criterion in tasks/gtd-high-prio.md requires it, so it is not a finding.

## Round 1 notes on production code (still valid, no finding)

- Migration `V202612161200__gtd_task_high_prio.sql` is new, in `db/migration/gtd/`, adds a nullable timestamptz column, and is later than every existing version. No applied migration was edited.
- `apply()` keeps the original time on a repeated `true` and clears it on `false`. PATCH rejects `null` through `NOT_NULLABLE`.
- `move()` clears the flag for SOMEDAY or a non-null `ticklerDate` before validation runs. `complete()` keeps the value. `createNextOccurrence()` builds the new task without the flag.
- Capture passes the flag to `create`, the preview DTO exposes it, and `plain()` defaults it to false.
- Backup export and restore include `high_prio_since`, and the record field defaults to null for older backups. The round-trip fixture covers a high-prio task.
- The OpenAPI spec and the generated web models match the DTOs. Leaving `highPrio` out of `required` is a recorded assumption.

## Review conclusion

No material issues found.
