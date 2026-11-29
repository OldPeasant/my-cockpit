# Test Report

Date: 2026-11-29

Task: mail-action-vanished-npe - Mail actions: 500 on moving 2+ messages (Angus VANISHED NPE with QRESYNC)

Scope: task commits on top of base 392d65db9a0d1d014c94c2fe290266d31d7a9745 (merge-base with origin/main after the parent rebased the task; the base given by the parent was 8a98c0b901d1eb2f70d1f1977aa62ca9062a1581, measured HEAD b33368b9e62290c0f57b91539534fdaf37edb2e9). `git diff --stat 9b254d413 b33368b9e -- server/src/main docs/upstream` is empty: the rebased HEAD has the same production code as the HEAD the parent handed over (9b254d413), and `git diff 392d65db..b33368b9e` touches exactly the task's 8 files (5 production/doc files, 3 test files). Uncommitted inputs: the test changes listed below (working tree, not committed).

Requirements:
- tasks/mail-action-vanished-npe.md (acceptance criteria 1-4, release/unhold notes, recorded assumption)
- AGENTS.md project notes, docs/ARCHITECTURE.md "Coverage"
- Parent instructions (Archive/Move actions, VANISHED comma lists and EARLIER, server without MOVE)

## Test files changed

- `server/src/test/kotlin/ch/sonensei/cockpit/mail/imap/ScriptedQresyncImapServer.kt` (configurable capabilities, optional unsolicited `* VANISHED 1:3` on NOOP and IDLE, `COPY`/`UID COPY` with COPYUID, plain `EXPUNGE`, `LIST`, EXAMINE answers READ-ONLY)
- `server/src/test/kotlin/ch/sonensei/cockpit/mail/imap/VanishedSafeImapStoreTests.kt`
- `server/src/test/kotlin/ch/sonensei/cockpit/mail/api/MailActionQresyncTests.kt`
- `server/src/test/kotlin/ch/sonensei/cockpit/mail/sync/ImapIdleConnectorVanishedTests.kt` (new)

## Tests added or updated

Count: 9 new test methods (the 6 existing ones kept unchanged in behavior); 15 tests in the three focused classes, all passing.

New tests:
- MailActionQresyncTests: `archive, spam and move of three messages each return ok for every id and the rows follow COPYUID`; `without MOVE, a delete of three messages copies, expunges by UID and the rows follow COPYUID`; `without UIDPLUS, a permanent delete of three messages in Trash expunges the folder and removes the rows`
- VanishedSafeImapStoreTests: `split matches case-insensitively, keeps every UID of mixed lists and ranges, and leaves tagged or malformed lines alone`; `an unsolicited multi-UID VANISHED on NOOP while the folder is open with QRESYNC crashes a plain store`; `an unsolicited multi-UID VANISHED on NOOP while the folder is open with QRESYNC expunges all three on the safe store`; `MailSessions connects a safe store whose named and listed folders split VANISHED`
- ImapIdleConnectorVanishedTests: `a plain Angus store fails the IDLE with an NPE on a multi-UID VANISHED (the bug on this path)`; `the IDLE session survives a multi-UID VANISHED, then await returns and refresh and close work`

## Requirement coverage

Focused command (F): `cd server && ./gradlew test --tests 'ch.sonensei.cockpit.mail.imap.VanishedSafeImapStoreTests' --tests 'ch.sonensei.cockpit.mail.api.MailActionQresyncTests' --tests 'ch.sonensei.cockpit.mail.sync.ImapIdleConnectorVanishedTests'` (run together with `ktlintCheck`).
Full command (C): `cd server && ./gradlew check jacocoTestReport`.

