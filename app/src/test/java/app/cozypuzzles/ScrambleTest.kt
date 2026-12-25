package app.cozypuzzles

import app.cozypuzzles.content.WordLists
import app.cozypuzzles.data.*
import app.cozypuzzles.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ScrambleTest {
    private fun round(words: List<String>, level: Difficulty = Difficulty.EASY, seed: Int = 1) =
        ScrambleGenerator.generate("Test", "cats", words, level, Random(seed))

    @Test fun everyListMakesFullRoundsOfTheRightLength() {
        for (list in WordLists.all + WordLists.mixed()) for (level in Difficulty.entries) repeat(20) { seed ->
            val g = round(list.words, level, seed)
            assertEquals(ScrambleGenerator.wordCount(level), g.words.size)
            for (w in g.words) {
                assertNotEquals(w.letters, w.tiles)
                assertEquals(w.letters.toList().sorted(), w.tiles.toList().sorted())
                val range = ScrambleGenerator.lengths(level)
                assertTrue("${list.id} $level ${w.word}", w.letters.length in range.first - 1..range.last + 1)
            }
        }
    }

    @Test fun spellingTheWordSolvesItAndMovesOn() {
        var g = round(listOf("Otter", "Crab", "Seal"))
        val first = g.word
        for (c in first.letters) g = g.put(first.tiles.indices.first { it !in g.slots && first.tiles[it] == c })
        assertEquals(setOf(0), g.solved)
        assertEquals(1, g.current)
        assertTrue(g.slots.all { it == null })
    }

    @Test fun wrongAnswersStayUntilChanged() {
        var g = round(listOf("Crab", "Seal", "Newt"))
        for (tile in g.word.tiles.indices) g = g.put(tile) // the scrambled order is never the answer
        assertTrue(g.isFull && g.solved.isEmpty())
        assertEquals(g, g.put(0))
        assertNull(g.takeBack(2).slots[2])
        assertTrue(g.clear().slots.all { it == null })
    }

    @Test fun hintsAloneFinishFromAnyState() {
        repeat(50) { seed ->
            var g = round(WordLists.mixed().words, Difficulty.HARD, seed)
            val random = Random(seed)
            var steps = 0
            while (!g.isComplete) {
                g = when (random.nextInt(4)) {
                    0 -> g.put(random.nextInt(g.word.tiles.length))
                    1 -> g.shuffle(random)
                    else -> g.hint()
                }
                assertTrue(++steps < 5000)
            }
        }
    }

    @Test fun shufflingKeepsLettersAlreadyPlaced() {
        val g = round(listOf("Butterfly", "Dragonfly", "Honeybee"), Difficulty.HARD).put(3).put(5)
        val s = g.shuffle(Random(9))
        assertEquals(g.slots.indices.map(g::letterIn), s.slots.indices.map(s::letterIn))
    }

    @Test fun skippingVisitsEveryUnsolvedWord() {
        var g = round(listOf("Crab", "Seal", "Newt", "Toad"))
        val seen = List(4) { g.current.also { g = g.skip() } }
        assertEquals(listOf(0, 1, 2, 3), seen)
        assertEquals(0, g.current)
    }

    @Test fun progressSurvivesSaving() {
        val g = round(listOf("Guinea pig", "Brontë", "Seal")).hint().put(2).copy(seconds = 8)
        val text = ProgressCodec.write(Progress(2, latest = GameKind.SCRAMBLE, scramble = g))
        assertEquals(g, ProgressCodec.read(text).scramble)
        val tiles = g.words[0].tiles
        for (bad in listOf(text.replace(tiles, "Z" + tiles.drop(1)), text.replace("\"current\":0", "\"current\":7"))) {
            assertNotEquals(text, bad)
            assertTrue(runCatching { ProgressCodec.read(bad) }.isFailure)
        }
    }
}
