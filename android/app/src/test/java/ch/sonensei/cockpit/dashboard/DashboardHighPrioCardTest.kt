package ch.sonensei.cockpit.dashboard

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.task.LocalTaskOpener
import ch.sonensei.cockpit.gtd.task.TaskOpener
import ch.sonensei.cockpit.ui.navigation.CockpitDestination
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** The High prio card: a tap on a task opens it, a cut list says there is more, the list label is translated. */
@RunWith(AndroidJUnit4::class)
class DashboardHighPrioCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private fun task(
        n: Int,
        title: String,
        list: TaskList = TaskList.NEXT,
    ) = HighPrioTask(id(n), title, list, Instant.now().minus(Duration.ofDays(40L - n)))

    private val passport = task(1, "Renew the fictitious passport")
    private val landlord = task(2, "Call the fictitious landlord", TaskList.WAITING)

    private val opened = mutableListOf<Pair<UUID, GtdTask?>>()
    private val screens = mutableListOf<CockpitDestination>()

    private fun show(
        data: WidgetData.HighPrio,
        opener: TaskOpener? = null,
    ) = composeRule.setContent {
        CockpitTheme {
            CompositionLocalProvider(LocalTaskOpener provides opener) {
                val state =
                    DashboardUiState(
                        widgets = listOf(WidgetId.HIGH_PRIO),
                        states = mapOf(WidgetId.HIGH_PRIO to WidgetState(data, loading = false)),
                    )
                DashboardContent(state, onRefresh = {}, onOpen = { screens += it })
            }
        }
    }

    private fun tap(task: HighPrioTask) {
        composeRule.onNodeWithTag(DashboardTags.task(task.id), useUnmergedTree = true).performClick()
    }

    private fun inCard(text: String) =
        composeRule.onNode(hasText(text) and hasAnyAncestor(hasTestTag(DashboardTags.card(WidgetId.HIGH_PRIO))), useUnmergedTree = true)

    @Test
    fun `tapping a high-prio task opens that task, not the Next Actions list`() {
        show(WidgetData.HighPrio(listOf(passport, landlord), total = 2), TaskOpener { id, snapshot, _ -> opened += id to snapshot })

        tap(landlord)
        tap(passport)

        assertEquals(listOf(landlord.id to null, passport.id to null), opened)
        assertTrue(screens.isEmpty())
    }

    @Test
    fun `outside the shell a high-prio task opens the card's screen, Next Actions`() {
        show(WidgetData.HighPrio(listOf(passport), total = 1))

        tap(passport)

        assertEquals(listOf(CockpitDestination.Next), screens)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun `more flagged tasks on the server than shown add the more hint, all shown do not`() {
        val seven = (1..7).map { task(it + 10, "Fictitious task $it") }
        show(WidgetData.HighPrio(seven, total = 7))

        (1..5).forEach { inCard("Fictitious task $it").assertExists() }
        inCard("Fictitious task 6").assertDoesNotExist()
        inCard("and more").assertExists()
    }

    @Test
    fun `a list the server cut shows the more hint even when fewer than five rows came`() {
        show(WidgetData.HighPrio(listOf(passport), total = 3))

        inCard("Renew the fictitious passport").assertExists()
        inCard("and more").assertExists()
    }

    @Test
    fun `all tasks shown means no more hint`() {
        show(WidgetData.HighPrio(listOf(passport, landlord), total = 2))

        inCard("and more").assertDoesNotExist()
        inCard("No high-prio tasks").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "de")
    fun `in German the card and its list labels are German`() {
        show(WidgetData.HighPrio(listOf(landlord), total = 1))

        inCard("Hohe Priorität").assertExists()
        inCard("Call the fictitious landlord").assertExists()
        inCard("Warten auf").assertExists()
    }
}
