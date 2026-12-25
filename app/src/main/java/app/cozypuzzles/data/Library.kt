package app.cozypuzzles.data

import app.cozypuzzles.content.Category
import app.cozypuzzles.content.WordList
import app.cozypuzzles.engine.Crossword
import app.cozypuzzles.engine.Difficulty
import app.cozypuzzles.engine.Picture
import app.cozypuzzles.engine.lettersOf
import app.cozypuzzles.engine.withoutAccents
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** A file of extra puzzles. Packs hold puzzle data only, never code. */
data class Pack(
    val id: String,
    val title: String,
    val wordLists: List<WordList> = emptyList(),
    val crosswords: List<Crossword> = emptyList(),
    val pictures: List<Picture> = emptyList(),
) {
    val puzzleIds: List<String> get() = wordLists.map { it.id } + crosswords.map { it.id } + pictures.map { it.id }
    /** Pictures are left out, since a title would give the answer away. */
    val puzzleTitles: List<String> get() = wordLists.map { it.title } + crosswords.map { it.title }
    val summary: String
        get() = listOfNotNull(
            count(wordLists.size, "word list"), count(crosswords.size, "crossword"), count(pictures.size, "hidden picture"),
        ).joinToString(", ")

    private fun count(size: Int, name: String) = when (size) {
        0 -> null
        1 -> "1 $name"
        else -> "$size ${name}s"
    }
}

/** Everything added on this device: lists written here, and packs loaded from files. */
data class Library(
    val own: List<WordList> = emptyList(),
    val packs: List<Pack> = emptyList(),
    /** Ids of puzzles from packs that haven't been played yet. */
    val unplayed: Set<String> = emptySet(),
) {
    val lists: List<WordList> get() = own + packs.flatMap { it.wordLists }

    val crosswords: List<Crossword> get() = packs.flatMap { it.crosswords }
    val pictures: List<Picture> get() = packs.flatMap { it.pictures }

    fun saveOwn(list: WordList): Library =
        if (own.any { it.id == list.id }) copy(own = own.map { if (it.id == list.id) list else it })
        else copy(own = own + list)

    fun deleteOwn(id: String) = copy(own = own.filter { it.id != id })

    /** Adds a pack, or replaces the older copy with the same id. */
    fun add(pack: Pack): Library {
        // The player's own lists, moved over from another device, stay editable.
        if (pack.id == OWN_PACK_ID) return pack.wordLists.fold(this) { library, list -> library.saveOwn(list) }
        val known = packs.flatMap { it.puzzleIds }.toSet()
        val fresh = pack.puzzleIds.filter { it !in known }
        val removed = remove(pack.id)
        return removed.copy(
            packs = removed.packs + pack,
            unplayed = (unplayed intersect pack.puzzleIds.toSet()) + removed.unplayed + fresh,
        )
    }

    fun remove(packId: String): Library {
        val gone = packs.filter { it.id == packId }.flatMap { it.puzzleIds }.toSet()
        return copy(packs = packs.filter { it.id != packId }, unplayed = unplayed - gone)
    }

    fun played(id: String) = copy(unplayed = unplayed - id)

    fun ownAsPack() = Pack(OWN_PACK_ID, "My word lists", own)

    companion object {
        const val OWN_PACK_ID = "mine"

        /** The crosswords and pictures that come with the app are stored as a pack too. */
        const val BUILT_IN_PACK_ID = "builtin"
    }
}

/** What's wrong with a pack or list, in words that can be shown on screen. */
class PackProblem(message: String) : Exception(message)

object WordRules {
    const val MIN_WORDS = 3
    const val MAX_WORDS = 300
    const val MAX_TITLE = 40
    val LENGTHS = 3..15

    data class Checked(val words: List<String>, val problems: List<String>)

    /** Splits typed text at new lines and commas, then checks each word. */
    fun check(text: String): Checked = check(text.split('\n', ',', ';'))

