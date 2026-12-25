package app.cozypuzzles.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import app.cozypuzzles.Screen
import app.cozypuzzles.engine.CrosswordGame
import app.cozypuzzles.engine.Cursor
import app.cozypuzzles.engine.Difficulty
import app.cozypuzzles.engine.Entry

/** "Warm-Up, 3 of 10 answers" */
fun describe(game: CrosswordGame) = "${game.puzzle.title}, ${game.filled} of ${game.puzzle.entries.size} answers"

@Composable
fun CrosswordPickerScreen(model: AppModel) = Page {
    val level = model.settings.crosswordLevel
    Header("Crossword", onBack = { model.open(Screen.HOME) })
    model.crossword?.let {
        TextButton("Continue ${describe(it)}", Modifier.fillMaxWidth(), strong = true) { model.open(Screen.CROSSWORD) }
    }
    Choices(Difficulty.entries, level, { it.label }) { model.update(model.settings.copy(crosswordLevel = it)) }
    Note(
        when (level) {
            Difficulty.EASY -> "Small grids with simple clues"
            Difficulty.MEDIUM -> "9 × 9, a little trickier"
            Difficulty.HARD -> "15 × 15, like the newspaper"
        }
    )
    val puzzles = model.allCrosswords.filter { it.level == level }
    // Finished ones go to the end, so the next one to try is always near the top.
    for (pair in puzzles.sortedBy { it.id in model.finishedCrosswords }.chunked(2)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (puzzle in pair) {
                val mark = when (puzzle.id) {
                    in model.crosswords -> " (started)"
                    in model.finishedCrosswords -> " (done)"
                    in model.library.unplayed -> " (new)"
                    else -> ""
                }
                TextButton(puzzle.title + mark, Modifier.weight(1f).fillMaxHeight()) { model.startCrossword(puzzle) }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
fun CrosswordScreen(model: AppModel) {
    val game = model.crossword ?: return
    val puzzle = game.puzzle
    var cursor by remember(puzzle.id) { mutableStateOf(Cursor.first(game)) }
    var zoomed by rememberSaveable(puzzle.id) { mutableStateOf(false) }
    var listing by rememberSaveable(puzzle.id) { mutableStateOf(false) }
    var reveal by remember(game.letters) { mutableStateOf(false) }
    val entry = cursor.entry(puzzle)

    if (listing && !game.isComplete) {
        BackHandler { listing = false }
        ClueList(game, onBack = { listing = false }) { cursor = Cursor.to(it, game); listing = false }
        return
    }

    fun type(letter: Char) {
        val next = model.playCrossword { it.write(cursor.cell, letter) } ?: return
        cursor = cursor.advanced(next)
    }

    GameFrame(
        model, puzzle.title, game.seconds, game.isComplete,
        actions = {
            if (!game.isComplete) {
                if (puzzle.size > 9) PadButton(if (zoomed) "Whole" else "Zoom", Modifier) { zoomed = !zoomed }
                PadButton("Clues", Modifier) { listing = true }
            }
        },
        board = { modifier ->
            CrosswordBoard(game, cursor.takeUnless { game.isComplete }, zoomed && !game.isComplete, reveal, modifier) {
                cursor = cursor.tapped(it, puzzle)
            }
        },
    ) {
        if (game.isComplete) {
            FinishPanel(model, "You finished it!")
            return@GameFrame
        }
        // Always room for two lines, so the keys stay put from one clue to the next.
        val clueHeight = with(LocalDensity.current) { 42.sp.toDp() } + 24.dp
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            PadButton("‹", Modifier.width(44.dp).fillMaxHeight().semantics { contentDescription = "Previous clue" }) { cursor = cursor.step(game, -1) }
            Tile({ cursor = cursor.turned(puzzle) }, Modifier.weight(1f).heightIn(min = clueHeight).fillMaxHeight(), alignment = Alignment.CenterStart) { ink ->
                Text("${entry.name}: ${entry.clue}", color = ink, fontSize = 16.sp, lineHeight = 21.sp)
            }
            PadButton("›", Modifier.width(44.dp).fillMaxHeight().semantics { contentDescription = "Next clue" }) { cursor = cursor.step(game, 1) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            KeyRow("QWERTYUIOP", ::type)
            Row(Modifier.padding(horizontal = 16.dp)) { KeyRow("ASDFGHJKL", ::type) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PadButton("Hint", Modifier.weight(1.8f), sidePadding = 0.dp) {
                    val current = cursor.entry(puzzle)
                    model.crossword?.hintCell(current, cursor.cell)?.let { cell ->
                        val next = model.playCrossword { it.reveal(cell) } ?: return@let
                        cursor = (if (cell in current.cells) cursor.copy(cell = cell) else cursor.tapped(cell, puzzle)).advanced(next)
                    }
                }
                Row(Modifier.weight(7f)) { KeyRow("ZXCVBNM", ::type) }
                PadButton("Erase", Modifier.weight(1.8f), sidePadding = 0.dp) {
                    // Like a typewriter: clear this square, or step back and clear that one.
                    if (model.crossword?.letters?.get(cursor.cell) == ' ') cursor = cursor.previousCell(puzzle)
                    model.playCrossword { it.write(cursor.cell, ' ') }
                }
            }
        }
        // Below the keyboard, so the keys don't move when this appears.
        if (game.isFull) {
            if (reveal) Note("The crossed-out letters need another look.")
            else TextButton("Something isn't right. Show mistakes", Modifier.fillMaxWidth()) { reveal = true }
        }
    }
}

@Composable
private fun KeyRow(keys: String, onType: (Char) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
        for (key in keys) Tile({ onType(key) }, Modifier.weight(1f), sidePadding = 0.dp) { ink ->
            Text(key.toString(), color = ink, fontSize = 19.sp, fontWeight = FontWeight.Medium)
        }
    }

@Composable
private fun ClueList(game: CrosswordGame, onBack: () -> Unit, onPick: (Entry) -> Unit) = Page {
    Header("Clues", onBack)
    for ((title, entries) in game.puzzle.entries.groupBy { if (it.isAcross) "Across" else "Down" }) {
        Title(title, size = 18)
        for (entry in entries) {
            val filled = game.isFilled(entry)
            Tile({ onPick(entry) }, Modifier.fillMaxWidth(), alignment = Alignment.CenterStart) { ink ->
                Text(
                    "${entry.number}. ${entry.clue}", color = ink, fontSize = 16.sp,
                    textDecoration = if (filled) TextDecoration.LineThrough else null,
                )
            }
        }
    }
}

/** How many squares fit across when zoomed in. */
private const val ZOOM_CELLS = 8.5f

@Composable
private fun CrosswordBoard(
    game: CrosswordGame, cursor: Cursor?, zoomed: Boolean, showMistakes: Boolean, modifier: Modifier, onTap: (Int) -> Unit,
) {
    val puzzle = game.puzzle
    val n = puzzle.size
    val eink = LocalEink.current
    val colors = MaterialTheme.colorScheme
    val block = if (colors.surface.luminance() < 0.5f) colors.outline else colors.onSurface
    val highlight = if (eink) Color(0xFFD6D6D6) else LocalMarkers.current[0]
    val measurer = rememberTextMeasurer(cacheSize = 128)
    val numbers = remember(puzzle) { List(n * n, puzzle::numberAt) }
    val tap by rememberUpdatedState(onTap)

    /** Square size and scroll position. Zoomed in, the view follows the cursor. */
    fun view(width: Float): Pair<Float, Offset> {
        if (!zoomed || cursor == null) return width / n to Offset.Zero
        val cell = width / ZOOM_CELLS
        fun scroll(at: Int) = ((at + 0.5f) * cell - width / 2).coerceIn(0f, n * cell - width)
        return cell to Offset(scroll(cursor.cell % n), scroll(cursor.cell / n))
    }
    val currentView by rememberUpdatedState(::view)

    Canvas(
        modifier.clipToBounds().semantics { contentDescription = "Crossword grid" }.pointerInput(puzzle) {
            detectTapGestures(onTap = { p ->
                val (cell, scroll) = currentView(size.width.toFloat())
                val col = ((p.x + scroll.x) / cell).toInt().coerceIn(0, n - 1)
                val row = ((p.y + scroll.y) / cell).toInt().coerceIn(0, n - 1)
                tap(row * n + col)
            })
        },
    ) {
        val (cell, scroll) = view(size.width)
        val entry = cursor?.entry(puzzle)
        val letterStyle = TextStyle(fontSize = (cell * 0.58f).toSp(), fontWeight = FontWeight.Medium)
        val numberStyle = TextStyle(fontSize = (cell * 0.29f).toSp())
        for (i in 0 until n * n) {
            val corner = Offset(i % n * cell, i / n * cell) - scroll
            if (corner.x > size.width || corner.y > size.height || corner.x < -cell || corner.y < -cell) continue
            val chosen = i == cursor?.cell
            val fill = when {
                puzzle.isBlock(i) -> block
                // On e-ink a filled square would look like a block, so it gets a thick frame instead.
                chosen -> if (eink) colors.surface else colors.primary
                entry != null && i in entry.cells -> highlight
                else -> colors.surface
            }
            drawRect(fill, corner, Size(cell, cell))
            drawRect(if (eink) colors.onSurface else block.copy(alpha = 0.55f), corner, Size(cell, cell), style = Stroke(1.dp.toPx()))
            if (puzzle.isBlock(i)) continue
            val ink = if (chosen && !eink) colors.onPrimary else colors.onSurface
            numbers[i]?.let { drawText(measurer.measure("$it", numberStyle), ink, corner + Offset(cell * 0.07f, 0f)) }
            if (game.letters[i] != ' ') {
                val text = measurer.measure(game.letters[i].toString(), letterStyle)
                drawText(text, ink, corner + Offset((cell - text.size.width) / 2, cell * 0.58f - text.size.height / 2f))
                if (showMistakes && game.isWrong(i)) drawLine(
                    if (chosen) ink else colors.error,
                    corner + Offset(cell * 0.15f, cell * 0.85f), corner + Offset(cell * 0.85f, cell * 0.15f), 2.dp.toPx(),
                )
            }
        }
        if (eink && cursor != null) {
            val line = 3.dp.toPx()
            val corner = Offset(cursor.cell % n * cell, cursor.cell / n * cell) - scroll
            drawRect(colors.onSurface, corner + Offset(line / 2, line / 2), Size(cell - line, cell - line), style = Stroke(line))
        }
        drawRect(colors.onSurface, style = Stroke(2.dp.toPx()))
    }
}
