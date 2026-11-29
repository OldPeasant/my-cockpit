# Test Report

Date: 2026-11-29

Task: mail-folder-unread-api - Mail API: unread count per folder

Scope: base 23228630f5f524ec992db7ec613cab149b6a5ef0 to HEAD 59543d0d8a33575d031ebda0a8faafa9512d458e (branch main).
Task-owned code commits: 728610355 (server: unreadCount per folder) and 3bbf6adde (openapi.yaml and web client
regeneration, web fixtures). The parent named them 2e63ac320 and 73c038df9; those are the pre-rebase hashes, the
diffs are the same task changes. HEAD 59543d0d8 only adds `reviews/mail-folder-unread-api/review.md`. The other
commits in the range touch only `tasks/`. Uncommitted inputs: the two test files listed below (mine). An unrelated
modification of `android/app/src/test/java/ch/sonensei/cockpit/mail/list/MailFolderManageModelsTest.kt` was present
in the working tree; it is not mine and not part of this measurement (server only).

Requirements:
- `tasks/mail-folder-unread-api.md` acceptance criteria and recorded assumptions
- parent instructions (real READ/UNREAD via the action API with a mail server, MAIL_FOLDER event, optional single-query check)
- `docs/ARCHITECTURE.md` "Coverage", existing test conventions (`@ExternalTest` GreenMail tests run in `integrationTest`)

## Test files changed

- `server/src/test/kotlin/ch/sonensei/cockpit/mail/imap/MailFolderUnreadCountWebTests.kt` (extended)
- `server/src/test/kotlin/ch/sonensei/cockpit/mail/imap/MailFolderUnreadCountGreenMailTests.kt` (new, `@ExternalTest`)

## Tests added or updated

Count: 7 (2 in MailFolderUnreadCountWebTests, 5 in MailFolderUnreadCountGreenMailTests)

MailFolderUnreadCountWebTests (Spring + Postgres Testcontainer, part of `test`/`check`):
- `the folder list needs the same number of queries for one folder as for many`: enables Hibernate statistics at
  runtime (restored afterwards, no configuration change), counts prepared JDBC statements of one GET of the folder
  list for an account with 1 folder and for an account with 7 folders (6 with messages, 1 non-selectable); asserts
  the count is greater than 0 and identical. An N+1 count would add a statement per folder.
- `a patched folder reports its own unread count, a non-selectable one 0`: PATCH `{"role": "ARCHIVE"}` returns the
  folder's own unreadCount (2, not the other folder's 4) and 0 for a non-selectable folder.

MailFolderUnreadCountGreenMailTests (GreenMail IMAP, real MailActionService via POST /api/v1/mail/messages/actions,
`@RecordApplicationEvents`):
- `READ and UNREAD change the unread count and publish a MAIL_FOLDER event for the folder`: 3 to 1 to 2 to 0, with a
  `MAIL_FOLDER` UPDATED event for INBOX after each action.
- `ARCHIVE moves the unread count to the target folder and publishes events for both folders`: INBOX and Archive
  counts change and both get events (Junk gets none); then SPAM moves the count to Junk with events for INBOX and Junk.
- `DELETE moves the unread count to Trash, and deleting from Trash drops it`: events for INBOX and Trash, then Trash.
- `a sync that brings new messages or a seen flag set by another client changes the count`: appended messages and a
  SEEN flag set by another IMAP client change the count after `syncFolder`, with a `MAIL_FOLDER` event.
- `the folder list returned by a manual folder sync carries the unread counts`: POST `/folders/sync` returns counts.

