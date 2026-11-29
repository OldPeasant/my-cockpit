package ch.sonensei.cockpit.mail.api

import ch.sonensei.cockpit.core.web.InvalidRequestException
import ch.sonensei.cockpit.core.web.NotFoundException
import ch.sonensei.cockpit.core.web.ProblemDetailsAdvice
import ch.sonensei.cockpit.mail.imap.MailConnectionError
import ch.sonensei.cockpit.mail.imap.MailConnectionException
import ch.sonensei.cockpit.mail.imap.MailFolderUnreadCounts
import ch.sonensei.cockpit.mail.model.MailFolder
import ch.sonensei.cockpit.mail.model.MailFolderRole
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.time.Instant
import java.util.UUID

/** `POST /folders/{id}/sync` and `POST /inboxes/sync` ([MailFolderSyncController]), with [MailFolderSyncNow] replaced. */
class MailFolderSyncControllerTests {
	private val syncNow = mockk<MailFolderSyncNow>()
	private val unreadCounts = mockk<MailFolderUnreadCounts>()
	private val mockMvc =
		MockMvcBuilders
			.standaloneSetup(MailFolderSyncController(syncNow, unreadCounts))
			.setControllerAdvice(MailConnectionAdvice(), ProblemDetailsAdvice())
			.build()
	private val syncedAt = Instant.parse("2026-11-20T10:00:00Z")
	private val folder = folder(UUID.randomUUID(), "Projects").apply { lastSyncedAt = syncedAt }

	init {
		every { unreadCounts.of(any<MailFolder>()) } returns 2
	}

	private fun folder(
		accountId: UUID,
		path: String,
	) = MailFolder(accountId, path, path)

	@Test
	fun `a finished check is 200 with the folder, its lastSyncedAt and unread count`() {
		every { syncNow.check(folder.id, any()) } returns FolderCheck.Finished(folder)

		mockMvc.post("/api/v1/mail/folders/${folder.id}/sync").andExpect {
			status { isOk() }
			jsonPath("$.id") { value(folder.id.toString()) }
			jsonPath("$.accountId") { value(folder.accountId.toString()) }
			jsonPath("$.path") { value("Projects") }
			jsonPath("$.lastSyncedAt") { value(startsWith("2026-11-20T10:00")) }
			jsonPath("$.unreadCount") { value(2) }
			jsonPath("$.selectable") { value(true) }
		}
		verify(exactly = 1) { syncNow.check(folder.id, MailFolderSyncNow.WAIT) }
	}

	@Test
	fun `a check still running after the wait is 202 with the folder as it is`() {
		folder.lastSyncedAt = null
		every { syncNow.check(folder.id, any()) } returns FolderCheck.Running(folder)

		mockMvc.post("/api/v1/mail/folders/${folder.id}/sync").andExpect {
			status { isAccepted() }
			jsonPath("$.id") { value(folder.id.toString()) }
			jsonPath("$.lastSyncedAt") { doesNotExist() }
		}
	}

	@Test
	fun `an unknown folder is 404, a non-selectable folder and a malformed id 400, all Problem Details`() {
		every { syncNow.check(folder.id, any()) } throws NotFoundException("Folder not found")
		mockMvc.post("/api/v1/mail/folders/${folder.id}/sync").andExpect {
			status { isNotFound() }
			content { contentTypeCompatibleWith("application/problem+json") }
		}

		every { syncNow.check(folder.id, any()) } throws InvalidRequestException("id", "The folder cannot hold messages")
		mockMvc.post("/api/v1/mail/folders/${folder.id}/sync").andExpect {
			status { isBadRequest() }
			content { contentTypeCompatibleWith("application/problem+json") }
		}

		mockMvc.post("/api/v1/mail/folders/not-a-uuid/sync").andExpect {
			status { isBadRequest() }
			content { contentTypeCompatibleWith("application/problem+json") }
		}
		verify(exactly = 2) { syncNow.check(any(), any()) }
	}

	@Test
	fun `an unreachable server is 502, busy connections 503, with the connection error code, never 500`() {
		every { syncNow.check(folder.id, any()) } throws MailConnectionException(MailConnectionError.CONNECTION_FAILED, RuntimeException("down"))
		mockMvc.post("/api/v1/mail/folders/${folder.id}/sync").andExpect {
			status { isBadGateway() }
			content { contentTypeCompatibleWith("application/problem+json") }
			jsonPath("$.errorCode") { value("CONNECTION_FAILED") }
			jsonPath("$.detail") { value(MailConnectionError.CONNECTION_FAILED.message) }
		}

		every { syncNow.check(folder.id, any()) } throws MailConnectionException(MailConnectionError.AUTHENTICATION_FAILED)
		mockMvc.post("/api/v1/mail/folders/${folder.id}/sync").andExpect {
			status { isBadGateway() }
			jsonPath("$.errorCode") { value("AUTHENTICATION_FAILED") }
		}

		every { syncNow.check(folder.id, any()) } throws MailConnectionException(MailConnectionError.POOL_EXHAUSTED)
		mockMvc.post("/api/v1/mail/folders/${folder.id}/sync").andExpect {
			status { isServiceUnavailable() }
			jsonPath("$.errorCode") { value("POOL_EXHAUSTED") }
		}
	}