| Requirement | Tests | Command | Result |
|---|---|---|---|
| AC1: Delete (move to Trash) of 3 messages on a QRESYNC connection returns ok for every id, rows follow COPYUID, no 500 | MailActionQresyncTests `delete of three messages to Trash ...` (existing) | F, C | Pass |
| AC1: Archive, Spam and Move (explicit target) of 3 messages, same expectations | MailActionQresyncTests `archive, spam and move of three messages ...` | F, C | Pass |
| AC1: permanent delete in Trash of 3 messages (UID EXPUNGE answered by VANISHED 1:3) | MailActionQresyncTests `permanent delete of three messages in Trash ...` (existing) | F, C | Pass |
| AC1: fallback without MOVE (UID COPY + STORE + UID EXPUNGE answered by VANISHED 1:3) keeps COPYUID locations | MailActionQresyncTests `without MOVE, a delete ...` | F, C | Pass |
| AC1: permanent delete without UIDPLUS (plain EXPUNGE answered by VANISHED 1:3) | MailActionQresyncTests `without UIDPLUS, a permanent delete ...` | F, C | Pass |
| AC1: capabilities read before folder.open, so the action uses the one pooled connection (the scripted server accepts a single connection, a second one would fail every action) | all MailActionQresyncTests success tests | F, C | Pass |
| AC1: fix is not a blanket NPE catch; the command counts as applied only when it was (messages really expunged, COPYUID kept) | VanishedSafeImapStoreTests `safe store moves three messages ...` (existing) | F, C | Pass |
| AC2: header sync / any open QRESYNC folder survives an unsolicited multi-UID VANISHED | VanishedSafeImapStoreTests NOOP tests (plain store NPE, safe store expunges all three, folder stays open) | F, C | Pass |
| AC2: Inbox IDLE path (ImapIdleConnector) survives a multi-UID VANISHED during IDLE, no exception that would cause a reconnect loop | ImapIdleConnectorVanishedTests (plain store NPE during IDLE; real ImapIdleConnector await/refresh/close succeed) | F, C | Pass |
| AC2: every store factory hands out the safe store, including folders created from LIST | VanishedSafeImapStoreTests `MailSessions connects a safe store ...`; ImapIdleConnectorVanishedTests (connector path) | F, C | Pass |
| AC3: regression reproduces the bug before the fix (scripted QRESYNC/MOVE/UIDPLUS server, UID MOVE of 3 answered with VANISHED + COPYUID) | `plain Angus store fails with an NPE ...`, `a plain Angus store fails a delete of three messages with the VANISHED NPE (the bug)` (existing), plus IDLE and NOOP plain-store tests | F, C | Pass |
| AC3: VANISHED parsing: comma lists, ranges, single UID, EARLIER untouched, tagged and malformed lines untouched | VanishedSafeImapStoreTests split tests | F, C | Pass |
| AC3: `cd server && ./gradlew check` passes | whole server suite | C | Pass |
| AC4: upstream bug report text in docs/upstream/angus-mail-vanished-npe.md | none (documentation, reviewed for presence only) | not applicable | Not testable |

## Focused test execution

Command:

`cd server && ./gradlew ktlintCheck test --tests 'ch.sonensei.cockpit.mail.imap.VanishedSafeImapStoreTests' --tests 'ch.sonensei.cockpit.mail.api.MailActionQresyncTests' --tests 'ch.sonensei.cockpit.mail.sync.ImapIdleConnectorVanishedTests'`

Result:

Pass (VanishedSafeImapStoreTests 7, MailActionQresyncTests 6, ImapIdleConnectorVanishedTests 2; 0 failures, 0 skipped; ktlint clean).

## Full test execution

Command:

`cd server && ./gradlew check jacocoTestReport`

Result:

Pass (BUILD SUCCESSFUL in 3m 45s, 2026-11-29 16:28:06 to 16:31:58 +01:00). Web and Android suites were not run: the task and these tests change only server code.

## .taskcheck

Result:

Pass for the parts this task touches: `sh scripts/check.sh tfp server` -> "all checks passed (tfp server)" (22 gate tests OK, server ktlint + tests). The web and android parts were not run here; the parent runs the full `.taskcheck` before `done`.

## Bugs found

None. No production defect was found in the task scope.

Observation, not verified and outside this task's diff: Angus's `moveUIDMessages`/`copyUIDMessages` appear to require UIDPLUS, so a server with MOVE but without UIDPLUS may get `REJECTED` for moves. This path was not changed by the task and no test was added for it; the parent may decide whether it deserves its own task.

## Coverage

Status: verified (fresh full-suite run on a stable snapshot).

Metric: whole-file coverage of task-changed production files.
Changed-line coverage: measured by intersecting JaCoCo per-line counters (`ci`/`mi`/`cb`/`mb`) from the final report with the added/modified lines of `git diff -U0 392d65db..b33368b9e -- server/src/main`: 28/28 changed executable lines covered (100%); branches on changed lines 21/24 (87.5%), the 3 missed are in VanishedSafeImapStore.kt lines 67 and 69 (see gaps).

