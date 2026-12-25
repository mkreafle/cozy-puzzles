package app.cozypuzzles

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.cozypuzzles.content.Category
import app.cozypuzzles.content.Dressing
import app.cozypuzzles.content.Holiday
import app.cozypuzzles.content.MoonCalendar
import app.cozypuzzles.content.Season
import app.cozypuzzles.content.ThemeChoice
import app.cozypuzzles.content.WordList
import app.cozypuzzles.content.WordLists
import app.cozypuzzles.data.GameKind
import app.cozypuzzles.data.Library
import app.cozypuzzles.data.Pack
import app.cozypuzzles.data.PackCodec
import app.cozypuzzles.data.PackProblem
import app.cozypuzzles.data.DeviceMoonCalendar
import app.cozypuzzles.data.Personal
import app.cozypuzzles.data.PersonalReader
import app.cozypuzzles.data.Progress
import app.cozypuzzles.data.ProgressCodec
import app.cozypuzzles.data.Settings
import app.cozypuzzles.data.Store
import app.cozypuzzles.engine.Cell
import app.cozypuzzles.engine.Crossword
import app.cozypuzzles.engine.CrosswordGame
import app.cozypuzzles.engine.Difficulty
import app.cozypuzzles.engine.Picture
import app.cozypuzzles.engine.PictureGame
import app.cozypuzzles.engine.Scene
import app.cozypuzzles.engine.SceneGame
import app.cozypuzzles.engine.SceneGenerator
import app.cozypuzzles.engine.ScrambleGame
import app.cozypuzzles.engine.ScrambleGenerator
import app.cozypuzzles.engine.SudokuGame
import app.cozypuzzles.engine.SudokuGenerator
import app.cozypuzzles.engine.SudokuLevel
import app.cozypuzzles.engine.WordSearchGame
import app.cozypuzzles.engine.WordSearchGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID
import kotlin.random.Random

enum class Screen { HOME, WORD_SEARCH_PICKER, WORD_SEARCH, SUDOKU_PICKER, SUDOKU, SCRAMBLE_PICKER, SCRAMBLE, CROSSWORD_PICKER, CROSSWORD, PICTURE_PICKER, PICTURE, SCENE_PICKER, SCENE, MY_PUZZLES, LIST_EDITOR, SETTINGS }

class AppModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    var screen by mutableStateOf(Screen.HOME)
        private set
    var settings by mutableStateOf(store.loadSettings())
        private set
    var finished by mutableStateOf(0)
        private set

    /** The game on screen or waiting to be continued. A finished game stays until the player leaves it. */
    var game by mutableStateOf<WordSearchGame?>(null)
        private set

    var sudoku by mutableStateOf<SudokuGame?>(null)
        private set
    private val sudokuPast = ArrayDeque<SudokuGame>()

    var scramble by mutableStateOf<ScrambleGame?>(null)
        private set

    /** Every crossword that has been started, by id, with the latest last. */
    var crosswords by mutableStateOf<Map<String, CrosswordGame>>(emptyMap())
        private set
    val crossword: CrosswordGame? get() = crosswords.values.lastOrNull()
    var finishedCrosswords by mutableStateOf<Set<String>>(emptySet())
        private set
    private val builtInCrosswords = store.builtInCrosswords()
    val allCrosswords: List<Crossword> get() = library.crosswords + builtInCrosswords

    /** Kept the same way as the crosswords. */
    var pictures by mutableStateOf<Map<String, PictureGame>>(emptyMap())
        private set
    val picture: PictureGame? get() = pictures.values.lastOrNull()
    var finishedPictures by mutableStateOf<Set<String>>(emptySet())
        private set
    private val picturePast = ArrayDeque<String>()
    private val builtInPictures = store.builtInPictures()
    val allPictures: List<Picture> get() = builtInPictures + library.pictures

    /** The rooms and objects for Hidden Objects. */
    val scenes = store.scenes()
    var scene by mutableStateOf<SceneGame?>(null)
        private set

    /** The game played most recently, for the Continue button. */
    var latest by mutableStateOf<GameKind?>(null)
        private set

    /** True while a puzzle is being made, which can take a moment on a slower device. */
    var making by mutableStateOf(false)
        private set

    /** Result of the last action, shown on whichever screen is open. */
    var message by mutableStateOf<String?>(null)
        private set

    /** The player's own lists and any added packs. */
    var library by mutableStateOf(store.loadLibrary())
        private set

    /** The list open in the editor, or null for a new one. */
    var editing by mutableStateOf<WordList?>(null)
        private set

    /** A pack that has been read and checked, waiting for a yes or no. */
    var pendingPack by mutableStateOf<Pack?>(null)
        private set

    /** The file someone wrote for the player, if there is one. */
    var personal by mutableStateOf(store.loadPersonal())
        private set
    var pendingPersonal by mutableStateOf<Personal?>(null)
        private set
    private var pendingPersonalText = ""
    var welcomeWaiting by mutableStateOf(store.welcomeWaiting)
        private set

    var today: LocalDate by mutableStateOf(LocalDate.now())
        private set

    /** The holiday being decorated for. A theme picked by hand stays as it is. */
    private val holiday: Holiday?
        get() = if (settings.theme == ThemeChoice.SEASONS) Holiday.on(today, settings.holidays, DeviceMoonCalendar) else null
    val greeting: String? get() = holiday?.takeIf { it.isToday(today, DeviceMoonCalendar) }?.greeting
    val specialDates get() = personal?.dates.orEmpty().filter { it.isOn(today) }

    val dressing: Dressing
        get() {
            val base = settings.theme.dressing ?: holiday?.dressing ?: Season.on(today, settings.southern).dressing
            return specialDates.firstOrNull()?.dress(base) ?: base
        }

    init {
        show(store.loadProgress())
    }

    private fun show(progress: Progress) {
        finished = progress.finished
        game = progress.wordSearch
        sudoku = progress.sudoku
        scramble = progress.scramble
        crosswords = progress.crosswords.associateBy { it.puzzle.id }
        finishedCrosswords = progress.finishedCrosswords
        pictures = progress.pictures.associateBy { it.picture.id }
        finishedPictures = progress.finishedPictures
        // A save from another version might use a scene or object this one doesn't have.
        scene = progress.scene?.takeIf { game ->
            scenes.scenes.any { it.id == game.sceneId } && game.items.all { it.id in scenes.objects }
        }
        picturePast.clear()
        sudokuPast.clear()
        latest = progress.latest ?: GameKind.WORD_SEARCH.takeIf { game != null }
        pickLatest()
    }

    /** If the latest game is over, Continue offers the other unfinished one. */
    private fun pickLatest() {
        val open = listOfNotNull(
            GameKind.WORD_SEARCH.takeIf { game != null }, GameKind.SUDOKU.takeIf { sudoku != null },
            GameKind.SCRAMBLE.takeIf { scramble != null },
            GameKind.CROSSWORD.takeIf { crossword != null },
            GameKind.PICTURE.takeIf { picture != null },
            GameKind.SCENE.takeIf { scene != null },
        )
        if (latest !in open) latest = open.firstOrNull()
    }

    private fun progress() = Progress(
        finished, game?.takeUnless { it.isComplete }, sudoku?.takeUnless { it.isComplete }, latest,
        scramble?.takeUnless { it.isComplete }, crosswords.values.filterNot { it.isComplete }, finishedCrosswords,
        pictures.values.filterNot { it.isComplete }, finishedPictures, scene?.takeUnless { it.isComplete },
    )

    fun save() = store.saveProgress(progress())

    fun open(target: Screen) {
        if (screen in listOf(Screen.WORD_SEARCH, Screen.SUDOKU, Screen.SCRAMBLE, Screen.CROSSWORD, Screen.PICTURE, Screen.SCENE)) {
            if (game?.isComplete == true) game = null
            if (sudoku?.isComplete == true) sudoku = null
            if (scramble?.isComplete == true) scramble = null
            crosswords = crosswords.filterValues { !it.isComplete }
            pictures = pictures.filterValues { !it.isComplete }
            if (scene?.isComplete == true) scene = null
            pickLatest()
            save()
        }
        if (target == Screen.WORD_SEARCH) latest = GameKind.WORD_SEARCH
        if (target == Screen.SUDOKU) latest = GameKind.SUDOKU
        if (target == Screen.SCRAMBLE) latest = GameKind.SCRAMBLE
        if (target == Screen.CROSSWORD) latest = GameKind.CROSSWORD
        if (target == Screen.PICTURE) latest = GameKind.PICTURE
        if (target == Screen.SCENE) latest = GameKind.SCENE
        message = null
        screen = target
    }

    /** Called whenever the app comes back to the screen, in case the day has changed. */
    fun refreshDate() {
        today = LocalDate.now()
    }

    fun closeWelcome() {
        welcomeWaiting = false
        store.welcomeWaiting = false
    }

    fun update(new: Settings) {
        settings = new
        store.saveSettings(new)
    }

    fun start(list: WordList, difficulty: Difficulty) {
        val random = Random(System.nanoTime())
        val puzzle = try {
            WordSearchGenerator.generate(list.words, difficulty, random)
        } catch (_: IllegalArgumentException) {
            message = "Not enough words in “${list.title}” fit the ${difficulty.label} board. Try a harder one, or add shorter words."
            screen = Screen.WORD_SEARCH_PICKER
            return
        }
        game = WordSearchGame(title = list.title, listId = list.id, difficulty = difficulty, puzzle = puzzle)
        latest = GameKind.WORD_SEARCH
        save()
        change(library.played(list.id))
        message = null
        screen = Screen.WORD_SEARCH
    }

    fun startSudoku(level: SudokuLevel) {
        if (making) return
        making = true
        val from = screen
        viewModelScope.launch {
            val new = withContext(Dispatchers.Default) { SudokuGenerator.generate(level, Random(System.nanoTime())) }
            making = false
            if (screen != from) return@launch // the player changed their mind and went back
            sudoku = new
            sudokuPast.clear()
            latest = GameKind.SUDOKU
            save()
            screen = Screen.SUDOKU
        }
    }

    // Moves are given as a change to make, never as a finished board. On a slow screen two taps can arrive before the
    // first is drawn, and a board worked out from the old drawing would wipe out the first tap.

    fun playSudoku(move: (SudokuGame) -> SudokuGame) {
        val now = sudoku ?: return
        val next = move(now)
        if (next == now) return
        sudokuPast.addLast(now)
        if (sudokuPast.size > 200) sudokuPast.removeFirst()
        sudoku = next
        if (next.isComplete) finished++
        save()
    }

    fun undoSudoku() {
        val now = sudoku ?: return
        sudoku = (sudokuPast.removeLastOrNull() ?: return).copy(seconds = now.seconds)
        save()
    }

    fun startScramble(list: WordList, level: Difficulty) {
        scramble = ScrambleGenerator.generate(list.title, list.id, list.words, level, Random(System.nanoTime()))
        latest = GameKind.SCRAMBLE
        save()
        change(library.played(list.id))
        message = null
        screen = Screen.SCRAMBLE
    }

    fun playScramble(move: (ScrambleGame) -> ScrambleGame) {
        val now = scramble ?: return
        val next = move(now)
        if (next == now) return
        scramble = next
        if (next.isComplete) finished++
        save()
    }

    fun shuffleScramble() {
        playScramble { it.shuffle(Random(System.nanoTime())) }
    }

    /** Opens a crossword, picking up where the player left off if it was already started. */
    fun startCrossword(puzzle: Crossword) {
        val game = crosswords[puzzle.id] ?: CrosswordGame(puzzle)
        crosswords = crosswords.filterValues { !it.isComplete } - puzzle.id + (puzzle.id to game)
        change(library.played(puzzle.id))
        latest = GameKind.CROSSWORD
        save()
        message = null
        screen = Screen.CROSSWORD
    }

    /** Returns the game after the move. */
    fun playCrossword(move: (CrosswordGame) -> CrosswordGame): CrosswordGame? {
        val now = crossword ?: return null
        val next = move(now)
        if (next == now) return now
        crosswords = crosswords + (next.puzzle.id to next)
        if (next.isComplete) {
            finished++
            finishedCrosswords = finishedCrosswords + next.puzzle.id
        }
        save()
        return next
    }

    /** Opens a picture, picking up where the player left off if it was already started. */
    fun startPicture(picture: Picture) {
        val game = pictures[picture.id] ?: PictureGame(picture)
        pictures = pictures.filterValues { !it.isComplete } - picture.id + (picture.id to game)
        picturePast.clear()
        change(library.played(picture.id))
        latest = GameKind.PICTURE
        save()
        message = null
        screen = Screen.PICTURE
    }

    fun playPicture(move: (PictureGame) -> PictureGame) {
        val now = picture ?: return
        val next = move(now)
        if (next == now) return
        picturePast.addLast(now.cells)
        if (picturePast.size > 200) picturePast.removeFirst()
        pictures = pictures + (next.picture.id to next)
        if (next.isComplete) {
            finished++
            finishedPictures = finishedPictures + next.picture.id
        }
        save()
    }

    fun undoPicture() {
        val now = picture ?: return
        pictures = pictures + (now.picture.id to now.copy(cells = picturePast.removeLastOrNull() ?: return))
        save()
    }

    fun startScene(where: Scene, level: Difficulty) {
        scene = SceneGenerator.generate(scenes, where, level, Random(System.nanoTime()))
        latest = GameKind.SCENE
        save()
        message = null
        screen = Screen.SCENE
    }

    fun playScene(move: (SceneGame) -> SceneGame) {
        val now = scene ?: return
        val next = move(now)
        if (next == now) return
        scene = next
        if (next.isComplete) finished++
        save()
    }

    /** A new puzzle of the same kind as the one just finished. */
    fun another() {
        when (screen) {
            Screen.WORD_SEARCH -> game?.let { start(findList(it.listId), it.difficulty) }
            Screen.SUDOKU -> sudoku?.let { startSudoku(it.level) }
            Screen.SCRAMBLE -> scramble?.let { startScramble(findList(it.listId), it.level) }
            Screen.CROSSWORD -> crossword?.let { last ->
                val next = allCrosswords.firstOrNull { it.level == last.puzzle.level && it.id !in finishedCrosswords }
                if (next != null) startCrossword(next) else open(Screen.CROSSWORD_PICKER)
            }
            Screen.PICTURE -> picture?.let { last ->
                val next = allPictures.firstOrNull { it.level == last.picture.level && it.id !in finishedPictures }
                if (next != null) startPicture(next) else open(Screen.PICTURE_PICKER)
            }
            Screen.SCENE -> scene?.let { last -> startScene(scenes.scenes.first { it.id == last.sceneId }, last.level) }
            else -> {}
        }
    }

    private fun findList(id: String): WordList =
        library.lists.firstOrNull { it.id == id } ?: WordLists.find(id) ?: WordLists.mixed()

    /** Returns true if there was a word there. */
    fun select(a: Cell, b: Cell): Boolean {
        val next = game?.select(a, b) ?: return false
        play(next)
        return true
    }

    fun hint() {
        game?.takeUnless { it.isComplete }?.let { play(it.useHint()) }
    }

    fun tick() {
        when (screen) {
            Screen.WORD_SEARCH -> game?.takeUnless { it.isComplete }?.let { game = it.copy(seconds = it.seconds + 1) }
            Screen.SUDOKU -> sudoku?.takeUnless { it.isComplete }?.let { sudoku = it.copy(seconds = it.seconds + 1) }
            Screen.SCRAMBLE -> scramble?.takeUnless { it.isComplete }?.let { scramble = it.copy(seconds = it.seconds + 1) }
            Screen.CROSSWORD -> crossword?.takeUnless { it.isComplete }?.let {
                crosswords = crosswords + (it.puzzle.id to it.copy(seconds = it.seconds + 1))
            }
            Screen.PICTURE -> picture?.takeUnless { it.isComplete }?.let {
                pictures = pictures + (it.picture.id to it.copy(seconds = it.seconds + 1))
            }
            Screen.SCENE -> scene?.takeUnless { it.isComplete }?.let { scene = it.copy(seconds = it.seconds + 1) }
            else -> {}
        }
    }

    private fun play(next: WordSearchGame) {
        game = next
        if (next.isComplete) finished++
        save()
    }

    fun edit(list: WordList?) {
        editing = list
        open(Screen.LIST_EDITOR)
    }

    fun saveList(title: String, words: List<String>) {
        val id = editing?.id ?: "${Library.OWN_PACK_ID}:${UUID.randomUUID()}"
        change(library.saveOwn(WordList(id, title, Category.MINE, words)))
        open(Screen.MY_PUZZLES)
        message = "“$title” is saved. Find it in Word Search or Word Scramble, under Mine."
    }

    fun deleteList() {
        editing?.let { change(library.deleteOwn(it.id)) }
        open(Screen.MY_PUZZLES)
    }

    fun removePack(id: String) = change(library.remove(id))

    private fun change(new: Library) {
        if (new == library) return
        library = new
        store.saveLibrary(new)
    }

    /** Reads a pack and holds it until the player says yes. Nothing is changed before that. */
    fun openPack(uri: Uri) = readFile(uri) { result ->
        val text = result.getOrNull()
        if (text != null && PersonalReader.matches(text)) {
            runCatching { PersonalReader.read(text) }.fold(
                onSuccess = { pendingPersonal = it; pendingPersonalText = text; message = null },
                onFailure = { message = (it as? PackProblem)?.message ?: "Sorry, that file couldn't be read." },
            )
            return@readFile
        }
        result.mapCatching(PackCodec::read).mapCatching {
            if (it.id == Library.BUILT_IN_PACK_ID) throw PackProblem("These puzzles are already in the app.") else it
        }.fold(
            onSuccess = { pendingPack = it; message = null },
            onFailure = { message = (it as? PackProblem)?.message ?: "Sorry, that file couldn't be opened." },
        )
    }

    fun answerPersonal(add: Boolean) {
        val new = pendingPersonal ?: return
        pendingPersonal = null
        if (!add) return
        store.savePersonal(pendingPersonalText)
        personal = new
        welcomeWaiting = true
        change(library.remove(Personal.PACK_ID).let { cleared -> new.pack?.let(cleared::add) ?: cleared })
        new.holidays?.let { update(settings.copy(holidays = it)) }
        open(Screen.HOME)
    }

    fun removePersonal() {
        store.savePersonal(null)
        personal = null
        welcomeWaiting = false
        change(library.remove(Personal.PACK_ID))
        message = "The personal file is gone from this device."
    }

    fun answerPack(add: Boolean) {
        val pack = pendingPack ?: return
        pendingPack = null
        if (!add) return
        change(library.add(pack))
        message = "“${pack.title}” is ready. " + listOfNotNull(
            "Word lists are in Word Search and Word Scramble, under Mine.".takeIf { pack.wordLists.isNotEmpty() },
            "Crosswords are with the others.".takeIf { pack.crosswords.isNotEmpty() },
            "Pictures are in Picture Logic.".takeIf { pack.pictures.isNotEmpty() },
        ).joinToString(" ")
    }

    fun saveOwnLists(uri: Uri) = writeFile(uri, PackCodec.write(library.ownAsPack()), "Lists saved.")

    fun saveToFile(uri: Uri) = writeFile(uri, ProgressCodec.write(progress()), "Progress saved.")

    fun loadFromFile(uri: Uri) = readFile(uri) { result ->
        val loaded = result.mapCatching(ProgressCodec::read)
        loaded.onSuccess { show(it); save() }
        message = if (loaded.isSuccess) "Progress loaded." else "That isn't a Cozy Puzzles save file. Nothing was changed."
    }

    private fun writeFile(uri: Uri, text: String, done: String) {
        viewModelScope.launch {
            message = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!
                        .use { it.write(text.toByteArray()) }
                }.fold({ done }, { "Sorry, that file couldn't be saved." })
            }
        }
    }

    private fun readFile(uri: Uri, then: (Result<String>) -> Unit) {
        viewModelScope.launch {
            then(withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)!!.bufferedReader().use { reader ->
                        // Real files are far smaller; stop early if someone picks something huge.
                        val buffer = CharArray(MAX_FILE_CHARS)
                        var length = 0
                        while (length < buffer.size) {
                            val count = reader.read(buffer, length, buffer.size - length)
                            if (count < 0) break
                            length += count
                        }
                        String(buffer, 0, length)
                    }
                }
            })
        }
    }

    fun noFilePicker() {
        message = "This device has no file picker."
    }

    private companion object {
        const val MAX_FILE_CHARS = 1_000_000
    }
}
