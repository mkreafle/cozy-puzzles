package app.cozypuzzles.engine

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

data class Cell(val row: Int, val col: Int)

enum class Direction(val dRow: Int, val dCol: Int) {
    E(0, 1), SE(1, 1), S(1, 0), SW(1, -1), W(0, -1), NW(-1, -1), N(-1, 0), NE(-1, 1)
}

enum class Difficulty(
    val label: String,
    val detail: String,
    val size: Int,
    val wordCount: Int,
    val directions: List<Direction>,
) {
    EASY("Easy", "8 × 8, words go across and down", 8, 6, listOf(Direction.E, Direction.S)),
    MEDIUM(
        "Medium", "12 × 12, adds diagonals", 12, 10,
        listOf(Direction.E, Direction.S, Direction.SE, Direction.NE),
    ),
    HARD("Hard", "15 × 15, adds backward words", 15, 14, Direction.entries),
}

fun withoutAccents(word: String): String =
    Normalizer.normalize(word, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/** The letters that go in the grid: "Guinea pig" becomes "GUINEAPIG" and "Brontë" becomes "BRONTE". */
fun lettersOf(word: String): String = withoutAccents(word).uppercase().filter { it in 'A'..'Z' }

data class PlacedWord(val word: String, val start: Cell, val direction: Direction) {
    val letters: String get() = lettersOf(word)
    val end: Cell
        get() = Cell(
            start.row + direction.dRow * (letters.length - 1),
            start.col + direction.dCol * (letters.length - 1),
        )
}

data class WordSearchPuzzle(val size: Int, val grid: String, val words: List<PlacedWord>) {
    fun letter(row: Int, col: Int): Char = grid[row * size + col]
}

/** A puzzle plus the player's progress. Immutable: every move returns a new game. */
data class WordSearchGame(
    val title: String,
    val listId: String,
    val difficulty: Difficulty,
    val puzzle: WordSearchPuzzle,
    val found: Set<Int> = emptySet(),
    val hint: Int? = null,
    val seconds: Int = 0,
) {
    val isComplete: Boolean get() = found.size == puzzle.words.size

    /** Marks the word running between two cells, in either order. Null if there isn't an unfound one. */
    fun select(a: Cell, b: Cell): WordSearchGame? {
        val index = puzzle.words.indices.firstOrNull { i ->
            val w = puzzle.words[i]
            i !in found && ((w.start == a && w.end == b) || (w.start == b && w.end == a))
        } ?: return null
        return markFound(index)
    }

    /** First press points out a word's first letter; pressing again finds that word. */
    fun useHint(): WordSearchGame {
        if (isComplete) return this
        hint?.let { return markFound(it) }
        return copy(hint = puzzle.words.indices.first { it !in found })
    }

    private fun markFound(index: Int) =
        copy(found = found + index, hint = hint.takeIf { it != index })
}

/** Bends a drag onto the nearest of the eight straight lines, and keeps it on the board. */
fun snapToLine(start: Cell, target: Cell, size: Int): Cell {
    val dRow = target.row - start.row
    val dCol = target.col - start.col
    if (dRow == 0 && dCol == 0) return start
    val octant = ((atan2(dRow.toDouble(), dCol.toDouble()) / (Math.PI / 4)).roundToInt() + 8) % 8
    val direction = Direction.entries[octant] // entries are ordered clockwise from east
    var end = start
    repeat(max(abs(dRow), abs(dCol))) {
        val next = Cell(end.row + direction.dRow, end.col + direction.dCol)
        if (next.row !in 0 until size || next.col !in 0 until size) return end
        end = next
    }
    return end
}

object WordSearchGenerator {
    // Short words we don't want random filler to spell by accident.
    private val unwanted = listOf(
        "ASS", "TIT", "FUK", "FUC", "SEX", "CUM", "FAG", "SHIT", "CUNT", "DICK", "COCK",
        "PISS", "SLUT", "RAPE", "NIGG", "KKK", "NAZI", "DIE",
    )

    const val MIN_WORDS = 3

    /** The words short enough for this board. */
    fun usable(words: List<String>, difficulty: Difficulty): List<String> =
        words.filter { lettersOf(it).length in 3..difficulty.size }

    /** Short lists make puzzles with fewer words. Throws if fewer than [MIN_WORDS] can be used. */
    fun generate(candidates: List<String>, difficulty: Difficulty, random: Random): WordSearchPuzzle {
        repeat(500) {
            val words = chooseWords(candidates, difficulty, random)
            attempt(words, difficulty, random)?.let { return it }
        }
        error("Could not build a ${difficulty.label} puzzle from these words")
    }

    private fun chooseWords(candidates: List<String>, difficulty: Difficulty, random: Random): List<String> {
        val chosen = mutableListOf<String>()
        for (word in usable(candidates, difficulty).shuffled(random)) {
            if (chosen.size == difficulty.wordCount) break
            val letters = lettersOf(word)
            // "CAT" next to "CATNIP" would leave two right answers for "CAT".
            val clashes = chosen.map(::lettersOf).any { other ->
                letters in other || other in letters ||
                    letters.reversed() in other || other.reversed() in letters
            }
            if (!clashes) chosen += word
        }
        require(chosen.size >= MIN_WORDS) { "Not enough words for ${difficulty.label}" }
        return chosen
    }

    private fun attempt(words: List<String>, difficulty: Difficulty, random: Random): WordSearchPuzzle? {
        val size = difficulty.size
        val grid = CharArray(size * size) { ' ' }
        val placed = mutableMapOf<String, PlacedWord>()
        for (word in words.sortedByDescending { lettersOf(it).length }) {
            placed[word] = place(word, grid, size, difficulty.directions, random) ?: return null
        }
        repeat(20) {
            val filled = CharArray(grid.size) { i -> if (grid[i] == ' ') 'A' + random.nextInt(26) else grid[i] }
            val clean = words.all { occurrences(lettersOf(it), filled, size) == expected(lettersOf(it)) } &&
                unwanted.all { bad ->
                    // Only the filler's fault if the placed words don't already spell it.
                    occurrences(bad, filled, size) == occurrences(bad, grid, size)
                }
            if (clean) {
                return WordSearchPuzzle(size, String(filled), words.map(placed::getValue).sortedBy { it.word })
            }
        }
        return null
    }

    private fun place(
        word: String, grid: CharArray, size: Int, directions: List<Direction>, random: Random,
    ): PlacedWord? {
        val letters = lettersOf(word)
        // Pick the direction first so that every direction is equally common.
        for (direction in directions.shuffled(random)) {
            val starts = (0 until size * size).filter { i ->
                fits(letters, grid, size, i / size, i % size, direction)
            }
            if (starts.isEmpty()) continue
            val at = starts.random(random)
            val start = Cell(at / size, at % size)
            letters.forEachIndexed { i, c ->
                grid[(start.row + direction.dRow * i) * size + start.col + direction.dCol * i] = c
            }
            return PlacedWord(word, start, direction)
        }
        return null
    }

    private fun fits(letters: String, grid: CharArray, size: Int, row: Int, col: Int, d: Direction): Boolean {
        val last = letters.length - 1
        if (row + d.dRow * last !in 0 until size || col + d.dCol * last !in 0 until size) return false
        return letters.indices.all { i ->
            val existing = grid[(row + d.dRow * i) * size + col + d.dCol * i]
            existing == ' ' || existing == letters[i]
        }
    }

    /** A word like "Hannah" reads the same both ways, so one copy counts twice. */
    private fun expected(letters: String) = if (letters == letters.reversed()) 2 else 1

    /** How many times a word can be read in the grid, in any direction. */
    internal fun occurrences(letters: String, grid: CharArray, size: Int): Int =
        Direction.entries.sumOf { d ->
            (0 until size * size).count { at ->
                val row = at / size
                val col = at % size
                val last = letters.length - 1
                row + d.dRow * last in 0 until size && col + d.dCol * last in 0 until size &&
                    letters.indices.all { i ->
                        grid[(row + d.dRow * i) * size + col + d.dCol * i] == letters[i]
                    }
            }
        }
}
