package app.cozypuzzles

import app.cozypuzzles.content.WordLists
import app.cozypuzzles.data.Progress
import app.cozypuzzles.data.ProgressCodec
import app.cozypuzzles.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class WordSearchTest {
    private val lists = WordLists.all + WordLists.mixed()
    private fun game(seed: Int = 1, difficulty: Difficulty = Difficulty.MEDIUM) = WordSearchGame(
        "Cats", "cats", difficulty,
        WordSearchGenerator.generate(WordLists.find("cats")!!.words, difficulty, Random(seed)),
    )

    @Test fun everyListMakesValidPuzzlesAtEveryDifficulty() {
        for (list in lists) for (d in Difficulty.entries) repeat(25) { seed ->
            val p = WordSearchGenerator.generate(list.words, d, Random(seed))
            val where = "${list.id} ${d.label} $seed"
            assertEquals(where, d.wordCount, p.words.size)
            assertTrue(where, p.grid.length == d.size * d.size && p.grid.all { it in 'A'..'Z' })
            for (w in p.words) {
                assertTrue(where, w.direction in d.directions)
                val read = w.letters.indices.map {
                    p.letter(w.start.row + w.direction.dRow * it, w.start.col + w.direction.dCol * it)
                }.joinToString("")
                assertEquals(where, w.letters, read)
                assertEquals("$where ${w.word}", 1, WordSearchGenerator.occurrences(w.letters, p.grid.toCharArray(), p.size))
            }
        }
    }

    @Test fun wordListsAreTidy() {
        assertEquals(20, WordLists.all.size)
        assertEquals(20, WordLists.all.map { it.id }.toSet().size)
        for (l in WordLists.all) assertEquals(l.id, l.words.size, l.words.map(::lettersOf).toSet().size)
    }

    @Test fun hardPuzzlesUseEveryDirection() {
        val used = (0 until 20).flatMap { game(it, Difficulty.HARD).puzzle.words }.map { it.direction }.toSet()
        assertEquals(Direction.entries.toSet(), used)
    }

    @Test fun wordsCanBeSelectedFromEitherEnd() {
        val g = game()
        val w = g.puzzle.words[3]
        assertEquals(setOf(3), g.select(w.start, w.end)!!.found)
        assertEquals(setOf(3), g.select(w.end, w.start)!!.found)
        assertNull(g.select(w.start, w.start))
        assertNull(g.select(w.start, w.end)!!.select(w.start, w.end))
    }

    @Test fun hintsPointThenSolveAndCanFinishTheGame() {
        var g = game().useHint()
        assertEquals(0, g.hint)
        assertTrue(g.found.isEmpty())
        g = g.useHint()
        assertEquals(setOf(0), g.found)
        assertNull(g.hint)
        repeat(100) { g = g.useHint() }
        assertTrue(g.isComplete)
    }

    @Test fun findingTheHintedWordClearsTheHint() {
        val g = game().useHint()
        val other = g.puzzle.words[1]
        assertEquals(0, g.select(other.start, other.end)!!.hint)
        val w = g.puzzle.words[0]
        assertNull(g.select(w.start, w.end)!!.hint)
    }

    @Test fun dragsSnapToStraightLinesOnTheBoard() {
        val s = Cell(4, 4)
        assertEquals(Cell(4, 7), snapToLine(s, Cell(5, 7), 8))
        assertEquals(Cell(7, 7), snapToLine(s, Cell(7, 6), 8))
        assertEquals(Cell(0, 4), snapToLine(s, Cell(0, 3), 8))
        assertEquals(Cell(1, 1), snapToLine(s, Cell(1, 2), 8))
        assertEquals(s, snapToLine(s, s, 8))
        assertEquals(Cell(0, 7), snapToLine(Cell(1, 6), Cell(0, 7), 8))
        for (a in 0 until 64) for (b in 0 until 64) {
            val e = snapToLine(Cell(a / 8, a % 8), Cell(b / 8, b % 8), 8)
            assertTrue(e.row in 0..7 && e.col in 0..7)
        }
    }

    @Test fun progressSurvivesSaving() {
        val p = Progress(7, game().useHint().useHint().useHint().copy(seconds = 95))
        assertEquals(p, ProgressCodec.read(ProgressCodec.write(p)))
        assertEquals(Progress(), ProgressCodec.read(ProgressCodec.write(Progress())))
    }

    @Test fun damagedSavesAreRejected() {
        val good = ProgressCodec.write(Progress(1, game()))
        val bad = listOf(
            "", "{}", "hello", good.dropLast(5),
            good.replace("\"size\":12", "\"size\":11"),
            good.replace("\"found\":[]", "\"found\":[99]"),
            good.replace(Regex("\"row\":\\d+"), "\"row\":50"),
        )
        for (text in bad) {
            assertNotEquals(good, text)
            assertTrue(text.take(60), runCatching { ProgressCodec.read(text) }.isFailure)
        }
    }
}
