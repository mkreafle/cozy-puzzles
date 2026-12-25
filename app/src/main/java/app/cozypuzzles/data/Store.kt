package app.cozypuzzles.data

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import app.cozypuzzles.content.Holiday
import app.cozypuzzles.content.ThemeChoice
import app.cozypuzzles.engine.Cell
import app.cozypuzzles.engine.Crossword
import app.cozypuzzles.engine.CrosswordGame
import app.cozypuzzles.engine.Difficulty
import app.cozypuzzles.engine.Direction
import app.cozypuzzles.engine.Picture
import app.cozypuzzles.engine.PictureGame
import app.cozypuzzles.engine.PlacedWord
import app.cozypuzzles.engine.SceneBook
import app.cozypuzzles.engine.SceneGame
import app.cozypuzzles.engine.ScrambleGame
import app.cozypuzzles.engine.ScrambledWord
import app.cozypuzzles.engine.SudokuGame
import app.cozypuzzles.engine.SudokuLevel
import app.cozypuzzles.engine.UNITS
import app.cozypuzzles.engine.WordSearchGame
import app.cozypuzzles.engine.WordSearchPuzzle
import org.json.JSONArray
import org.json.JSONObject

enum class Look(val label: String) { COLOR("Color"), EINK("E-ink") }
enum class Brightness(val label: String) { SYSTEM("Auto"), LIGHT("Light"), DARK("Dark") }
enum class TextSize(val label: String, val scale: Float) {
    NORMAL("Normal", 1f), LARGE("Large", 1.2f), LARGEST("Largest", 1.4f)
}

data class Settings(
    val look: Look = Look.COLOR,
    val brightness: Brightness = Brightness.SYSTEM,
    val textSize: TextSize = TextSize.NORMAL,
    val showTimer: Boolean = false,
    val difficulty: Difficulty = Difficulty.EASY,
    val sudokuLevel: SudokuLevel = SudokuLevel.EASY,
    val markMistakes: Boolean = true,
    val scrambleLevel: Difficulty = Difficulty.EASY,
    val crosswordLevel: Difficulty = Difficulty.EASY,
    val pictureLevel: Difficulty = Difficulty.EASY,
    val sceneLevel: Difficulty = Difficulty.EASY,
    val theme: ThemeChoice = ThemeChoice.SEASONS,
    val decorations: Boolean = true,
    /** Holidays to decorate for when the theme follows the seasons. */
    val holidays: Set<Holiday> = Holiday.USUAL,
    val southern: Boolean = false,
)

enum class GameKind { WORD_SEARCH, SUDOKU, SCRAMBLE, CROSSWORD, PICTURE, SCENE }

/** What "Save to file" writes: progress only. Settings stay with each device. */
data class Progress(
    val finished: Int = 0,
    val wordSearch: WordSearchGame? = null,
    val sudoku: SudokuGame? = null,
    /** The unfinished game played most recently. */
    val latest: GameKind? = null,
    val scramble: ScrambleGame? = null,
    /** Every crossword that has been started, with the latest last. A big one can wait during a small one. */
    val crosswords: List<CrosswordGame> = emptyList(),
    val finishedCrosswords: Set<String> = emptySet(),
    /** Kept the same way as the crosswords. */
    val pictures: List<PictureGame> = emptyList(),
    val finishedPictures: Set<String> = emptySet(),
    val scene: SceneGame? = null,
)

/** Turns progress into text and back. Reading throws if the text isn't a valid save. */
object ProgressCodec {
    private const val FORMAT = 1

    fun write(progress: Progress): String = JSONObject().apply {
        put("app", "cozypuzzles")
        put("format", FORMAT)
        put("finished", progress.finished)
        progress.wordSearch?.let { put("wordSearch", writeGame(it)) }
        progress.sudoku?.let { put("sudoku", writeSudoku(it)) }
        progress.scramble?.let { put("scramble", writeScramble(it)) }
        put("crosswords", JSONArray(progress.crosswords.map { game ->
            JSONObject()
                .put("pack", game.puzzle.id.substringBeforeLast(':'))
                .put("puzzle", PackCodec.crosswordJson(game.puzzle))
                .put("letters", game.letters)
                .put("seconds", game.seconds)
        }))
        put("finishedCrosswords", JSONArray(progress.finishedCrosswords.toList()))
        put("pictures", JSONArray(progress.pictures.map { game ->
            JSONObject()
                .put("pack", game.picture.id.substringBeforeLast(':'))
                .put("picture", PackCodec.pictureJson(game.picture))
                .put("cells", game.cells)
                .put("seconds", game.seconds)
        }))
        put("finishedPictures", JSONArray(progress.finishedPictures.toList()))
        progress.scene?.let { put("scene", SceneCodec.writeGame(it)) }
        progress.latest?.let { put("latest", it.name) }
    }.toString()

