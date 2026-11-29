# Code Review

Date: 2026-11-29

Task: mail-action-vanished-npe - Mail actions: 500 on moving 2+ messages (Angus VANISHED NPE with QRESYNC)

Scope: `git diff 8a98c0b9..HEAD -- server docs/upstream` (task commits on top of base 8a98c0b9; the code diff is identical to the earlier revision 9b254d413 before the history was rebased, checked with `git diff 9b254d413 b33368b9e -- server docs/upstream`, which is empty)

Requirements:
- tasks/mail-action-vanished-npe.md (goal, acceptance criteria 1-4, recorded assumption and release notes)
- AGENTS.md project notes (module boundaries, logging, lint, assumptions/ADR rule)
- Parent instructions: check VANISHED splitting (order, ranges, EARLIER, Angus message cache, COPYUID), coverage of every QRESYNC path, upstream report accuracy; Gradle not run by the reviewer

Git range:
- Branch: main
- HEAD: b33368b9e62290c0f57b91539534fdaf37edb2e9
- Base/start: 8a98c0b901d1eb2f70d1f1977aa62ca9062a1581
- Commits reviewed: 6 code/doc commits (f0839b69c, 4d54106c1, ba03042ee, 10015f680, 83c0b5d20, b33368b9e) plus TFP state commits

Summary: 0 P0, 0 P1, 1 P2, 1 P3

## What was checked

- `VanishedSafeImapStore` builds the store the same way `Session.getStore(protocol)` does (same `URLName`, the
  `imap`/`imaps` property prefix through `name`, `isSSL` for `imaps`); both `newIMAPFolder` factories are
  overridden, so `getFolder`, `list` and folders created from a parent folder are all `VanishedSafeImapFolder`.
- All IMAP store creation in `server/src/main` goes through `MailSessions.connectImap` (pool: actions and header
  sync) or `ImapIdleConnector.open`; no other `getStore`/`IMAPStore(` call remains. The IDLE store opens INBOX with
  plain `open(READ_ONLY)` (no ResyncData, so no `ENABLE QRESYNC`), and is covered by the safe store anyway.
- Splitting: the regex accepts only a digits/`:`/`,` set right after `VANISHED`, so `VANISHED (EARLIER) ...` and
  single-UID responses go to Angus unchanged; ranges and lists are expanded with `UIDSet`, order is highest UID first.
  Highest-first is required: Angus expunges a vanished message from its cache by `getMessageNumber()` used as a
  sequence number, so ascending order would expunge the wrong entries (the release note and KDoc record exactly
  this observation). `toString()` of a network response matches the regex (proved by the scripted-server tests).
- COPYUID: the tagged `OK [COPYUID ...]` is parsed by Angus after the untagged responses; the safe-store test asserts
  new UIDs 11..13, and the action test asserts the rows follow them.
- `MailActionService`: MOVE/UIDPLUS are read before `folder.open`, inside the same try (MessagingException mapped as
  before); this removes the hidden second connection that the open folder forced. Behaviour otherwise unchanged.
- Tests: plain Angus store reproduces the NPE both directly and through `MailActionService.apply`; safe store passes
  move (COPYUID) and permanent delete (`UID EXPUNGE`) of three messages after a QRESYNC open on the same connection.
- No logging of secrets or bodies added; no schema/API change; no ADR needed for a local workaround (assumption recorded).

## P0 Critical

None.

## P1 High

None.

## P2 Medium

- [ ] **CR-1 | Upstream report and workaround removal condition name only half of the Angus defect**
    - File: `docs/upstream/angus-mail-vanished-npe.md:39` (also `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/VanishedSafeImapStore.kt:23-26` and the recorded assumption "drop it once Angus fixes createMessagesForUIDs")
    - Category: Correctness
    - Problem: The report proposes `msgs[i] = m;` as the complete fix. The implementation's own finding (KDoc lines 23-26, release note "ascending order left messages unexpunged") shows a second defect in the same `VANISHED` branch: Angus passes each message's `getMessageNumber()` to the message cache as if it were a current sequence number, and `createMessagesForUIDs` returns the messages in ascending UID order. With only the off-by-one fixed, a multi-UID `VANISHED` would no longer throw but would expunge the wrong cache entries (every second message stays, others are removed in its place). The report also does not say that the loop processes only every second UID (not just leaves null slots). As written, a human filing it gets an incomplete fix upstream, and the assumption tells future maintainers to remove the workaround as soon as that one line is fixed, which would silently reintroduce a corrupted Angus message cache after multi-message moves.
    - Why it matters: AC4 asks for an accurate report a human can file; the removal condition in the assumption/KDoc would lead to a regression that no exception reveals.
    - Suggested fix: In the report, add the second issue (expunge by message number vs. sequence number; an ascending multi-UID VANISHED mis-expunges even after the off-by-one fix; reproduction: the same script, check `isExpunged` of all three messages) and suggest iterating highest first or expunging by sequence number. Change the KDoc and, via a new `tasks.py assume` line by the parent, the removal condition to "once Angus handles a multi-UID VANISHED correctly (both issues), verified with VanishedSafeImapStoreTests against a plain store".

## P3 Low

- [ ] **CR-2 | No test pins that the production store factories return the safe store**
    - File: `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/MailSessions.kt:115`, `server/src/main/kotlin/ch/sonensei/cockpit/mail/sync/ImapIdleConnector.kt:80`
    - Category: Tests
    - Problem: `MailActionQresyncTests` mocks `ImapConnectionPool` and constructs `VanishedSafeImapStore` itself; `VanishedSafeImapStoreTests` does the same. `ImapConnectionPoolTests` and other users mock `connectImap`. Reverting either factory line to `session.getStore(protocol)` would keep every test green while bringing the production NPE back.
    - Why it matters: the one-line wiring is the part of the fix that actually reaches production; it is the most likely place for a silent regression (e.g. a later refactor of `MailSessions`).
    - Suggested fix: a small test that `MailSessions.connectImap` against `ScriptedQresyncImapServer` (account with `MailSecurity.NONE`, password credentials) returns a `VanishedSafeImapStore`, and likewise for `ImapIdleConnector.open` (the scripted server would need `IDLE` in its capabilities), or drive `MailActionQresyncTests` through a real `ImapConnectionPool`.

## Review conclusion

Material issues found; fix before completing the task. No P0/P1: the fix itself is correct for every QRESYNC path in the codebase and the acceptance criteria are met by the code and tests. CR-1 (upstream report accuracy and the workaround removal condition) should be corrected; CR-2 is a recommended test hardening.
