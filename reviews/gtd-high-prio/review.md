# Code Review

Date: 2026-12-16

Task: gtd-high-prio - Server: high prio flag on tasks (model, API, rules, !! capture, backup)

Scope: task commits of gtd-high-prio. Originally 747879fc1 and 27d8fb211 on base 5fdcb907f; after the rebase they are dbec41990 and b75170cd7. Between 27d8fb211 and HEAD only `tasks/gtd-high-prio.md` changed (verify commits), so the reviewed code diff is identical (`git diff 5fdcb907f..27d8fb211`). Static review only (Gradle not run, at the parent's request).

Requirements:
- tasks/gtd-high-prio.md acceptance criteria and recorded assumptions (highPrio optional in OpenAPI; highPrio=true on SOMEDAY/tickler task rejected with 400)
- SPEC.md §4.5 (`!!` capture token), §5.1 data model (`high_prio_since`), §5.2 "High prio"
- docs/ARCHITECTURE.md and AGENTS.md project notes (Flyway naming, generated API files, backup round-trip)

Git range:
- Branch: main
- HEAD: b75170cd7c81a6e1da1f32a6d45d47b0d005fb97
- Base/start: 5fdcb907f6cf1cc5ddfc0015e59e1cde35227839
- Commits reviewed: 2 code commits (dbec41990 and b75170cd7, which were 747879fc1 and 27d8fb211 before the rebase), plus the 6 verify commits that touch only the task file

Summary: 0 P0, 0 P1, 2 P2, 0 P3

## P0 Critical

None.

## P1 High

None.

## P2 Medium

- [ ] **CR-1 | `!!` parsing has no CaptureParser unit tests for its edge cases**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/gtd/domain/CaptureParser.kt:86`
    - Category: Tests
    - Problem: The new branch `if (sigil == "!" && token == "!")` is only exercised by one web test (`HighPrioWebTests`, `!!` followed by a date token). `CaptureParserTests` / `CaptureParserEdgeCaseTests` contain no `!!` case. Behavior that depends on the exact regex match is not tested: `!!!` and `!!,` must stay text (the token is not exactly `!`); `Wow!! great` must stay text (no whitespace before the token); a title line made only of `!!` must take the next line as the title; `!!` together with `>next` / `^waiting` / `#project`; and `!!` on a line after the title line must not set the flag. The SPEC calls it "a standalone token, not a due date", so these boundaries are part of the requirement.
    - Why it matters: The parser is pure and regex-driven. A small change to `TOKEN` or to the order of the checks could silently make `!!!` set the flag or eat `!!` in normal text. The web test would not notice.
    - Suggested fix: Add parametrized cases to `CaptureParserTests` for the inputs listed above, asserting `highPrio`, `title` and `dueDate`.

- [ ] **CR-2 | The 400 rejection of highPrio on SOMEDAY/tickler tasks is only partly tested**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/gtd/domain/TaskService.kt:437`
    - Category: Tests
    - Problem: The recorded assumption says that setting `highPrio=true` on a SOMEDAY task or a task in a tickler is rejected with 400 Problem Details on field `highPrio`, for both create and PATCH. `HighPrioWebTests` only covers create on SOMEDAY, and it asserts nothing but `isBadRequest()` (no problem+json content type, no `highPrio` field error). PATCH `{"highPrio":true}` on a SOMEDAY task, and on a task that was moved into a tickler, is not tested. Neither is the other half of the rule: PATCH `{"highPrio":false}` on such a task must still succeed, and so must a PATCH of an unrelated field.
    - Why it matters: The PATCH path is how clients will set the flag. Without these tests, the decided behavior could change without anyone noticing, for example to silently ignoring the flag or to rejecting harmless PATCHes.
    - Suggested fix: Add web tests: create on SOMEDAY with `highPrio:true` returns 400 problem+json with an error on field `highPrio`. PATCH `highPrio:true` on a SOMEDAY task and on a ticklered task returns 400 and leaves `highPrioSince` null. PATCH `highPrio:false` or a title change on those tasks returns 200.

## P3 Low

None.

## Review notes (verified, no finding)

- Migration `V202612161200__gtd_task_high_prio.sql` is new, in `db/migration/gtd/`, nullable timestamptz, and later than every existing version. No applied migration was edited.
- `apply()` keeps the original time on a repeated `true` (`task.highPrioSince ?: clock.storableInstant()`) and clears it on `false`. PATCH rejects `null` through `NOT_NULLABLE`, and the stale If-Match test covers the ETag check.
- `move()` clears the flag for SOMEDAY or a non-null `ticklerDate` before validation runs. `ticklerDate` can only be set through `move()` (it is not in `TaskChanges`), and no other service moves tasks to SOMEDAY or sets a tickler (MailGtdService creates tasks without the flag). `complete()` keeps the value. `createNextOccurrence()` builds a new `Task` without the flag.
- Capture: `CaptureService` passes the flag to `create`. The preview DTO exposes it, and `plain()` defaults it to false. Capture never targets SOMEDAY, so the validation cannot reject a capture.
- Backup: export reads `high_prio_since`, restore inserts it (25 columns and 25 placeholders match), and the record field defaults to null for older backups. The fixture adds a high-prio task with microsecond precision, and the round-trip snapshot (`select * from task`) covers the new column.
- OpenAPI and generated web models match the DTOs. Leaving `highPrio` out of `required` is a recorded assumption.

## Review conclusion

No material issues found. The two P2 findings are test gaps around behavior that is already implemented correctly. Fixing them is recommended but not required before completion.
