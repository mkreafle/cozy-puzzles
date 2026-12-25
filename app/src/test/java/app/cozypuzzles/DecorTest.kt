package app.cozypuzzles

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.cozypuzzles.content.*
import app.cozypuzzles.data.*
import app.cozypuzzles.ui.shades
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

class DecorTest {
    private val book = SceneCodec.readBook(File("src/main/assets/scenes.json").readText())
    private val moon = object : MoonCalendar {
        override fun hanukkah(year: Int) = LocalDate.of(2026, 12, 5).takeIf { year == 2026 }
    }
    private fun on(date: String, chosen: Set<Holiday> = Holiday.USUAL) = Holiday.on(LocalDate.parse(date), chosen, moon)

    @Test fun everyDressingCanBeDrawn() {
        val special = SpecialDate(1, 1, "Happy birthday", "")
        val base = ThemeChoice.entries.mapNotNull { it.dressing } + Season.entries.map { it.dressing } + Holiday.entries.map { it.dressing }
        for (d in base + base.map(special::dress) + base.map(special.copy(title = "Anniversary")::dress)) {
            assertTrue(d.view, d.view in book.windows)
            assertTrue("${d.garland}", d.garland == null || d.garland in book.windows)
            for (id in d.sill) assertTrue(id, id in book.objects)
        }
    }

    @Test fun textIsEasyToReadInEveryTheme() {
        fun contrast(a: Color, b: Color): Float {
            val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
            return (light + 0.05f) / (dark + 0.05f)
        }
        for (palette in Palette.entries) for (dark in listOf(false, true)) with(shades(palette, dark)) {
            for ((text, behind) in listOf(ink to background, ink to surface, softInk to background, softInk to surface, onPrimary to primary, primary to surface)) {
                assertTrue("$palette dark=$dark ${contrast(text, behind)}", contrast(text, behind) >= 4.5f)
            }
        }
    }

    @Test fun seasons() {
        fun season(month: Int, southern: Boolean = false) = Season.on(LocalDate.of(2027, month, 15), southern)
        assertEquals(
            listOf("WINTER", "WINTER", "SPRING", "SPRING", "SPRING", "SUMMER", "SUMMER", "SUMMER", "AUTUMN", "AUTUMN", "AUTUMN", "WINTER"),
            (1..12).map { season(it).name },
        )
        assertEquals(Season.SUMMER, season(1, southern = true))
        assertEquals(Season.WINTER, season(7, southern = true))
    }

    @Test fun holidays() {
        for ((year, day) in mapOf(2024 to "03-31", 2025 to "04-20", 2026 to "04-05", 2027 to "03-28", 2028 to "04-16", 2038 to "04-25")) {
            assertEquals(LocalDate.parse("$year-$day"), easter(year))
        }
        assertEquals(Holiday.CHRISTMAS, on("2026-12-25"))
        assertEquals(Holiday.NEW_YEAR, on("2026-12-31"))
        assertEquals(Holiday.NEW_YEAR, on("2027-01-01"))
        assertNull(on("2027-01-02"))
        assertEquals(Holiday.THANKSGIVING, on("2026-11-26"))
        assertTrue(Holiday.THANKSGIVING.isToday(LocalDate.parse("2026-11-26"), moon))
        assertFalse(Holiday.THANKSGIVING.isToday(LocalDate.parse("2026-11-25"), moon))
        assertNull("only the chosen ones", on("2026-12-25", setOf(Holiday.EASTER)))
        val all = Holiday.entries.toSet()
        assertEquals(Holiday.HANUKKAH, on("2026-12-04", all))
        assertEquals(Holiday.HANUKKAH, on("2026-12-12", all))
        assertEquals(Holiday.CHRISTMAS, on("2026-12-13", all))
        assertEquals(Holiday.LUNAR_NEW_YEAR, on("2027-02-06", all))
        assertTrue(Holiday.LUNAR_NEW_YEAR.isToday(LocalDate.parse("2027-02-06"), moon))
        assertFalse(Holiday.LUNAR_NEW_YEAR.isToday(LocalDate.parse("2027-02-07"), moon))
        assertNull(on("2060-02-06", setOf(Holiday.LUNAR_NEW_YEAR)))
    }

    private val filled = """
        # Cozy Puzzles personal file
        To: Robin
        From: Sam

        [Welcome message]
        Hello there.

        Enjoy!

        [Special dates]
        14 June | Our anniversary | Dinner | drinks
        March 3rd | Happy birthday!
        29 February 2016 | Leap day

        [Holidays]
        st patricks, Christmas,
        Valentine’s Day
        [Word list: Favorite Places]
        Lighthouse, Bookshop
        Café
    """.trimIndent()

    @Test fun readsAPersonalFile() {
        assertTrue(PersonalReader.matches("\uFEFF\n$filled"))
        assertFalse(PersonalReader.matches("""{"app":"cozypuzzles-pack"}"""))
        val p = PersonalReader.read("\uFEFF" + filled.replace("\n", "\r\n"))
        assertEquals("For Robin, from Sam", p.title)
        assertEquals("Hello there.\n\nEnjoy!", p.welcome)
        assertEquals(SpecialDate(6, 14, "Our anniversary", "Dinner | drinks"), p.dates[0])
        assertEquals(SpecialDate(3, 3, "Happy birthday!", ""), p.dates[1])
        assertEquals(setOf(Holiday.ST_PATRICKS, Holiday.CHRISTMAS, Holiday.VALENTINES), p.holidays)
        assertEquals(listOf("Lighthouse", "Bookshop", "Café"), p.pack!!.wordLists.single().words)
        assertTrue(p.dates[2].isOn(LocalDate.of(2027, 2, 28)))
        assertFalse(p.dates[2].isOn(LocalDate.of(2028, 2, 28)))
        assertTrue(p.dates[2].isOn(LocalDate.of(2028, 2, 29)))
        assertTrue("cake" in p.dates[1].dress(Season.SPRING.dressing).sill)
    }

    @Test fun personalMistakesNameTheLine() {
        fun problem(old: String, new: String) =
            assertThrows(PackProblem::class.java) { PersonalReader.read(filled.replace(old, new)) }.message!!
        assertEquals("Line 11: June doesn't have a day 31.", problem("14 June", "31 June"))
        assertTrue("Line 11" in problem("14 June", "Someday"))
        assertTrue("add a title" in problem("| Our anniversary | Dinner | drinks", ""))
        assertTrue("isn't one of the holidays" in problem("st patricks", "Pancake Day"))
        assertTrue("isn't a section" in problem("[Holidays]", "[Vacations]"))
        assertTrue("at least 3 words" in problem("Café", ""))
        assertTrue("Line 2" in problem("To: Robin", "Dear Robin"))
    }

    @Test fun theBlankFormWorksOnceFilledIn() {
        val form = File("../docs/personal-file.txt").readText()
        assertTrue(PersonalReader.matches(form))
        assertTrue("filled in" in assertThrows(PackProblem::class.java) { PersonalReader.read(form) }.message!!)
        // Taking the # off every example has to give a working file.
        val examples = listOf("I made", "14 June", "3 March", "[Holidays]", "New Year,", "[Word list", "Lighthouse,")
        val p = PersonalReader.read(form.lines().joinToString("\n") { line -> if (examples.any { line.startsWith("# $it") }) line.drop(2) else line })
        assertEquals("I made this for you.", p.welcome)
        assertEquals(2, p.dates.size)
        assertEquals(Holiday.entries.toSet(), p.holidays)
        assertEquals(1, p.lists.size)
    }
}
