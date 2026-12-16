package ch.sonensei.cockpit.core.settings

import ch.sonensei.cockpit.core.settings.infra.DashboardSettings
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * The High prio widget in the dashboard layout setting (task dash-review-high-prio-server): shown by default right
 * after Today; a stored layout without it gets it added (shown) without losing its order.
 */
class DashboardWidgetsHighPrioTests {
	private val type = DashboardSettings.DASHBOARD_WIDGETS.type

	private fun normalize(vararg layout: String) = DashboardSettings.withHighPrio(layout.toList())

	@Test
	fun `the empty default stays empty`() {
		DashboardSettings.DASHBOARD_WIDGETS.default shouldBe emptyList()
		normalize() shouldBe emptyList()
		type.parse(emptyList<String>()) shouldBe emptyList()
	}

	@Test
	fun `a layout that already lists the widget, shown or hidden, is unchanged`() {
		normalize("inbox", "highPrio", "today") shouldBe listOf("inbox", "highPrio", "today")
		normalize("today", "inbox", "highPrio:hidden") shouldBe listOf("today", "inbox", "highPrio:hidden")
		normalize("highPrio") shouldBe listOf("highPrio")
	}

	@Test
	fun `the widget is inserted, shown, right after today`() {
		normalize("inbox", "today", "pinnedNotes:hidden") shouldBe listOf("inbox", "today", "highPrio", "pinnedNotes:hidden")
		normalize("today") shouldBe listOf("today", "highPrio")
		normalize("today", "inbox") shouldBe listOf("today", "highPrio", "inbox")
	}

	@Test
	fun `the widget is inserted, shown, right after a hidden today`() {
		normalize("inbox", "today:hidden", "upcoming") shouldBe listOf("inbox", "today:hidden", "highPrio", "upcoming")
	}

	@Test
	fun `without today the widget is appended`() {
		normalize("inbox", "upcoming:hidden") shouldBe listOf("inbox", "upcoming:hidden", "highPrio")
	}

	@Test
	fun `ids that only resemble today or highPrio do not count`() {
		normalize("todayish", "inbox") shouldBe listOf("todayish", "inbox", "highPrio")
		normalize("today", "highPrioOld") shouldBe listOf("today", "highPrio", "highPrioOld")
	}

	@Test
	fun `parsing the setting value applies the normalization after trimming`() {
		type.parse(listOf(" inbox ", " today ")) shouldBe listOf("inbox", "today", "highPrio")
		type.parse(listOf("inbox", " highPrio:hidden ")) shouldBe listOf("inbox", "highPrio:hidden")
	}

	@Test
	fun `invalid layouts are still rejected before normalization`() {
		type.parse(listOf("today", "today")).shouldBeNull()
		type.parse(listOf("today", " ")).shouldBeNull()
		type.parse((1..51).map { "widget$it" }).shouldBeNull()
	}

	@Test
	fun `a full layout of 50 entries is not pushed over the limit`() {
		val full = listOf("today") + (1..49).map { "widget$it" }

		val parsed = type.parse(full)

		// Whatever the normalization does, its result must still be a valid value of the setting, or a saved
		// layout would be dropped (back to the default) on the next read.
		val result = checkNotNull(parsed)
		type.parse(result) shouldBe result
		(result.size <= 50) shouldBe true
	}

	@Test
	fun `a layout of 49 entries still gets the widget and reaches exactly the limit`() {
		val layout = listOf("today") + (1..48).map { "widget$it" }

		val parsed = checkNotNull(type.parse(layout))

		parsed.size shouldBe 50
		parsed[1] shouldBe "highPrio"
		type.parse(parsed) shouldBe parsed
	}
}
