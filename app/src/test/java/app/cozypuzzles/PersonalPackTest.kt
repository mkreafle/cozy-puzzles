package app.cozypuzzles

import app.cozypuzzles.data.PackCodec
import app.cozypuzzles.engine.*
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Checks any private packs in personal_files, which is not in the repository. Skipped when there are none. */
class PersonalPackTest {
    @Test fun privatePacksLoadAndPlay() {
        val files = File("../personal_files").listFiles { f -> f.extension == "json" }.orEmpty()
        assumeTrue(files.isNotEmpty())
        for (file in files) for (list in PackCodec.read(file.readText()).wordLists) for (d in Difficulty.entries) repeat(20) {
            assertEquals(list.title, d.wordCount, WordSearchGenerator.generate(list.words, d, Random(it)).words.size)
            ScrambleGenerator.generate(list.title, list.id, list.words, d, Random(it))
        }
    }
}
