package app.cozypuzzles.engine

/** A hidden picture. Rows use # for filled squares and . for empty ones. Cells count left to right, top to bottom. */
data class Picture(val id: String, val title: String, val level: Difficulty, val rows: List<String>) {
    val size: Int get() = rows.size
    val solution: String = rows.joinToString("")

    /** Rows, then columns, as lists of cells. */
    val lines: List<List<Int>> = List(size) { r -> List(size) { r * size + it } } + List(size) { c -> List(size) { it * size + c } }

    /** The numbers for each line: how many squares are filled in a row, in order. */
    val clues: List<List<Int>> = lines.map { line -> runs(line) { solution[it] == '#' } }

    /** True if it can be finished one line at a time, without guessing. Then it also has only one answer. */
    fun isFair(): Boolean = ' ' !in PictureSolver.solve(this)
}

private fun runs(line: List<Int>, filled: (Int) -> Boolean): List<Int> =
    line.joinToString("") { if (filled(it)) "#" else " " }.split(' ').map { it.length }.filter { it > 0 }

data class PictureGame(
    val picture: Picture,
    /** What the player has marked: # for filled, x for "nothing here", and a space for not decided. */
    val cells: String = " ".repeat(picture.solution.length),
    val seconds: Int = 0,
) {
    /** The crosses are only notes, so they don't need to be right or finished. */
    val isComplete: Boolean get() = cells.indices.all(::isSettled)
    val filled: Int get() = cells.count { it == '#' }
    val total: Int get() = picture.solution.count { it == '#' }

    private fun isSettled(cell: Int) = (cells[cell] == '#') == (picture.solution[cell] == '#')
    fun isWrong(cell: Int): Boolean = cells[cell] == if (picture.solution[cell] == '#') 'x' else '#'
    fun isLineDone(line: Int): Boolean = runs(picture.lines[line]) { cells[it] == '#' } == picture.clues[line]

    /** Marks a stroke of squares. Starting on a square that already has the mark clears it instead. */
    fun mark(stroke: List<Int>, mark: Char): PictureGame {
        if (isComplete || stroke.isEmpty()) return this
        // Only squares like the first one change, so a long stroke can't spoil earlier work.
        val from = cells[stroke[0]]
        val next = StringBuilder(cells)
        for (cell in stroke) if (cells[cell] == from) next[cell] = if (from == mark) ' ' else mark
        return copy(cells = next.toString())
    }

    /** What a hint should set right: a mistake first, otherwise a square that can be worked out now. */
    fun hintCell(): Int? {
        if (isComplete) return null
        cells.indices.firstOrNull(::isWrong)?.let { return it }
        for (line in picture.lines.indices) {
            val seen = PictureSolver.lineUp(picture.clues[line], picture.lines[line].map { cells[it] })
            val found = picture.lines[line].filterIndexed { i, cell -> cells[cell] == ' ' && seen[i] == '#' }
            if (found.isNotEmpty()) return found[0]
        }
        return cells.indices.firstOrNull { !isSettled(it) }
    }

    fun reveal(cell: Int): PictureGame =
        copy(cells = cells.replaceRange(cell, cell + 1, if (picture.solution[cell] == '#') "#" else "x"))
}

/** Solves the way a person does: one row or column at a time, never guessing. */
internal object PictureSolver {
    fun solve(picture: Picture): String {
        val cells = CharArray(picture.solution.length) { ' ' }
        do {
            var changed = false
            picture.lines.forEachIndexed { at, line ->
                val seen = lineUp(picture.clues[at], line.map { cells[it] })
                line.forEachIndexed { i, cell ->
                    if (cells[cell] != seen[i]) {
                        cells[cell] = seen[i]
                        changed = true
                    }
                }
            }
        } while (changed)
        return String(cells)
    }

    /** Fills in every square that is the same in all the ways the numbers can fit this line. */
    fun lineUp(clue: List<Int>, line: List<Char>): List<Char> {
        val n = line.size
        val before = fits(clue, line)
        val after = fits(clue.reversed(), line.reversed())
        val canFill = BooleanArray(n)
        val canEmpty = BooleanArray(n) { i -> line[i] != '#' && clue.indices.plus(clue.size).any { before[i][it] && after[n - 1 - i][clue.size - it] } }
        clue.forEachIndexed { k, length ->
            for (start in 0..n - length) {
                val end = start + length
                val left = if (start == 0) k == 0 else line[start - 1] != '#' && before[start - 1][k]
                val rest = clue.size - k - 1
                val right = if (end == n) rest == 0 else line[end] != '#' && after[n - end - 1][rest]
                if (left && right && (start until end).all { line[it] != 'x' }) canFill.fill(true, start, end)
            }
        }
        return line.indices.map { if (canFill[it] == canEmpty[it]) line[it] else if (canFill[it]) '#' else 'x' }
    }

    /** fits[i][k]: can the first k runs go in the first i squares? */
    private fun fits(clue: List<Int>, line: List<Char>): Array<BooleanArray> {
        val fits = Array(line.size + 1) { BooleanArray(clue.size + 1) }
        fits[0][0] = true
        for (i in 1..line.size) for (k in 0..clue.size) {
            if (line[i - 1] != '#' && fits[i - 1][k]) fits[i][k] = true
            if (k == 0 || i < clue[k - 1]) continue
            val start = i - clue[k - 1]
            val gapFits = if (start == 0) k == 1 else line[start - 1] != '#' && fits[start - 1][k - 1]
            if (gapFits && (start until i).all { line[it] != 'x' }) fits[i][k] = true
        }
        return fits
    }
}
