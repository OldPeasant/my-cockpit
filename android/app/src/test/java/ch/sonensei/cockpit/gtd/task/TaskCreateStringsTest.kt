package ch.sonensei.cockpit.gtd.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every create form string exists in English and German, is not blank and is translated. */
class TaskCreateStringsTest {
    private val res = File("src/main/res")

    private fun strings(file: File): Map<String, String> {
        val nodes =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(file)
                .getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it) as Element }.associate { it.getAttribute("name") to it.textContent }
    }

    private val english = strings(File(res, "values/strings_task_create.xml"))
    private val german = strings(File(res, "values-de/strings_task_create.xml"))

    @Test
    fun `every string exists in German, is not blank and is translated`() {
        assertEquals(
            setOf(
                "task_create_title",
                "task_create_add_next",
                "task_create_add_waiting",
                "task_create_add_scheduled",
                "task_create_add_someday",
                "task_create_fab_next",
                "task_create_fab_waiting",
                "task_create_fab_scheduled",
                "task_create_fab_someday",
                "task_create_message_offline",
            ),
            english.keys,
        )
        assertEquals(english.keys, german.keys)
        german.forEach { (key, text) ->
            assertTrue("$key is blank in German", text.isNotBlank())
            assertNotEquals("$key is not translated", english.getValue(key), text)
        }
    }
}
