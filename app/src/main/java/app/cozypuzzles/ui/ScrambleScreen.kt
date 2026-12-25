package app.cozypuzzles.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cozypuzzles.AppModel
import app.cozypuzzles.Screen
import app.cozypuzzles.engine.ScrambleGame
import app.cozypuzzles.engine.ScrambleGenerator
import app.cozypuzzles.engine.lettersOf

/** "Cats, 2 of 7 words solved" */
fun describe(game: ScrambleGame) = "${game.title}, ${game.solved.size} of ${game.words.size} words solved"

@Composable
fun ScramblePickerScreen(model: AppModel) {
    val level = model.settings.scrambleLevel
    val lengths = ScrambleGenerator.lengths(level)
    WordListPicker(
        model, "Word Scramble", level,
        detail = "${ScrambleGenerator.wordCount(level)} words, mostly ${lengths.first} to ${lengths.last} letters",
        unfinished = model.scramble?.let(::describe),
        onLevel = { model.update(model.settings.copy(scrambleLevel = it)) },
        onContinue = { model.open(Screen.SCRAMBLE) },
        onStart = { model.startScramble(it, level) },
    )
}

@Composable
fun ScrambleScreen(model: AppModel) {
    val game = model.scramble ?: return
    GameScaffold(model, game.title, game.seconds, game.isComplete) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().align(Alignment.CenterHorizontally).weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (game.isComplete) {
                Text(game.words.joinToString(", ") { it.word }, fontSize = 18.sp, lineHeight = 28.sp)
                FinishPanel(model, "You unscrambled them all!")
                return@Column
            }
            Note("Word ${game.solved.size + 1} of ${game.words.size}")
            Answer(game) { slot -> model.playScramble { if (it.current == game.current) it.takeBack(slot) else it } }
            Spacer(Modifier.height(4.dp))
            LetterRows(rowsOf(game.word.tiles.length)) { tile, size ->
                val used = tile in game.slots
                LetterTile(if (used) null else game.word.tiles[tile], size, raised = !used) { 
                    // A tap meant for the word just solved mustn't land on the next one.
                    model.playScramble { if (it.current == game.current) it.put(tile) else it }
                }
            }
            // Always takes up space, so nothing jumps when it appears.
            Text(if (game.isFull) "Not quite. Tap a letter to take it back." else " ", fontSize = 16.sp)
            if (game.solved.isNotEmpty()) {
                Note("Solved: " + game.solved.joinToString(", ") { game.words[it].word }, Modifier.fillMaxWidth())
            }
        }
        // Pinned to the bottom so the buttons stay put from word to word.
        if (!game.isComplete) Row(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().align(Alignment.CenterHorizontally), Arrangement.spacedBy(8.dp),
        ) {
            PadButton("Clear", Modifier.weight(1f)) { model.playScramble { it.clear() } }
            PadButton("Shuffle", Modifier.weight(1f)) { model.shuffleScramble() }
            PadButton("Skip", Modifier.weight(1f)) { model.playScramble { it.skip() } }
            PadButton("Hint", Modifier.weight(1f)) { model.playScramble { it.hint() } }
        }
    }
}

/** The spaces to fill, with "Guinea pig" on two lines to show that it's two words. */
@Composable
private fun Answer(game: ScrambleGame, onTap: (Int) -> Unit) {
    var next = 0
    val rows = game.word.word.split(' ', '-').map { part ->
        val length = lettersOf(part).length
        (next until next + length).toList().also { next += length }
    }.filter { it.isNotEmpty() }
    // A long single word is split evenly over two lines.
    LetterRows(rows.flatMap { row -> if (row.size > 8) row.chunked((row.size + 1) / 2) else listOf(row) }) { slot, size ->
        LetterTile(game.letterIn(slot), size, raised = false) { onTap(slot) }
    }
}

private fun rowsOf(count: Int): List<List<Int>> =
    (0 until count).toList().let { if (count > 6) it.chunked((count + 1) / 2) else listOf(it) }

@Composable
private fun LetterRows(rows: List<List<Int>>, tile: @Composable (Int, Dp) -> Unit) {
    val gap = 6.dp
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val most = rows.maxOf { it.size }
        val size = minOf(60.dp, (maxWidth - gap * (most - 1)) / most)
        Column(verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
            for (row in rows) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (index in row) tile(index, size)
            }
        }
    }
}

/** Raised tiles are letters to use; flat ones are spaces in the answer. */
@Composable
private fun LetterTile(letter: Char?, size: Dp, raised: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(size).clip(shape)
            .background(if (raised) colors.primary else colors.surface)
            .border(1.5.dp, if (raised) colors.primary else colors.outline, shape)
            .tap(enabled = letter != null, onClick = onClick)
            .semantics { if (letter == null) contentDescription = "Empty" },
        contentAlignment = Alignment.Center,
    ) {
        if (letter != null) Text(
            letter.toString(), color = if (raised) colors.onPrimary else colors.onSurface,
            fontSize = with(LocalDensity.current) { (size * 0.5f).toSp() }, fontWeight = FontWeight.SemiBold,
        )
    }
}
