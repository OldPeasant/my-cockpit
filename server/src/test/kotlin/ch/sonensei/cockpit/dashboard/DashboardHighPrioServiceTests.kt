package ch.sonensei.cockpit.dashboard

import ch.sonensei.cockpit.core.settings.domain.SettingsService
import ch.sonensei.cockpit.core.web.CursorPage
import ch.sonensei.cockpit.core.web.CursorRequest
import ch.sonensei.cockpit.dashboard.domain.DashboardSection
import ch.sonensei.cockpit.dashboard.domain.DashboardSummaryService
import ch.sonensei.cockpit.gtd.domain.Task
import ch.sonensei.cockpit.gtd.domain.TaskFilter
import ch.sonensei.cockpit.gtd.domain.TaskList
import ch.sonensei.cockpit.gtd.domain.TaskService
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/**
 * The `highPrio` section of [DashboardSummaryService] (task dash-review-high-prio-server, SPEC.md §8.7): open high-prio
 * tasks of any list, oldest flag first (ties by id), `limit`/`total` like the other parts, `available: false` when the
 * task service fails.
 */
class DashboardHighPrioServiceTests {
	private val clock = Clock.fixed(Instant.parse("2026-03-04T08:00:00Z"), ZoneOffset.UTC)
	private val tasks = mockk<TaskService>()
	private val settings = mockk<SettingsService>().also { every { it.timeZone() } returns ZoneId.of("Europe/Zurich") }
	private val service = DashboardSummaryService(tasks, mockk(), mockk(), mockk(), mockk(), mockk(), settings, clock)

	private fun task(
		title: String,
		list: TaskList = TaskList.NEXT,
		since: String? = null,
		id: UUID? = null,
	) = Task(title, list, id).apply { highPrioSince = since?.let(Instant::parse) }

	private fun highPrio(limit: Int = DashboardSummaryService.DEFAULT_LIMIT) =
		checkNotNull(service.summary(setOf(DashboardSection.HIGH_PRIO), limit).highPrio)

	@Test
	fun `only flagged tasks of any list, oldest flag first, ties by id`() {
		val lowId = UUID.fromString("01950a3e-6c1a-7d2b-9f00-000000000001")
		val highId = UUID.fromString("01950a3e-6c1a-7d2b-9f00-000000000002")
		every { tasks.list(TaskFilter(), any()) } returns
			CursorPage(
				listOf(
					task("Not flagged", TaskList.NEXT),
					task("Flagged Monday", TaskList.INBOX, "2026-03-02T10:00:00Z"),
					task("Same time, higher id", TaskList.WAITING, "2026-02-20T09:00:00Z", highId),
					task("Same time, lower id", TaskList.SCHEDULED, "2026-02-20T09:00:00Z", lowId),
					task("Flagged yesterday", TaskList.NEXT, "2026-03-03T07:00:00Z"),
				),
				null,
			)

		val part = highPrio()

		part.available shouldBe true
		part.total shouldBe 4
		part.items.map { it.title } shouldContainExactly
			listOf("Same time, lower id", "Same time, higher id", "Flagged Monday", "Flagged yesterday")
	}

	@Test
	fun `reads every page of the task service`() {
		val first = (1..3).map { task("Page one $it", since = "2026-03-0${it}T08:00:00Z") }
		val second = listOf(task("Page two, oldest", since = "2026-02-01T08:00:00Z"))
		every { tasks.list(TaskFilter(), match { it.position == null }) } returns
			CursorPage(first, CursorRequest.encodeCursor("page-2"))
		every { tasks.list(TaskFilter(), match { it.position == "page-2" }) } returns CursorPage(second, null)

		val part = highPrio()

		part.total shouldBe 4
		part.items.first().title shouldBe "Page two, oldest"
	}

	@Test
	fun `limit caps the items, total counts all, limit 0 gives no items`() {
		every { tasks.list(TaskFilter(), any()) } returns
			CursorPage((1..7).map { task("Flag $it", since = "2026-03-01T0$it:00:00Z") }, null)

		highPrio(2).let {
			it.total shouldBe 7
			it.items.map { t -> t.title } shouldContainExactly listOf("Flag 1", "Flag 2")
		}
		highPrio(0).let {
			it.total shouldBe 7
			it.items shouldBe emptyList()
		}
		highPrio(50).items.size shouldBe 7
	}

	@Test
	fun `no flagged task gives an empty available part`() {
		every { tasks.list(TaskFilter(), any()) } returns CursorPage(listOf(task("Plain task")), null)

		val part = highPrio()

		part.available shouldBe true
		part.total shouldBe 0
		part.items shouldBe emptyList()
	}

	@Test
	fun `a failing task service marks only the high prio part unavailable`() {
		every { tasks.list(any(), any()) } throws IllegalStateException("fictitious database outage")

		val part = highPrio()

		part.available shouldBe false
		part.total shouldBe 0
		part.items shouldBe emptyList()
	}

	@Test
	fun `the section is null and not read when it is not asked for`() {
		every { tasks.list(any(), any()) } returns CursorPage(emptyList(), null)

		val summary = service.summary(setOf(DashboardSection.WAITING_OVERDUE), 5)

		summary.highPrio.shouldBeNull()
		verify(exactly = 0) { tasks.list(TaskFilter(), any()) }
	}

	@Test
	fun `highPrio is a known section key`() {
		DashboardSection.byKey("highPrio") shouldBe DashboardSection.HIGH_PRIO
	}
}
