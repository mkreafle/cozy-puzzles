package app.cozypuzzles

import app.cozypuzzles.data.*
import app.cozypuzzles.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

class PictureTest {
    private val builtIn = PackCodec.read(File("src/main/assets/pictures.json").readText()).pictures // reading checks fairness
    private val tiny = Regex("```json\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
        .findAll(File("../docs/puzzle-packs.md").readText()).map { it.groupValues[1] }.first { "Little Heart" in it }
    private fun pack(picture: String) = """{"app":"cozypuzzles-pack","format":1,"id":"p","title":"P","pictures":[$picture]}"""
    private val heart = PackCodec.read(pack(tiny)).pictures.single()

    @Test fun builtInPicturesAreFair() {
        assertEquals(mapOf(Difficulty.EASY to 12, Difficulty.MEDIUM to 12, Difficulty.HARD to 10), builtIn.groupingBy { it.level }.eachCount())
        for (p in builtIn) assertEquals(p.title, p.solution.replace('.', 'x'), PictureSolver.solve(p))
    }

    @Test fun cluesCountTheRuns() {
        assertEquals(listOf(listOf(1, 1), listOf(5), listOf(5), listOf(3), listOf(1)), heart.clues.take(5))
        assertEquals(listOf(listOf(2), listOf(4), listOf(4), listOf(4), listOf(2)), heart.clues.drop(5))
    }

    /** Compares the solver with trying every possible line. */
    @Test fun lineSolverMatchesBruteForce() {
        val random = Random(7)
        repeat(3000) {
            val n = random.nextInt(1, 11)
            val truth = List(n) { if (random.nextInt(5) < 3) '#' else 'x' }
            val known = truth.map { if (random.nextInt(4) == 0) it else ' ' }
            fun runs(line: List<Char>) = line.joinToString("").split('x').map { it.length }.filter { it > 0 }
            val ways = (0 until (1 shl n)).map { bits -> List(n) { if (bits shr it and 1 == 1) '#' else 'x' } }
                .filter { way -> runs(way) == runs(truth) && way.indices.all { known[it] == ' ' || known[it] == way[it] } }
            val expected = List(n) { i -> ways.map { it[i] }.toSet().singleOrNull() ?: ' ' }
            assertEquals(expected, PictureSolver.lineUp(runs(truth), known))
        }
    }

    @Test fun marking() {
        val g = PictureGame(heart)
        val row = g.mark(listOf(5, 6, 7), '#')
        assertEquals("###", row.cells.substring(5, 8))
        assertEquals("starting on a filled square clears", "  #", row.mark(listOf(5, 6), '#').cells.substring(5, 8))
        assertEquals("a cross stroke leaves filled squares alone", "###xx", row.mark(listOf(9, 8, 7), 'x').cells.substring(5, 10))
        assertTrue(row.mark(listOf(8, 9), '#').isLineDone(1))
        assertFalse(row.isLineDone(1))
        assertTrue(g.mark(listOf(0), '#').isWrong(0))
        assertTrue(g.mark(listOf(1), 'x').isWrong(1))
        assertFalse(g.isWrong(1))
    }

    @Test fun hintsFixMistakesThenFinishEveryPicture() {
        assertEquals(0, PictureGame(heart).mark(listOf(0), '#').hintCell())
        for (p in builtIn + heart) {
            var g = PictureGame(p)
            while (!g.isComplete) g = g.reveal(g.hintCell()!!)
            assertEquals("hints go straight to filled squares", g.total, g.cells.count { it != ' ' })
            assertEquals(g, g.mark(listOf(0), '#'))
        }
    }

    @Test fun progressAndPacksSurviveSaving() {
        val game = PictureGame(builtIn.last()).mark(listOf(0, 1), '#').mark(listOf(3), 'x').copy(seconds = 9)
        val p = Progress(2, latest = GameKind.PICTURE, pictures = listOf(game), finishedPictures = setOf("builtin:easy-1"))
        assertEquals(p, ProgressCodec.read(ProgressCodec.write(p)))
        val library = Library().add(PackCodec.read(pack(tiny)))
        assertEquals("1 hidden picture", library.packs[0].summary)
        assertEquals(emptyList<String>(), library.packs[0].puzzleTitles)
        assertEquals(library, PackCodec.readLibrary(PackCodec.writeLibrary(library)))
    }

    @Test fun badPicturesExplainThemselves() {
        fun problem(text: String) = assertThrows(PackProblem::class.java) { PackCodec.read(pack(text)) }.message!!
        assertTrue("squares long" in problem(tiny.replace(".#.#.", ".#.#")))
        assertTrue("only use #" in problem(tiny.replace(".#.#.", ".#o#.")))
        val twoWays = """{"id":"c","title":"C","level":"easy","rows":["#....",".#...",".....",".....","....."]}"""
        assertTrue("guessing" in problem(twoWays))
    }
}
