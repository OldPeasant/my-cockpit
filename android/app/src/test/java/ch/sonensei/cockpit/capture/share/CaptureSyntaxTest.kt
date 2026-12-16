package ch.sonensei.cockpit.capture.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The device's port of the capture syntax. The cases mirror the server's `CaptureParserTests` with the same inputs and
 * expectations, so a rule changed on one side and not the other shows up here.
 */
class CaptureSyntaxTest {
    private val today = LocalDate.of(2026, 3, 1)
    private val renovation = SyntaxProject("00000000-0000-7000-8000-000000000001", "Home Renovation")
    private val garden = SyntaxProject("00000000-0000-7000-8000-000000000002", "Garden")
    private val home = SyntaxContext("00000000-0000-7000-8000-000000000011", "@home")
    private val phone = SyntaxContext("00000000-0000-7000-8000-000000000012", "@Phone")
    private val errands = SyntaxContext("00000000-0000-7000-8000-000000000013", "errands")
    private val vocabulary = CaptureVocabulary(listOf(renovation, garden), listOf(home, phone, errands))

    private fun parse(text: String): CapturePreview = CaptureSyntax.parse(text, today, vocabulary)

    @Test
    fun `plain text is the title and has no tokens`() {
        val preview = parse("Call the plumber")

        assertEquals(CapturePreview("Call the plumber"), preview)
        assertFalse(preview.hasTokens)
    }

    @Test
    fun `a project is found by title, case-insensitive, with dashes or underscores for spaces`() {
        parse("Buy paint #garden").let {
            assertEquals(garden, it.project)
            assertEquals("Buy paint", it.title)
            assertTrue(it.hasTokens)
        }
        assertEquals(renovation, parse("Buy tiles #home-renovation").project)
        assertEquals(renovation, parse("Buy tiles #HOME_renovation").project)
    }

    @Test
    fun `an unknown project is kept as text`() {
        assertEquals(CapturePreview("Read #book soon"), parse("Read #book soon"))
    }

    @Test
    fun `the first known project wins, later ones stay as text`() {
        parse("#unknown #garden #home-renovation weeds").let {
            assertEquals(garden, it.project)
            assertEquals("#unknown #home-renovation weeds", it.title)
        }
    }

    @Test
    fun `the first project in the vocabulary's order wins when two have the same name`() {
        val older = SyntaxProject("00000000-0000-7000-8000-000000000003", "garden")
        val preview = CaptureSyntax.parse("Weeds #Garden", today, CaptureVocabulary(listOf(older, garden)))

        assertEquals(older, preview.project)
    }

    @Test
    fun `contexts are found with or without their at sign and accumulate`() {
        parse("@HOME call mom @phone @errands @home").let {
            assertEquals(listOf(home, phone, errands), it.contexts)
            assertEquals("call mom", it.title)
            assertTrue(it.hasTokens)
        }
    }

    @Test
    fun `an unknown context is kept as text`() {
        parse("Ask @office about it").let {
            assertEquals(emptyList<SyntaxContext>(), it.contexts)
            assertEquals("Ask @office about it", it.title)
        }
    }

    @Test
    fun `due today, tomorrow and an ISO date`() {
        assertEquals(today, parse("Pay bill !today").dueDate)
        assertEquals(today.plusDays(1), parse("Pay bill !Tomorrow").dueDate)
        parse("Pay bill !2026-11-03").let {
            assertEquals(LocalDate.of(2026, 11, 3), it.dueDate)
            assertEquals("Pay bill", it.title)
            assertTrue(it.hasTokens)
        }
    }

    @Test
    fun `tomorrow follows the given date across a month and a leap day`() {
        assertEquals(
            LocalDate.of(2028, 2, 29),
            CaptureSyntax.parse("Pay !tomorrow", LocalDate.of(2028, 2, 28), vocabulary).dueDate,
        )
        assertEquals(
            LocalDate.of(2027, 1, 1),
            CaptureSyntax.parse("Pay !tomorrow", LocalDate.of(2026, 12, 31), vocabulary).dueDate,
        )
    }

    @Test
    fun `invalid dates and unknown keywords stay as text`() {
        assertEquals(CapturePreview("Pay !2026-13-45 bill !soon !"), parse("Pay !2026-13-45 bill !soon !"))
        // Right shape, impossible day; and a date that is not zero-padded.
        assertEquals(CapturePreview("Pay !2026-02-30 !2026-4-1"), parse("Pay !2026-02-30 !2026-4-1"))
    }

