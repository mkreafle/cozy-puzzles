package app.cozypuzzles

import app.cozypuzzles.data.*
import app.cozypuzzles.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class SudokuTest {
    private val game = SudokuGenerator.generate(SudokuLevel.MEDIUM, Random(5))
    private val empty = game.givens.indexOf('0')
    private val answer = game.solution[empty] - '0'
    private val wrong = answer % 9 + 1

    /** Counts answers by brute force, independently of the solver that made the puzzle. */
    private fun answers(board: IntArray, limit: Int = 2): Int {
        var best = -1
        var bestFree = emptyList<Int>()
        for (cell in 0 until 81) if (board[cell] == 0) {
            val r = cell / 9; val c = cell % 9
            val free = (1..9).filter { d ->
                (0 until 9).none { board[r * 9 + it] == d || board[it * 9 + c] == d || board[(r / 3 * 3 + it / 3) * 9 + c / 3 * 3 + it % 3] == d }
            }
            if (best == -1 || free.size < bestFree.size) { best = cell; bestFree = free }
        }
        if (best == -1) return 1
        var total = 0
        for (d in bestFree) {
            board[best] = d
            total += answers(board, limit - total)
            if (total >= limit) break
        }
        board[best] = 0
        return total
    }

    @Test fun everyPuzzleHasExactlyOneAnswerAndTheRightDifficulty() {
        for (level in SudokuLevel.entries) {
            val started = System.nanoTime()
            val games = List(60) { SudokuGenerator.generate(level, Random(it)) }
            println("$level: ${(System.nanoTime() - started) / 60_000_000} ms each, givens ${games.map { g -> g.givens.count { it != '0' } }.groupingBy { it }.eachCount()}")
            for (g in games) {
                assertEquals(1, answers(IntArray(81) { g.givens[it] - '0' }))
                assertTrue(g.givens.indices.all { g.givens[it] == '0' || g.givens[it] == g.solution[it] })
                assertEquals(level != SudokuLevel.HARD, SudokuSolver(g.givens).canSolve(1))
            }
        }
    }

    @Test fun writingErasingAndNotes() {
        var g = game.toggleNote(empty, 1).toggleNote(empty, 9)
        assertTrue(g.hasNote(empty, 1) && g.hasNote(empty, 9))
        g = g.write(empty, wrong)
        assertTrue(g.isWrong(empty) && !g.hasNote(empty, 1))
        assertEquals('0', g.write(empty, wrong).board[empty]) // same number again clears it
        assertEquals('0', g.erase(empty).board[empty])
        val given = game.givens.indexOfFirst { it != '0' }
        assertEquals(game, game.write(given, 1).erase(given))
    }

    @Test fun writingANumberClearsThatNoteNearby() {
        val peer = PEERS[empty].first { game.givens[it] == '0' }
        val g = game.toggleNote(peer, answer).toggleNote(peer, wrong).write(empty, answer)
        assertFalse(g.hasNote(peer, answer))
        assertTrue(g.hasNote(peer, wrong))
    }

    @Test fun hintsFixMistakesFirstAndCanFinish() {
        var g = game.write(empty, wrong)
        assertEquals(empty, g.hintCell(null))
        var steps = 0
        while (!g.isComplete) { g = g.solve(g.hintCell(null)!!); assertTrue(++steps < 82) }
        assertNull(g.hintCell(null))
    }

    @Test fun progressSurvivesSavingAndOldSavesStillLoad() {
        val p = Progress(3, null, game.toggleNote(empty, 4).copy(seconds = 12), GameKind.SUDOKU)
        val text = ProgressCodec.write(p)
        assertEquals(p, ProgressCodec.read(text))
        assertEquals(Progress(4), ProgressCodec.read("""{"app":"cozypuzzles","format":1,"finished":4}"""))
        for (bad in listOf(
            text.replace(game.solution, game.solution.reversed().replace('1', '2')),
            text.replace("\"givens\":\"", "\"givens\":\"1"),
            text.replace("\"notes\":[", "\"notes\":[5000,"),
        )) {
            assertNotEquals(text, bad)
            assertTrue(runCatching { ProgressCodec.read(bad) }.isFailure)
        }
    }
}
