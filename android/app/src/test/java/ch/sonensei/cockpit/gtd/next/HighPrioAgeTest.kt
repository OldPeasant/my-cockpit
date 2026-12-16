package ch.sonensei.cockpit.gtd.next

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import javax.xml.parsers.DocumentBuilderFactory

/** The age of a high-prio flag in calendar days (and-high-prio-badge) and the badge's English and German strings. */
class HighPrioAgeTest {
    private val zurich = ZoneId.of("Europe/Zurich")
    private val today = LocalDate.of(2026, 10, 20)

    @Test
    fun `whole calendar days between the flag's day and today`() {
        assertEquals(12, highPrioAgeDays(Instant.parse("2026-10-08T10:00:00Z"), today, zurich))
        assertEquals(1, highPrioAgeDays(Instant.parse("2026-10-19T10:00:00Z"), today, zurich))
        assertEquals(0, highPrioAgeDays(Instant.parse("2026-10-20T10:00:00Z"), today, zurich))
    }

    @Test
    fun `days are calendar days, not 24-hour periods`() {
        // 23:59 yesterday is already one day old at any time today.
        assertEquals(1, highPrioAgeDays(Instant.parse("2026-10-19T21:59:00Z"), today, zurich))
        // 00:01 today is today.
        assertEquals(0, highPrioAgeDays(Instant.parse("2026-10-19T22:01:00Z"), today, zurich))
    }

    @Test
    fun `the day boundary is the one of the given zone`() {
        // 23:30 UTC on the 19th is 01:30 on the 20th in Zurich (UTC+2 in October).
        val lateEvening = Instant.parse("2026-10-19T23:30:00Z")
        assertEquals(0, highPrioAgeDays(lateEvening, today, zurich))
        assertEquals(1, highPrioAgeDays(lateEvening, today, ZoneOffset.UTC))
        assertEquals(1, highPrioAgeDays(lateEvening, today, ZoneId.of("America/New_York")))
    }

    @Test
    fun `across the daylight saving change a day still counts once`() {
        // Zurich leaves summer time on 2026-10-25; a day of 25 hours is still one day.
        val beforeChange =
            LocalDate
                .of(2026, 10, 25)
                .atTime(0, 30)
                .atZone(zurich)
                .toInstant()
        assertEquals(1, highPrioAgeDays(beforeChange, LocalDate.of(2026, 10, 26), zurich))
    }

    @Test
    fun `a flag in the future counts as today, never negative`() {
        assertEquals(0, highPrioAgeDays(Instant.parse("2026-10-23T10:00:00Z"), today, zurich))
        assertEquals(0, highPrioAgeDays(Instant.parse("2027-01-01T00:00:00Z"), today, zurich))
    }

    @Test
    fun `extreme dates are clamped instead of overflowing`() {
        assertEquals(0, highPrioAgeDays(Instant.EPOCH, LocalDate.MIN, ZoneOffset.UTC))
        assertEquals(Int.MAX_VALUE, highPrioAgeDays(Instant.EPOCH, LocalDate.MAX, ZoneOffset.UTC))
    }

    @Test
    fun `the zone defaults to the device zone`() {
        val since =
            today
                .minusDays(5)
                .atTime(12, 0)
                .atZone(ZoneId.systemDefault())
                .toInstant()
        assertEquals(5, highPrioAgeDays(since, today))
    }

    private val res = File("src/main/res")

    private fun texts(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val strings = doc.getElementsByTagName("string")
        val items = doc.getElementsByTagName("item")
        return (0 until strings.length).map { strings.item(it) as Element }.associate { it.getAttribute("name") to it.textContent } +
            (0 until items.length).map { items.item(it) as Element }.associate {
                val plural = (it.parentNode as Element).getAttribute("name")
                "$plural/${it.getAttribute("quantity")}" to it.textContent
            }
    }

    private val english = texts(File(res, "values/strings_high_prio.xml"))
    private val german = texts(File(res, "values-de/strings_high_prio.xml"))

    @Test
    fun `every badge string exists in English and German`() {
        assertEquals(
            setOf(
                "tasks_high_prio",
                "tasks_high_prio_badge",
                "tasks_high_prio_today",
                "tasks_high_prio_days/one",
                "tasks_high_prio_days/other",
                "tasks_high_prio_hint/one",
                "tasks_high_prio_hint/other",
            ),
            english.keys,
        )
        assertEquals(english.keys, german.keys)
        german.forEach { (key, text) -> assertTrue("$key is blank in German", text.isNotBlank()) }
        assertEquals("High prio", english["tasks_high_prio"])
        assertEquals("Hohe Priorität", german["tasks_high_prio"])
    }

    @Test
    fun `the German texts are translated, apart from the shared separator`() {
        english
            .filterKeys { it != "tasks_high_prio_badge" }
            .forEach { (key, text) -> assertNotEquals(key, text, german.getValue(key)) }
    }

    @Test
    fun `the badge text and the day counts keep their placeholders`() {
        val placeholder = Regex("%(\\d+\\$)?[sdf]")
        listOf(english, german).forEach { texts ->
            assertEquals(listOf("%1\$s", "%2\$s"), placeholder.findAll(texts.getValue("tasks_high_prio_badge")).map { it.value }.toList())
            assertEquals(listOf("%1\$d"), placeholder.findAll(texts.getValue("tasks_high_prio_days/one")).map { it.value }.toList())
            assertEquals(listOf("%1\$d"), placeholder.findAll(texts.getValue("tasks_high_prio_days/other")).map { it.value }.toList())
            assertEquals(emptyList<String>(), placeholder.findAll(texts.getValue("tasks_high_prio_today")).map { it.value }.toList())
        }
    }
}
