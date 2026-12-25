package app.cozypuzzles.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cozypuzzles.AppModel
import app.cozypuzzles.Screen
import app.cozypuzzles.engine.SudokuGame
import app.cozypuzzles.engine.SudokuLevel

@Composable
fun SudokuPickerScreen(model: AppModel) {
    val level = model.settings.sudokuLevel
    var asking by remember { mutableStateOf(false) }
    val old = model.sudoku
    if (asking && old != null) {
        ReplaceWarning(
            describe(old),
            onStart = { asking = false; model.startSudoku(level) },
            onContinue = { model.open(Screen.SUDOKU) },
            onCancel = { asking = false },
        )
        return
    }
    Page {
        Header("Sudoku", onBack = { model.open(Screen.HOME) })
        Text("Fill the grid so every row, column and box has the numbers 1 to 9.", fontSize = 18.sp)
        Choices(SudokuLevel.entries, level, { it.label }) { model.update(model.settings.copy(sudokuLevel = it)) }
        Note(level.detail)
        TextButton(if (model.making) "Making your puzzle…" else "New puzzle", Modifier.fillMaxWidth(), strong = true) {
            if (old != null) asking = true else model.startSudoku(level)
        }
        if (old != null) TextButton("Continue ${describe(old)}", Modifier.fillMaxWidth()) { model.open(Screen.SUDOKU) }
    }
}

/** "Easy, 23 to go" */
fun describe(game: SudokuGame) = "${game.level.label}, ${game.left} to go"

@Composable
fun SudokuScreen(model: AppModel) {
    val game = model.sudoku ?: return
    var chosen by remember(game.givens) { mutableStateOf<Int?>(null) }
    var pencil by remember(game.givens) { mutableStateOf(false) }
    // With mistake marking off, the player can still ask for one look when the board is full but wrong.
    var reveal by remember(game.board) { mutableStateOf(false) }
    val showMistakes = model.settings.markMistakes || reveal

    GameFrame(
        model, "Sudoku", game.seconds, game.isComplete,
        board = { SudokuBoard(game, chosen, showMistakes, { chosen = it }, it) },
    ) {
        if (game.isComplete) {
            FinishPanel(model, "You solved it!")
            return@GameFrame
        }
        fun press(digit: Int) {
            val cell = chosen ?: return
            model.playSudoku { if (pencil) it.toggleNote(cell, digit) else it.write(cell, digit) }
        }
        for (row in listOf(1..5, 6..9)) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            for (digit in row) Tile({ press(digit) }, Modifier.weight(1f), enabled = !game.isUsedUp(digit)) { ink ->
                Text("$digit", color = ink, fontSize = 24.sp, fontWeight = FontWeight.Medium)
            }
            if (row.last == 9) PadButton("Erase", Modifier.weight(1f)) { chosen?.let { cell -> model.playSudoku { it.erase(cell) } } }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            PadButton(if (pencil) "Notes on" else "Notes", Modifier.weight(1f), strong = pencil) { pencil = !pencil }
            PadButton("Undo", Modifier.weight(1f)) { model.undoSudoku() }
            PadButton("Hint", Modifier.weight(1f)) {
                model.sudoku?.hintCell(chosen)?.let { cell -> chosen = cell; model.playSudoku { it.solve(cell) } }
            }
        }
        if (game.isFull && !showMistakes) {
            Text("Almost! Something isn't quite right.", fontSize = 16.sp)
            TextButton("Show mistakes", Modifier.fillMaxWidth()) { reveal = true }
        } else if (chosen == null) Note("Tap a square, then a number.")
    }
}

@Composable
fun PadButton(text: String, modifier: Modifier, strong: Boolean = false, sidePadding: Dp = 4.dp, onClick: () -> Unit) =
    Tile(onClick, modifier, strong, sidePadding = sidePadding) { ink -> Text(text, color = ink, fontSize = 15.sp, maxLines = 1, softWrap = false) }

@Composable
private fun SudokuBoard(
    game: SudokuGame, chosen: Int?, showMistakes: Boolean, onChoose: (Int) -> Unit, modifier: Modifier,
) {
    val eink = LocalEink.current
    val colors = MaterialTheme.colorScheme
    val markers = LocalMarkers.current
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val choose by rememberUpdatedState(onChoose)
    val sameDigit = if (eink) Color(0xFFD6D6D6) else markers[0]

    Canvas(
        modifier
            .semantics { contentDescription = "Sudoku board" }
            .pointerInput(Unit) {
                detectTapGestures(onPress = { p ->
                    val col = (p.x / size.width * 9).toInt().coerceIn(0, 8)
                    val row = (p.y / size.height * 9).toInt().coerceIn(0, 8)
                    choose(row * 9 + col)
                })
            },
    ) {
        val cell = size.width / 9
        val digitSize = (cell * 0.62f).toSp()
        val noteSize = (cell * 0.27f).toSp()
        val chosenDigit = chosen?.let(game::digit) ?: 0
        drawRect(colors.surface)

        for (i in 0 until 81) {
            val corner = Offset(i % 9 * cell, i / 9 * cell)
            val digit = game.digit(i)
            val isChosen = i == chosen
            val wrong = showMistakes && game.isWrong(i)
            when {
                isChosen -> drawRect(colors.primary, corner, Size(cell, cell))
                digit != 0 && digit == chosenDigit -> drawRect(sameDigit, corner, Size(cell, cell))
                !eink && chosen != null && (i / 9 == chosen / 9 || i % 9 == chosen % 9) ->
                    drawRect(colors.primary.copy(alpha = 0.07f), corner, Size(cell, cell))
            }
            fun write(text: String, style: TextStyle, color: Color, center: Offset) {
                val laid = measurer.measure(text, style)
                drawText(laid, color, center - Offset(laid.size.width / 2f, laid.size.height / 2f))
            }
            if (digit != 0) {
                val given = game.isGiven(i)
                val ink = when {
                    isChosen -> colors.onPrimary
                    wrong -> colors.error
                    given || eink -> colors.onSurface
                    else -> colors.primary
                }
                write(
                    "$digit", TextStyle(fontSize = digitSize, fontWeight = if (given) FontWeight.Bold else FontWeight.Normal),
                    ink, corner + Offset(cell / 2, cell / 2),
                )
                // A slash as well as a color, so mistakes show without color.
                if (wrong) drawLine(
                    ink, corner + Offset(cell * 0.18f, cell * 0.82f), corner + Offset(cell * 0.82f, cell * 0.18f), 2.dp.toPx(),
                )
            } else for (n in 1..9) if (game.hasNote(i, n)) write(
                "$n", TextStyle(fontSize = noteSize), if (isChosen) colors.onPrimary else colors.onSurface,
                corner + Offset(cell * (0.2f + (n - 1) % 3 * 0.3f), cell * (0.2f + (n - 1) / 3 * 0.3f)),
            )
        }

        for (n in 0..9) {
            val heavy = n % 3 == 0
            val width = (if (heavy) 2.5.dp else 1.dp).toPx()
            val color = if (heavy) colors.onSurface else colors.outline
            val at = (n * cell).coerceIn(width / 2, size.width - width / 2)
            drawLine(color, Offset(at, 0f), Offset(at, size.height), width)
            drawLine(color, Offset(0f, at), Offset(size.width, at), width)
        }
    }
}