	@Test
	fun `checking all inboxes is 200 when every check finished or failed, listing the failures by account`() {
		val ok = folder(UUID.randomUUID(), "INBOX").apply { role = MailFolderRole.INBOX }
		val down = folder(UUID.randomUUID(), "INBOX").apply { role = MailFolderRole.INBOX }
		val gone = folder(UUID.randomUUID(), "INBOX").apply { role = MailFolderRole.INBOX }
		val broken = folder(UUID.randomUUID(), "INBOX").apply { role = MailFolderRole.INBOX }
		every { syncNow.checkInboxes(any()) } returns
			listOf(
				FolderCheck.Finished(ok),
				FolderCheck.Failed(down, MailConnectionException(MailConnectionError.AUTHENTICATION_FAILED, RuntimeException("secret"))),
				FolderCheck.Failed(gone, NotFoundException("Mail folder not found on the server")),
				FolderCheck.Failed(broken, IllegalStateException("Check of mail folder failed")),
			)

		mockMvc.post("/api/v1/mail/inboxes/sync").andExpect {
			status { isOk() }
			jsonPath("$.items.length()") { value(4) }
			jsonPath("$.items[0].id") { value(ok.id.toString()) }
			jsonPath("$.items[1].id") { value(down.id.toString()) }
			jsonPath("$.pending.length()") { value(0) }
			jsonPath("$.failures.length()") { value(3) }
			jsonPath("$.failures[0].accountId") { value(down.accountId.toString()) }
			jsonPath("$.failures[0].folderId") { value(down.id.toString()) }
			jsonPath("$.failures[0].errorCode") { value("AUTHENTICATION_FAILED") }
			jsonPath("$.failures[0].detail") { value(MailConnectionError.AUTHENTICATION_FAILED.message) }
			jsonPath("$.failures[1].accountId") { value(gone.accountId.toString()) }
			jsonPath("$.failures[1].errorCode") { value(MailFolderSyncController.FOLDER_GONE) }
			jsonPath("$.failures[1].detail") { value("Mail folder not found on the server") }
			jsonPath("$.failures[2].accountId") { value(broken.accountId.toString()) }
			jsonPath("$.failures[2].errorCode") { value(MailFolderSyncController.SYNC_FAILED) }
			jsonPath("$.failures[2].detail") { value("Check of mail folder failed") }
		}
		verify(exactly = 1) { syncNow.checkInboxes(MailFolderSyncNow.WAIT) }
	}

	@Test
	fun `checking all inboxes is 202 while a check still runs, listing its account as pending`() {
		val ok = folder(UUID.randomUUID(), "INBOX")
		val slow = folder(UUID.randomUUID(), "INBOX")
		every { syncNow.checkInboxes(any()) } returns listOf(FolderCheck.Finished(ok), FolderCheck.Running(slow))

		mockMvc.post("/api/v1/mail/inboxes/sync").andExpect {
			status { isAccepted() }
			jsonPath("$.items.length()") { value(2) }
			jsonPath("$.pending.length()") { value(1) }
			jsonPath("$.pending[0]") { value(slow.accountId.toString()) }
			jsonPath("$.failures.length()") { value(0) }
		}
	}

	@Test
	fun `a failure without a message is reported with the generic code as its detail`() {
		val broken = folder(UUID.randomUUID(), "INBOX")
		every { syncNow.checkInboxes(any()) } returns listOf(FolderCheck.Failed(broken, IllegalStateException()))

		mockMvc.post("/api/v1/mail/inboxes/sync").andExpect {
			status { isOk() }
			jsonPath("$.failures[0].errorCode") { value(MailFolderSyncController.SYNC_FAILED) }
			jsonPath("$.failures[0].detail") { value(MailFolderSyncController.SYNC_FAILED) }
		}
	}

	@Test
	fun `checking all inboxes without accounts is 200 with empty lists`() {
		every { syncNow.checkInboxes(any()) } returns emptyList()

		mockMvc.post("/api/v1/mail/inboxes/sync").andExpect {
			status { isOk() }
			jsonPath("$.items.length()") { value(0) }
			jsonPath("$.pending.length()") { value(0) }
			jsonPath("$.failures.length()") { value(0) }
		}
	}
}
