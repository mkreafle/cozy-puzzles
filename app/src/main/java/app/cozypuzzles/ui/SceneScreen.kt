package app.cozypuzzles.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cozypuzzles.AppModel
import app.cozypuzzles.Screen
import app.cozypuzzles.engine.Difficulty
import app.cozypuzzles.engine.Scene
import app.cozypuzzles.engine.SceneBook
import app.cozypuzzles.engine.SceneGame

/** "The Cozy Library, 4 of 10 found" */
fun describe(game: SceneGame, model: AppModel) =
    "${model.scenes.scenes.first { it.id == game.sceneId }.title}, ${game.found.size} of ${game.targets.size} found"

@Composable
fun ScenePickerScreen(model: AppModel) {
    val level = model.settings.sceneLevel
    var waiting by remember { mutableStateOf<Scene?>(null) }
    val old = model.scene
    val next = waiting
    if (next != null && old != null) {
        ReplaceWarning(
            describe(old, model),
            onStart = { waiting = null; model.startScene(next, level) },
            onContinue = { model.open(Screen.SCENE) },
            onCancel = { waiting = null },
        )
        return
    }
    fun choose(scene: Scene) = if (old != null) waiting = scene else model.startScene(scene, level)
    Page {
        Header("Hidden Objects", onBack = { model.open(Screen.HOME) })
        Text("Find everything on the list and tap it. Each scene is arranged differently every time.", fontSize = 18.sp)
        if (old != null) TextButton("Continue ${describe(old, model)}", Modifier.fillMaxWidth(), strong = true) { model.open(Screen.SCENE) }
        Choices(Difficulty.entries, level, { it.label }) { model.update(model.settings.copy(sceneLevel = it)) }
        Note(
            when (level) {
                Difficulty.EASY -> "6 large things to find"
                Difficulty.MEDIUM -> "10 things to find"
                Difficulty.HARD -> "15 small things in a crowded scene"
            }
        )
        for (scene in model.scenes.scenes) TextButton(scene.title, Modifier.fillMaxWidth()) { choose(scene) }
        TextButton("Surprise me", Modifier.fillMaxWidth()) { choose(model.scenes.scenes.random()) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SceneScreen(model: AppModel) {
    val game = model.scene ?: return
    val book = model.scenes
    val scene = book.scenes.first { it.id == game.sceneId }
    fun name(target: Int) = book.objects.getValue(game.items[target].id).name

    GameFrame(
        model, scene.title, game.seconds, game.isComplete,
        board = { modifier -> SceneBoard(book, scene, game, modifier) { x, y -> model.playScene { now -> now.targetAt(x, y)?.let(now::find) ?: now } } },
    ) {
        if (game.isComplete) {
            FinishPanel(model, "You found everything!")
            return@GameFrame
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (target in game.targets) {
                val done = target in game.found
                Text(
                    name(target), fontSize = 18.sp,
                    fontWeight = if (target == game.hint) FontWeight.Bold else null,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
            }
        }
        val hint = game.hint
        if (hint != null) Note("Look inside the circle: ${name(hint)}")
        else TextButton("Hint", Modifier.fillMaxWidth()) { model.playScene { it.useHint() } }
    }
}

private const val HINT_RADIUS = 150f

@Composable
private fun SceneBoard(book: SceneBook, scene: Scene, game: SceneGame, modifier: Modifier, onTap: (Float, Float) -> Unit) {
    val eink = LocalEink.current
    val colors = MaterialTheme.colorScheme
    val markers = LocalMarkers.current
    val room = remember(scene) { parseArt(scene.art) }
    val pieces = remember(book) { book.objects.mapValues { parseArt(it.value.art) } }
    val tap by rememberUpdatedState(onTap)

    Canvas(
        modifier.clipToBounds().semantics { contentDescription = "Scene: ${scene.title}" }.pointerInput(Unit) {
            detectTapGestures(onTap = { tap(it.x / size.width * Scene.SIZE, it.y / size.width * Scene.SIZE) })
        },
    ) {
        val ink = colors.onSurface
        val unit = size.width / Scene.SIZE
        val pens = Pens(ink, colors.surface, if (eink) null else markers)
        drawRect(colors.surface)
        withTransform({ scale(unit, unit, Offset.Zero) }) {
            drawArt(room, if (eink) colors.surface else colors.background, 2.5f, pens)
            game.items.forEachIndexed { i, item ->
                val thing = book.objects.getValue(item.id)
                val scale = item.height / thing.height
                val tint = when {
                    // On e-ink, found things turn gray.
                    eink -> if (i in game.found) Color(0xFFC4C4C4) else colors.surface
                    thing.name.isEmpty() -> markers[(thing.tint + i) % markers.size]
                    else -> markers[thing.tint]
                }
                withTransform({
                    translate(if (item.flipped) item.right else item.left, item.top)
                    scale(if (item.flipped) -scale else scale, scale, Offset.Zero)
                }) { drawArt(pieces.getValue(item.id), tint, 3f / scale, pens) }
            }
            for (i in game.found) {
                val item = game.items[i]
                val corner = Offset(item.left - 10, item.top - 10)
                val box = Size(item.width + 20, item.height + 20)
                drawOval(colors.surface, corner, box, style = Stroke(13f))
                drawOval(colors.primary, corner, box, style = Stroke(6f))
            }
            game.hint?.let {
                val item = game.items[it]
                // Off center, so the hint shows where to look but not exactly where it is.
                fun near(at: Float, shift: Float) = (at + shift).coerceIn(HINT_RADIUS, Scene.SIZE - HINT_RADIUS)
                val center = Offset(near(item.centerX, if (it % 2 == 0) 55f else -55f), near(item.centerY, if (it % 3 == 0) 45f else -45f))
                drawCircle(colors.surface, HINT_RADIUS, center, style = Stroke(16f))
                drawCircle(colors.primary, HINT_RADIUS, center, style = Stroke(8f))
            }
        }
        drawRect(ink, style = Stroke(2.dp.toPx()))
    }
}
