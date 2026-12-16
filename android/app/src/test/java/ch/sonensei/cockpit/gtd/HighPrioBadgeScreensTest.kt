package ch.sonensei.cockpit.gtd

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.GtdProject
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.ProjectStatus
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.inbox.InboxCallbacks
import ch.sonensei.cockpit.gtd.inbox.InboxContent
import ch.sonensei.cockpit.gtd.inbox.InboxTags
import ch.sonensei.cockpit.gtd.inbox.InboxUiState
import ch.sonensei.cockpit.gtd.lists.LiveListCallbacks
import ch.sonensei.cockpit.gtd.lists.LogbookCallbacks
import ch.sonensei.cockpit.gtd.lists.LogbookContent
import ch.sonensei.cockpit.gtd.lists.LogbookUiState
import ch.sonensei.cockpit.gtd.lists.LoggedTask
import ch.sonensei.cockpit.gtd.lists.ScheduledContent
import ch.sonensei.cockpit.gtd.lists.SomedayContent
import ch.sonensei.cockpit.gtd.lists.TaskListUiState
import ch.sonensei.cockpit.gtd.lists.TicklerContent
import ch.sonensei.cockpit.gtd.lists.WaitingContent
import ch.sonensei.cockpit.gtd.next.HighPrioTags
import ch.sonensei.cockpit.gtd.next.NextCallbacks
import ch.sonensei.cockpit.gtd.next.NextContent
import ch.sonensei.cockpit.gtd.next.NextUiState
import ch.sonensei.cockpit.gtd.next.TaskListTags
import ch.sonensei.cockpit.gtd.projects.ProjectDetailState
import ch.sonensei.cockpit.gtd.projects.ProjectsCallbacks
import ch.sonensei.cockpit.gtd.projects.ProjectsContent
import ch.sonensei.cockpit.gtd.projects.ProjectsUiState
import ch.sonensei.cockpit.gtd.task.TaskDetail
import ch.sonensei.cockpit.gtd.task.TaskDetailCallbacks
import ch.sonensei.cockpit.gtd.task.TaskDetailContent
import ch.sonensei.cockpit.gtd.task.TaskDetailUiState
import ch.sonensei.cockpit.gtd.today.TodayCallbacks
import ch.sonensei.cockpit.gtd.today.TodayContent
import ch.sonensei.cockpit.gtd.today.TodaySection
import ch.sonensei.cockpit.gtd.today.TodaySectionKind
import ch.sonensei.cockpit.gtd.today.TodayUiState
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * Every task view shows the high-prio badge of a flagged task and none for a normal one (and-high-prio-badge, SPEC.md
 * §5.3 "High prio display"): Inbox (list and processing card), Next, Today, Waiting, Scheduled, Tickler, Someday,
 * project detail and task detail.
 */