    fun check(entries: List<String>): Checked {
        val words = LinkedHashMap<String, String>()
        val problems = mutableListOf<String>()
        for (entry in entries) {
            val word = entry.trim().replace(Regex("\\s+"), " ")
            if (word.isEmpty()) continue
            val shown = if (word.length > 24) word.take(24) + "…" else word
            val letters = lettersOf(word)
            when {
                withoutAccents(word).uppercase().any { it !in 'A'..'Z' && it !in " -'’.&" } ->
                    problems += "“$shown” can only use letters."
                letters.length < LENGTHS.first -> problems += "“$shown” is too short."
                letters.length > LENGTHS.last -> problems += "“$shown” is too long. The limit is ${LENGTHS.last} letters."
                else -> words.putIfAbsent(letters, word)
            }
        }
        if (words.size > MAX_WORDS) problems += "That's more than $MAX_WORDS words."
        return Checked(words.values.toList(), problems)
    }
}

/** The pack file format, documented in docs/puzzle-packs.md. */
object PackCodec {
    private const val APP = "cozypuzzles-pack"
    private const val FORMAT = 1
    private const val MAX_PUZZLES = 200
    private const val MAX_CLUE = 200
    private const val LEVEL_PROBLEM = "the level must be easy, medium or hard."
    private val ID = Regex("[A-Za-z0-9_-]{1,64}")

    fun write(pack: Pack): String = packJson(pack).toString(2)

    fun read(text: String): Pack = try {
        readPack(JSONObject(text))
    } catch (_: JSONException) {
        throw PackProblem("That isn't a Cozy Puzzles pack, or the file is damaged.")
    }

    fun writeLibrary(library: Library): String = JSONObject()
        .put("own", packJson(library.ownAsPack()))
        .put("packs", JSONArray(library.packs.map(::packJson)))
        .put("unplayed", JSONArray(library.unplayed.toList()))
        .toString()

    fun readLibrary(text: String): Library {
        val json = JSONObject(text)
        val packs = json.getJSONArray("packs")
        val unplayed = json.getJSONArray("unplayed")
        return Library(
            own = readPack(json.getJSONObject("own"), mayBeEmpty = true).wordLists,
            packs = List(packs.length()) { readPack(packs.getJSONObject(it)) },
            unplayed = List(unplayed.length()) { unplayed.getString(it) }.toSet(),
        )
    }

    private fun packJson(pack: Pack) = JSONObject()
        .put("app", APP)
        .put("format", FORMAT)
        .put("id", pack.id)
        .put("title", pack.title)
        .put("wordLists", JSONArray(pack.wordLists.map { list ->
            JSONObject()
                .put("id", list.id.substringAfterLast(':'))
                .put("title", list.title)
                .put("words", JSONArray(list.words))
        }))
        .put("crosswords", JSONArray(pack.crosswords.map(::crosswordJson)))
        .put("pictures", JSONArray(pack.pictures.map(::pictureJson)))

    /** Also used for saved games, where the id must be kept whole. */
    fun crosswordJson(puzzle: Crossword): JSONObject = JSONObject()
        .put("id", puzzle.id.substringAfterLast(':'))
        .put("title", puzzle.title)
        .put("level", puzzle.level.name)
        .put("rows", JSONArray(puzzle.rows))
        .put("across", JSONArray(puzzle.across))
        .put("down", JSONArray(puzzle.down))

    fun pictureJson(picture: Picture): JSONObject = JSONObject()
        .put("id", picture.id.substringAfterLast(':'))
        .put("title", picture.title)
        .put("level", picture.level.name)
        .put("rows", JSONArray(picture.rows))

    private fun readPack(json: JSONObject, mayBeEmpty: Boolean = false): Pack {
        if (json.optString("app") != APP) throw PackProblem("That isn't a Cozy Puzzles pack.")
        if (json.getInt("format") > FORMAT) throw PackProblem("This pack needs a newer version of the app.")
        val packId = id(json)
        val listsJson = json.optJSONArray("wordLists") ?: JSONArray()
        val crosswordsJson = json.optJSONArray("crosswords") ?: JSONArray()
        val picturesJson = json.optJSONArray("pictures") ?: JSONArray()
        val counts = listOf(listsJson, crosswordsJson, picturesJson).map { it.length() }
        if (counts.sum() == 0 && !mayBeEmpty) throw PackProblem("This pack is empty.")
        if (counts.any { it > MAX_PUZZLES }) throw PackProblem("This pack is too big.")
        val lists = List(listsJson.length()) { readList(packId, listsJson.getJSONObject(it)) }
        val crosswords = List(crosswordsJson.length()) { readCrossword(packId, crosswordsJson.getJSONObject(it)) }
        val pictures = List(picturesJson.length()) { readPicture(packId, picturesJson.getJSONObject(it)) }
        val pack = Pack(packId, title(json), lists, crosswords, pictures)
        if (pack.puzzleIds.toSet().size != pack.puzzleIds.size) throw PackProblem("Two puzzles in this pack share an id.")
        return pack
    }

