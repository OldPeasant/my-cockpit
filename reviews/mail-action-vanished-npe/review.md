# Code Review

Date: 2026-11-29

Task: mail-action-vanished-npe - Mail actions: 500 on moving 2+ messages (Angus VANISHED NPE with QRESYNC)

Scope: Round 1: `git diff 8a98c0b9..b33368b9e -- server docs/upstream` (task commits on top of base 8a98c0b9; the code diff is identical to the earlier revision 9b254d413 before the history was rebased, checked with `git diff 9b254d413 b33368b9e -- server docs/upstream`, which is empty). Round 2 (delta): `git diff b33368b9e 616734284 -- server docs`, final reviewed revision 616734284aadac16ebdf903a20a14bf6fd109a3c on base 392d65db9a0d1d014c94c2fe290266d31d7a9745.

Requirements:
- tasks/mail-action-vanished-npe.md (goal, acceptance criteria 1-4, recorded assumptions and release notes)
- AGENTS.md project notes (module boundaries, logging, lint, assumptions/ADR rule)
- Parent instructions: check VANISHED splitting (order, ranges, EARLIER, Angus message cache, COPYUID), coverage of every QRESYNC path, upstream report accuracy; in round 2 check CR-1, CR-2 and the new tests for correctness and flakiness (ports, timeouts, threads); Gradle not run by the reviewer

Git range:
- Branch: main
- HEAD: 616734284aadac16ebdf903a20a14bf6fd109a3c (reviewed revision; the current local HEAD cada03240 is the same change after a rebase, `git diff 616734284 cada03240 -- server docs` is empty)
- Base/start: 392d65db9a0d1d014c94c2fe290266d31d7a9745 (round 1 base before rebase: 8a98c0b901d1eb2f70d1f1977aa62ca9062a1581)
- Commits reviewed: round 1: 6 code/doc commits (f0839b69c, 4d54106c1, ba03042ee, 10015f680, 83c0b5d20, b33368b9e); round 2: 2 commits (0553085e4, 616734284)

Summary: 0 P0, 0 P1, 0 P2 open, 1 P3 open (round 1 CR-1 resolved, CR-2 resolved; round 2 adds CR-3, P3)

## Round 1 (reviewed revision b33368b9e)

### What was checked

- `VanishedSafeImapStore` builds the store the same way `Session.getStore(protocol)` does (same `URLName`, the
  `imap`/`imaps` property prefix through `name`, `isSSL` for `imaps`); both `newIMAPFolder` factories are
  overridden, so `getFolder`, `list` and folders created from a parent folder are all `VanishedSafeImapFolder`.
- All IMAP store creation in `server/src/main` goes through `MailSessions.connectImap` (pool: actions and header
  sync) or `ImapIdleConnector.open`; no other `getStore`/`IMAPStore(` call remains. The IDLE store opens INBOX with
  plain `open(READ_ONLY)` (no ResyncData, so no `ENABLE QRESYNC`), and is covered by the safe store anyway.
- Splitting: the regex accepts only a digits/`:`/`,` set right after `VANISHED`, so `VANISHED (EARLIER) ...` and
  single-UID responses go to Angus unchanged; ranges and lists are expanded with `UIDSet`, order is highest UID first.
  Highest-first is required: Angus expunges a vanished message from its cache by `getMessageNumber()` used as a
  sequence number, so ascending order would expunge the wrong entries.
- COPYUID: the tagged `OK [COPYUID ...]` is parsed by Angus after the untagged responses; the safe-store test asserts
  new UIDs 11..13, and the action test asserts the rows follow them.
- `MailActionService`: MOVE/UIDPLUS are read before `folder.open`, inside the same try (MessagingException mapped as
  before); this removes the hidden second connection that the open folder forced.
- No logging of secrets or bodies added; no schema/API change; no ADR needed for a local workaround (assumption recorded).

### Round 1 findings

- [x] **CR-1 (P2) | Upstream report and workaround removal condition name only half of the Angus defect**
    - File: `docs/upstream/angus-mail-vanished-npe.md:39`, `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/VanishedSafeImapStore.kt:23-26`
    - Category: Correctness
    - Problem: the report proposed `msgs[i] = m;` as the complete fix, although the implementation itself found a second defect (vanished messages expunged by stale message number in ascending order); the removal condition in the assumption named only `createMessagesForUIDs`.
    - Status after round 2: Resolved (see below).