    @Test
    fun `the first due date wins`() {
        parse("Pay !tomorrow !today").let {
            assertEquals(today.plusDays(1), it.dueDate)
            assertEquals("Pay !today", it.title)
        }
    }

    @Test
    fun `waiting puts the task on the waiting list, a name says for whom`() {
        parse("Quote for the roof ^waiting").let {
            assertTrue(it.waiting)
            assertNull(it.waitingFor)
            assertEquals("Quote for the roof", it.title)
            assertTrue(it.hasTokens)
        }
        parse("Quote for the roof ^WAITING").let {
            assertTrue(it.waiting)
            assertNull(it.waitingFor)
        }
        parse("Quote for the roof ^Anna ^Ben").let {
            assertTrue(it.waiting)
            assertEquals("Anna", it.waitingFor)
            assertEquals("Quote for the roof ^Ben", it.title)
        }
    }

    @Test
    fun `tokens need whitespace before them, so urls and emails are untouched`() {
        val text = "See https://example.org/page#garden and mail me@home.example a#garden!today"

        assertEquals(CapturePreview(text), parse(text))
    }

    @Test
    fun `a sigil alone or followed only by punctuation is text`() {
        assertEquals(CapturePreview("What # @ ^ !"), parse("What # @ ^ !"))
        assertEquals(CapturePreview("Hm ^. #, @;"), parse("Hm ^. #, @;"))
    }

    @Test
    fun `trailing punctuation is not part of a token and stays in the title`() {
        parse("Call mom @phone, tomorrow is due !tomorrow.").let {
            assertEquals(listOf(phone), it.contexts)
            assertEquals(today.plusDays(1), it.dueDate)
            assertEquals("Call mom, tomorrow is due.", it.title)
        }
        parse("Buy tiles (for #garden) today").let {
            assertEquals(garden, it.project)
            assertEquals("Buy tiles (for) today", it.title)
        }
    }

    @Test
    fun `all tokens together`() {
        assertEquals(
            CapturePreview(
                title = "Plant tulips",
                project = garden,
                contexts = listOf(home),
                dueDate = LocalDate.of(2026, 4, 1),
                waiting = true,
                waitingFor = "Anna",
            ),
            parse("#garden Plant tulips @home !2026-04-01 ^Anna"),
        )
    }

    @Test
    fun `the first non-blank line is the title line and runs of spaces collapse`() {
        parse("\n  Read   article @home\n\nhttps://example.org/a\nsecond line  \n").let {
            assertEquals("Read article", it.title)
            assertEquals(listOf(home), it.contexts)
        }
        assertEquals("Title with spaces", parse("\n  Title   with\tspaces @home \n\nbody").title)
    }

    @Test
    fun `a text of only tokens has an empty title`() {
        parse("#garden @home !today").let {
            assertEquals("", it.title)
            assertTrue(it.hasTokens)
        }
        parse("   \n ").let {
            assertEquals("", it.title)
            assertFalse(it.hasTokens)
        }
        assertEquals(CapturePreview(""), parse(""))
    }

    @Test
    fun `tokens on later lines are not parsed`() {
        val body = "see footnote ^1 and ask @home\n#garden !today !2026-04-01 ^waiting"

        assertEquals(CapturePreview("Read article"), parse("Read article\n$body"))
    }

    @Test
    fun `a title line of only tokens takes the next line as the title, unparsed`() {
        parse("#garden !today\n\nPlant tulips @home\n  bulbs").let {
            assertEquals(garden, it.project)
            assertEquals(today, it.dueDate)
            assertEquals(emptyList<SyntaxContext>(), it.contexts)
            assertEquals("Plant tulips @home", it.title)
        }
    }

    @Test
    fun `a title line of unknown tokens only stays the title`() {
        assertEquals(CapturePreview("#book @office"), parse("#book @office\nnext line"))
    }

    @Test
    fun `without a vocabulary only dates and waiting are recognized`() {
        val preview = CaptureSyntax.parse("Plant #garden @home !today ^Anna", today, CaptureVocabulary.EMPTY)

        assertNull(preview.project)
        assertEquals(emptyList<SyntaxContext>(), preview.contexts)
        assertEquals(today, preview.dueDate)
        assertEquals("Anna", preview.waitingFor)
        assertEquals("Plant #garden @home", preview.title)
    }

