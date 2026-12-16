package ch.sonensei.cockpit.gtd

import ch.sonensei.cockpit.gtd.domain.CaptureContext
import ch.sonensei.cockpit.gtd.domain.CaptureParser
import ch.sonensei.cockpit.gtd.domain.CaptureProject
import ch.sonensei.cockpit.gtd.domain.ParsedCapture
import ch.sonensei.cockpit.gtd.domain.TaskList
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.UUID

/** The standalone `!!` token of the capture syntax (gtd-high-prio, SPEC.md §4.5, §5.2). */
class CaptureParserHighPrioTests {
	private val today = LocalDate.of(2026, 3, 1)
	private val garden = CaptureProject(UUID.fromString("0192f000-0000-7000-8000-000000000010"), "Garden")
	private val phone = CaptureContext(UUID.fromString("0192f000-0000-7000-8000-000000000002"), "@phone")

	private fun parse(text: String): ParsedCapture = CaptureParser.parse(text, today, listOf(garden), listOf(phone))

	@Test
	fun `a trailing, leading or middle !! sets high prio and is removed from the title`() {
		parse("Call the bank !!") shouldBe ParsedCapture("Call the bank", highPrio = true)
		parse("!! Call the bank") shouldBe ParsedCapture("Call the bank", highPrio = true)
		parse("Call !! the bank") shouldBe ParsedCapture("Call the bank", highPrio = true)
		parse("Call the bank\t!!") shouldBe ParsedCapture("Call the bank", highPrio = true)
	}

	@Test
	fun `a text without !! is not high prio`() {
		parse("Call the bank").highPrio shouldBe false
		parse("Call the bank !today").highPrio shouldBe false
	}

	@Test
	fun `three or more exclamation marks are text, not high prio`() {
		parse("Wow !!! nice") shouldBe ParsedCapture("Wow !!! nice")
		parse("Call the bank !!!!") shouldBe ParsedCapture("Call the bank !!!!")
	}

	@Test
	fun `!! inside or glued to a word is text`() {
		parse("a!!b") shouldBe ParsedCapture("a!!b")
		parse("Call the bank!!") shouldBe ParsedCapture("Call the bank!!")
		parse("Call !!x") shouldBe ParsedCapture("Call !!x")
	}

	@Test
	fun `!! followed by punctuation is not the standalone token and stays as text`() {
		// The parser documents `!!` as "nothing but the two `!`"; unlike other tokens, punctuation does not split off.
		parse("Call the bank !!.") shouldBe ParsedCapture("Call the bank !!.")
		parse("Call the bank !!, then pay") shouldBe ParsedCapture("Call the bank !!, then pay")
		parse("Call the bank !!?") shouldBe ParsedCapture("Call the bank !!?")
	}

	@Test
	fun `!!today is neither a due date nor high prio`() {
		parse("Pay !!today") shouldBe ParsedCapture("Pay !!today")
		parse("Pay !!2026-03-05") shouldBe ParsedCapture("Pay !!2026-03-05")
	}

	@Test
	fun `!! and a due date work together in either order`() {
		parse("Pay the rent !! !today") shouldBe ParsedCapture("Pay the rent", dueDate = today, highPrio = true)
		parse("Pay the rent !tomorrow !!") shouldBe ParsedCapture("Pay the rent", dueDate = today.plusDays(1), highPrio = true)
		parse("!2026-03-05 !! Pay the rent") shouldBe ParsedCapture("Pay the rent", dueDate = LocalDate.of(2026, 3, 5), highPrio = true)
	}

	@Test
	fun `!! does not take the due date slot, so the first date still wins and a later one stays text`() {
		parse("Pay !! !today !tomorrow") shouldBe ParsedCapture("Pay !tomorrow", dueDate = today, highPrio = true)
	}

	@Test
	fun `a repeated !! is removed every time`() {
		parse("!! Call the bank !!") shouldBe ParsedCapture("Call the bank", highPrio = true)
	}

	@Test
	fun `!! combines with project, context and list tokens`() {
		parse("Buy seeds #garden @phone !! >next").let {
			it.title shouldBe "Buy seeds"
			it.project shouldBe garden
			it.contexts shouldBe listOf(phone)
			it.list shouldBe TaskList.NEXT
			it.highPrio shouldBe true
		}
		parse("Offer from the landlord ^Anna !!").let {
			it.list shouldBe TaskList.WAITING
			it.waitingFor shouldBe "Anna"
			it.title shouldBe "Offer from the landlord"
			it.highPrio shouldBe true
		}
	}

	@Test
	fun `!! alone on the title line makes the next line the title`() {
		parse("!!\nCall the bank\nabout the card") shouldBe
			ParsedCapture("Call the bank", extraNotes = "about the card", highPrio = true)
		parse("  !!  !today \n\nCall the bank") shouldBe ParsedCapture("Call the bank", dueDate = today, highPrio = true)
	}

	@Test
	fun `!! alone with nothing after it gives an empty title`() {
		parse("!!") shouldBe ParsedCapture("", highPrio = true)
	}

	@Test
	fun `!! on a later line is part of the notes and not parsed`() {
		parse("Call the bank\nreally !! urgent") shouldBe ParsedCapture("Call the bank", extraNotes = "really !! urgent")
	}

	@Test
	fun `plain capture never sets high prio and keeps the !!`() {
		CaptureParser.plain("Call the bank !!") shouldBe ParsedCapture("Call the bank !!")
	}
}