## Requirement coverage

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: required unreadCount = cached messages with seen=false; empty and non-selectable folders 0 | Web: `each folder reports its unread messages, empty and non-selectable folders report 0`, `messages without a location are not counted`, `a patched folder reports its own unread count, a non-selectable one 0`; GreenMail: `the folder list returned by a manual folder sync carries the unread counts` | `./gradlew test --tests '*MailFolderUnreadCountWebTests'`; `./gradlew integrationTest --tests '*MailFolderUnreadCountGreenMailTests'` | Pass |
| AC1: one aggregate query per folder list (no N+1, no IMAP round trip) | `the folder list needs the same number of queries for one folder as for many` (the web tests use unreachable IMAP hosts, so any IMAP round trip would fail them) | `./gradlew test --tests '*MailFolderUnreadCountWebTests'` | Pass |
| AC2: count follows read/unread with a MAIL_FOLDER event for the folder | `READ and UNREAD change the unread count and publish a MAIL_FOLDER event for the folder` | `./gradlew integrationTest --tests '*MailFolderUnreadCountGreenMailTests'` | Pass |
| AC2: count follows archive, spam, delete (move between folders) with events for each affected folder | `ARCHIVE moves the unread count ...`, `DELETE moves the unread count to Trash ...` | same | Pass |
| AC2: count follows a sync with new or changed messages, with event | `a sync that brings new messages or a seen flag set by another client changes the count` | same | Pass |
| AC2: explicit MOVE action | not separately tested; MOVE shares the move path used by ARCHIVE/SPAM/DELETE (MailActionService `Operation.Move`) | n/a | Not run: covered through ARCHIVE/SPAM/DELETE |
| AC3: openapi.yaml and web client regenerated, web check passes | outside this helper's server scope | n/a | Not run: parent verifies with `cd web && npm run check` |
| AC4: tests cover the count (mix, empty folder, several folders and accounts) and its change after read/unread; `./gradlew check` passes | all of the above plus `counts are per account`, `the count follows a changed seen flag` | `cd server && ./gradlew check jacocoTestReport` | Pass |

## Focused test execution

Command:

`cd server && ./gradlew test --tests '*MailFolderUnreadCountWebTests'`

Result:

Pass (7 tests, 0 failures)

Command:

`cd server && ./gradlew integrationTest --tests '*MailFolderUnreadCountGreenMailTests' ktlintTestSourceSetCheck`

Result:

Pass (5 tests, 0 failures; ktlint clean). The first run had 3 failures caused by a test bug (Jackson 3
`JsonNode.map` maps the node itself, not its elements); fixed in the test with `toList().map`.

## Full test execution

Command:

`cd server && ./gradlew check jacocoTestReport`

Result:

Pass: BUILD SUCCESSFUL in 4m 33s, 5350 tests, 0 failures, 0 skipped; ktlint main and test source sets clean.
`integrationTest` was run only for the new class (the full external suite is not part of `check`).

## .taskcheck

Result:

Not run: the server part of it (`./gradlew check`) passed above; `scripts/check.sh` also runs web and Android, which
this server-only change does not touch, and the parent runs `.taskcheck` before `done` (avoids parallel Gradle runs).

## Bugs found

None. All new tests pass against the current implementation.

## Coverage

Status: verified (server `test` task, JaCoCo).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: not measured (not supported by the configured tooling without extra scripting).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: mail-folder-unread-api; base
  23228630f5f524ec992db7ec613cab149b6a5ef0; HEAD 59543d0d8a33575d031ebda0a8faafa9512d458e; task commits 728610355 and
  3bbf6adde from `git log` and `git diff --stat 23228630f..HEAD`, matching the parent's description.
- Source/test snapshot identifier (including uncommitted inputs): production files unchanged since HEAD
  (sha256 MailFolderUnreadCounts.kt 34d87832f8da..., MailAccountController.kt 6739ac276a6d...,
  MailRepositories.kt d10d6cd345f5...). MailFolderUnreadCountWebTests.kt sha256 68d9da8e0a47... (same before and after
  the coverage run). MailFolderUnreadCountGreenMailTests.kt sha256 a2b9c26bac53... at the coverage run, 3fec44d0ce52...
  final (one GreenMail test added afterwards; the class is tagged external and excluded from `test`, so it does not
  affect these JaCoCo numbers).
