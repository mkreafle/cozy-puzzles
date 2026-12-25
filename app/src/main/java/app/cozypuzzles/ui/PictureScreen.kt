package app.cozypuzzles.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cozypuzzles.AppModel
import app.cozypuzzles.Screen
import app.cozypuzzles.engine.Difficulty
import app.cozypuzzles.engine.Picture
import app.cozypuzzles.engine.PictureGame
import kotlin.math.abs

/** "Easy 3". The real title would give the picture away, so it stays hidden until the end. */
private fun number(picture: Picture, model: AppModel): String =
    "${picture.level.label} ${model.allPictures.filter { it.level == picture.level }.indexOfFirst { it.id == picture.id } + 1}"

/** "Easy 3, 12 of 38 squares" */
fun describe(game: PictureGame, model: AppModel) = "${number(game.picture, model)}, ${game.filled} of ${game.total} squares"

@Composable
fun PicturePickerScreen(model: AppModel) = Page {
    val level = model.settings.pictureLevel
    Header("Picture Logic", onBack = { model.open(Screen.HOME) })
    Text("The numbers tell you how many squares to fill in a row, in order. Each group has a gap after it. A picture appears!", fontSize = 18.sp)
    model.picture?.let {
        TextButton("Continue ${describe(it, model)}", Modifier.fillMaxWidth(), strong = true) { model.open(Screen.PICTURE) }
    }
    Choices(Difficulty.entries, level, { it.label }) { model.update(model.settings.copy(pictureLevel = it)) }
    Note(
        when (level) {
            Difficulty.EASY -> "8 × 8, a quick picture"
            Difficulty.MEDIUM -> "10 × 10, takes a little more thought"
            Difficulty.HARD -> "15 × 15, for a long cup of tea"
        }
    )
    val pictures = model.allPictures.filter { it.level == level }
    // Finished ones go to the end and become a little gallery.
    for (pair in pictures.sortedBy { it.id in model.finishedPictures }.chunked(2)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (picture in pair) Tile({ model.startPicture(picture) }, Modifier.weight(1f).fillMaxHeight()) { ink ->
                val done = picture.id in model.finishedPictures
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (done) Canvas(Modifier.size(40.dp)) { drawPicture(picture, ink) }
                    Text(
                        if (done) picture.title else number(picture, model) + when (picture.id) {
                            in model.pictures -> " (started)"
                            in model.library.unplayed -> " (new)"
                            else -> ""
                        },
                        color = ink, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                    )
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

private fun DrawScope.drawPicture(picture: Picture, ink: Color) {
    val cell = size.width / picture.size
    picture.solution.forEachIndexed { i, c ->
        if (c == '#') drawRect(ink, Offset(i % picture.size * cell, i / picture.size * cell), Size(cell + 0.5f, cell + 0.5f))
    }
}

@Composable
fun PictureScreen(model: AppModel) {
    val game = model.picture ?: return
    val picture = game.picture
    var crossing by remember(picture.id) { mutableStateOf(false) }
    var touched by remember(picture.id) { mutableStateOf<Int?>(null) }
    var reveal by remember(game.cells) { mutableStateOf(false) }

    GameFrame(
        model, if (game.isComplete) picture.title else number(picture, model), game.seconds, game.isComplete,
        board = { modifier ->
            if (game.isComplete) {
                val ink = MaterialTheme.colorScheme.onSurface
                Canvas(modifier.padding(16.dp).semantics { contentDescription = "Picture: ${picture.title}" }) { drawPicture(picture, ink) }
            } else PictureBoard(game, touched, reveal, { touched = it }, modifier) { stroke ->
                model.playPicture { it.mark(stroke, if (crossing) 'x' else '#') }
            }
        },
    ) {
        if (game.isComplete) {
            FinishPanel(model, "It's a picture: ${picture.title}!")
            return@GameFrame
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            PadButton("Fill", Modifier.weight(1f), strong = !crossing) { crossing = false }
            PadButton("Cross out", Modifier.weight(1f), strong = crossing) { crossing = true }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            PadButton("Undo", Modifier.weight(1f)) { model.undoPicture() }
            PadButton("Hint", Modifier.weight(1f)) {
                model.picture?.hintCell()?.let { cell -> touched = cell; model.playPicture { it.reveal(cell) } }
            }
        }
        // The same numbers as beside the grid, but large enough to read easily.
        val at = touched
        if (at == null) Note("Tap a square, or slide along several. Cross out squares you know are empty.")
        else Text(
            "Row ${at / picture.size + 1}: ${picture.clues[at / picture.size].spoken()}\n" +
                "Column ${at % picture.size + 1}: ${picture.clues[picture.size + at % picture.size].spoken()}",
            fontSize = 17.sp, lineHeight = 24.sp,
        )
        if (game.filled >= game.total) {
            if (reveal) Note("The marked squares need another look.")
            else TextButton("Something isn't right. Show mistakes", Modifier.fillMaxWidth()) { reveal = true }
        }
    }
}

private fun List<Int>.spoken() = if (isEmpty()) "none" else joinToString(", ")

/** Width of one clue number, compared with one square. */
private const val CLUE = 0.62f

@Composable
private fun PictureBoard(
    game: PictureGame, touched: Int?, showMistakes: Boolean, onTouch: (Int) -> Unit, modifier: Modifier, onStroke: (List<Int>) -> Unit,
) {
    val picture = game.picture
    val n = picture.size
    val eink = LocalEink.current
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val highlight = if (eink) Color(0xFFD6D6D6) else LocalMarkers.current[0]
    val faded = if (eink) Color(0xFF8A8A8A) else colors.onSurfaceVariant.copy(alpha = 0.6f)
    val margin = picture.clues.maxOf { it.size } * CLUE + 0.3f
    var stroke by remember(picture.id) { mutableStateOf<List<Int>>(emptyList()) }
    val touch by rememberUpdatedState(onTouch)
    val finish by rememberUpdatedState(onStroke)

    Canvas(
        modifier.semantics { contentDescription = "Picture grid" }.pointerInput(picture.id) {
            val cell = size.width / (n + margin)
            fun at(p: Offset) = ((p.y / cell - margin).toInt().coerceIn(0, n - 1)) to ((p.x / cell - margin).toInt().coerceIn(0, n - 1))
            awaitEachGesture {
                val down = awaitFirstDown()
                if (down.position.x < margin * cell || down.position.y < margin * cell) return@awaitEachGesture
                val (row, col) = at(down.position)
                touch(row * n + col)
                stroke = listOf(row * n + col)
                // The marks are only made when the finger lifts, and always in one straight line.
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    val cancelled = change.isConsumed
                    val (r, c) = at(change.position)
                    fun steps(from: Int, to: Int) = if (from <= to) (from..to).toList() else (from downTo to).toList()
                    stroke = if (abs(r - row) > abs(c - col)) steps(row, r).map { it * n + col } else steps(col, c).map { row * n + it }
                    change.consume()
                    // Checked last, because a quick slide can lift well past the last place it was seen.
                    if (!change.pressed) {
                        if (!cancelled) finish(stroke)
                        break
                    }
                }
                stroke = emptyList()
            }
        },
    ) {
        val cell = size.width / (n + margin)
        val edge = margin * cell
        fun corner(i: Int) = Offset(edge + i % n * cell, edge + i / n * cell)
        drawRect(colors.surface, Offset(edge, edge), Size(n * cell, n * cell))
        if (touched != null) {
            // The clues for this square's row and column.
            drawRect(highlight, Offset(0f, corner(touched).y), Size(edge, cell))
            drawRect(highlight, Offset(corner(touched).x, 0f), Size(cell, edge))
        }
        for (i in stroke) drawRect(highlight, corner(i), Size(cell, cell))

        val inset = cell * 0.08f
        for (i in game.cells.indices) {
            val at = corner(i)
            fun slash(color: Color, up: Boolean, reach: Float, width: Float) = drawLine(
                color, at + Offset(cell * reach, cell * if (up) 1 - reach else reach),
                at + Offset(cell * (1 - reach), cell * if (up) reach else 1 - reach), width,
            )
            val filled = game.cells[i] == '#'
            if (filled) drawRect(colors.primary, at + Offset(inset, inset), Size(cell - inset * 2, cell - inset * 2))
            val wrong = showMistakes && game.isWrong(i)
            if (game.cells[i] == 'x') {
                val ink = if (eink || wrong) colors.onSurface else colors.onSurfaceVariant
                slash(ink, true, 0.3f, 1.5.dp.toPx())
                slash(ink, false, 0.3f, 1.5.dp.toPx())
            }
            // Wrong squares get a ring in the middle, which shows without color.
            if (wrong) {
                drawCircle(colors.surface, cell * 0.3f, at + Offset(cell / 2, cell / 2))
                drawCircle(if (eink) colors.onSurface else colors.error, cell * 0.16f, at + Offset(cell / 2, cell / 2))
            }
        }

        for (k in 0..n) {
            val heavy = k % 5 == 0 || k == n
            val width = (if (heavy) 2.dp else 1.dp).toPx()
            val color = if (heavy) colors.onSurface else colors.outline
            val at = (edge + k * cell).coerceAtMost(size.width - width / 2)
            drawLine(color, Offset(at, edge), Offset(at, size.height), width)
            drawLine(color, Offset(edge, at), Offset(size.width, at), width)
        }

        val style = TextStyle(fontSize = (cell * 0.52f).toSp(), fontWeight = FontWeight.Medium)
        picture.clues.forEachIndexed { line, clue ->
            val ink = if (game.isLineDone(line)) faded else colors.onBackground
            val shown = clue.ifEmpty { listOf(0) }
            shown.forEachIndexed { k, value ->
                val text = measurer.measure("$value", style)
                val along = edge - cell * ((shown.size - 1 - k) * CLUE + 0.42f)
                val across = edge + (line % n + 0.5f) * cell
                val center = if (line < n) Offset(along, across) else Offset(across, along)
                drawText(text, ink, center - Offset(text.size.width / 2f, text.size.height / 2f))
            }
        }
    }
}
