package app.cozypuzzles

import app.cozypuzzles.data.*
import app.cozypuzzles.engine.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

class SceneTest {
    private val book = SceneCodec.readBook(File("src/main/assets/scenes.json").readText())
    private fun game(scene: Scene, level: Difficulty, seed: Int) = SceneGenerator.generate(book, scene, level, Random(seed))
    private fun everyGame(check: (Scene, SceneGame) -> Unit) {
        for (scene in book.scenes) for (level in Difficulty.entries) for (seed in 0 until 300) check(scene, game(scene, level, seed))
    }

    @Test fun everySceneHasTheRightList() = everyGame { scene, g ->
        assertEquals(mapOf(Difficulty.EASY to 6, Difficulty.MEDIUM to 10, Difficulty.HARD to 15)[g.level], g.targets.size)
        val names = g.targets.map { book.objects.getValue(g.items[it].id).name }
        assertTrue(names.none { it.isEmpty() } && names.toSet().size == names.size)
        // Nothing on the list has a twin that wouldn't count.
        for (t in g.targets) assertEquals(1, g.items.count { it.id == g.items[t].id })
        assertTrue(g.items.filterIndexed { i, _ -> i !in g.targets }.all { it.id in scene.scenery })
        assertTrue("looks furnished", g.items.size > g.targets.size + 5)
    }

    @Test fun thingsStandOnSurfacesInPlainSight() = everyGame { scene, g ->
        for (item in g.items) {
            assertTrue(item.toString(), scene.surfaces.any {
                it.y == item.bottom && item.left >= it.left - 0.1f && item.right <= it.right + 0.1f && item.height <= it.headroom
            })
        }
        for (t in g.targets) {
            val item = g.items[t]
            val inFront = g.items.drop(t + 1).filter { it.left < item.right && it.right > item.left && it.top < item.bottom && it.bottom > item.top }
            val visible = (0 until 100).count { k -> (item.left + item.width * (k + 0.5f) / 100).let { x -> inFront.none { x in it.left..it.right } } }
            assertTrue("${item.id} is $visible% visible", visible >= 55)
        }
    }

    @Test fun tappingEachThingFindsIt() = everyGame { _, start ->
        var g = start
        for (t in start.targets) {
            val item = start.items[t]
            if (t in g.found) continue
            assertEquals(t, g.targetAt(item.centerX, item.centerY))
            g = g.find(t)
            assertNotEquals(t, g.targetAt(item.centerX, item.centerY))
        }
        assertTrue(g.isComplete)
    }

    @Test fun hintsPointAtSomethingMissing() {
        var g = game(book.scenes[0], Difficulty.EASY, 1).useHint()
        assertEquals(g.targets[0], g.hint)
        assertEquals(g, g.useHint())
        g = g.find(g.targets[1])
        assertEquals(g.targets[0], g.hint)
        g = g.find(g.targets[0])
        assertNull(g.hint)
        assertEquals(g.targets[2], g.useHint().hint)
        assertNull(g.targetAt(-200f, -200f))
    }

    @Test fun scenesAreDifferentEveryTime() {
        val seen = (0 until 50).map { game(book.scenes[1], Difficulty.MEDIUM, it).items }.toSet()
        assertEquals(50, seen.size)
    }

    @Test fun gamesSurviveSaving() {
        val g = game(book.scenes[2], Difficulty.HARD, 5).let { it.find(it.targets[3]).useHint() }.copy(seconds = 12)
        val p = Progress(1, latest = GameKind.SCENE, scene = g)
        assertEquals(p, ProgressCodec.read(ProgressCodec.write(p)))
        val bad = SceneCodec.writeGame(g).put("targets", org.json.JSONArray(listOf(9999)))
        assertThrows(IllegalArgumentException::class.java) { SceneCodec.readGame(JSONObject(bad.toString())) }
    }
}
