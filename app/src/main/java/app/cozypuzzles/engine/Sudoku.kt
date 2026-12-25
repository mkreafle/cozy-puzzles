package app.cozypuzzles.engine

import kotlin.random.Random

enum class SudokuLevel(val label: String, val detail: String, val givens: Int, internal val skill: Int) {
    EASY("Easy", "Plenty of numbers to start with", 40, SINGLES),
    MEDIUM("Medium", "Fewer numbers to start with", 32, SINGLES),
    HARD("Hard", "Pencil notes help, and you never have to guess", 26, PAIRS),
}

private const val SINGLES = 1
private const val PAIRS = 2
private const val ALL = 0x1FF

private fun bit(digit: Int) = 1 shl (digit - 1)

/** Rows, then columns, then 3 by 3 boxes, as lists of cell numbers 0 to 80. */
internal val UNITS: List<IntArray> =
    List(9) { r -> IntArray(9) { r * 9 + it } } +
        List(9) { c -> IntArray(9) { it * 9 + c } } +
        List(9) { b -> IntArray(9) { (b / 3 * 3 + it / 3) * 9 + b % 3 * 3 + it % 3 } }

/** For each cell, the other 20 that can't share its number. */
internal val PEERS: List<IntArray> = List(81) { cell ->
    UNITS.filter { cell in it }.flatMap { it.toList() }.toSet().minus(cell).toIntArray()
}

/** Immutable, like the word search: every move returns a new game. */
data class SudokuGame(
    val level: SudokuLevel,
    /** 81 digits, with 0 for the cells to fill in. */
    val givens: String,
    val solution: String,
    /** The board as it stands, givens included. */
    val board: String = givens,
    /** Pencil notes, one bit per digit. */
    val notes: List<Int> = List(81) { 0 },
    val seconds: Int = 0,
) {
    val isComplete: Boolean get() = board == solution
    val isFull: Boolean get() = '0' !in board
    val left: Int get() = board.count { it == '0' }

    fun digit(cell: Int): Int = board[cell] - '0'
    fun isGiven(cell: Int): Boolean = givens[cell] != '0'
    fun hasNote(cell: Int, digit: Int): Boolean = notes[cell] and bit(digit) != 0
    fun isWrong(cell: Int): Boolean = board[cell] != '0' && board[cell] != solution[cell]
    fun isUsedUp(digit: Int): Boolean = board.count { it - '0' == digit } >= 9

    /** Writes a number, or clears it if it was already there. Also tidies the notes around it. */
    fun write(cell: Int, digit: Int): SudokuGame {
        if (isGiven(cell) || isComplete) return this
        if (digit(cell) == digit) return erase(cell)
        val tidied = notes.toMutableList()
        tidied[cell] = 0
        for (peer in PEERS[cell]) tidied[peer] = tidied[peer] and bit(digit).inv()
        return copy(board = board.with(cell, digit), notes = tidied)
    }

    fun toggleNote(cell: Int, digit: Int): SudokuGame {
        if (board[cell] != '0') return this
        return copy(notes = notes.toMutableList().also { it[cell] = it[cell] xor bit(digit) })
    }

    fun erase(cell: Int): SudokuGame {
        if (isGiven(cell) || isComplete) return this
        return copy(board = board.with(cell, 0), notes = notes.toMutableList().also { it[cell] = 0 })
    }

    /** The cell a hint should fill: the chosen one if it needs it, then mistakes, then the easiest next step. */
    fun hintCell(chosen: Int?): Int? = when {
        isComplete -> null
        chosen != null && board[chosen] != solution[chosen] -> chosen
        else -> (0 until 81).firstOrNull(::isWrong) ?: SudokuSolver(board).nextSingle() ?: board.indexOf('0')
    }

    fun solve(cell: Int): SudokuGame =
        if (board[cell] == solution[cell]) this else write(cell, solution[cell] - '0')

    private fun String.with(cell: Int, digit: Int) = replaceRange(cell, cell + 1, digit.toString())
}

/**
 * Solves the way a person does and never guesses. If it can finish a puzzle, the puzzle has
 * exactly one answer, because each step is forced.
 */
internal class SudokuSolver(board: String) {
    private val digits = IntArray(81)
    private val options = IntArray(81) { ALL }

    init {
        board.forEachIndexed { cell, c -> if (c != '0') place(cell, c - '0') }
    }

