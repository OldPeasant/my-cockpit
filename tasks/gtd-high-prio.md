---
title: Server: high prio flag on tasks (model, API, rules, !! capture, backup)
status: done
owner: dell26/agent-1
deps: []
touches: [server/src/main/kotlin/ch/sonensei/cockpit/gtd,server/src/main/resources/db/migration/gtd,server/src/test/kotlin/ch/sonensei/cockpit/gtd,api/openapi.yaml,web/src/app/api/generated]
prio: 2
lease_until: 
---
## Goal
Server side of the **high prio** flag (SPEC.md §5.1, §5.2 "High prio", §4.5 `!!`): a single on/off flag on a task for the
rare task that is above everything else. Stored as a timestamp so clients can show its age and sort by it.

## Acceptance criteria
- [x] New Flyway migration in `db/migration/gtd/` adds nullable `task.high_prio_since` (timestamptz); no edit of applied migrations
  - verified (2026-12-16 13:22+0100 by dell26/agent-1): added server/src/main/resources/db/migration/gtd/V202612161200__gtd_task_high_prio.sql (alter table task add column high_prio_since timestamptz); git diff 5fdcb907f..HEAD shows no change to applied migrations; Flyway applied it in Testcontainers runs of HighPrioWebTests -> pass
- [x] Task API: responses carry `highPrio` (boolean) and `highPrioSince` (ISO-8601, nullable, read-only); create and
  update accept `highPrio`. `true` sets `highPrioSince` to now, `true` again keeps the original time, `false` clears it.
  ETag/If-Match and Problem Details behave as for other fields
  - verified (2026-12-16 13:22+0100 by dell26/agent-1): ./server/gradlew -p server test --tests '*HighPrioWebTests' --tests '*Task*' (Testcontainers Postgres) -> pass: set/true-again keeps time/false clears, create highPrio, highPrio null -> 400 problem+json, stale If-Match -> 412
- [x] Moving a task to SOMEDAY or setting a `ticklerDate` clears the flag (also through Inbox processing / list moves
  that do this). Completing keeps the value. The next occurrence of a recurring task starts without the flag
  - verified (2026-12-16 13:23+0100 by dell26/agent-1): HighPrioWebTests: move to SOMEDAY clears, move with ticklerDate clears, WAITING move keeps, complete keeps highPrioSince, next occurrence highPrio=false -> pass (plus existing Tickler*/Recurrence* tests pass)
- [x] Capture syntax: a standalone `!!` token sets high prio on the captured task, is shown in the capture preview
  response, and does not break `!today`/`!tomorrow`/`!yyyy-MM-dd`
  - verified (2026-12-16 13:23+0100 by dell26/agent-1): HighPrioWebTests: POST /api/v1/capture/preview 'Call the bank !! !tomorrow' -> highPrio=true, title 'Call the bank', dueDate 2026-03-02; POST /api/v1/capture with '!! !2026-03-05' -> highPrio task due 2026-03-05; all *Capture* tests pass
- [x] Backup/restore includes `high_prio_since`; the GTD backup round-trip test covers a high-prio task
  - verified (2026-12-16 13:23+0100 by dell26/agent-1): GtdBackupFixture has a high-prio task (highPrioSince with micros); ./server/gradlew -p server test --tests '*BackupRoundTripTest' --tests '*GtdBackup*' -> pass
- [x] `api/openapi.yaml` and `web/src/app/api/generated/` regenerated (see `api/README.md`)
  - verified (2026-12-16 13:23+0100 by dell26/agent-1): ./server/gradlew -p server updateOpenApi and npm --prefix web run api:gen -> api/openapi.yaml + 5 generated models updated and committed; npm --prefix web run check -> 203 test files passed
- [x] Tests for set / set-again keeps time / clear / Someday clears / tickler clears / recurrence / `!!`.
  `cd server && ./gradlew check` and `sh scripts/check.sh` pass
  - verified (2026-12-16 13:34+0100 by dell26/agent-1): Tests HighPrioWebTests, HighPrioEdgeCaseWebTests, CaptureParserHighPrioTests, GtdBackupContributorTests (set/set-again/clear/Someday/tickler/recurrence/!!) -> pass; ./server/gradlew -p server check jacocoTestReport -> exit 0; sh scripts/check.sh run by done

## Notes
- Owner's request 2026-12-16: one flag, no priority levels, meant to stay rare. Spec amendment in commit
  "SPEC: high prio flag for tasks".
- No dashboard or review changes here (`dash-review-high-prio-server`).
- ASSUMPTION (2026-12-16 13:22+0100 by dell26/agent-1): highPrio in TaskResponse/CapturePreviewResponse is not marked required in OpenAPI (server always sends it): required broke dozens of web/Android test fixtures outside this task's touches; client tasks can rely on it being present
- ASSUMPTION (2026-12-16 13:22+0100 by dell26/agent-1): Setting highPrio=true on a SOMEDAY task or one in a tickler (create or PATCH) is rejected with 400 Problem Details (field highPrio); setting it on a done task is allowed. Spec only says moves clear it
- done by dell26/agent-1: `sh scripts/check.sh` passed in 459s on c230ad2d1; criteria verified 7/7
