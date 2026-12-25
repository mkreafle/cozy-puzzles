package app.cozypuzzles.engine

/** One numbered answer. Cells count from 0, left to right and top to bottom. */
data class Entry(val number: Int, val isAcross: Boolean, val cells: List<Int>, val clue: String) {
    val name: String get() = "$number ${if (isAcross) "Across" else "Down"}"
}

/**
 * A finished crossword. Rows hold the answers, with # for black squares. Clues are listed in
 * number order, so the numbers themselves never need to be written down.
 */
data class Crossword(
    val id: String,
    val title: String,
    val level: Difficulty,
    val rows: List<String>,
    val across: List<String>,
    val down: List<String>,
) {
    val size: Int get() = rows.size
    val solution: String = rows.joinToString("")

    /** Throws if the clues don't match the grid. */
    val entries: List<Entry> = buildList {
        var number = 0
        var acrossCount = 0
        var downCount = 0
        for (cell in solution.indices) {
            val right = run(cell, 1)
            val below = run(cell, rows.size) // not "size", which here is the list being built
            if (right != null || below != null) number++
            if (right != null) add(Entry(number, true, right, across.getOrNull(acrossCount++).orEmpty()))
            if (below != null) add(Entry(number, false, below, down.getOrNull(downCount++).orEmpty()))
        }
        require(acrossCount == across.size && downCount == down.size) {
            "it needs $acrossCount across and $downCount down clues"
        }
    }.sortedBy { !it.isAcross }

    fun isBlock(cell: Int): Boolean = solution[cell] == '#'
    fun entryAt(cell: Int, across: Boolean): Entry? = entries.firstOrNull { it.isAcross == across && cell in it.cells }
    fun numberAt(cell: Int): Int? = entries.firstOrNull { it.cells[0] == cell }?.number

    /** The cells of an answer starting here, or null if none does. The step is 1 for across, or the width for down. */
    private fun run(cell: Int, step: Int): List<Int>? {
        fun joined(a: Int, b: Int) = b in solution.indices && !isBlock(b) && (step != 1 || a / size == b / size)
        if (isBlock(cell) || (cell - step >= 0 && joined(cell, cell - step))) return null
        return generateSequence(cell) { at -> (at + step).takeIf { joined(at, it) } }.toList().takeIf { it.size > 1 }
    }
}

data class CrosswordGame(
    val puzzle: Crossword,
    /** What the player has written: one character per cell, with a space for empty and # for black. */
    val letters: String = puzzle.solution.map { if (it == '#') '#' else ' ' }.joinToString(""),
    val seconds: Int = 0,
) {
    val isComplete: Boolean get() = letters == puzzle.solution
    val isFull: Boolean get() = ' ' !in letters

    fun isWrong(cell: Int): Boolean = letters[cell] != ' ' && letters[cell] != puzzle.solution[cell]
    fun isFilled(entry: Entry): Boolean = entry.cells.none { letters[it] == ' ' }
    val filled: Int get() = puzzle.entries.count(::isFilled)

    /** Writes a letter, or a space to erase. */
    fun write(cell: Int, letter: Char): CrosswordGame =
        if (isComplete || puzzle.isBlock(cell)) this else copy(letters = letters.replaceRange(cell, cell + 1, letter.toString()))

    fun reveal(cell: Int): CrosswordGame = write(cell, puzzle.solution[cell])

    /** The cell a hint should fill: the chosen one if it needs it, otherwise the first in its answer that does. */
    fun hintCell(entry: Entry, chosen: Int): Int? =
        (listOf(chosen) + entry.cells + letters.indices).firstOrNull { letters[it] != puzzle.solution[it] }
}

/** Where the next letter goes. */
data class Cursor(val cell: Int, val isAcross: Boolean) {
    fun entry(puzzle: Crossword): Entry = checkNotNull(puzzle.entryAt(cell, isAcross) ?: puzzle.entryAt(cell, !isAcross))

    /** Tapping a new square moves there; tapping the same one switches between across and down. */
    fun tapped(cell: Int, puzzle: Crossword): Cursor = when {
        puzzle.isBlock(cell) -> this
        cell == this.cell -> turned(puzzle)
        puzzle.entryAt(cell, isAcross) == null -> Cursor(cell, !isAcross)
        else -> copy(cell = cell)
    }

    fun turned(puzzle: Crossword): Cursor = if (puzzle.entryAt(cell, !isAcross) != null) copy(isAcross = !isAcross) else this

    /** After a letter: the next square of the answer, or the next unfinished answer once this one is full. */
    fun advanced(game: CrosswordGame): Cursor {
        val entry = entry(game.puzzle)
        val at = entry.cells.indexOf(cell)
        return when {
            game.isFilled(entry) && !game.isFull -> step(game, 1, unfinishedOnly = true)
            at < entry.cells.lastIndex -> copy(cell = entry.cells[at + 1])
            else -> copy(cell = entry.cells.firstOrNull { game.letters[it] == ' ' } ?: cell)
        }
    }

    fun previousCell(puzzle: Crossword): Cursor {
        val entry = entry(puzzle)
        return copy(cell = entry.cells[(entry.cells.indexOf(cell) - 1).coerceAtLeast(0)])
    }

    /** Moves to the next (1) or previous (-1) clue, wrapping around. */
    fun step(game: CrosswordGame, by: Int, unfinishedOnly: Boolean = false): Cursor {
        val entries = game.puzzle.entries
        val at = entries.indexOf(entry(game.puzzle))
        val next = (1..entries.size).map { entries[(at + by * it).mod(entries.size)] }
            .firstOrNull { !unfinishedOnly || !game.isFilled(it) } ?: return this
        return to(next, game)
    }

    companion object {
        fun to(entry: Entry, game: CrosswordGame) =
            Cursor(entry.cells.firstOrNull { game.letters[it] == ' ' } ?: entry.cells[0], entry.isAcross)

        fun first(game: CrosswordGame) = to(game.puzzle.entries.firstOrNull { !game.isFilled(it) } ?: game.puzzle.entries[0], game)
    }
}
