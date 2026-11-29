# Fix Report

Date: 2026-11-29

Task: mail-action-vanished-npe - Mail actions: 500 on moving 2+ messages (Angus VANISHED NPE with QRESYNC)

Scope: current task; findings CR-1 and CR-2 from `reviews/mail-action-vanished-npe/review.md`

## Fixed findings

### CR-1 - Upstream report and workaround removal condition name only half of the Angus defect

Files changed:
- `docs/upstream/angus-mail-vanished-npe.md`
- `server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/VanishedSafeImapStore.kt` (KDoc only)

Problem:
The upstream report presented `msgs[i] = m;` as the complete fix and did not say that the broken loop only
processes every second UID. It also left out the second defect: Angus expunges each vanished message from its
cache using the stored message number as the current sequence number, in ascending order, so a multi-UID
`VANISHED` removes the wrong cached messages even with the off-by-one fixed. The KDoc did not say when the
workaround can be removed, and the recorded assumption named only `createMessagesForUIDs`.

Fix:
- Report: the off-by-one section now says that the loop looks at only every second UID and skips the others. A new
  section, "Second problem: vanished messages are expunged by message number, in ascending order", explains the
  renumbering and the observation from the scripted-server test (ascending order left every second message
  unexpunged). A "Suggested fix" section lists both parts: fill every slot, and expunge highest first or by the
  current sequence number. The reproduction has a step 5 that checks `isExpunged()` of all three messages, and
  "Our workaround" now says which defect each part of the workaround avoids.
- KDoc: states why highest-first is needed (Angus expunges by stored message number as sequence number) and adds
  the removal condition. Drop the workaround only once Angus handles a multi-UID `VANISHED` correctly in both
  respects (the `createMessagesForUIDs` off-by-one and the ascending expunge by stale message number in
  `handleResponse`), verified with `VanishedSafeImapStoreTests` against a plain Angus store.
- No behavior change: only comments and docs were edited.
- Left for the parent worker: the assumption recorded in the task file still says "drop it once Angus fixes
  createMessagesForUIDs". A new `tasks.py assume` line with the two-part condition is needed. The fixer does not
  touch TFP state.

Validation:
- `cd server && ./gradlew ktlintCheck compileKotlin -q` - Pass (exit 0, no output)

## Not fixed

### CR-2 - No test pins that the production store factories return the safe store

Status:
Invalid (no change needed here; the test-writer has already addressed it)

Reason:
`server/src/test/kotlin/ch/sonensei/cockpit/mail/imap/VanishedSafeImapStoreTests.kt` now calls
`MailSessions.connectImap(account)` and asserts that the store is a `VanishedSafeImapStore` and that its INBOX
folder is a `VanishedSafeImapFolder`. That pins the production pool factory used by mail actions and header sync,
which are the paths that enable QRESYNC. No test asserts the same for `ImapIdleConnector.open`. That store opens
INBOX without ResyncData, so it never sends `ENABLE QRESYNC` and cannot get a `VANISHED` response, which keeps the
remaining gap low risk. The parent may decide whether to add an IDLE wiring test.

## Validation summary

Focused tests:
- Not run. The change only touches comments and docs, so compiling and linting covers it.

Full test suite:
- Not run (no behavior change)

Lint/type-check/build:
- `cd server && ./gradlew ktlintCheck compileKotlin -q` - Pass

`.taskcheck`:
- Not run (the parent worker runs it before done)

Remaining unresolved findings:
0

## Final status

All validated findings fixed and validation passed.