- [x] **CR-2 (P3) | No test pins that the production store factories return the safe store**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/MailSessions.kt:115`, `server/src/main/kotlin/ch/sonensei/cockpit/mail/sync/ImapIdleConnector.kt:80`
    - Category: Tests
    - Problem: reverting either factory line to `session.getStore(protocol)` would have kept every test green.
    - Status after round 2: Resolved (see below).

## Round 2 (reviewed revision 616734284aadac16ebdf903a20a14bf6fd109a3c)

### Finding status

- CR-1: Resolved. The report now says the broken loop visits only every second UID (correct: `msgs[i++]` plus the
  loop's own `i++`), adds a section on the second defect (expunge by stored message number in ascending order,
  silently desynchronising the cache), a two-part suggested fix, and reproduction step 5 (`isExpunged()` of all
  three messages). The KDoc explains why highest-first is needed and states the two-part removal condition, verified
  against a plain store with `VanishedSafeImapStoreTests`. The task file has a new assumption (2026-11-29 16:35)
  correcting the earlier removal condition. Only comments and docs changed in production code.
- CR-2: Resolved. `VanishedSafeImapStoreTests` "MailSessions connects a safe store ..." calls the real
  `MailSessions.connectImap` against the scripted server and asserts `VanishedSafeImapStore`, a
  `VanishedSafeImapFolder` from `getFolder` and from `defaultFolder.list("*")`. `ImapIdleConnectorVanishedTests`
  drives the real `ImapIdleConnector.open` and `await`: a regression to a plain store would surface as an NPE, which
  `await` does not catch (only `MessagingException`), so the test would fail. Both factories are now pinned. (The
  fixer report's remark that no IDLE wiring test exists predates the test-writer's IDLE test.)

### New tests checked

- `MailActionQresyncTests`: archive, spam and move each use a fresh scripted server per iteration and close store
  and server at the end of the iteration; `@AfterEach` closes the last ones again (both closes are idempotent).
  Target folders have UIDVALIDITY 7, matching `COPYUID 7`. The no-MOVE delete reaches `copyUIDMessages` plus
  `UID EXPUNGE`; a regression there would raise an NPE (a RuntimeException), which escapes the
  `MessagingException`-only cleanup catch in `MailActionService.move`, so the test is meaningful. The no-UIDPLUS
  permanent delete asserts a plain `EXPUNGE` and no `UID EXPUNGE`, matching `MailActionService.expunge`.
- `ScriptedQresyncImapServer`: capabilities are configurable; `COPY`/`UID COPY`, plain `EXPUNGE`, `LIST`, `NOOP`
  and `IDLE` (waits for the untagged `DONE`, then the tagged OK) are scripted; `EXAMINE` now answers `READ-ONLY`.
  Ports are ephemeral (`ServerSocket(0)`), the accept thread is a daemon, every new test sets an Angus read timeout
  (5 s, IDLE connector 10 s from `reIdleInterval` 5 s plus `readTimeout` 5 s), and the unsolicited `VANISHED` is
  sent right after the `+` continuation, so `idle(true)` returns at once with no timing dependency. No sleeps, no
  fixed ports, no shared state between tests (one server per test instance).
- `VanishedSafeImapStoreTests`: case-insensitive split, mixed lists/ranges, `7:7`, malformed and tagged lines;
  unsolicited `VANISHED` on NOOP crashes a plain store and expunges all three on the safe store with the folder
  still open. Credentials in tests are fictitious.
- `ImapIdleConnectorVanishedTests`: a QRESYNC-compliant server would not send `VANISHED` on a connection that never
  enabled QRESYNC (RFC 7162); the test is therefore defensive rather than a reproduction of a production path. That
  is stated reasonably in the class KDoc and is harmless.

### P0 Critical

None.

### P1 High

None.

### P2 Medium

None.

### P3 Low

- [ ] **CR-3 | Tests that expect the plain-store crash leave the client socket and the scripted server thread open**
    - File: `server/src/test/kotlin/ch/sonensei/cockpit/mail/imap/ScriptedQresyncImapServer.kt:32` (`close()` closes only the listening socket); `server/src/test/kotlin/ch/sonensei/cockpit/mail/sync/ImapIdleConnectorVanishedTests.kt:59-66`; `server/src/test/kotlin/ch/sonensei/cockpit/mail/imap/VanishedSafeImapStoreTests.kt` (NOOP plain-store test)
    - Category: Tests
    - Problem: the plain-store tests never close their `IMAPStore` after the expected NPE, and `ScriptedQresyncImapServer.close()` does not close the accepted socket. In the IDLE plain-store test the server thread stays blocked in the `DONE` wait loop (no read timeout on the server side) and the client socket stays open until the test JVM exits. The same pattern exists in the round-1 plain-store move test.
    - Why it matters: not a flakiness source (daemon thread, ephemeral port), but each run leaks a thread and two sockets into the shared Gradle test JVM, and the number grows as more scripted-server tests are added.
    - Suggested fix: keep the accepted socket in a field and close it in `close()` (or set `socket.soTimeout`), and close the plain store in a `finally`/`runCatching` in those tests.

### Round 2 conclusion

CR-1 and CR-2 are resolved; the new tests are correct and deterministic (no fixed ports, no sleeps, bounded read timeouts). One optional P3 test-hygiene item remains.

## Review conclusion

No material issues found.