    fun read(text: String): Progress {
        val json = JSONObject(text)
        require(json.getString("app") == "cozypuzzles") { "Not a Cozy Puzzles file" }
        require(json.getInt("format") == FORMAT) { "Unknown save format" }
        return Progress(
            finished = json.getInt("finished").also { require(it >= 0) },
            wordSearch = json.optJSONObject("wordSearch")?.let(::readGame),
            sudoku = json.optJSONObject("sudoku")?.let(::readSudoku),
            latest = if (json.has("latest")) GameKind.valueOf(json.getString("latest")) else null,
            scramble = json.optJSONObject("scramble")?.let(::readScramble),
            crosswords = json.optJSONArray("crosswords")?.let { a -> List(a.length()) { readCrossword(a.getJSONObject(it)) } }.orEmpty(),
            finishedCrosswords = ids(json, "finishedCrosswords"),
            pictures = json.optJSONArray("pictures")?.let { a -> List(a.length()) { readPicture(a.getJSONObject(it)) } }.orEmpty(),
            finishedPictures = ids(json, "finishedPictures"),
            scene = json.optJSONObject("scene")?.let(SceneCodec::readGame),
        )
    }

    private fun ids(json: JSONObject, name: String): Set<String> =
        json.optJSONArray(name)?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty().toSet()

    private fun readPicture(json: JSONObject): PictureGame {
        val picture = PackCodec.readPicture(json.getString("pack"), json.getJSONObject("picture"), checkFair = false)
        val cells = json.getString("cells")
        require(cells.length == picture.solution.length && cells.all { it in "# x" }) { "Bad picture squares" }
        return PictureGame(picture, cells, json.getInt("seconds").coerceAtLeast(0))
    }

    private fun readCrossword(json: JSONObject): CrosswordGame {
        val puzzle = PackCodec.readCrossword(json.getString("pack"), json.getJSONObject("puzzle"))
        val letters = json.getString("letters")
        require(letters.length == puzzle.solution.length) { "Bad crossword letters" }
        require(letters.indices.all { if (puzzle.isBlock(it)) letters[it] == '#' else letters[it] == ' ' || letters[it] in 'A'..'Z' }) {
            "Bad crossword letters"
        }
        return CrosswordGame(puzzle, letters, json.getInt("seconds").coerceAtLeast(0))
    }

    private fun writeScramble(game: ScrambleGame) = JSONObject()
        .put("title", game.title)
        .put("listId", game.listId)
        .put("level", game.level.name)
        .put("words", JSONArray(game.words.map { JSONObject().put("word", it.word).put("tiles", it.tiles) }))
        .put("solved", JSONArray(game.solved.toList()))
        .put("current", game.current)
        .put("slots", JSONArray(game.slots.map { it ?: -1 }))
        .put("seconds", game.seconds)

    private fun readScramble(json: JSONObject): ScrambleGame {
        val wordsJson = json.getJSONArray("words")
        val words = List(wordsJson.length()) { i ->
            wordsJson.getJSONObject(i).let { ScrambledWord(it.getString("word"), it.getString("tiles")) }
        }
        require(words.isNotEmpty() && words.all { it.letters.isNotEmpty() && it.tiles.toList().sorted() == it.letters.toList().sorted() }) {
            "Letters don't match"
        }
        val solvedJson = json.getJSONArray("solved")
        val solved = List(solvedJson.length()) { solvedJson.getInt(it) }.toSet()
        val current = json.getInt("current")
        require(solved.all { it in words.indices } && current in words.indices && current !in solved) { "Bad word number" }
        val slotsJson = json.getJSONArray("slots")
        val slots = List(slotsJson.length()) { slotsJson.getInt(it).takeIf { tile -> tile != -1 } }
        val used = slots.filterNotNull()
        require(slots.size == words[current].tiles.length && used.all { it in slots.indices } && used.toSet().size == used.size) {
            "Bad answer"
        }
        return ScrambleGame(
            json.getString("title"), json.getString("listId"), Difficulty.valueOf(json.getString("level")),
            words, solved, current, slots, json.getInt("seconds").coerceAtLeast(0),
        )
    }