    @Test
    fun `a context name with surrounding spaces is still found`() {
        val padded = SyntaxContext("00000000-0000-7000-8000-000000000014", "  @Office ")

        assertEquals(listOf(padded), CaptureSyntax.parse("Print @office", today, CaptureVocabulary(contexts = listOf(padded))).contexts)
    }

    @Test
    fun `only ASCII whitespace separates tokens, as on the server (CR-1)`() {
        // No-break and narrow no-break spaces are part of the word on the server's java.util.regex; the device must agree
        // even where its own regex engine would treat them as \s.
        val noBreak = "Call @phone and #garden"
        assertEquals(CapturePreview(noBreak), parse(noBreak))
        parse("Call\t@phone\u000B#garden\u000C!today").let {
            assertEquals(listOf(phone), it.contexts)
            assertEquals(garden, it.project)
            assertEquals(today, it.dueDate)
        }
    }

    @Test
    fun `a no-break space does not end a token, so the longer name is unknown`() {
        parse("Call @phone now").let {
            assertEquals(emptyList<SyntaxContext>(), it.contexts)
            assertEquals("Call @phone now", it.title)
        }
    }

    @Test
    fun `a project title with runs of spaces or tabs is matched like single spaces`() {
        val spaced = SyntaxProject("00000000-0000-7000-8000-000000000004", "Tax  Return\t2026")

        assertEquals(spaced, CaptureSyntax.parse("File #tax-return_2026", today, CaptureVocabulary(listOf(spaced))).project)
    }

    @Test
    fun `next puts the task on the next list, case-insensitive`() {
        parse(">next Call the plumber").let {
            assertTrue(it.next)
            assertFalse(it.waiting)
            assertEquals("Call the plumber", it.title)
            assertNull(it.waitingFor)
            assertTrue(it.hasTokens)
        }
        parse("Call the plumber >NEXT").let {
            assertTrue(it.next)
            assertEquals("Call the plumber", it.title)
        }
        assertEquals("Call the plumber.", parse("Call the plumber >Next.").title)
    }

    @Test
    fun `a greater-than sign followed by anything else stays text`() {
        listOf("a > b", "a->b", "a -> b", "go >> on", "plan >nextweek", "x>next", "a >next-thing").forEach {
            assertEquals(it, CapturePreview(it), parse(it))
        }
    }

    @Test
    fun `with waiting and next the first list token wins`() {
        parse("Quote ^Anna >next").let {
            assertTrue(it.waiting)
            assertFalse(it.next)
            assertEquals("Anna", it.waitingFor)
            assertEquals("Quote >next", it.title)
        }
        parse("Quote >next ^Anna >next").let {
            assertTrue(it.next)
            assertFalse(it.waiting)
            assertNull(it.waitingFor)
            assertEquals("Quote ^Anna >next", it.title)
        }
    }

    @Test
    fun `next splits on ASCII whitespace only, a bare greater-than sign is text, and next combines with other tokens`() {
        // The device's regex engine counts U+00A0 as whitespace, the server's does not: the port must not see a token.
        val noBreak = "Call the plumber >next"
        assertEquals(CapturePreview(noBreak), parse(noBreak))
        parse("Call the plumber\t>next").let {
            assertTrue(it.next)
            assertEquals("Call the plumber", it.title)
        }
        assertEquals(CapturePreview("Hm > >. >!"), parse("Hm > >. >!"))
        assertEquals(
            CapturePreview(title = "Plant tulips!", project = garden, contexts = listOf(home), dueDate = today, next = true),
            parse("#garden Plant tulips >next! @home !today"),
        )
        parse(">next").let {
            assertEquals("", it.title)
            assertTrue(it.hasTokens)
        }
    }

    @Test
    fun `next on later lines is not parsed, a title line of only tokens takes the next line`() {
        parse("Read article\n>next").let {
            assertFalse(it.next)
            assertEquals("Read article", it.title)
        }
        parse(">next #garden\nPlant tulips >next").let {
            assertTrue(it.next)
            assertEquals(garden, it.project)
            assertEquals("Plant tulips >next", it.title)
        }
    }