    fun readCrossword(packId: String, json: JSONObject): Crossword {
        val title = title(json)
        fun strings(name: String) = json.getJSONArray(name).let { a -> List(a.length()) { a.getString(it).trim() } }
        fun check(ok: Boolean, problem: String) { if (!ok) throw PackProblem("Problem in “$title”: $problem") }
        val rows = strings("rows").map { it.uppercase() }
        val across = strings("across")
        val down = strings("down")
        check(rows.size in 3..21, "the grid must be 3 to 21 squares wide.")
        check(rows.all { it.length == rows.size }, "every row must be ${rows.size} squares long.")
        check(rows.all { row -> row.all { it in 'A'..'Z' || it == '#' } }, "rows can only use letters and #.")
        check((across + down).all { it.length in 1..MAX_CLUE }, "every clue needs 1 to $MAX_CLUE characters.")
        val level = Difficulty.entries.firstOrNull { it.name == json.getString("level").uppercase() }
        check(level != null, LEVEL_PROBLEM)
        val puzzle = try {
            Crossword("$packId:${id(json)}", title, level!!, rows, across, down)
        } catch (e: IllegalArgumentException) {
            throw PackProblem("Problem in “$title”: ${e.message}.")
        }
        val reachable = puzzle.entries.flatMap { it.cells }.toSet()
        check(puzzle.solution.indices.all { puzzle.isBlock(it) || it in reachable }, "a square isn't part of any answer.")
        check(puzzle.entries.isNotEmpty(), "the grid is empty.")
        return puzzle
    }

    /** Saved games skip the slower fairness check, since their pictures passed it when they were added. */
    fun readPicture(packId: String, json: JSONObject, checkFair: Boolean = true): Picture {
        val title = title(json)
        fun check(ok: Boolean, problem: String) { if (!ok) throw PackProblem("Problem in “$title”: $problem") }
        val rows = json.getJSONArray("rows").let { a -> List(a.length()) { a.getString(it).trim() } }
        check(rows.size in 5..20, "the picture must be 5 to 20 squares wide.")
        check(rows.all { it.length == rows.size }, "every row must be ${rows.size} squares long.")
        check(rows.all { row -> row.all { it in "#." } }, "rows can only use # and full stops.")
        check(rows.any { '#' in it }, "the picture is empty.")
        val level = Difficulty.entries.firstOrNull { it.name == json.getString("level").uppercase() }
        check(level != null, LEVEL_PROBLEM)
        val picture = Picture("$packId:${id(json)}", title, level!!, rows)
        check(!checkFair || picture.isFair(), "it can't be solved without guessing. Try changing a square or two.")
        return picture
    }

    private fun readList(packId: String, json: JSONObject): WordList {
        val title = title(json)
        val wordsJson = json.getJSONArray("words")
        val checked = WordRules.check(List(wordsJson.length()) { wordsJson.getString(it) })
        checked.problems.firstOrNull()?.let { throw PackProblem("Problem in “$title”: $it") }
        if (checked.words.size < WordRules.MIN_WORDS) throw PackProblem("“$title” needs at least ${WordRules.MIN_WORDS} words.")
        // Prefixed so a pack can never collide with the built-in lists or another pack.
        return WordList("$packId:${id(json)}", title, Category.MINE, checked.words)
    }

    private fun id(json: JSONObject): String =
        json.getString("id").also { if (!ID.matches(it)) throw PackProblem("This pack has an invalid id.") }

    private fun title(json: JSONObject): String =
        json.getString("title").trim().also {
            if (it.isEmpty() || it.length > WordRules.MAX_TITLE) throw PackProblem("Titles must be 1 to ${WordRules.MAX_TITLE} characters.")
        }
}
