---
title: Mail actions: 500 on moving 2+ messages (Angus VANISHED NPE with QRESYNC)
status: done
owner: dell26/agent-1
deps: []
touches: [server/src/main/kotlin/ch/sonensei/cockpit/mail,server/src/test/kotlin/ch/sonensei/cockpit/mail,docs/upstream]
prio: 2
lease_until: 
releases: 0
extended: 
hold: 
---
## Goal
Bulk Delete/Archive (any move of 2+ messages) in the web often answers HTTP 500 although the server did move
the messages; the web then shows "Not every message could be changed" and puts them back until the refresh.
Production log (2026-11-29, POST /api/v1/mail/messages/actions, action DELETE, single account Inbox):

```
java.lang.NullPointerException: Cannot invoke "jakarta.mail.Message.getMessageNumber()" because "m" is null
  at org.eclipse.angus.mail.imap.IMAPFolder.handleResponse(IMAPFolder.java:3608)
  at org.eclipse.angus.mail.iap.Protocol.notifyResponseHandlers(Protocol.java:253)
  at org.eclipse.angus.mail.imap.protocol.IMAPProtocol.moveuid(IMAPProtocol.java:2326)
  at org.eclipse.angus.mail.imap.IMAPFolder.moveUIDMessages(IMAPFolder.java:2098)
  at ch.sonensei.cockpit.mail.api.MailActionService.move(MailActionService.kt:341)
```

Root cause (analysed, Angus Mail 2.0.5; still present in 2.1.0-M1): `IMAPFolder.createMessagesForUIDs` has
`for (int i = 0; ...; i++) { ...; msgs[i++] = m; }`, so every second array slot stays null. It is used for an
untagged `VANISHED` response (without EARLIER), which a server sends instead of `EXPUNGE` once QRESYNC is
enabled on the connection (RFC 7162). Our header sync opens folders with QRESYNC (`mail/sync/RemoteFolder.kt`),
`ENABLE QRESYNC` stays on for the pooled connection, and `MailActionService` later borrows that connection:
any `UID MOVE` (or `UID EXPUNGE`) that vanishes 2+ UIDs crashes in `handleResponse` after the server already
applied the command. One message works (slot 0 is filled), which is why it shows with "many" messages.

## Acceptance criteria
- [x] Moves (Delete, Archive, Spam, Move) and permanent deletes in Trash of 2+ messages on a connection with
      QRESYNC enabled succeed: the request returns 200 with every id ok, the cache rows follow (COPYUID where
      available, else removed + resynced, as the class KDoc defines), and no 500. Choose the most robust fix
      and record it with `tasks.py assume` (+ ADR if architectural), e.g.: keep QRESYNC off on connections used
      for actions (separate pool use / never ENABLE on action connections), or issue the command so that
      Angus does not dispatch `VANISHED` to the folder's broken handler and handle VANISHED/COPYUID ourselves.
      A blanket catch of NullPointerException is not acceptable as the only fix; if a defensive guard is added
      on top, it must treat the command as applied only when it really was.
  - verified (2026-11-29 16:40+0100 by dell26/agent-1): cd server && ./gradlew test --tests '*MailActionQresyncTests' (MailActionService over ScriptedQresyncImapServer with QRESYNC enabled on the connection; Delete, Archive, Spam, Move of 3 msgs answered with VANISHED 1:3 + COPYUID, permanent delete in Trash, no-MOVE and no-UIDPLUS fallbacks) -> all pass: every id ok, rows follow COPYUID 11..13 or are removed; plain Angus store reproduces the NPE; ./server/gradlew -p server check -> pass
- [x] Every other place that can receive an unsolicited `VANISHED` with 2+ UIDs on a QRESYNC connection is
      checked and fixed the same way, in particular the Inbox IDLE watcher (`mail/sync/InboxWatcher.kt`,
      `ImapIdleConnector.kt`) and the header sync while a folder is open; none may crash or drop into a
      reconnect loop because of it.
  - verified (2026-11-29 16:19+0100 by dell26/agent-1): grep for IMAPStore creation/ResyncData in server/.../mail: only MailSessions.connectImap (pool: actions + header sync, which opens with QRESYNC) and ImapIdleConnector create stores; both use VanishedSafeImapStore.of, so every unsolicited VANISHED is split before IMAPFolder.handleResponse. ImapIdleConnector never opens with ResyncData, so the IDLE connection never ENABLEs QRESYNC (covered by the safe store anyway). VanishedSafeImapStoreTests (split + NPE repro) pass -> no crash path left
- [x] A regression test reproduces the bug before the fix: an IMAP server (scripted socket server or a
      test double that speaks enough IMAP, since GreenMail lacks QRESYNC) that advertises QRESYNC/MOVE/UIDPLUS
      and answers a `UID MOVE` of 3 messages with `VANISHED <uid-set>` + `COPYUID`; the action returns ok for all
      ids. Same for the IDLE path if it was affected. `cd server && ./gradlew check` passes.
  - verified (2026-11-29 16:40+0100 by dell26/agent-1): Regression tests on a scripted socket IMAP server (ScriptedQresyncImapServer: CAPABILITY QRESYNC MOVE UIDPLUS, UID MOVE of 3 -> VANISHED 1:3 + COPYUID): plain IMAPStore throws the getMessageNumber NPE (bug reproduced), safe store returns ok for all ids; IDLE path: ImapIdleConnectorVanishedTests (plain store NPE, ImapIdleConnector survives VANISHED 1:3 during IDLE); ./server/gradlew -p server check -q at cada03240 -> exit 0, no failures