    @Test
    fun `a standalone double bang is high prio and is removed from the title`() {
        assertEquals(CapturePreview(title = "Call the plumber", highPrio = true), parse("Call the plumber !!"))
        assertEquals(CapturePreview(title = "Call the plumber", highPrio = true), parse("!! Call the plumber"))
        assertEquals(CapturePreview(title = "Call the plumber", highPrio = true), parse("Call !! the plumber"))
        parse("!!").let {
            assertEquals("", it.title)
            assertTrue(it.highPrio)
            assertTrue(it.hasTokens)
        }
    }

    @Test
    fun `a double bang inside a word or with more characters is text`() {
        listOf("Wow!! that works", "Call!!", "Stop !!! now", "Do it !!now", "a!!b").forEach { text ->
            parse(text).let {
                assertFalse(text, it.highPrio)
                assertFalse(text, it.hasTokens)
                assertEquals(text, text, it.title)
            }
        }
    }

    @Test
    fun `high prio combines with the other tokens and does not take the due date slot`() {
        assertEquals(
            CapturePreview(title = "Plant tulips", project = garden, contexts = listOf(home), dueDate = today, highPrio = true),
            parse("#garden !! Plant tulips !today @home !!"),
        )
        assertEquals(today.plusDays(1), parse("!! Pay bill !tomorrow").dueDate)
    }

    @Test
    fun `high prio on later lines is not parsed, a title line of only the token takes the next line`() {
        parse("Read article\n!!").let {
            assertFalse(it.highPrio)
            assertEquals("Read article", it.title)
        }
        parse("!!\nCall the plumber !!").let {
            assertTrue(it.highPrio)
            assertEquals("Call the plumber !!", it.title)
        }
    }

    // Parity with the server's CaptureParserHighPrioTests: same inputs, same expectations.

    @Test
    fun `a double bang after a tab is high prio like after a space`() {
        assertEquals(CapturePreview(title = "Call the bank", highPrio = true), parse("Call the bank\t!!"))
    }

    @Test
    fun `a double bang followed by punctuation is not the standalone token and stays as text`() {
        listOf("Call the bank !!.", "Call the bank !!, then pay", "Call the bank !!?", "Call the bank !!)").forEach { text ->
            assertEquals(text, CapturePreview(text), parse(text))
        }
    }

    @Test
    fun `a double bang glued to a date or keyword is neither a due date nor high prio`() {
        assertEquals(CapturePreview("Pay !!today"), parse("Pay !!today"))
        assertEquals(CapturePreview("Pay !!2026-03-05"), parse("Pay !!2026-03-05"))
        assertEquals(CapturePreview("Call the bank !!!!"), parse("Call the bank !!!!"))
    }

    @Test
    fun `a double bang after a non-breaking space is text, as on the server`() {
        assertEquals(CapturePreview("Call !!"), parse("Call !!"))
    }

    @Test
    fun `a double bang and a due date work together in either order, the first date still wins`() {
        assertEquals(CapturePreview("Pay the rent", dueDate = today, highPrio = true), parse("Pay the rent !! !today"))
        assertEquals(CapturePreview("Pay the rent", dueDate = today.plusDays(1), highPrio = true), parse("Pay the rent !tomorrow !!"))
        assertEquals(
            CapturePreview("Pay the rent", dueDate = LocalDate.of(2026, 3, 5), highPrio = true),
            parse("!2026-03-05 !! Pay the rent"),
        )
        assertEquals(CapturePreview("Pay !tomorrow", dueDate = today, highPrio = true), parse("Pay !! !today !tomorrow"))
    }

    @Test
    fun `a double bang combines with the list tokens`() {
        assertEquals(
            CapturePreview("Buy seeds", project = garden, contexts = listOf(phone), next = true, highPrio = true),
            parse("Buy seeds #garden @phone !! >next"),
        )
        assertEquals(
            CapturePreview("Offer from the landlord", waiting = true, waitingFor = "Anna", highPrio = true),
            parse("Offer from the landlord ^Anna !!"),
        )
    }

    @Test
    fun `a title line of only a double bang and a date takes the next non-blank line`() {
        assertEquals(CapturePreview("Call the bank", dueDate = today, highPrio = true), parse("  !!  !today \n\nCall the bank"))
        assertEquals(CapturePreview("Call the bank", highPrio = true), parse("!!\nCall the bank\nabout the card"))
    }

    @Test
    fun `a double bang on a later line is not parsed`() {
        assertEquals(CapturePreview("Call the bank"), parse("Call the bank\nreally !! urgent"))
    }
}