    fun canSolve(skill: Int): Boolean {
        while (true) {
            val single = findSingle()
            if (single != null) place(single.first, single.second)
            else if (skill < PAIRS || !(narrowLines() || narrowPairs())) return digits.none { it == 0 }
        }
    }

    fun nextSingle(): Int? = findSingle()?.first

    private fun place(cell: Int, digit: Int) {
        digits[cell] = digit
        options[cell] = 0
        for (peer in PEERS[cell]) options[peer] = options[peer] and bit(digit).inv()
    }

    /** A digit with only one home in a row, column or box, or a cell with only one digit left. */
    private fun findSingle(): Pair<Int, Int>? {
        for (unit in UNITS) for (digit in 1..9) {
            val home = unit.singleOrNull { options[it] and bit(digit) != 0 }
            if (home != null) return home to digit
        }
        for (cell in 0 until 81) {
            if (options[cell].countOneBits() == 1) return cell to options[cell].countTrailingZeroBits() + 1
        }
        return null
    }

    /** If a digit's homes in one unit all lie in a second unit, it can't be elsewhere in the second. */
    private fun narrowLines(): Boolean {
        for (unit in UNITS) for (digit in 1..9) {
            val homes = unit.filter { options[it] and bit(digit) != 0 }
            if (homes.size !in 2..3) continue
            for (other in UNITS) {
                if (other === unit || !homes.all { it in other }) continue
                if (remove(other.filter { it !in homes }, bit(digit))) return true
            }
        }
        return false
    }

    private fun narrowPairs(): Boolean {
        for (unit in UNITS) {
            // Two cells that share the same two digits keep them from the rest of the unit.
            for (cell in unit) {
                if (options[cell].countOneBits() != 2) continue
                val pair = unit.filter { options[it] == options[cell] }
                if (pair.size == 2 && remove(unit.filter { it !in pair }, options[cell])) return true
            }
            // Two digits that only fit in the same two cells push everything else out of them.
            val homes = (1..9).associateWith { d -> unit.filter { options[it] and bit(d) != 0 } }.filterValues { it.size == 2 }
            for ((a, cells) in homes) for ((b, others) in homes) {
                if (a < b && cells == others && remove(cells, (bit(a) or bit(b)).inv() and ALL)) return true
            }
        }
        return false
    }

    private fun remove(cells: List<Int>, mask: Int): Boolean {
        var changed = false
        for (cell in cells) if (options[cell] and mask != 0) {
            options[cell] = options[cell] and mask.inv()
            changed = true
        }
        return changed
    }
}

object SudokuGenerator {
    fun generate(level: SudokuLevel, random: Random): SudokuGame {
        while (true) {
            val solution = fullBoard(random)
            val givens = dig(solution, level, random)
            // A hard puzzle has to need more than the simplest steps.
            if (level == SudokuLevel.HARD && SudokuSolver(givens).canSolve(SINGLES)) continue
            if (givens.count { it != '0' } > level.givens + 2) continue
            return SudokuGame(level, givens, solution)
        }
    }

    /** Clears cells in opposite pairs, the traditional symmetrical look, while it stays solvable. */
    private fun dig(solution: String, level: SudokuLevel, random: Random): String {
        val board = StringBuilder(solution)
        var left = 81
        for (cell in (0..40).shuffled(random)) {
            if (left <= level.givens) break
            val pair = setOf(cell, 80 - cell)
            for (c in pair) board[c] = '0'
            if (SudokuSolver(board.toString()).canSolve(level.skill)) left -= pair.size
            else for (c in pair) board[c] = solution[c]
        }
        return board.toString()
    }

    private fun fullBoard(random: Random): String {
        val digits = IntArray(81)
        fun fill(): Boolean {
            // Always fill the tightest cell next, which keeps this fast.
            var best = -1
            var bestOptions = 0
            for (cell in 0 until 81) if (digits[cell] == 0) {
                var free = ALL
                for (peer in PEERS[cell]) if (digits[peer] != 0) free = free and bit(digits[peer]).inv()
                if (best == -1 || free.countOneBits() < bestOptions.countOneBits()) {
                    best = cell
                    bestOptions = free
                }
            }
            if (best == -1) return true
            for (digit in (1..9).shuffled(random)) if (bestOptions and bit(digit) != 0) {
                digits[best] = digit
                if (fill()) return true
            }
            digits[best] = 0
            return false
        }
        check(fill())
        return digits.joinToString("")
    }
}