- [x] A short upstream bug report text for Angus Mail (title, affected versions, the off-by-one line, a minimal
      reproduction) is written to `docs/upstream/angus-mail-vanished-npe.md`, so a human can file it.
  - verified (2026-11-29 16:19+0100 by dell26/agent-1): docs/upstream/angus-mail-vanished-npe.md written: title, affected versions (Angus 2.0.5, 2.1.0-M1), the createMessagesForUIDs msgs[i++] off-by-one, minimal reproduction -> file present and complete
- release by dell26/agent-1: Done: VanishedSafeImapStore/Folder (mail/imap/VanishedSafeImapStore.kt) splits '* VANISHED a:b' into single-UID responses before IMAPFolder.handleResponse; wired into MailSessions.connectImap and ImapIdleConnector. Test VanishedSafeImapStoreTests: plain IMAPStore reproduces the NPE (passes), split unit test passes. Left: (1) the 'safe store moves three' test fails with a 2nd Angus NPE 'cuid is null' at IMAPFolder.copymoveUIDMessages:2247 - Angus returns no COPYUID from the scripted server (tried untagged and tagged OK [COPYUID 7 1:3 11:13]); find out whether the script is wrong (capability/UIDPLUS detection, response format) or Angus needs a guard in MailActionService.move (treat null COPYUID as removed+resync). (2) action-level test via MailActionService, IDLE path check (IDLE opens without QRESYNC on its own store, so no ENABLE; already uses safe store), assume entry, docs/upstream/angus-mail-vanished-npe.md, quality helpers.
- ASSUMPTION (2026-11-29 15:45+0100 by dell26/agent-1): Fix for the Angus VANISHED NPE: every IMAP store (MailSessions.connectImap, ImapIdleConnector) is a VanishedSafeImapStore whose folders split a multi-UID '* VANISHED' into single-UID responses, highest UID first, before IMAPFolder.handleResponse. Chosen over keeping QRESYNC off on action connections because it covers actions, IDLE and sync in one place and keeps Angus's cache/COPYUID handling. It's a local workaround, not an architecture change, so no ADR; drop it once Angus fixes createMessagesForUIDs (docs/upstream/angus-mail-vanished-npe.md).
- release by dell26/agent-1: Done: VanishedSafeImapStore/Folder (mail/imap) splits multi-UID '* VANISHED' highest UID first (ascending order left messages unexpunged); used by MailSessions.connectImap and ImapIdleConnector, the only IMAP store factories in mail/. VanishedSafeImapStoreTests all pass: plain IMAPStore reproduces the getMessageNumber NPE, safe store returns COPYUID 11..13 and expunges all 3. Cause of the earlier 'cuid is null': Angus moveUIDMessages sends 'MOVE <seqset>' (not UID MOVE), and the script only answered 'UID MOVE'. Assumption recorded; docs/upstream/angus-mail-vanished-npe.md written. Left: (1) action-level regression test, MailActionService DELETE of 3 ids against the scripted QRESYNC server (reuse its serve() script, add LIST/STATUS as needed) returns ok for all ids; (2) check whether the IDLE path ever gets ENABLE QRESYNC (ImapIdleConnector already uses the safe store, so it's covered either way), and say so in verify; (3) test-writer + code-reviewer, quality.json, verify 1-4, done.
- release by dell26/agent-1: Done: test ScriptedQresyncImapServer (mail/imap test pkg, shared by VanishedSafeImapStoreTests which pass) and MailActionQresyncTests (mail/api: MailActionService with mocked repos and a real store from pool.withStore, after INBOX was opened with QRESYNC and closed). Left: MailActionQresyncTests fails. All 3 actions return 'The server could not be reached'. Server log: SELECT INBOX, UID FETCH 1,2,3 (UID), then EXAMINE+CLOSE, with no MOVE/STORE in between, so a MessagingException is thrown locally between the fetch and the move. The same steps in a standalone test pass up to getMessagesByUID; the moveUIDMessages step is not checked yet (a gradle -i run hung, don't use -i). Next: catch the cause, e.g. a debug test calling f.moveUIDMessages after getMessagesByUID(longArrayOf(1,2,3)), or set a breakpoint/log in MailActionService.remote. The 'plain store throws NPE' test can't pass until the action reaches MOVE. Then: IDLE verify note, test-writer + code-reviewer, quality.json, verify 1-4, done.
- unhold by Peter Gürtler: Cause of 'The server could not be reached' in MailActionQresyncTests (found by a human-guided debug run): MailActionService.move calls store.hasCapability("MOVE") while the source folder is open, so Angus opens a second store connection (IMAPStore.getStoreProtocol -> 'failed to create new store connection'); ScriptedQresyncImapServer accepts only one connection. A direct moveUIDMessages on the safe store passes. Fix: read the MOVE/UIDPLUS capabilities before folder.open in MailActionService.remote (also saves a real extra IMAP connection per action), and/or let the scripted server accept several connections. Then: IDLE verify note, test-writer + code-reviewer, quality.json, verify 1-4, done.
- ASSUMPTION (2026-11-29 16:19+0100 by dell26/agent-1): MailActionService reads the MOVE/UIDPLUS capabilities before opening the source folder: with the folder open, Angus opens an extra store connection just to answer hasCapability; reading them first saves one IMAP connection per action.
- ASSUMPTION (2026-11-29 16:35+0100 by dell26/agent-1): Correction of the earlier workaround assumption: drop VanishedSafeImapStore only once Angus fixes both the createMessagesForUIDs off-by-one and the removal of vanished messages by stale message number in handleResponse (see docs/upstream/angus-mail-vanished-npe.md), checked with VanishedSafeImapStoreTests against a plain store.
- done by dell26/agent-1: `sh scripts/check.sh` passed in 81s on 33c7f1d6a; criteria verified 4/4
