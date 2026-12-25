package app.cozypuzzles.engine

import kotlin.random.Random

/** One word and its letters in mixed-up order. */
data class ScrambledWord(val word: String, val tiles: String) {
    val letters: String get() = lettersOf(word)
}

/** A round of words to unscramble, one at a time and in any order. */
data class ScrambleGame(
    val title: String,
    val listId: String,
    val level: Difficulty,
    val words: List<ScrambledWord>,
    val solved: Set<Int> = emptySet(),
    val current: Int = 0,
    /** For each space in the current answer, which tile is in it. */
    val slots: List<Int?> = emptySlots(words[current]),
    val seconds: Int = 0,
) {
    val word: ScrambledWord get() = words[current]
    val isComplete: Boolean get() = solved.size == words.size
    val isFull: Boolean get() = null !in slots

    fun letterIn(slot: Int): Char? = slots[slot]?.let { word.tiles[it] }

    /** Moves a tile to the first empty space. */
    fun put(tile: Int): ScrambleGame {
        val slot = slots.indexOf(null)
        if (isComplete || slot == -1 || tile in slots) return this
        return withSlot(slot, tile).checked()
    }

    fun takeBack(slot: Int): ScrambleGame = if (isComplete) this else withSlot(slot, null)

    fun clear(): ScrambleGame = if (isComplete) this else copy(slots = emptySlots(word))

    /** Puts the right letter in the first space that doesn't have it. */
    fun hint(): ScrambleGame {
        if (isComplete) return this
        val slot = slots.indices.first { letterIn(it) != word.letters[it] }
        val settled = slots.take(slot).toSet()
        val tile = word.tiles.indices.first { it !in settled && word.tiles[it] == word.letters[slot] }
        return copy(slots = slots.map { if (it == tile) null else it }).withSlot(slot, tile).checked()
    }

    fun skip(): ScrambleGame = if (isComplete) this else moveOn()

    fun shuffle(random: Random): ScrambleGame {
        if (isComplete) return this
        val order = word.tiles.indices.shuffled(random)
        val mixed = word.copy(tiles = order.map { word.tiles[it] }.joinToString(""))
        return copy(
            words = words.toMutableList().also { it[current] = mixed },
            slots = slots.map { tile -> tile?.let(order::indexOf) },
        )
    }

    private fun withSlot(slot: Int, tile: Int?) = copy(slots = slots.toMutableList().also { it[slot] = tile })

    private fun checked(): ScrambleGame {
        if (slots.indices.any { letterIn(it) != word.letters[it] }) return this
        val next = copy(solved = solved + current)
        return if (next.isComplete) next else next.moveOn()
    }

    private fun moveOn(): ScrambleGame {
        val next = (1..words.size).map { (current + it) % words.size }.first { it !in solved }
        return copy(current = next, slots = emptySlots(words[next]))
    }

    companion object {
        fun emptySlots(word: ScrambledWord): List<Int?> = List(word.letters.length) { null }
    }
}

object ScrambleGenerator {
    fun wordCount(level: Difficulty) = when (level) {
        Difficulty.EASY -> 5
        Difficulty.MEDIUM -> 7
        Difficulty.HARD -> 9
    }

    fun lengths(level: Difficulty) = when (level) {
        Difficulty.EASY -> 3..5
        Difficulty.MEDIUM -> 5..7
        Difficulty.HARD -> 7..11
    }

    /** Prefers words of the right length, then the nearest to it, so short lists still work. */
    fun generate(title: String, listId: String, candidates: List<String>, level: Difficulty, random: Random): ScrambleGame {
        val range = lengths(level)
        val words = candidates
            .filter { lettersOf(it).toSet().size > 1 }
            .shuffled(random)
            .sortedBy { word ->
                val length = lettersOf(word).length
                maxOf(range.first - length, length - range.last, 0)
            }
            .take(wordCount(level))
            .shuffled(random)
        require(words.isNotEmpty()) { "No words to scramble" }
        return ScrambleGame(title, listId, level, words.map { ScrambledWord(it, scramble(lettersOf(it), random)) })
    }

    private fun scramble(letters: String, random: Random): String {
        while (true) {
            val mixed = letters.toList().shuffled(random).joinToString("")
            if (mixed != letters) return mixed
        }
    }
}
