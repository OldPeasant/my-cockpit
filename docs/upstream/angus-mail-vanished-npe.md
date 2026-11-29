# Upstream bug report: Angus Mail NPE on untagged VANISHED with several UIDs

Text for a human to file at https://github.com/eclipse-ee4j/angus-mail/issues.

## Title

IMAPFolder: NullPointerException in handleResponse for an untagged `VANISHED` with two or more UIDs (QRESYNC)

## Affected versions

Angus Mail 2.0.5 (seen in production); the same code is still in 2.1.0-M1. JavaMail 1.6.x has the same code.

## Description

Once QRESYNC is enabled on a connection (RFC 7162), the server reports expunges as `* VANISHED <uid-set>`
instead of `* n EXPUNGE`. `IMAPFolder.handleResponse` builds the vanished messages with
`createMessagesForUIDs(long[] uids)`, which increments the index twice per iteration:

```java
for (int i = 0; i < uids.length; i++) {
    IMAPMessage m = ...;          // from uidTable, or a new expunged message
    msgs[i++] = m;                // off-by-one: i is also incremented by the for loop
}
```

The loop therefore looks at only every second UID (`uids[0]`, `uids[2]`, ...): the other UIDs are skipped
entirely, not just stored in the wrong slot. Every second slot of the array stays `null`, and the following loop
in `handleResponse` fails:

```
java.lang.NullPointerException: Cannot invoke "jakarta.mail.Message.getMessageNumber()" because "m" is null
  at org.eclipse.angus.mail.imap.IMAPFolder.handleResponse(IMAPFolder.java:3608)
  at org.eclipse.angus.mail.iap.Protocol.notifyResponseHandlers(Protocol.java:253)
  at org.eclipse.angus.mail.imap.protocol.IMAPProtocol.moveuid(IMAPProtocol.java:2326)
  at org.eclipse.angus.mail.imap.IMAPFolder.moveUIDMessages(IMAPFolder.java:2098)
```

A `VANISHED` with a single UID works, because slot 0 is filled. The exception is thrown after the server has
already run the command (e.g. `MOVE` of several messages), so the caller can't tell whether the command was applied.

## Second problem: vanished messages are expunged by message number, in ascending order

Fixing the off-by-one alone is not enough. For each vanished message, the loop in `handleResponse` passes
`m.getMessageNumber()` to the message cache as if it were a current sequence number, and expunging one message
renumbers every message after it. `createMessagesForUIDs` returns the messages in ascending UID order, so after
the first message of a multi-UID `VANISHED` is expunged, the stored message numbers of the following ones point one
(or more) positions too far: the wrong cached messages are removed, and some vanished messages stay in the cache
as not expunged. No exception reveals this; the folder's message cache is silently out of step with the server.

We saw this with our workaround: handing Angus one `VANISHED` per UID in ascending order left every second message
unexpunged in the scripted-server test; highest UID first works, because expunging a message never renumbers the
lower ones still to come.

## Suggested fix

Both parts are needed for a multi-UID `VANISHED` to work:

1. In `createMessagesForUIDs`, fill every slot: `msgs[i] = m;` (no `i++` in the body).
2. In the `VANISHED` branch of `handleResponse`, expunge the messages from the highest message number down (or
   look up each message's current sequence number at the moment it is expunged), instead of using the stored
   message numbers in ascending order.

## Minimal reproduction

1. Open a folder with QRESYNC: `folder.open(Folder.READ_WRITE, new ResyncData(uidValidity, modSeq))` on a server
   that advertises `QRESYNC MOVE UIDPLUS` (this sends `ENABLE QRESYNC`).
2. `folder.moveUIDMessages(folder.getMessagesByUID(1, 3), store.getFolder("Trash"))`.
3. The server answers `* VANISHED 1:3` and `A5 OK [COPYUID 7 1:3 11:13] done` (allowed by RFC 6851 and RFC 7162).
4. `moveUIDMessages` throws the NullPointerException above.
5. With only the off-by-one fixed, the same script no longer throws; check `isExpunged()` of all three moved
   messages afterwards: with the ascending expunge, not all of them report `true` (second problem).

A scripted socket server that does exactly this is in our test
`VanishedSafeImapStoreTests` ("plain Angus store fails with an NPE on a multi-UID VANISHED").

## Related observation

After a `VANISHED` the folder's `getMessageCount()` still returns the old total, even for a single UID, unless the
server sends a new `EXISTS`.

## Our workaround

An `IMAPFolder` subclass whose `handleResponse` passes a multi-UID `VANISHED` on as one `VANISHED` per UID, highest
UID first (`server/src/main/kotlin/ch/sonensei/cockpit/mail/imap/VanishedSafeImapStore.kt`). A single-UID
`VANISHED` avoids the off-by-one, and highest first avoids the renumbering problem.