- Exact included files: `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/MailFolderUnreadCounts.kt`,
  `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/MailAccountController.kt`,
  `server/src/main/kotlin/ch/sonensei/cockpit/mail/model/MailRepositories.kt`. Excluded: `api/openapi.yaml` and
  `web/src/app/api/generated/models/mail-folder-response.ts` (generated), web `*.spec.ts`/`testing.ts` fixtures (tests),
  `tasks/`, `reviews/` (not code). No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via Gradle `jacoco` plugin;
  `./gradlew check jacocoTestReport` in `server/`; full `test` task (tag `external` excluded).
- Run start/completion time and exit status: 2026-11-29T09:54:24+01:00 to 09:58:58+01:00, BUILD SUCCESSFUL (exit 0).
- Generated report paths and report hashes/run identifier: `server/build/reports/jacoco/test/jacocoTestReport.xml`
  sha256 b3a33855e37b38f6c993d1289d0e6bce8680428066cf6b0b5de361c818afbd0f.
- Evidence outputs are fresh and inputs stayed unchanged: the test task re-executed (test classes changed), the report
  was regenerated by this run; production files and the web test file had identical hashes before and after.
- Final run after latest test additions and production fixes: yes for the `test`-task tests; the last GreenMail test
  added afterwards is not part of the JaCoCo `test` run (verified separately in `integrationTest`). No production
  fixes were made.

Values below use covered/total (percentage); zero-denominator or unsupported metrics are N/A.
"Statements" are JaCoCo instructions.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/MailFolderUnreadCounts.kt` | 69/69 (100%) | 8/8 (100%) | 4/4 (100%) | 8/8 (100%) |
| `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/MailAccountController.kt` | 1021/1139 (89.6%) | 34/40 (85.0%) | 82/108 (75.9%) | 236/242 (97.5%) |
| `server/src/main/kotlin/ch/sonensei/cockpit/mail/model/MailRepositories.kt` | N/A | N/A | N/A | N/A |

MailRepositories.kt contains only Spring Data interfaces (no bytecode of their own; the queries run through the
repository proxy), so JaCoCo reports no counters for it. `countUnreadByFolder` and
`countByFolderIdAndUidIsNotNullAndSeenFalse` are exercised by the web tests (list and PATCH). Aggregate over the two
measured files: statements 1090/1208 (90.2%), branches 42/48 (87.5%), functions 86/112 (76.8%), lines 244/250 (97.6%);
MailRepositories.kt is not included (no counters). Most of the controller's missed instructions are pre-existing
(schema/data class accessors in lines 414-618, account `toResponse` lines 676-677).

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `MailAccountController.kt:239` (`syncFolders` returning `toListResponse`) | AC1: every endpoint returning MailFolderResponse | Needs a mail server, so not reachable in `test`; added GreenMail test `the folder list returned by a manual folder sync carries the unread counts` (passes in `integrationTest`, not counted by JaCoCo) |
| `MailAccountController.kt:399` branch `counts[it.id] ?: 0` | defensive default | Not reachable: `MailFolderUnreadCounts.of(accountId, folders)` returns an entry for every folder; justified gap |
| `MailAccountController.kt:305` one branch of `checkNotNull(folder)` | pre-existing guard (a PATCH that neither renames nor changes the role) | Unchanged pre-existing logic; not task behavior |
| `MailAccountController.kt:350` (create folder response) | AC1: POST create returns unreadCount | Covered by existing tests in `test` (line hit); creating on IMAP is otherwise exercised in existing GreenMail tests |

## Unable to test

- Web regeneration and `npm run check` (AC3): outside this server-scoped helper run; the parent verifies it.
- A dedicated MOVE action test was not added; MOVE, ARCHIVE, SPAM and DELETE share the same move path in
  MailActionService and three of them are tested. No follow-up needed unless the reviewer wants it explicitly.

## Summary

Tests added and all validation passed. Tests and task-scoped coverage are sufficient; no production defects found.