    private fun writeSudoku(game: SudokuGame) = JSONObject()
        .put("level", game.level.name)
        .put("givens", game.givens)
        .put("solution", game.solution)
        .put("board", game.board)
        .put("notes", JSONArray(game.notes))
        .put("seconds", game.seconds)

    private fun readSudoku(json: JSONObject): SudokuGame {
        val givens = json.getString("givens")
        val solution = json.getString("solution")
        val board = json.getString("board")
        val notesJson = json.getJSONArray("notes")
        val notes = List(notesJson.length()) { notesJson.getInt(it) }
        for (text in listOf(givens, solution, board)) {
            require(text.length == 81 && text.all { it in '0'..'9' }) { "Bad Sudoku grid" }
        }
        require(UNITS.all { unit -> unit.map { solution[it] }.toSet() == ('1'..'9').toSet() }) { "Bad solution" }
        for (cell in 0 until 81) if (givens[cell] != '0') {
            require(givens[cell] == solution[cell] && givens[cell] == board[cell]) { "Grids don't match" }
        }
        require(notes.size == 81 && notes.all { it in 0..0x1FF }) { "Bad notes" }
        return SudokuGame(
            SudokuLevel.valueOf(json.getString("level")), givens, solution, board, notes,
            json.getInt("seconds").coerceAtLeast(0),
        )
    }

    private fun writeGame(game: WordSearchGame) = JSONObject().apply {
        put("title", game.title)
        put("listId", game.listId)
        put("difficulty", game.difficulty.name)
        put("size", game.puzzle.size)
        put("grid", game.puzzle.grid)
        put("words", JSONArray(game.puzzle.words.map { w ->
            JSONObject()
                .put("word", w.word).put("row", w.start.row).put("col", w.start.col)
                .put("direction", w.direction.name)
        }))
        put("found", JSONArray(game.found.toList()))
        game.hint?.let { put("hint", it) }
        put("seconds", game.seconds)
    }

    private fun readGame(json: JSONObject): WordSearchGame {
        val size = json.getInt("size")
        val grid = json.getString("grid")
        require(size in 3..30 && grid.length == size * size && grid.all { it in 'A'..'Z' }) { "Bad grid" }
        val wordsJson = json.getJSONArray("words")
        val words = List(wordsJson.length()) { i ->
            val w = wordsJson.getJSONObject(i)
            PlacedWord(
                w.getString("word"),
                Cell(w.getInt("row"), w.getInt("col")),
                Direction.valueOf(w.getString("direction")),
            )
        }
        require(words.isNotEmpty()) { "No words" }
        val puzzle = WordSearchPuzzle(size, grid, words)
        words.forEach { w ->
            require(w.letters.isNotEmpty()) { "Empty word" }
            for (cell in listOf(w.start, w.end)) {
                require(cell.row in 0 until size && cell.col in 0 until size) { "Word off the board" }
            }
            w.letters.forEachIndexed { i, c ->
                require(puzzle.letter(w.start.row + w.direction.dRow * i, w.start.col + w.direction.dCol * i) == c) {
                    "Word doesn't match the grid"
                }
            }
        }
        val foundJson = json.getJSONArray("found")
        val found = List(foundJson.length()) { foundJson.getInt(it) }.toSet()
        val hint = if (json.has("hint")) json.getInt("hint") else null
        require(found.all { it in words.indices }) { "Bad found word" }
        require(hint == null || (hint in words.indices && hint !in found)) { "Bad hint" }
        return WordSearchGame(
            title = json.getString("title"),
            listId = json.getString("listId"),
            difficulty = Difficulty.valueOf(json.getString("difficulty")),
            puzzle = puzzle,
            found = found,
            hint = hint,
            seconds = json.getInt("seconds").coerceAtLeast(0),
        )
    }
}

