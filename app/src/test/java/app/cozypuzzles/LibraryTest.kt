package app.cozypuzzles

import app.cozypuzzles.content.Category
import app.cozypuzzles.content.WordList
import app.cozypuzzles.data.*
import app.cozypuzzles.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

class LibraryTest {
    private val example = File("../docs/spring-birds.json").readText()
    private fun own(id: String, title: String) = WordList("mine:$id", title, Category.MINE, listOf("Hannah", "Brontë", "Ice cream"))
    private fun problem(text: String): String = assertThrows(PackProblem::class.java) { PackCodec.read(text) }.message!!

    @Test fun examplePackLoadsAndPlaysAtEveryDifficulty() {
        val pack = PackCodec.read(example)
        assertEquals("2 word lists", pack.summary)
        for (list in pack.wordLists) for (d in Difficulty.entries) repeat(20) {
            assertEquals(d.wordCount, WordSearchGenerator.generate(list.words, d, Random(it)).words.size)
        }
    }

    @Test fun packsAddUpdateAndRemove() {
        val pack = PackCodec.read(example)
        var library = Library(own = listOf(own("a", "Family"))).add(pack)
        assertEquals(3, library.lists.size)
        assertEquals(pack.wordLists.map { it.id }.toSet(), library.unplayed)
        library = library.played("spring-birds:nesting")
        library = library.add(pack.copy(title = "Newer")) // an update doesn't mark played lists as new
        assertEquals(listOf("Newer"), library.packs.map { it.title })
        assertEquals(setOf("spring-birds:birdwatching"), library.unplayed)
        library = library.remove(pack.id)
        assertEquals(Library(own = listOf(own("a", "Family"))), library)
    }

    @Test fun libraryAndOwnListsSurviveSaving() {
        val library = Library(own = listOf(own("a", "Family"), own("b", "Trips"))).add(PackCodec.read(example))
        assertEquals(library, PackCodec.readLibrary(PackCodec.writeLibrary(library)))
        assertEquals(Library(), PackCodec.readLibrary(PackCodec.writeLibrary(Library())))
        // Moving lists to a second device keeps them editable and merges by id.
        val other = Library(own = listOf(own("b", "Old name"), own("c", "Only here")))
        val merged = other.add(PackCodec.read(PackCodec.write(library.ownAsPack())))
        assertEquals(listOf("Trips", "Only here", "Family"), merged.own.map { it.title })
        assertTrue(merged.packs.isEmpty())
    }

    @Test fun badPacksExplainThemselves() {
        assertTrue("damaged" in problem("not json"))
        assertTrue("damaged" in problem(example.dropLast(20)))
        assertTrue("isn't" in problem(ProgressCodec.write(Progress())))
        assertTrue("newer version" in problem(example.replace("\"format\": 1", "\"format\": 2")))
        assertTrue("only use letters" in problem(example.replace("\"Moss\"", "\"M0ss\"")))
        assertTrue("too long" in problem(example.replace("\"Moss\"", "\"Supercalifragilistic\"")))
        assertTrue("share an id" in problem(example.replace("birdwatching", "nesting")))
        assertTrue("invalid id" in problem(example.replace("\"spring-birds\"", "\"a:b\"")))
    }

    @Test fun typedWordsAreTidied() {
        val c = WordRules.check("Cat, dog\n  Ice   cream \n\ncat\nBrontë\nHi\nR2D2")
        assertEquals(listOf("Cat", "dog", "Ice cream", "Brontë"), c.words)
        assertEquals(2, c.problems.size)
        assertEquals("BRONTE", lettersOf("Brontë"))
    }

    @Test fun shortListsAndMirrorWordsStillMakePuzzles() {
        for (d in Difficulty.entries) repeat(50) { seed ->
            val p = WordSearchGenerator.generate(listOf("Hannah", "Mom", "Otto", "Ice cream"), d, Random(seed))
            assertTrue(p.words.size >= 3)
            val w = p.words.first { it.word == "Hannah" }
            assertNotNull(WordSearchGame("x", "x", d, p).select(w.end, w.start))
        }
        assertThrows(IllegalArgumentException::class.java) {
            WordSearchGenerator.generate(listOf("Hummingbird", "Woodpecker", "Cat"), Difficulty.EASY, Random(1))
        }
    }
}
