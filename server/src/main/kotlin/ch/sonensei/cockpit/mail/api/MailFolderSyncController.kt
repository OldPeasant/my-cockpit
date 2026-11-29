package ch.sonensei.cockpit.mail.api

import ch.sonensei.cockpit.core.web.NotFoundException
import ch.sonensei.cockpit.mail.imap.MailConnectionException
import ch.sonensei.cockpit.mail.imap.MailFolderResponse
import ch.sonensei.cockpit.mail.imap.MailFolderUnreadCounts
import ch.sonensei.cockpit.mail.imap.toResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** Checking folders against the mail server now, instead of at the next poll. */
@RestController
@RequestMapping("/api/v1/mail")
@Tag(name = "Mail messages")
class MailFolderSyncController(
	private val syncNow: MailFolderSyncNow,
	private val unreadCounts: MailFolderUnreadCounts,
) {
	@PostMapping("/folders/{id}/sync", produces = [MediaType.APPLICATION_JSON_VALUE])
	@Operation(
		operationId = "syncMailFolder",
		summary = "Check a folder against the mail server now",
		description =
			"Syncs the folder's cached headers with the server: new messages, flag changes and messages deleted or " +
				"moved elsewhere. Answers 200 with the folder once the check finished, or 202 with the folder as it " +
				"is if the check did not finish within 15 s; it then continues in the background. The usual " +
				"`MAIL_FOLDER` change event follows only when the check changed the folder's content (no event when " +
				"nothing changed or the check failed), so clients should re-read the folder after a timeout instead " +
				"of waiting for the event. Requests for a folder whose check is running join " +
				"it; a folder synced within the last 5 s is not checked again.",
	)
	@ApiResponse(responseCode = "200", description = "The check finished; the folder with its new `lastSyncedAt`")
	@ApiResponse(responseCode = "202", description = "The check continues in the background; the folder as it is")
	@ApiResponse(
		responseCode = "400",
		description = "Malformed id, or the folder cannot hold messages",
		content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = PROBLEM))],
	)
	@ApiResponse(
		responseCode = "404",
		description = "No such folder, or it is no longer on the server",
		content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = PROBLEM))],
	)
	@ApiResponse(
		responseCode = "502",
		description = "The mail server could not be reached or rejected the login; `errorCode` says why",
		content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = PROBLEM))],
	)
	@ApiResponse(
		responseCode = "503",
		description = "The account's connections are busy (`errorCode` `POOL_EXHAUSTED`)",
		content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = PROBLEM))],
	)
	fun syncFolder(
		@PathVariable id: UUID,
	): ResponseEntity<MailFolderResponse> {
		val check = syncNow.check(id)
		val status = if (check is FolderCheck.Running) HttpStatus.ACCEPTED else HttpStatus.OK
		return ResponseEntity.status(status).body(check.folder.toResponse(unreadCounts.of(check.folder)))
	}

	@PostMapping("/inboxes/sync", produces = [MediaType.APPLICATION_JSON_VALUE])
	@Operation(
		operationId = "syncMailInboxes",
		summary = "Check the Inbox of every account against the mail server now",
		description =
			"Like `POST /folders/{id}/sync` for the Inboxes of all accounts at once (\"All inboxes\"), within one " +
				"wait of 15 s. An account that fails does not fail the others: it is listed in `failures`. Answers " +
				"202 when a check is still running (listed in `pending`), else 200.",
	)
	@ApiResponse(responseCode = "200", description = "Every check finished or failed")
	@ApiResponse(responseCode = "202", description = "Some checks continue in the background")
	fun syncInboxes(): ResponseEntity<MailInboxesSyncResponse> {
		val checks = syncNow.checkInboxes()
		val response =
			MailInboxesSyncResponse(
				items = checks.map { it.folder.toResponse(unreadCounts.of(it.folder)) },
				pending = checks.filterIsInstance<FolderCheck.Running>().map { it.folder.accountId },
				failures = checks.filterIsInstance<FolderCheck.Failed>().map { it.toFailure() },
			)
		val status = if (response.pending.isEmpty()) HttpStatus.OK else HttpStatus.ACCEPTED
		return ResponseEntity.status(status).body(response)
	}

	private fun FolderCheck.Failed.toFailure(): MailInboxSyncFailure {
		val connection = error as? MailConnectionException
		return MailInboxSyncFailure(
			accountId = folder.accountId,
			folderId = folder.id,
			errorCode = connection?.error?.name ?: if (error is NotFoundException) FOLDER_GONE else SYNC_FAILED,
			detail = connection?.error?.message ?: error.message ?: SYNC_FAILED,
		)
	}

	companion object {
		const val PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON_VALUE
		const val PROBLEM = "#/components/schemas/ProblemDetail"
		const val FOLDER_GONE = "FOLDER_GONE"
		const val SYNC_FAILED = "SYNC_FAILED"
	}
}

data class MailInboxesSyncResponse(
	@field:Schema(description = "The Inbox of every account, after its check (or as it is)", requiredMode = RequiredMode.REQUIRED)
	val items: List<MailFolderResponse>,
	@field:Schema(description = "Accounts whose check continues in the background", requiredMode = RequiredMode.REQUIRED)
	val pending: List<UUID>,
	@field:Schema(description = "Accounts whose check failed", requiredMode = RequiredMode.REQUIRED)
	val failures: List<MailInboxSyncFailure>,
)

data class MailInboxSyncFailure(
	@field:Schema(requiredMode = RequiredMode.REQUIRED)
	val accountId: UUID,
	@field:Schema(requiredMode = RequiredMode.REQUIRED)
	val folderId: UUID,
	@field:Schema(
		description = "A `MailConnectionError` name, `FOLDER_GONE` (no longer on the server) or `SYNC_FAILED`",
		requiredMode = RequiredMode.REQUIRED,
	)
	val errorCode: String,
	@field:Schema(requiredMode = RequiredMode.REQUIRED)
	val detail: String,
)
