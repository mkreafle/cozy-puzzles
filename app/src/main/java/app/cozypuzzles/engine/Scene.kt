package app.cozypuzzles.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * One stroke of a drawing: b is a tinted shape, w a white one, l a line and k solid ink. The path is SVG.
 * A stroke can have a tint of its own; otherwise it uses the one the whole drawing gets.
 */
data class ArtStroke(val kind: Char, val path: String, val tint: Int? = null)

/** Something that can stand in a scene. Scenery has no name and is never on the list. */
data class SceneObject(
    val id: String, val name: String, val width: Float, val height: Float, val size: Float, val tint: Int, val art: List<ArtStroke>,
)

/** A shelf, table or patch of floor. Things stand on y and mustn't be taller than the headroom. */
data class Surface(val left: Float, val right: Float, val y: Float, val headroom: Float)

/** A room to hide things in, drawn 1000 wide and 1000 high. */
data class Scene(
    val id: String, val title: String, val scenery: List<String>, val hide: List<String>, val art: List<ArtStroke>, val surfaces: List<Surface>,
) {
    companion object {
        const val SIZE = 1000f
    }
}

/** The view from the window on the home screen, or something hung in front of it. */
data class WindowArt(val sky: Int?, val art: List<ArtStroke>)

/** Everything drawn as line art. */
data class SceneBook(val objects: Map<String, SceneObject>, val scenes: List<Scene>, val windows: Map<String, WindowArt>)

/** An object in its place. Left and bottom are where it stands. */
data class Placed(val id: String, val left: Float, val bottom: Float, val width: Float, val height: Float, val flipped: Boolean) {
    val right: Float get() = left + width
    val top: Float get() = bottom - height
    val centerX: Float get() = left + width / 2
    val centerY: Float get() = bottom - height / 2
}

data class SceneGame(
    val sceneId: String,
    val level: Difficulty,
    /** Everything in the scene, from back to front. */
    val items: List<Placed>,
    /** Positions in items of the things to find, in list order. */
    val targets: List<Int>,
    val found: Set<Int> = emptySet(),
    val hint: Int? = null,
    val seconds: Int = 0,
) {
    val isComplete: Boolean get() = found.size == targets.size

    /** The thing to find at this spot, if any. Small ones get a little extra room for fingertips. */
    fun targetAt(x: Float, y: Float): Int? = targets.filter { it !in found }.filter {
        val item = items[it]
        val reachX = max(item.width / 2 + 12, FINGER)
        val reachY = max(item.height / 2 + 12, FINGER)
        x in item.centerX - reachX..item.centerX + reachX && y in item.centerY - reachY..item.centerY + reachY
    }.minByOrNull { (items[it].centerX - x).let { d -> d * d } + (items[it].centerY - y).let { d -> d * d } }

    fun find(target: Int): SceneGame =
        if (target !in targets) this else copy(found = found + target, hint = hint.takeIf { it != target })

    /** Points out the neighborhood of the first missing thing. Asking again keeps the same one. */
    fun useHint(): SceneGame = copy(hint = hint ?: targets.firstOrNull { it !in found })

    private companion object {
        const val FINGER = 48f
    }
}

object SceneGenerator {
    /** How many things to find, how tall an ordinary one is, and how much neighbors may overlap. */
    private class Style(val count: Int, val height: Float, val overlap: Float, val fullness: Float)

    private fun style(level: Difficulty) = when (level) {
        Difficulty.EASY -> Style(6, 148f, 0f, 0.7f)
        Difficulty.MEDIUM -> Style(10, 120f, 0.08f, 0.9f)
        Difficulty.HARD -> Style(15, 94f, 0.2f, 1f)
    }

    private class Shelf(val surface: Surface, val things: MutableList<Placed> = mutableListOf()) {
        /** Room used when neighbors overlap as much as they're allowed to. */
        fun used(overlap: Float) = things.sumOf { it.width.toDouble() }.toFloat() - things.zipWithNext { a, b -> overlapOf(a, b, overlap) }.sum()
        val length get() = surface.right - surface.left
    }

    /** At most a fixed share of the narrower one, so nothing is ever covered by its neighbors. */
    private fun overlapOf(a: Placed, b: Placed, share: Float) = min(a.width, b.width) * share

    fun generate(book: SceneBook, scene: Scene, level: Difficulty, random: Random): SceneGame {
        val style = style(level)
        val shelves = scene.surfaces.map { Shelf(it) }
        fun sized(id: String, surface: Surface): Placed {
            val art = book.objects.getValue(id)
            val height = (style.height * art.size).coerceIn(min(44f, surface.headroom - 8), surface.headroom - 8)
            return Placed(id, 0f, surface.y, height * art.width / art.height, height, random.nextBoolean())
        }
        /** Tries to squeeze it in at a random place. */
        fun Shelf.fit(id: String, fullness: Float): Boolean {
            val at = random.nextInt(things.size + 1)
            things.add(at, sized(id, surface))
            if (used(style.overlap) <= length * fullness) return true
            things.removeAt(at)
            return false
        }

        val chosen = mutableListOf<String>()
        for (id in scene.hide.shuffled(random)) {
            if (chosen.size == style.count) break
            // Emptier surfaces first, so the things to find are spread around the whole scene.
            val order = shelves.shuffled(random).sortedBy { shelf -> shelf.things.sumOf { it.width.toDouble() } / shelf.length }
            if (order.any { it.fit(id, 1f) }) chosen += id
        }
        for (shelf in shelves) repeat(30) { shelf.fit(scene.scenery.random(random), style.fullness) }

        val items = shelves.flatMap { shelf -> arrange(shelf, style.overlap, random).shuffled(random) }
        return SceneGame(scene.id, level, items, chosen.map { id -> items.indexOfFirst { it.id == id } })
    }

    /** Spreads any room to spare between the things on a shelf. */
    private fun arrange(shelf: Shelf, overlap: Float, random: Random): List<Placed> {
        val spare = shelf.length - shelf.used(overlap)
        val shares = List(shelf.things.size + 1) { 0.3f + random.nextFloat() }
        val total = shares.sum()
        var x = shelf.surface.left
        return shelf.things.mapIndexed { i, thing ->
            if (i > 0) x -= overlapOf(shelf.things[i - 1], thing, overlap)
            x += spare * shares[i] / total
            thing.copy(left = x).also { x += thing.width }
        }
    }
}