Evidence:
- Task id, immutable base, measured HEAD, and task-owned commits/file-scope source: mail-action-vanished-npe; parent-supplied base 8a98c0b901d1eb2f70d1f1977aa62ca9062a1581; the parent rebased while this run was in progress, new merge-base 392d65db9a0d1d014c94c2fe290266d31d7a9745; measured HEAD b33368b9e62290c0f57b91539534fdaf37edb2e9. Ownership: the task file's touches and the parent's file list; the production diff equals the pre-rebase HEAD 9b254d413 (empty diff for server/src/main and docs/upstream).
- Source/test snapshot identifier (including uncommitted inputs): HEAD b33368b9e plus working-tree test files with sha256: ScriptedQresyncImapServer.kt 0d0b8059f3bae490..., VanishedSafeImapStoreTests.kt 878307b02b121558..., MailActionQresyncTests.kt bc4af7b875258614..., ImapIdleConnectorVanishedTests.kt fd3b907bf6c32a5a...; hashes identical before and after the final run.
- Exact included files: `server/src/main/kotlin/ch/sonensei/cockpit/mail/api/MailActionService.kt`, `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/MailSessions.kt`, `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/VanishedSafeImapStore.kt` (new), `server/src/main/kotlin/ch/sonensei/cockpit/mail/sync/ImapIdleConnector.kt`. Excluded: `docs/upstream/angus-mail-vanished-npe.md` (documentation), the three test files. No renames or deletions.
- Provider/version, command, working directory, and test selection: JaCoCo via the Gradle `jacoco` plugin (Gradle 9.8.1 default tool version, not pinned in build.gradle.kts); `./gradlew check jacocoTestReport`; working directory `server/`; whole server test suite.
- Run start/completion time and exit status: 2026-11-29T16:28:06+01:00 to 16:31:58+01:00, exit 0 (BUILD SUCCESSFUL).
- Generated report paths and report hashes/run identifier: `server/build/reports/jacoco/test/jacocoTestReport.xml`, sha256 a157d6b3fc4d6b9630c869bd26c49ec2ca58561c3297189685fee9b433241aa6, written 16:31:54 +01:00 (inside the run window).
- Evidence outputs are fresh and inputs stayed unchanged: yes (report timestamp inside the run; HEAD and test file hashes identical before and after).
- Final run after latest test additions and production fixes: yes (no production change after the run; no fixer has run yet).

Values below use covered/total (percentage); JaCoCo counters INSTRUCTION (as statements), BRANCH, METHOD, LINE.

| Changed file | Statements | Branches | Functions | Lines |
|---|---:|---:|---:|---:|
| `server/src/main/kotlin/ch/sonensei/cockpit/mail/api/MailActionService.kt` | 1596/1667 (95.7%) | 149/162 (92.0%) | 46/46 (100%) | 216/216 (100%) |
| `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/MailSessions.kt` | 517/611 (84.6%) | 58/61 (95.1%) | 20/21 (95.2%) | 80/93 (86.0%) |
| `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/VanishedSafeImapStore.kt` | 144/150 (96.0%) | 15/18 (83.3%) | 9/9 (100%) | 16/16 (100%) |
| `server/src/main/kotlin/ch/sonensei/cockpit/mail/sync/ImapIdleConnector.kt` | 140/184 (76.1%) | 2/4 (50.0%) | 10/10 (100%) | 39/52 (75.0%) |
| Aggregate (summed counters, all 4 scoped files measured, none missing) | 2397/2612 (91.8%) | 224/245 (91.4%) | 85/86 (98.8%) | 351/377 (93.1%) |

Before the new tests (first full run, 16:22-16:27, report sha256 e5fddc96...), `MailSessions.connectImap` (lines 112-121, including the changed line 115) and `VanishedSafeImapStore.newIMAPFolder(ListInfo)` (lines 39, 55) were not executed by any test; both are covered now.

