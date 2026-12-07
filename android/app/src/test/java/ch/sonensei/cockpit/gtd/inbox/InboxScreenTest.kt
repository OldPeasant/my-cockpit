package ch.sonensei.cockpit.gtd.inbox

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onChildAt
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import ch.sonensei.cockpit.gtd.data.Energy
import ch.sonensei.cockpit.gtd.data.GtdContext
import ch.sonensei.cockpit.gtd.data.GtdProject
import ch.sonensei.cockpit.gtd.data.GtdTask
import ch.sonensei.cockpit.gtd.data.ProjectStatus
import ch.sonensei.cockpit.gtd.data.TaskList
import ch.sonensei.cockpit.gtd.next.Completion
import ch.sonensei.cockpit.gtd.next.CompletionMessage
import ch.sonensei.cockpit.gtd.next.CompletionSnackbar
import ch.sonensei.cockpit.gtd.next.TaskListTags
import ch.sonensei.cockpit.gtd.task.LocalTaskOpener
import ch.sonensei.cockpit.gtd.task.TaskOpener
import ch.sonensei.cockpit.ui.theme.CockpitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.util.TimeZone
import java.util.UUID

/** The screen alone, driven by a state the test controls. */
@RunWith(AndroidJUnit4::class)
class InboxScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun id(n: Int): UUID = UUID.fromString("00000000-0000-7000-8000-%012d".format(n))

    private val first = GtdTask(id(1), "Call the plumber", TaskList.INBOX, 0, 1, notesMd = "About the leak")
    private val second = GtdTask(id(2), "Buy tiles", TaskList.INBOX, 1, 1)
    private val today = LocalDate.of(2026, 10, 20)
    private val loaded =
        InboxUiState(
            tasks = listOf(first, second),
            refreshedAt = Instant.parse("2026-10-20T09:00:00Z"),
            contexts = listOf(GtdContext(id(80), "home", 0, 1)),
            today = today,
        )

    private val calls = mutableListOf<String>()
    private var state by mutableStateOf(loaded)

    private fun show(initial: InboxUiState) {
        state = initial
        val callbacks =
            InboxCallbacks(
                startProcessing = { calls += "start" },
                stopProcessing = { calls += "stop" },
                setEnergy = { calls += "energy $it" },
                setCreativity = { calls += "creativity $it" },
                setEstimate = { calls += "estimate $it" },
                toggleContext = { calls += "context $it" },
                selectProject = { project ->
                    calls += "project $project"
                    state = state.copy(clarification = state.clarification.copy(projectId = project, newProject = null))
                },
                selectNewProject = {
                    calls += "new project"
                    state = state.copy(clarification = state.clarification.copy(projectId = null, newProject = ""))
                },
                setNewProjectName = { name -> state = state.copy(clarification = state.clarification.copy(newProject = name)) },
                choose = { id, kind -> calls += "choose $id $kind" },
                updatePrompt = { change -> state = state.copy(prompt = state.prompt?.let(change)) },
                confirmPrompt = { calls += "confirm $it" },
                retry = { calls += "retry" },
                cancelPrompt = { calls += "cancel" },
                dismissMessage = { calls += "dismiss" },
                complete = { calls += "complete ${it.title}" },
                undo = { calls += "undo ${it.completion.title}" },
                dismissSnackbar = { calls += "dismissSnackbar" },
            )
        composeRule.setContent {
            CockpitTheme { CompositionLocalProvider(LocalTaskOpener provides opener) { InboxContent(state, callbacks) } }
        }
    }

    /** The shell's task opener; `null` outside the shell. */
    private var opener: TaskOpener? = null

    private fun action(kind: InboxActionKind) = composeRule.onNodeWithTag(InboxTags.action(kind)).performScrollTo()

    @Test
    fun `the list shows the items, their count and starts processing`() {
        show(loaded)

        composeRule.onNodeWithText("2 items to process").assertExists()
        composeRule.onNodeWithText("Call the plumber").assertExists()
        composeRule.onNodeWithText("Buy tiles").assertExists()
        composeRule.onNodeWithTag(InboxTags.OFFLINE).assertDoesNotExist()
        composeRule.onNodeWithTag(InboxTags.PROCESS).assertIsEnabled().performClick()

        assertEquals(listOf("start"), calls)
    }

    @Test
    fun `an empty inbox says so and cannot be processed`() {
        show(loaded.copy(tasks = emptyList()))

        composeRule.onNodeWithText("Inbox is empty. Everything you capture lands here.").assertExists()
        composeRule.onNodeWithTag(InboxTags.PROCESS).assertIsNotEnabled()
    }

    @Test
    fun `processing shows one item, how many are left, and every action`() {
        show(loaded.copy(processing = true))

        composeRule.onNodeWithTag(InboxTags.CURRENT, useUnmergedTree = true).onChildAt(0).assertTextContains("Call the plumber")
        composeRule.onNodeWithText("Buy tiles").assertDoesNotExist()
        composeRule.onNodeWithTag(InboxTags.LEFT).assertTextContains("2 items left")
        InboxActionKind.entries.forEach { kind ->
            action(kind).assertIsEnabled().performClick()
        }

        assertEquals(InboxActionKind.entries.map { "choose ${first.id} $it" }, calls)
    }

    @Test
    fun `attributes are set inline`() {
        show(loaded.copy(processing = true, clarification = Clarification(energy = Energy.LOW)))

        composeRule
            .onNodeWithText("Low")
            .assertIsSelected()
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText("High").performScrollTo().performClick()
        composeRule.onNodeWithText("15 min").performScrollTo().performClick()
        composeRule.onNodeWithText("home").performScrollTo().performClick()

        assertEquals(listOf("energy null", "energy HIGH", "estimate 15", "context ${id(80)}"), calls)
    }

    @Test
    fun `offline shows the banner and disables processing and every action`() {
        show(loaded.copy(offline = true))
        composeRule.onNodeWithTag(InboxTags.OFFLINE).assertExists()
        composeRule.onNodeWithTag(InboxTags.PROCESS).assertIsNotEnabled()

        state = state.copy(processing = true)
        InboxActionKind.entries.forEach { action(it).assertIsNotEnabled() }
        composeRule.onNodeWithText("Low").assertIsNotEnabled()
        composeRule.onNodeWithText("home").assertIsNotEnabled()
    }

    @Test
    fun `the offline banner offers a retry, disabled while one runs`() {
        show(loaded.copy(offline = true))

        composeRule.onNodeWithTag(InboxTags.RETRY).assertIsEnabled().performClick()
        assertEquals(listOf("retry"), calls)

        state = state.copy(retrying = true)
        composeRule.onNodeWithTag(InboxTags.RETRY).assertIsNotEnabled()
    }

    @Test
    fun `offline also disables a prompt's confirmation`() {
        show(loaded.copy(processing = true, offline = true, prompt = InboxPrompt(InboxActionKind.SCHEDULE, today.plusDays(1))))

        composeRule.onNodeWithTag(InboxTags.PROMPT_CONFIRM).assertIsNotEnabled()
    }

    @Test
    fun `the waiting prompt takes a name and confirms`() {
        show(loaded.copy(processing = true, prompt = InboxPrompt(InboxActionKind.WAITING, today.plusDays(1))))

        composeRule.onNodeWithTag(InboxTags.PROMPT_TEXT).performTextReplacement("Alex")
        composeRule.onNodeWithTag(InboxTags.PROMPT_CONFIRM).performScrollTo().performClick()

        assertEquals("Alex", state.prompt?.text)
        assertEquals(listOf("confirm ${first.id}"), calls)
    }

    @Test
    fun `the tickler prompt refuses today and offers quick dates`() {
        show(loaded.copy(processing = true, prompt = InboxPrompt(InboxActionKind.TICKLER, today)))

        composeRule.onNodeWithTag(InboxTags.PROMPT_CONFIRM).performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("In a week").performScrollTo().performClick()

        assertEquals(today.plusWeeks(1), state.prompt?.date)
        composeRule.onNodeWithTag(InboxTags.PROMPT_CONFIRM).assertIsEnabled()
    }

    @Test
    fun `the tickler prompt names the Tickler and explains it, the schedule prompt has no such hint`() {
        val hint = "Hidden until then; on that day it comes back to the Inbox."
        show(loaded.copy(processing = true, prompt = InboxPrompt(InboxActionKind.TICKLER, today.plusDays(3))))
        composeRule.onNodeWithText("Tickler: hidden until").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(hint).performScrollTo().assertIsDisplayed()

        state = state.copy(prompt = InboxPrompt(InboxActionKind.SCHEDULE, today.plusDays(3)))
        composeRule.onNodeWithText("Schedule for").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(hint).assertDoesNotExist()
    }

    @Test
    fun `a failed action is explained and can be dismissed`() {
        show(loaded.copy(message = InboxMessage.CONFLICT))

        composeRule.onNodeWithTag(InboxTags.MESSAGE).assertExists()
        composeRule.onNodeWithText("Dismiss").performClick()

        assertEquals(listOf("dismiss"), calls)
    }

    @Test
    fun `before the first load it says it is loading, not that the inbox is empty`() {
        show(loaded.copy(tasks = emptyList(), refreshedAt = null))

        composeRule.onNodeWithText("Loading the Inbox…").assertExists()
        composeRule.onNodeWithText("Inbox is empty. Everything you capture lands here.").assertDoesNotExist()
        composeRule.onNodeWithTag(InboxTags.PROCESS).assertIsNotEnabled()
    }

    @Test
    fun `offline before any load says the inbox could not be loaded`() {
        show(loaded.copy(tasks = emptyList(), refreshedAt = null, offline = true))

        composeRule.onNodeWithText("Offline: the Inbox could not be loaded yet.").assertExists()
        composeRule.onNodeWithText("Loading the Inbox…").assertDoesNotExist()
    }

    @Test
    fun `offline and failed messages are explained`() {
        show(loaded.copy(message = InboxMessage.OFFLINE))
        composeRule.onNodeWithText("The server could not be reached. The item is back in the Inbox.").assertExists()

        state = state.copy(message = InboxMessage.FAILED)
        composeRule.onNodeWithText("The server refused this action. The item is back in the Inbox.").assertExists()
    }

    @Test
    fun `creativity and a chosen estimate toggle inline`() {
        show(loaded.copy(processing = true, clarification = Clarification(timeEstimateMin = 15)))

        composeRule.onNodeWithText("Creative").performScrollTo().performClick()
        composeRule
            .onNodeWithText("15 min")
            .assertIsSelected()
            .performScrollTo()
            .performClick()

        assertEquals(listOf("creativity CREATIVE", "estimate null"), calls)
    }

    private val kitchen = GtdProject(id(51), "Kitchen", ProjectStatus.ACTIVE, stalled = false, version = 1)
    private val garden = GtdProject(id(50), "Garden", ProjectStatus.ACTIVE, stalled = false, version = 1)

    private fun projectChip(tag: String) = composeRule.onNodeWithTag(tag).performScrollTo()

    private val projectUsers = listOf(InboxActionKind.NEXT, InboxActionKind.WAITING, InboxActionKind.SCHEDULE, InboxActionKind.SOMEDAY)

    @Test
    fun `the project row offers none, the active projects and a new one, none selected by default`() {
        show(loaded.copy(processing = true, projects = listOf(garden, kitchen)))

        composeRule.onNodeWithText("Project").performScrollTo().assertIsDisplayed()
        projectChip(InboxTags.PROJECT_NONE).assertTextContains("None").assertIsSelected()
        projectChip(InboxTags.project(garden.id)).assertTextContains("Garden").assertIsNotSelected()
        projectChip(InboxTags.project(kitchen.id)).assertTextContains("Kitchen").assertIsNotSelected()
        projectChip(InboxTags.PROJECT_NEW).assertTextContains("+ New project…").assertIsNotSelected()
        composeRule.onNodeWithTag(InboxTags.PROJECT_NAME).assertDoesNotExist()
    }

    @Test
    fun `choosing a project and next takes two taps`() {
        show(loaded.copy(processing = true, projects = listOf(garden, kitchen)))

        projectChip(InboxTags.project(kitchen.id)).performClick()
        action(InboxActionKind.NEXT).performClick()

        assertEquals(listOf("project ${kitchen.id}", "choose ${first.id} NEXT"), calls)
        projectChip(InboxTags.project(kitchen.id)).assertIsSelected()
        projectChip(InboxTags.PROJECT_NONE).assertIsNotSelected()
    }

    @Test
    fun `a captured project is shown selected and none clears it`() {
        show(loaded.copy(processing = true, projects = listOf(garden, kitchen), clarification = Clarification(projectId = kitchen.id)))

        projectChip(InboxTags.project(kitchen.id)).assertIsSelected()
        projectChip(InboxTags.project(garden.id)).assertIsNotSelected()
        projectChip(InboxTags.PROJECT_NONE).assertIsNotSelected().performClick()

        assertEquals(listOf("project null"), calls)
        projectChip(InboxTags.PROJECT_NONE).assertIsSelected()
        projectChip(InboxTags.project(kitchen.id)).assertIsNotSelected()
    }

    @Test
    fun `a new project shows a name field and disables the actions that use it until named`() {
        show(loaded.copy(processing = true, projects = listOf(kitchen)))

        projectChip(InboxTags.PROJECT_NEW).performClick()
        projectChip(InboxTags.PROJECT_NEW).assertIsSelected()
        projectChip(InboxTags.PROJECT_NONE).assertIsNotSelected()
        projectUsers.forEach { action(it).assertIsNotEnabled() }
        listOf(InboxActionKind.DONE, InboxActionKind.TICKLER, InboxActionKind.TRASH).forEach { action(it).assertIsEnabled() }

        composeRule.onNodeWithTag(InboxTags.PROJECT_NAME).performScrollTo().performTextReplacement("   ")
        projectUsers.forEach { action(it).assertIsNotEnabled() }

        composeRule.onNodeWithTag(InboxTags.PROJECT_NAME).performScrollTo().performTextReplacement("Bathroom")
        assertEquals("Bathroom", state.clarification.newProject)
        projectUsers.forEach { action(it).assertIsEnabled() }
        action(InboxActionKind.NEXT).performClick()

        assertEquals(listOf("new project", "choose ${first.id} NEXT"), calls)
    }

    @Test
    fun `a prompt of an action that uses the project waits for the new project's name`() {
        show(
            loaded.copy(
                processing = true,
                clarification = Clarification(newProject = ""),
                prompt = InboxPrompt(InboxActionKind.WAITING, today.plusDays(1)),
            ),
        )
        composeRule.onNodeWithTag(InboxTags.PROMPT_CONFIRM).performScrollTo().assertIsNotEnabled()

        state = state.copy(clarification = Clarification(newProject = "Bathroom"))
        composeRule.onNodeWithTag(InboxTags.PROMPT_CONFIRM).performScrollTo().assertIsEnabled()

        state = state.copy(clarification = Clarification(newProject = ""), prompt = InboxPrompt(InboxActionKind.TICKLER, today.plusDays(1)))
        composeRule.onNodeWithTag(InboxTags.PROMPT_CONFIRM).performScrollTo().assertIsEnabled()
    }

    @Test
    fun `there is no to project action any more`() {
        show(loaded.copy(processing = true, projects = listOf(kitchen)))

        composeRule.onNodeWithText("To project").assertDoesNotExist()
        composeRule.onNodeWithText("Move to project").assertDoesNotExist()
    }

    @Test
    fun `offline disables the project row`() {
        show(loaded.copy(processing = true, offline = true, projects = listOf(kitchen), clarification = Clarification(newProject = "")))

        projectChip(InboxTags.PROJECT_NONE).assertIsNotEnabled()
        projectChip(InboxTags.project(kitchen.id)).assertIsNotEnabled()
        projectChip(InboxTags.PROJECT_NEW).assertIsNotEnabled()
        composeRule.onNodeWithTag(InboxTags.PROJECT_NAME).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `the schedule prompt picks a quick date and can be cancelled`() {
        show(loaded.copy(processing = true, prompt = InboxPrompt(InboxActionKind.SCHEDULE, today.plusDays(1))))

        composeRule.onNodeWithText("Tomorrow").assertIsSelected()
        composeRule.onNodeWithText("In a month").performScrollTo().performClick()
        assertEquals(today.plusMonths(1), state.prompt?.date)
        composeRule.onNodeWithText("Cancel").performScrollTo().performClick()

        assertEquals(listOf("cancel"), calls)
    }

    @Test
    fun `an existing project can be picked after typing a new one`() {
        show(loaded.copy(processing = true, projects = listOf(kitchen), clarification = Clarification(newProject = "Bathroom")))
        composeRule.onNodeWithTag(InboxTags.PROJECT_NAME).performScrollTo().assertTextContains("Bathroom")

        projectChip(InboxTags.project(kitchen.id)).performClick()

        assertEquals(kitchen.id, state.clarification.projectId)
        assertNull(state.clarification.newProject)
        composeRule.onNodeWithTag(InboxTags.PROJECT_NAME).assertDoesNotExist()
    }

    @Test
    fun `the other-day picker keeps the prompt's date when confirmed, in a zone east of UTC`() {
        val zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland"))
        try {
            val date = LocalDate.of(2026, 11, 3)
            show(loaded.copy(processing = true, prompt = InboxPrompt(InboxActionKind.SCHEDULE, date)))

            composeRule.onNodeWithText("Other day…").performScrollTo().performClick()
            composeRule.onNodeWithText("OK").assertExists().performClick()

            composeRule.onNodeWithText("OK").assertDoesNotExist()
            assertEquals(date, state.prompt?.date)
            assertEquals(emptyList<String>(), calls)
        } finally {
            TimeZone.setDefault(zone)
        }
    }

    @Test
    fun `the other-day picker can be dismissed without changing the date`() {
        val date = LocalDate.of(2026, 11, 3)
        show(loaded.copy(processing = true, prompt = InboxPrompt(InboxActionKind.TICKLER, date)))

        composeRule.onNodeWithText("Other day…").performScrollTo().performClick()
        composeRule.onAllNodesWithText("Cancel")[1].performClick()

        composeRule.onNodeWithText("OK").assertDoesNotExist()
        assertEquals(date, state.prompt?.date)
        // The prompt itself stays open: its own Cancel was not used.
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `processing can be stopped from the top bar`() {
        show(loaded.copy(processing = true))

        composeRule.onNodeWithContentDescription("Stop processing").performClick()

        assertEquals(listOf("stop"), calls)
    }

    @Test
    fun `when everything is processed it says so`() {
        show(loaded.copy(tasks = emptyList(), processing = true, processed = 2))

        composeRule.onNodeWithText("Inbox processed. Nothing left to decide.").assertExists()
        composeRule.onNodeWithText("Back to the list").performClick()

        assertEquals(listOf("stop"), calls)
    }

    // --- List rows: complete and open (and-inbox-rows) ---

    @Test
    fun `every row has an unchecked complete checkbox labelled with its title that completes it`() {
        show(loaded)

        composeRule.onNodeWithTag(TaskListTags.complete(first.id)).assertIsOff().assertIsEnabled()
        composeRule.onNodeWithContentDescription("Complete Buy tiles").assertIsOff().performClick()
        composeRule.onNodeWithTag(TaskListTags.complete(first.id)).performClick()

        assertEquals(listOf("complete Buy tiles", "complete Call the plumber"), calls)
    }

    @Test
    fun `offline every row checkbox is disabled and completes nothing`() {
        show(loaded.copy(offline = true))

        listOf(first, second).forEach { task ->
            composeRule.onNodeWithTag(TaskListTags.complete(task.id)).assertIsNotEnabled().performClick()
        }

        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `tapping a row opens its task detail, the checkbox does not`() {
        val opened = mutableListOf<Pair<UUID, GtdTask?>>()
        opener = TaskOpener { id, snapshot, _ -> opened += id to snapshot }
        show(loaded)

        composeRule.onNodeWithTag(TaskListTags.row(first.id)).assertIsDisplayed().performClick()
        composeRule.onNodeWithTag(TaskListTags.complete(second.id)).performClick()

        assertEquals(listOf(first.id to first), opened)
        assertEquals(listOf("complete Buy tiles"), calls)
    }

    @Test
    fun `offline a row still opens its task detail`() {
        val opened = mutableListOf<UUID>()
        opener = TaskOpener { id, _, _ -> opened += id }
        show(loaded.copy(offline = true))

        composeRule.onNodeWithTag(TaskListTags.row(second.id)).performClick()

        assertEquals(listOf(second.id), opened)
    }

    @Test
    fun `outside the shell a row has no tap target`() {
        show(loaded)

        val row = composeRule.onNodeWithTag(TaskListTags.row(first.id)).fetchSemanticsNode()
        assertFalse(SemanticsActions.OnClick in row.config)
    }

    @Test
    fun `in the shell a row announces that it opens the task`() {
        opener = TaskOpener { _, _, _ -> }
        show(loaded)

        val row = composeRule.onNodeWithTag(TaskListTags.row(first.id)).fetchSemanticsNode()
        assertTrue(SemanticsActions.OnClick in row.config)
        assertEquals("Open task", row.config[SemanticsActions.OnClick].label)
    }

    @Test
    fun `processing mode shows the current item without the list rows and their checkboxes`() {
        opener = TaskOpener { _, _, _ -> }
        show(loaded.copy(processing = true))

        composeRule.onNodeWithTag(TaskListTags.complete(first.id)).assertDoesNotExist()
        composeRule.onNodeWithTag(TaskListTags.row(first.id)).assertDoesNotExist()
        composeRule.onNodeWithTag(InboxTags.LIST).assertDoesNotExist()
        composeRule.onNodeWithTag(InboxTags.CURRENT).assertExists()
    }

    @Test
    fun `the undo snackbar after completing from the list reopens the task`() {
        show(loaded)
        state = state.copy(tasks = listOf(second), snackbar = CompletionSnackbar.Undo(Completion(first.id, first.title, 2)))

        composeRule.onNodeWithText("Completed Call the plumber").assertIsDisplayed()
        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("undo Call the plumber"), calls)
    }

    @Test
    fun `an undo offer that times out is dismissed, not undone`() {
        show(loaded.copy(snackbar = CompletionSnackbar.Undo(Completion(first.id, first.title, 2))))
        composeRule.onNodeWithText("Completed Call the plumber").assertIsDisplayed()

        composeRule.mainClock.advanceTimeBy(UNDO_TIMEOUT_MS)
        composeRule.waitForIdle()

        assertEquals(listOf("dismissSnackbar"), calls)
        composeRule.onNodeWithText("Completed Call the plumber").assertDoesNotExist()
    }

    @Test
    fun `a refused completion is explained in the snackbar`() {
        show(loaded.copy(snackbar = CompletionSnackbar.Failed(CompletionMessage.CONFLICT)))

        composeRule.onNodeWithText("This task was changed elsewhere. The list now shows its current state.").assertIsDisplayed()
        composeRule.onNodeWithText("Undo").assertDoesNotExist()
    }

    @Test
    fun `the completion snackbar also shows while processing`() {
        show(loaded.copy(processing = true, snackbar = CompletionSnackbar.Failed(CompletionMessage.OFFLINE)))

        composeRule.onNodeWithText("Not saved: the server is unreachable. Try again when you are online.").assertIsDisplayed()
    }

    private companion object {
        /** Longer than a long snackbar (the undo offer) is shown. */
        const val UNDO_TIMEOUT_MS = 15_000L
    }
}
