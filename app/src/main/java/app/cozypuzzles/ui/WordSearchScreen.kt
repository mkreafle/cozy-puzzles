package app.cozypuzzles.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cozypuzzles.AppModel
import app.cozypuzzles.engine.Cell
import app.cozypuzzles.engine.WordSearchGame
import app.cozypuzzles.engine.snapToLine
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun WordSearchScreen(model: AppModel) {
    val game = model.game ?: return
    GameFrame(
        model, game.title, game.seconds, game.isComplete,
        actions = { if (!game.isComplete) TextButton(if (game.hint == null) "Hint" else "Show me") { model.hint() } },
        board = { Board(game, model::select, it) },
    ) {
        if (game.isComplete) {
            FinishPanel(model, "You found them all!")
            return@GameFrame
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            game.puzzle.words.forEachIndexed { i, w ->
                val found = i in game.found
                Text(
                    w.word,
                    color = if (found) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    fontSize = 18.sp,
                    fontWeight = if (i == game.hint) FontWeight.Bold else FontWeight.Normal,
                    textDecoration = if (found) TextDecoration.LineThrough else null,
                    modifier = Modifier.semantics { if (found) contentDescription = "${w.word}, found" },
                )
            }
        }
    }
}

/**
 * The letter grid. Words can be dragged across, or marked by tapping the first and then the
 * last letter, which is more comfortable on a slow e-ink screen.
 */
@Composable
private fun Board(game: WordSearchGame, onSelect: (Cell, Cell) -> Boolean, modifier: Modifier) {
    val puzzle = game.puzzle
    val size = puzzle.size
    val eink = LocalEink.current
    val markers = LocalMarkers.current
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer(cacheSize = 32)
    var anchor by remember(puzzle) { mutableStateOf<Cell?>(null) }
    var drag by remember(puzzle) { mutableStateOf<Pair<Cell, Cell>?>(null) }
    val select by rememberUpdatedState(onSelect)

    Canvas(
        modifier
            .systemGestureExclusion()
            .semantics { contentDescription = "Letter grid, $size by $size" }
            .pointerInput(puzzle) {
                fun cellAt(p: Offset) = Cell(
                    (p.y / this.size.height * size).toInt().coerceIn(0, size - 1),
                    (p.x / this.size.width * size).toInt().coerceIn(0, size - 1),
                )
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val start = cellAt(down.position)
                    var end = start
                    var dragged = false
                    var lifted = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed) break
                        end = snapToLine(start, cellAt(change.position), size)
                        if (end != start) dragged = true
                        if (dragged && drag != start to end) drag = start to end
                        val up = !change.pressed
                        change.consume()
                        if (up) { lifted = true; break }
                    }
                    drag = null
                    if (!lifted) return@awaitEachGesture
                    val first = anchor
                    anchor = when {
                        dragged -> { if (end != start) select(start, end); null }
                        first == null -> start
                        first == start || select(first, start) -> null
                        else -> start
                    }
                }
            },
    ) {
        val cell = this.size.width / size
        val line = Stroke((if (eink) 2.dp else 2.5.dp).toPx())

        if (!eink) drawRoundRect(colors.surface, cornerRadius = CornerRadius(12.dp.toPx()))
        for (i in game.found) {
            val w = puzzle.words[i]
            if (eink) capsule(w.start, w.end, cell, Color.Black, Stroke(1.5.dp.toPx()))
            else capsule(w.start, w.end, cell, markers[i % markers.size], Fill)
        }
        drag?.let { (a, b) ->
            if (!eink) capsule(a, b, cell, colors.primary.copy(alpha = 0.25f), Fill)
            capsule(a, b, cell, colors.primary, line)
        }
        // Solid cells: the tapped first letter, and the letter a hint points to.
        val solid = listOfNotNull(anchor, game.hint?.let { puzzle.words[it].start })
        for (c in solid) capsule(c, c, cell, colors.primary, Fill)

        val style = TextStyle(fontSize = (cell * 0.6f).toSp(), fontWeight = FontWeight.Medium)
        for (row in 0 until size) for (col in 0 until size) {
            val text = measurer.measure(puzzle.letter(row, col).toString(), style)
            drawText(
                text,
                color = if (Cell(row, col) in solid) colors.onPrimary else colors.onSurface,
                topLeft = Offset((col + 0.5f) * cell - text.size.width / 2f, (row + 0.5f) * cell - text.size.height / 2f),
            )
        }
    }
}

/** A rounded pill around a straight run of letters. */
private fun DrawScope.capsule(
    a: Cell, b: Cell, cell: Float, color: Color, style: androidx.compose.ui.graphics.drawscope.DrawStyle,
) {
    val from = Offset((a.col + 0.5f) * cell, (a.row + 0.5f) * cell)
    val to = Offset((b.col + 0.5f) * cell, (b.row + 0.5f) * cell)
    val radius = cell * 0.41f
    val length = hypot(to.x - from.x, to.y - from.y)
    rotate(Math.toDegrees(atan2(to.y - from.y, to.x - from.x).toDouble()).toFloat(), from) {
        drawRoundRect(
            color, Offset(from.x - radius, from.y - radius), Size(length + 2 * radius, 2 * radius),
            CornerRadius(radius), style = style,
        )
    }
}
