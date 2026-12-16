package ch.sonensei.cockpit.dashboard.api

import ch.sonensei.cockpit.core.web.InvalidRequestException
import ch.sonensei.cockpit.dashboard.domain.DashboardSection
import ch.sonensei.cockpit.dashboard.domain.DashboardSummaryService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/** The dashboard summary for external clients such as a launcher (SPEC.md §8.7), see `docs/LAUNCHER.md`. */
@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard", description = "The dashboard sections in one call, for external clients such as a launcher")
class DashboardSummaryController(
	private val summaries: DashboardSummaryService,
) {
	@GetMapping("/summary", produces = [MediaType.APPLICATION_JSON_VALUE])
	@Operation(
		operationId = "getDashboardSummary",
		summary = "Dashboard sections in one call",
		description =
			"The Today, Inbox, Upcoming events, Waiting For overdue and High prio sections of the dashboard (read-only), " +
				"with the same contents as the web dashboard. \"Today\" and \"now\" are in the owner's time zone setting (`timeZone`, " +
				"`date`). `today`: open tasks due before today (overdue, first) and today, today's event occurrences " +
				"(all-day included, cancelled left out) and the habits due today with how many are done. `inbox`: the " +
				"number of open GTD Inbox tasks and of unread cached messages in the Inbox folders of all mail accounts. " +
				"`upcoming`: event occurrences from now to midnight seven days ahead. `waitingOverdue`: Waiting For tasks " +
				"whose due date is before today. `highPrio`: all open high-prio tasks of any list, oldest flag first. " +
				"Every task item has `highPrioSince` (null when not flagged). Every list part has the `total` count and its first `limit` items.\n\n" +
				"Partial failure: every part is read on its own. When its source fails (e.g. a mail account cannot be " +
				"read), that part has `available: false`, `total` 0 and no items; the other parts and sections are " +
				"returned as usual with status 200. Sections not asked for in `sections` are absent (null).",
	)
	@ApiResponse(responseCode = "200", description = "The asked-for sections")
	@ApiResponse(
		responseCode = "400",
		description = "Unknown section name or limit out of range",
		content = [Content(mediaType = "application/problem+json", schema = Schema(ref = "#/components/schemas/ProblemDetail"))],
	)
	fun summary(
		@Parameter(
			description = "How many items each list part carries at most (the totals count all)",
			schema = Schema(type = "integer", format = "int32", minimum = "0", maximum = "50", defaultValue = "5"),
		)
		@RequestParam(required = false)
		limit: Int?,
		@Parameter(
			description = "Comma-separated sections to return (default: all): today, inbox, upcoming, waitingOverdue, highPrio",
			schema = Schema(type = "string", example = "today,inbox"),
		)
		@RequestParam(required = false)
		sections: String?,
	): DashboardSummaryResponse {
		val max = DashboardSummaryService.MAX_LIMIT
		val size = limit ?: DashboardSummaryService.DEFAULT_LIMIT
		if (size !in 0..max) throw InvalidRequestException("limit", "must be between 0 and $max")
		return DashboardSummaryResponse.of(summaries.summary(parseSections(sections), size))
	}

	private fun parseSections(value: String?): Set<DashboardSection> {
		if (value == null) return DashboardSection.entries.toSet()
		val names = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
		if (names.isEmpty()) throw InvalidRequestException("sections", "must name at least one section")
		val unknown = names.filter { DashboardSection.byKey(it) == null }
		if (unknown.isNotEmpty()) {
			throw InvalidRequestException(
				"sections",
				"unknown section(s) ${unknown.joinToString()}; known: ${DashboardSection.entries.joinToString { it.key }}",
			)
		}
		return names.mapNotNull(DashboardSection::byKey).toSet()
	}
}