@RunWith(AndroidJUnit4::class)
class HighPrioBadgeScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    /** The day lists that take their day from the state count against it. */
    private val stateToday = LocalDate.of(2026, 10, 20)

    /** Inbox, Someday, project detail and task detail count against the device's clock. */
    private val clockToday: LocalDate get() = LocalDate.now()

    private fun since(
        today: LocalDate,
        days: Long,
    ): Instant =
        today
            .minusDays(days)
            .atTime(12, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()

    private fun task(
        n: Int,
        title: String,
        list: TaskList,
        highPrioSince: Instant? = null,
    ) = GtdTask(id(n), title, list, n, 1, highPrioSince = highPrioSince)

    private fun badge(task: GtdTask): SemanticsNodeInteraction =
        composeRule.onNodeWithTag(HighPrioTags.badge(task.id), useUnmergedTree = true)

    private fun assertBadge(
        flagged: GtdTask,
        plain: GtdTask,
        text: String = "High prio · 12 days",
    ) {
        composeRule.onNodeWithTag(TaskListTags.row(plain.id)).assertIsDisplayed()
        badge(flagged).assertIsDisplayed().assertContentDescriptionEquals(text)
        badge(plain).assertDoesNotExist()
    }

    private fun liveList(vararg tasks: GtdTask) =
        TaskListUiState(tasks = tasks.toList(), loading = false, loaded = true, today = stateToday)

    private val liveCallbacks = LiveListCallbacks(retry = {}, complete = {})

    @Test
    fun `Next actions`() {
        val flagged = task(1, "File the tax return", TaskList.NEXT, since(stateToday, 12))
        val plain = task(2, "Water the plants", TaskList.NEXT)
        val state =
            NextUiState(
                tasks = listOf(flagged, plain),
                total = 2,
                refreshedAt = Instant.parse("2026-10-20T09:00:00Z"),
                today = stateToday,
            )
        val callbacks =
            NextCallbacks(
                toggleContext = {},
                toggleEnergy = {},
                toggleCreativity = {},
                toggleMaxMinutes = {},
                clearFilter = {},
                complete = {},
                undo = {},
                dismiss = {},
                retry = {},
            )
        composeRule.setContent { CockpitTheme { NextContent(state, callbacks) } }
        assertBadge(flagged, plain)
    }

    @Test
    fun `Today`() {
        val flagged = task(1, "Pay the electricity bill", TaskList.NEXT, since(stateToday, 12)).copy(dueDate = stateToday)
        val plain = task(2, "Return library books", TaskList.NEXT).copy(dueDate = stateToday)
        val state =
            TodayUiState(
                sections = listOf(TodaySection(TodaySectionKind.DUE, listOf(flagged, plain))),
                refreshedAt = Instant.parse("2026-10-20T09:00:00Z"),
                today = stateToday,
            )
        composeRule.setContent {
            CockpitTheme { TodayContent(state, TodayCallbacks(complete = {}, undo = {}, dismiss = {}, retry = {})) }
        }
        assertBadge(flagged, plain)
    }

    @Test
    fun `Waiting For counts against the list's today`() {
        val flagged =
            task(1, "Contract from the landlord", TaskList.WAITING, since(stateToday, 12))
                .copy(waitingForText = "Anna Example", waitingSince = stateToday.minusDays(3))
        val plain = task(2, "Parcel", TaskList.WAITING).copy(waitingSince = stateToday.minusDays(1))
        composeRule.setContent { CockpitTheme { WaitingContent(liveList(flagged, plain), liveCallbacks, followUp = { _, _ -> }) } }
        assertBadge(flagged, plain)
    }

    @Test
    fun `Scheduled counts against the list's today`() {
        val flagged =
            task(
                1,
                "Renew the car insurance",
                TaskList.SCHEDULED,
                since(stateToday, 1),
            ).copy(scheduledDate = stateToday.plusDays(2))
        val plain = task(2, "Book the train", TaskList.SCHEDULED).copy(scheduledDate = stateToday.plusDays(2))
        composeRule.setContent { CockpitTheme { ScheduledContent(liveList(flagged, plain), liveCallbacks) } }
        assertBadge(flagged, plain, "High prio · 1 day")
    }

    @Test
    fun `Tickler counts against the list's today`() {
        val flagged = task(1, "Renew passport", TaskList.INBOX, since(stateToday, 0)).copy(ticklerDate = stateToday.plusDays(7))
        val plain = task(2, "Plan summer trip", TaskList.SOMEDAY).copy(ticklerDate = stateToday.plusDays(9))
        composeRule.setContent { CockpitTheme { TicklerContent(liveList(flagged, plain), liveCallbacks) } }
        assertBadge(flagged, plain, "High prio · today")
    }

    @Test
    fun `Someday`() {
        val flagged = task(1, "Learn to sail", TaskList.SOMEDAY, since(clockToday, 12))
        val plain = task(2, "Visit Iceland", TaskList.SOMEDAY)
        composeRule.setContent { CockpitTheme { SomedayContent(liveList(flagged, plain), liveCallbacks, activate = {}) } }
        assertBadge(flagged, plain)
    }

    @Test
    fun `project detail`() {
        val flagged = task(1, "Book the flights", TaskList.NEXT, since(clockToday, 12)).copy(projectId = id(10))
        val plain = task(2, "Compare hotels", TaskList.NEXT).copy(projectId = id(10))
        val project = GtdProject(id(10), "Plan holiday", ProjectStatus.ACTIVE, stalled = false, version = 2, nextTaskId = flagged.id)
        val state =
            ProjectsUiState(
                today = stateToday,
                detail = ProjectDetailState(project, tasks = listOf(flagged, plain), loading = false, loaded = true),
            )
        composeRule.setContent { CockpitTheme { ProjectsContent(state, ProjectsCallbacks()) } }
        assertBadge(flagged, plain)
    }

    @Test
    fun `Logbook keeps the badge of a completed high-prio task`() {
        val flagged = task(1, "File the tax return", TaskList.NEXT, since(stateToday, 12))
        val plain = task(2, "Water the plants", TaskList.NEXT)
        val completedAt = stateToday.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant()
        val state =
            LogbookUiState(
                tasks = listOf(LoggedTask(flagged, completedAt), LoggedTask(plain, completedAt)),
                loading = false,
                loaded = true,
                today = stateToday,
            )
        composeRule.setContent { CockpitTheme { LogbookContent(state, LogbookCallbacks()) } }
        assertBadge(flagged, plain)
    }

    private fun inbox(vararg tasks: GtdTask) =
        InboxUiState(tasks = tasks.toList(), refreshedAt = Instant.parse("2026-10-20T09:00:00Z"), today = stateToday)

    @Test
    fun `Inbox list`() {
        val flagged = task(1, "Call the plumber", TaskList.INBOX, since(clockToday, 12))
        val plain = task(2, "Buy tiles", TaskList.INBOX)
        composeRule.setContent { CockpitTheme { InboxContent(inbox(flagged, plain), InboxCallbacks()) } }
        assertBadge(flagged, plain)
    }

    @Test
    fun `Inbox processing card of a high-prio item`() {
        val flagged = task(1, "Call the plumber", TaskList.INBOX, since(clockToday, 12))
        composeRule.setContent { CockpitTheme { InboxContent(inbox(flagged).copy(processing = true), InboxCallbacks()) } }
        composeRule.onNodeWithTag(InboxTags.CURRENT).assertIsDisplayed()
        badge(flagged).assertIsDisplayed().assertContentDescriptionEquals("High prio · 12 days")
    }

    @Test
    fun `Inbox processing card of a normal item has no badge`() {
        val plain = task(2, "Buy tiles", TaskList.INBOX)
        composeRule.setContent { CockpitTheme { InboxContent(inbox(plain).copy(processing = true), InboxCallbacks()) } }
        composeRule.onNodeWithTag(InboxTags.CURRENT).assertIsDisplayed()
        badge(plain).assertDoesNotExist()
    }

    private val detailCallbacks =
        TaskDetailCallbacks(
            close = {},
            complete = {},
            move = { _, _ -> },
            delete = {},
            undoDelete = {},
            toggleItem = {},
            renameItem = { _, _ -> },
            addItem = {},
            deleteItem = {},
            dismiss = {},
        )

    @Test
    fun `task detail of a high-prio task`() {
        val flagged = task(1, "File the tax return", TaskList.NEXT, since(clockToday, 12))
        composeRule.setContent {
            CockpitTheme { TaskDetailContent(TaskDetailUiState(loading = false, detail = TaskDetail(flagged)), detailCallbacks) }
        }
        badge(flagged).assertIsDisplayed().assertContentDescriptionEquals("High prio · 12 days")
    }

    @Test
    fun `task detail of a normal task has no badge`() {
        val plain = task(2, "Water the plants", TaskList.NEXT)
        composeRule.setContent {
            CockpitTheme { TaskDetailContent(TaskDetailUiState(loading = false, detail = TaskDetail(plain)), detailCallbacks) }
        }
        badge(plain).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "de")
    fun `German badge in a list row`() {
        val flagged = task(1, "Steuererklärung einreichen", TaskList.SOMEDAY, since(clockToday, 12))
        val plain = task(2, "Pflanzen giessen", TaskList.SOMEDAY)
        composeRule.setContent { CockpitTheme { SomedayContent(liveList(flagged, plain), liveCallbacks, activate = {}) } }
        assertBadge(flagged, plain, "Hohe Priorität · 12 Tage")
    }

    @Test
    @Config(qualifiers = "de")
    fun `German badge in the task detail`() {
        val flagged = task(1, "Steuererklärung einreichen", TaskList.NEXT, since(clockToday, 1))
        composeRule.setContent {
            CockpitTheme { TaskDetailContent(TaskDetailUiState(loading = false, detail = TaskDetail(flagged)), detailCallbacks) }
        }
        badge(flagged).assertIsDisplayed().assertContentDescriptionEquals("Hohe Priorität · 1 Tag")
    }
}
