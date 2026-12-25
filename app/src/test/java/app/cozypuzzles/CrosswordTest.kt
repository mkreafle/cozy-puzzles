package app.cozypuzzles

import app.cozypuzzles.data.*
import app.cozypuzzles.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CrosswordTest {
    private val builtIn = PackCodec.read(File("src/main/assets/crosswords.json").readText()).crosswords
    private val tiny = Regex("```json\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
        .find(File("../docs/puzzle-packs.md").readText())!!.groupValues[1] // the example in the guide has to work
    private fun pack(crossword: String) = """{"app":"cozypuzzles-pack","format":1,"id":"p","title":"P","crosswords":[$crossword]}"""
    private val game = CrosswordGame(PackCodec.read(pack(tiny)).crosswords.single())
    private fun answer(p: Crossword, e: Entry) = e.cells.map { p.solution[it] }.joinToString("")

    @Test fun builtInCrosswordsAreComplete() {
        assertEquals(mapOf(Difficulty.EASY to 20, Difficulty.MEDIUM to 10, Difficulty.HARD to 3), builtIn.groupingBy { it.level }.eachCount())
        for (p in builtIn) {
            assertTrue(p.title, p.entries.all { it.clue.isNotBlank() && it.cells.size >= 3 })
            assertEquals(p.title, p.entries.size, p.entries.map { answer(p, it) }.toSet().size)
        }
    }

    @Test fun cluesLineUpWithAnswers() {
        val p = builtIn.first { it.title == "The Classics Shelf" }
        val clues = p.entries.associate { answer(p, it) to it.clue }
        assertEquals("Novel about the March sisters (2 words)", clues["LITTLEWOMEN"])
        assertEquals("\"Jaws\" island", clues["AMITY"])
        assertEquals("Uses a keyboard", clues["TYPES"])
        assertEquals(listOf("1 Across", "4 Across", "5 Across", "1 Down", "2 Down", "3 Down"), game.puzzle.entries.map { it.name })
    }

    @Test fun typingThroughEveryClueFinishesEveryPuzzle() {
        for (p in builtIn) {
            var g = CrosswordGame(p)
            var cursor = Cursor.first(g)
            var steps = 0
            while (!g.isComplete) {
                assertEquals("only empty squares are visited", ' ', g.letters[cursor.cell])
                g = g.write(cursor.cell, p.solution[cursor.cell])
                cursor = cursor.advanced(g)
                // Squares already filled by crossing answers are passed over by hand, as a player would.
                while (!g.isComplete && g.letters[cursor.cell] != ' ') cursor = cursor.advanced(g)
                assertTrue(p.title, ++steps <= p.solution.length)
            }
        }
    }

    @Test fun tappingMovesAndTurns() {
        val c = Cursor(0, true)
        assertEquals(Cursor(4, true), c.tapped(4, game.puzzle))
        assertEquals(Cursor(0, false), c.tapped(0, game.puzzle))
        val p = builtIn[0] // its first square is black
        assertEquals(Cursor(1, true), Cursor(1, true).tapped(0, p))
        val g = CrosswordGame(p)
        val all = generateSequence(Cursor.first(g)) { it.step(g, 1) }.take(p.entries.size).map { it.entry(p) }.toSet()
        assertEquals(p.entries.toSet(), all)
        assertEquals(p.entries.last(), Cursor.first(g).step(g, -1).entry(p))
    }

    @Test fun mistakesAndHints() {
        val g = game.write(0, 'X')
        assertTrue(g.isWrong(0))
        val entry = g.puzzle.entries[0]
        assertEquals(1, g.hintCell(entry, 1))
        assertEquals(0, g.reveal(1).hintCell(entry, 1))
        assertEquals(' ', g.write(0, ' ').letters[0])
        var h = game
        repeat(9) { h = h.reveal(h.hintCell(entry, 0)!!) }
        assertTrue(h.isComplete)
        assertEquals(h, h.write(0, 'Q'))
    }

    @Test fun progressAndPacksSurviveSaving() {
        val big = CrosswordGame(builtIn.last()).write(0, 'S').copy(seconds = 40)
        val p = Progress(5, latest = GameKind.CROSSWORD, crosswords = listOf(big, game), finishedCrosswords = setOf("builtin:easy-1"))
        assertEquals(p, ProgressCodec.read(ProgressCodec.write(p)))
        val library = Library().add(PackCodec.read(pack(tiny)))
        assertEquals(setOf("p:tiny"), library.unplayed)
        assertEquals("1 crossword", library.packs[0].summary)
        assertEquals(library, PackCodec.readLibrary(PackCodec.writeLibrary(library)))
    }

    @Test fun badCrosswordsExplainThemselves() {
        fun problem(text: String) = assertThrows(PackProblem::class.java) { PackCodec.read(pack(text)) }.message!!
        assertTrue("3 across and 3 down" in problem(tiny.replace("\"Taxi\", ", "")))
        assertTrue("squares long" in problem(tiny.replace("\"CAB\"", "\"CABS\"")))
        assertTrue("letters and #" in problem(tiny.replace("\"CAB\"", "\"C4B\"")))
        assertTrue("level" in problem(tiny.replace("\"easy\"", "\"tricky\"")))
    }
}