/** Everything lives in the app's private storage on this device. */
class Store(context: Context) {
    private val assets = context.assets
    private val prefs = context.getSharedPreferences("cozypuzzles", Context.MODE_PRIVATE)

    fun loadSettings() = Settings(
        look = pick("look", if (isEinkDevice()) Look.EINK else Look.COLOR),
        brightness = pick("brightness", Brightness.SYSTEM),
        textSize = pick("textSize", TextSize.NORMAL),
        showTimer = prefs.getBoolean("showTimer", false),
        difficulty = pick("difficulty", Difficulty.EASY),
        sudokuLevel = pick("sudokuLevel", SudokuLevel.EASY),
        scrambleLevel = pick("scrambleLevel", Difficulty.EASY),
        crosswordLevel = pick("crosswordLevel", Difficulty.EASY),
        pictureLevel = pick("pictureLevel", Difficulty.EASY),
        sceneLevel = pick("sceneLevel", Difficulty.EASY),
        theme = pick("theme", ThemeChoice.SEASONS),
        decorations = prefs.getBoolean("decorations", true),
        holidays = prefs.getStringSet("holidays", null)?.let { names -> Holiday.entries.filter { it.name in names }.toSet() } ?: Holiday.USUAL,
        southern = prefs.getBoolean("southern", false),
        markMistakes = prefs.getBoolean("markMistakes", true),
    )

    fun saveSettings(s: Settings) = prefs.edit {
        putString("look", s.look.name)
        putString("brightness", s.brightness.name)
        putString("textSize", s.textSize.name)
        putBoolean("showTimer", s.showTimer)
        putString("difficulty", s.difficulty.name)
        putString("sudokuLevel", s.sudokuLevel.name)
        putBoolean("markMistakes", s.markMistakes)
        putString("scrambleLevel", s.scrambleLevel.name)
        putString("crosswordLevel", s.crosswordLevel.name)
        putString("pictureLevel", s.pictureLevel.name)
        putString("sceneLevel", s.sceneLevel.name)
        putString("theme", s.theme.name)
        putBoolean("decorations", s.decorations)
        putStringSet("holidays", s.holidays.map { it.name }.toSet())
        putBoolean("southern", s.southern)
    }

    fun loadProgress(): Progress =
        prefs.getString("progress", null)?.let { runCatching { ProgressCodec.read(it) }.getOrNull() } ?: Progress()

    fun saveProgress(progress: Progress) = prefs.edit { putString("progress", ProgressCodec.write(progress)) }

    /** Kept exactly as it was written, and never part of "Save to file". */
    fun loadPersonal(): Personal? = prefs.getString("personal", null)?.let { runCatching { PersonalReader.read(it) }.getOrNull() }

    fun savePersonal(text: String?) = prefs.edit {
        putString("personal", text)
        putBoolean("welcome", text != null)
    }

    /** True until the welcome message has been read. */
    var welcomeWaiting: Boolean
        get() = prefs.getBoolean("welcome", false)
        set(value) = prefs.edit { putBoolean("welcome", value) }

    fun builtInCrosswords(): List<Crossword> = builtIn("crosswords.json").crosswords
    fun builtInPictures(): List<Picture> = builtIn("pictures.json").pictures
    fun scenes(): SceneBook = SceneCodec.readBook(asset("scenes.json"))
    private fun builtIn(file: String) = PackCodec.read(asset(file))
    private fun asset(file: String) = assets.open(file).bufferedReader().use { it.readText() }

    fun loadLibrary(): Library =
        prefs.getString("library", null)?.let { runCatching { PackCodec.readLibrary(it) }.getOrNull() } ?: Library()

    fun saveLibrary(library: Library) = prefs.edit { putString("library", PackCodec.writeLibrary(library)) }

    private inline fun <reified T : Enum<T>> pick(key: String, default: T): T =
        prefs.getString(key, null)?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default

    private fun isEinkDevice() =
        listOf(Build.MANUFACTURER, Build.BRAND).any { it.contains("onyx", true) || it.contains("boox", true) }
}