| File and uncovered lines/branch locations | Required behavior or risk | Action/test added or reason left uncovered |
|---|---|---|
| `VanishedSafeImapStore.kt:67` (1 branch: a `Response` that is not an `IMAPResponse`) | defensive type guard | Left: Angus hands IMAPFolder only IMAPResponse objects; the guard is trivially correct |
| `VanishedSafeImapStore.kt:69` (2 branches: `parseUIDSets`/`toArray` returning null) | defensive null handling after the regex already restricted input to digits, `:` and `,` | Left: not reachable with the current Angus parser (`* VANISHED ,` is covered and yields null through the size check) |
| `MailSessions.kt:113` (imaps branch), `118-119` (connect failure), `126-137` (`checkSmtp`) | pre-existing code, not changed by the task | Left: outside the task's change |
| `ImapIdleConnector.kt:69` (imaps), `83` (no IDLE), `87-95` (error paths), `106-107` (IDLE failure), `128-129` (close failure) | pre-existing code, not changed by the task | Left: outside the task's change; the changed line 80 is covered |
| `MailActionService.kt:156,193,263,295,326,389,456,458` and partial branches there | pre-existing code (null-safety, finally, cache conflict) | Left: none is on a changed line; all 10 changed executable lines and their 6 branches are covered |

## Unable to test

- A real mail server with QRESYNC (Dovecot, etc.): not available here and GreenMail lacks QRESYNC; the scripted socket server stands in, as the criterion allows.
- AC4 (upstream bug report text) is documentation; only its presence was checked.
- Web and Android suites: not run, no changes there.

## Round 2

Date: 2026-11-29

Final revision: cada03240b9802b4aac52eaabc8354c616eb5f13, the parent's final reviewed code; it was given as 616734284aadac16ebdf903a20a14bf6fd109a3c before a rebase. While this report was being updated, the clone moved to 812b4ac06bcd9a4f7523fd5b217c606dcf04394d. `git diff --stat cada03240 812b4ac06 -- . ':!tasks' ':!reviews'` is empty, so the code and tests there are identical. Base: 392d65db9a0d1d014c94c2fe290266d31d7a9745.

Changes since round 1 (measured at b33368b9e):
- 0553085e4 (now 0eab1eb28 / c94f478f4): the round-1 tests listed above, committed unchanged.
- 616734284 (now cada03240 / 812b4ac06): comments and docs only. It changes the KDoc in `VanishedSafeImapStore.kt`, `docs/upstream/angus-mail-vanished-npe.md` and `reviews/mail-action-vanished-npe/fixes.md`. None of the changed Kotlin lines is code (checked with `git show 616734284 -- '*.kt'`).
- `git range-diff 392d65db..616734284 392d65db..cada03240` lists all 8 task commits as patch-identical. The only extra commits are heartbeat and assume commits on `tasks/`.

No new tests were added in round 2.

Execution: in this round the test-writer could not run Gradle, because the permission system refused it. The parent ran the command below on the final revision. The test-writer read the resulting JUnit XML files and did not run them itself.

Command: `./server/gradlew -p server check -q` (equivalent to `cd server && ./gradlew check -q`), at HEAD cada03240, about 16:38 to 16:40 +01:00. The parent reported exit 0 with no FAILED output.

Focused classes, from `server/build/test-results/test/TEST-*.xml` (files written 2026-11-29 16:40:00 +01:00, inside the parent's run window):

| Test class | Tests | Failures | Errors | Skipped | Suite timestamp (UTC) |
|---|---:|---:|---:|---:|---|
| `ch.sonensei.cockpit.mail.imap.VanishedSafeImapStoreTests` | 7 | 0 | 0 | 0 | 2026-11-29T15:39:38Z |
| `ch.sonensei.cockpit.mail.api.MailActionQresyncTests` | 6 | 0 | 0 | 0 | 2026-11-29T15:39:07Z |
| `ch.sonensei.cockpit.mail.sync.ImapIdleConnectorVanishedTests` | 2 | 0 | 0 | 0 | 2026-11-29T15:39:45Z |

Result: Pass. The 15 focused tests match the round-1 counts, and the full server `check` passed.

Coverage: no new measurement. The round-1 numbers above still apply to the final revision, because no executable production line changed after b33368b9e (KDoc and docs only). JaCoCo was not re-run in round 2.

## Summary

Tests and task-scoped coverage are sufficient; no production defects found.
