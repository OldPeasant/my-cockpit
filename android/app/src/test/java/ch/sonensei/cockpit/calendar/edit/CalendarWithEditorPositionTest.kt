package ch.sonensei.cockpit.calendar.edit

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.calendar.agenda.CalendarInfo
import ch.sonensei.cockpit.calendar.agenda.CalendarRepository
import ch.sonensei.cockpit.calendar.agenda.CalendarResult
import ch.sonensei.cockpit.calendar.agenda.CalendarTags
import ch.sonensei.cockpit.calendar.agenda.CalendarView
import ch.sonensei.cockpit.calendar.agenda.CalendarViewModel
import ch.sonensei.cockpit.calendar.agenda.LocalNowClock
import ch.sonensei.cockpit.calendar.agenda.Occurrence
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID

/**
 * Opening an entry (or a new event, or a birthday's contact) and closing it again brings the calendar back to where
 * the user was: the agenda at the same entries, a grid view at the same period and hour, not at today.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-rUS")
class CalendarWithEditorPositionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val utc = ZoneId.of("UTC")

    // Wednesday 21 October 2026, 10:20 UTC.
    private val clock = Clock.fixed(Instant.parse("2026-10-21T10:20:00Z"), utc)
    private val today = LocalDate.parse("2026-10-21")
    private val nowClock = Clock.fixed(Instant.parse("2026-10-21T08:00:00Z"), utc)

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val work = CalendarInfo(id(900), "Work", 0xFF3366FFL, true, false, 1)
    private val birthdays = CalendarInfo(id(901), "Birthdays", 0xFFE91E63L, true, true, 1, virtual = true)

    // One timed entry each day from today on for 90 days (beyond the agenda's first 30 days), 10:00 to 11:00.
    private val entries =
        (0 until 90).map { n ->
            val day = today.plusDays(n.toLong())
            val start = day.atTime(10, 0).atZone(utc).toInstant()
            Occurrence(id(n + 1), work.id, "Meeting $n", null, false, start, start.plusSeconds(3600), null, null)
        }
    private val adaId = id(500)

    // A birthday in two weeks: in a later week than today's.
    private val birthdayDate = today.plusDays(14)
    private val birthday =
        Occurrence(
            adaId,
            birthdays.id,
            "Ada Lovelace",
            null,
            true,
            null,
            null,
            birthdayDate,
            birthdayDate.plusDays(1),
            seriesId = adaId,
            occurrence = birthdayDate.toString(),
        )

    // An entry the server only has after the editor was opened (a change saved meanwhile): shown once the views reload.
    private var addedMeanwhile: List<Occurrence> = emptyList()

    // When set, loads wait for it: the views see the state before the answer, as with a real server.
    private var pending: CompletableDeferred<Unit>? = null

    /** Presses Today while loads wait, then lets them answer. */
    private fun pressTodayWithSlowLoad() {
        val gate = CompletableDeferred<Unit>()
        pending = gate
        composeRule.onNodeWithTag(CalendarTags.TODAY).performClick()
        composeRule.waitForIdle()
        pending = null
        gate.complete(Unit)
        composeRule.waitForIdle()
    }

    private val calendarRepo = mockk<CalendarRepository>()
    private val editRepo = mockk<EventEditRepository>()

    private fun dayOf(occurrence: Occurrence): LocalDate = occurrence.startDate ?: occurrence.start!!.atZone(utc).toLocalDate()

    @Before
    fun setUp() {
        coEvery { calendarRepo.calendars() } returns CalendarResult.Ok(listOf(work, birthdays))
        coEvery { calendarRepo.occurrences(any(), any(), any()) } coAnswers {
            pending?.await()
            val from = firstArg<LocalDate>()
            val to = secondArg<LocalDate>()
            CalendarResult.Ok((entries + birthday + addedMeanwhile).filter { dayOf(it) in from..<to })
        }
        coEvery { editRepo.event(any()) } answers {
            val occurrence = entries.first { it.eventId == firstArg<UUID>() }
            CalendarResult.Ok(
                EventDetails(
                    id = occurrence.eventId,
                    calendarId = work.id,
                    title = occurrence.title,
                    location = null,
                    description = null,
                    allDay = false,
                    start = occurrence.start,
                    end = occurrence.end,
                    startDate = null,
                    endDate = null,
                    timeZone = "UTC",
                    rrule = null,
                    seriesId = null,
                    version = 1,
                ),
            )
        }
    }

    private var backFromContact: (() -> Unit)? = null

    private fun show(): CalendarViewModel {
        val calendar = CalendarViewModel(calendarRepo, clock, Locale.US)
        val editor = EventEditorViewModel(editRepo, clock)
        composeRule.setContent {
            CompositionLocalProvider(LocalNowClock provides nowClock) {
                CockpitTheme {
                    CalendarWithEditor(
                        calendarViewModel = calendar,
                        editor = editor,
                        contact = { _, back ->
                            backFromContact = back
                            Text("Contact", Modifier.testTag("contact"))
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        return calendar
    }

    private fun entryTag(occurrence: Occurrence) = CalendarTags.entry(occurrence.key, dayOf(occurrence))

    private fun top(tag: String): Float =
        composeRule
            .onNodeWithTag(tag)
            .fetchSemanticsNode()
            .boundsInRoot.top

    /** Opens the entry, then closes the editor with [close] (its back arrow or its save button). */
    private fun openAndClose(
        tag: String,
        close: String,
    ) {
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(EventEditorTags.EDITOR).assertExists()
        composeRule.onNodeWithTag(close).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(EventEditorTags.EDITOR).assertDoesNotExist()
    }

    private fun grid(first: LocalDate): SemanticsNodeInteraction =
        composeRule.onNode(hasTestTag(CalendarTags.GRID_SCROLL) and hasAnyAncestor(hasTestTag(CalendarTags.page(first))))

    private fun scrolled(first: LocalDate): Float =
        grid(first)
            .fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange]
            .value()

    @Test
    fun `closing an entry far down the agenda, also in days loaded later, keeps the agenda where it was`() {
        val calendar = show()
        // Scrolled to the end of the first 30 days, the agenda loads the next ones by itself.
        val later = entries[40]
        composeRule.onNodeWithTag(CalendarTags.AGENDA).performScrollToNode(hasTestTag(entryTag(entries[29])))
        composeRule.waitForIdle()
        assertTrue(calendar.uiState.value.to > today.plusDays(40))
        composeRule.onNodeWithTag(CalendarTags.AGENDA).performScrollToNode(hasTestTag(entryTag(later)))
        composeRule.waitForIdle()
        val before = top(entryTag(later))
        val range = calendar.uiState.value.from to calendar.uiState.value.to

        openAndClose(entryTag(later), EventEditorTags.CLOSE)
        assertEquals(before, top(entryTag(later)))
        composeRule.onNodeWithTag(entryTag(entries[0])).assertDoesNotExist()

        openAndClose(entryTag(later), EventEditorTags.SAVE)
        assertEquals(before, top(entryTag(later)))
        composeRule.onNodeWithTag(entryTag(entries[0])).assertDoesNotExist()
        // The reload on the way back keeps the days scrolled to so far.
        assertEquals(range, calendar.uiState.value.from to calendar.uiState.value.to)
    }

    @Test
    fun `a new event from the add button, cancelled, keeps the agenda where it was`() {
        show()
        val later = entries[20]
        composeRule.onNodeWithTag(CalendarTags.AGENDA).performScrollToNode(hasTestTag(entryTag(later)))
        composeRule.waitForIdle()
        val before = top(entryTag(later))
        openAndClose(EventEditorTags.ADD, EventEditorTags.CLOSE)
        assertEquals(before, top(entryTag(later)))
        composeRule.onNodeWithTag(entryTag(entries[0])).assertDoesNotExist()
    }

    @Test
    fun `closing an entry in the week view keeps the week and the hour it was scrolled to`() {
        val calendar = show()
        composeRule.onNodeWithTag(CalendarTags.view(CalendarView.WEEK)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(CalendarTags.NEXT).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(CalendarTags.NEXT).performClick()
        composeRule.waitForIdle()
        val week = calendar.uiState.value.days
        val first = week.first()
        assertTrue(first > today)
        // A short drag down to earlier hours, so the 10:00 entries stay in view.
        val before = scrolled(first)
        grid(first).performTouchInput { swipeDown(startY = centerY, endY = centerY + 100f) }
        composeRule.waitForIdle()
        val hour = scrolled(first)
        assertNotEquals(before, hour)
        val entry = entries.first { dayOf(it) == week[2] }

        openAndClose(entryTag(entry), EventEditorTags.CLOSE)
        assertEquals(week, calendar.uiState.value.days)
        assertEquals(hour, scrolled(first))

        // A new event from the add button, cancelled, also keeps it.
        openAndClose(EventEditorTags.ADD, EventEditorTags.CLOSE)
        assertEquals(week, calendar.uiState.value.days)
        assertEquals(hour, scrolled(first))
    }

    @Test
    fun `a birthday opened from the day view goes back to its day and hour`() {
        val calendar = show()
        composeRule.onNodeWithTag(CalendarTags.view(CalendarView.DAY)).performClick()
        composeRule.waitForIdle()
        composeRule.runOnIdle { calendar.openDay(birthdayDate) }
        composeRule.waitForIdle()
        grid(birthdayDate).performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        val hour = scrolled(birthdayDate)
        assertNotEquals(0f, hour)

        composeRule.onNodeWithTag(entryTag(birthday)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("contact").assertExists()
        composeRule.runOnIdle { backFromContact!!.invoke() }
        composeRule.waitForIdle()

        assertEquals(birthdayDate, calendar.uiState.value.anchor)
        assertEquals(hour, scrolled(birthdayDate))
    }

    @Test
    fun `a new event cancelled in the month view keeps the month`() {
        val calendar = show()
        composeRule.onNodeWithTag(CalendarTags.view(CalendarView.MONTH)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(CalendarTags.NEXT).performClick()
        composeRule.waitForIdle()
        val month = calendar.uiState.value.days
        assertTrue(month.first() > today)

        openAndClose(EventEditorTags.ADD, EventEditorTags.CLOSE)
        assertEquals(month, calendar.uiState.value.days)
        composeRule.onNodeWithTag(CalendarTags.page(month.first())).assertExists()
    }

    @Test
    fun `Today in the agenda goes back to today from a later day of the first loaded days`() {
        // No round trip here: the agenda scrolled within its first 30 days (nothing loaded later) and Today pressed.
        val calendar = show()
        composeRule.onNodeWithTag(CalendarTags.AGENDA).performScrollToNode(hasTestTag(entryTag(entries[20])))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(entryTag(entries[0])).assertDoesNotExist()
        pressTodayWithSlowLoad()
        assertEquals(today, calendar.uiState.value.from)
        composeRule.onNodeWithTag(entryTag(entries[0])).assertIsDisplayed()
    }

    @Test
    fun `a Today press already handled does not move the agenda again after closing an entry`() {
        show()
        composeRule.onNodeWithTag(CalendarTags.AGENDA).performScrollToNode(hasTestTag(entryTag(entries[20])))
        composeRule.waitForIdle()
        pressTodayWithSlowLoad()
        composeRule.onNodeWithTag(entryTag(entries[0])).assertIsDisplayed()

        val later = entries[20]
        composeRule.onNodeWithTag(CalendarTags.AGENDA).performScrollToNode(hasTestTag(entryTag(later)))
        composeRule.waitForIdle()
        val before = top(entryTag(later))
        openAndClose(entryTag(later), EventEditorTags.CLOSE)
        assertEquals(before, top(entryTag(later)))
        composeRule.onNodeWithTag(entryTag(entries[0])).assertDoesNotExist()
    }

    @Test
    fun `a fresh calendar still opens the agenda at today`() {
        val calendar = show()
        assertEquals(CalendarView.AGENDA, calendar.uiState.value.view)
        assertEquals(today, calendar.uiState.value.from)
        composeRule.onNodeWithTag(entryTag(entries[0])).assertIsDisplayed()
    }

    @Test
    fun `after closing an entry in days loaded later, Today still goes back to today`() {
        val calendar = show()
        // Beyond the first 30 days, so the agenda has loaded more days and Today shrinks the range again.
        val later = entries[40]
        composeRule.onNodeWithTag(CalendarTags.AGENDA).performScrollToNode(hasTestTag(entryTag(entries[29])))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(CalendarTags.AGENDA).performScrollToNode(hasTestTag(entryTag(later)))
        composeRule.waitForIdle()
        openAndClose(entryTag(later), EventEditorTags.CLOSE)
        composeRule.onNodeWithTag(entryTag(entries[0])).assertDoesNotExist()

        pressTodayWithSlowLoad()
        assertEquals(today, calendar.uiState.value.from)
        composeRule.onNodeWithTag(entryTag(entries[0])).assertIsDisplayed()
    }

    @Test
    fun `after closing an entry in a later week, Today still goes back to this week`() {
        val calendar = show()
        composeRule.onNodeWithTag(CalendarTags.view(CalendarView.WEEK)).performClick()
        composeRule.waitForIdle()
        val thisWeek = calendar.uiState.value.days
        composeRule.onNodeWithTag(CalendarTags.NEXT).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(CalendarTags.NEXT).performClick()
        composeRule.waitForIdle()
        val week = calendar.uiState.value.days
        openAndClose(entryTag(entries.first { dayOf(it) == week[2] }), EventEditorTags.CLOSE)
        assertEquals(week, calendar.uiState.value.days)

        composeRule.onNodeWithTag(CalendarTags.TODAY).performClick()
        composeRule.waitForIdle()
        assertEquals(today, calendar.uiState.value.anchor)
        assertEquals(thisWeek, calendar.uiState.value.days)
        composeRule.onNodeWithTag(CalendarTags.page(thisWeek.first())).assertIsDisplayed()
        composeRule.onNodeWithTag(entryTag(entries[0])).assertIsDisplayed()
    }

    @Test
    fun `a change saved while the editor was open shows after closing it, at the kept agenda position`() {
        show()
        val later = entries[20]
        composeRule.onNodeWithTag(CalendarTags.AGENDA).performScrollToNode(hasTestTag(entryTag(later)))
        composeRule.waitForIdle()
        val before = top(entryTag(later))
        composeRule.onNodeWithTag(entryTag(later)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(EventEditorTags.EDITOR).assertExists()
        // Saved while the editor was open, on the same day: the views must reload to show it.
        val start = dayOf(later).atTime(15, 0).atZone(utc).toInstant()
        val added = Occurrence(id(700), work.id, "Fictitious review", null, false, start, start.plusSeconds(1800), null, null)
        addedMeanwhile = listOf(added)
        composeRule.onNodeWithTag(EventEditorTags.CLOSE).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(entryTag(added)).assertExists()
        assertEquals(before, top(entryTag(later)))
    }
}
