package app.cozypuzzles.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cozypuzzles.AppModel
import app.cozypuzzles.Screen
import app.cozypuzzles.content.Category
import app.cozypuzzles.content.Holiday
import app.cozypuzzles.content.ThemeChoice
import app.cozypuzzles.content.WordList
import app.cozypuzzles.content.WordLists
import app.cozypuzzles.data.Brightness
import app.cozypuzzles.data.GameKind
import app.cozypuzzles.data.Look
import app.cozypuzzles.data.TextSize
import app.cozypuzzles.engine.Difficulty
import app.cozypuzzles.engine.WordSearchGame

/** Centered column for menus. It only scrolls if large text makes it too tall. */
@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun Header(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton("Back", onClick = onBack)
        Title(title, Modifier.weight(1f), size = 22)
        trailing()
    }
}

/** "Cats, 4 of 10 words found" */
fun describe(game: WordSearchGame) = "${game.title}, ${game.found.size} of ${game.puzzle.words.size} words found"

@Composable
fun HomeScreen(model: AppModel) = Page {
    if (model.settings.decorations) HomeWindow(model.scenes, model.dressing) else Spacer(Modifier.height(20.dp))
    Title("Cozy Puzzles", size = 36)
    model.personal?.takeIf { model.welcomeWaiting && it.welcome.isNotEmpty() }?.let {
        Card(it.title, it.welcome) { TextButton("Close", strong = true) { model.closeWelcome() } }
    }
    for (day in model.specialDates) Card(day.title, day.message)
    Note(
        (model.greeting?.let { "$it " }.orEmpty()) + when (model.finished) {
            0 -> "Pick a game to begin."
            1 -> "1 puzzle finished"
            else -> "${model.finished} puzzles finished"
        }
    )
    val wordSearch = model.game?.let(::describe)
    val sudoku = model.sudoku?.let(::describe)
    // The big button resumes whichever game was played last; the others can be resumed from their own page.
    when (model.latest) {
        GameKind.WORD_SEARCH -> wordSearch?.let { GameCard("Continue", it, strong = true) { model.open(Screen.WORD_SEARCH) } }
        GameKind.SUDOKU -> sudoku?.let { GameCard("Continue", "Sudoku: $it", strong = true) { model.open(Screen.SUDOKU) } }
        GameKind.SCRAMBLE -> model.scramble?.let {
            GameCard("Continue", "Scramble: ${describe(it)}", strong = true) { model.open(Screen.SCRAMBLE) }
        }
        GameKind.CROSSWORD -> model.crossword?.let {
            GameCard("Continue", "Crossword: ${describe(it)}", strong = true) { model.open(Screen.CROSSWORD) }
        }
        GameKind.PICTURE -> model.picture?.let {
            GameCard("Continue", "Picture Logic: ${describe(it, model)}", strong = true) { model.open(Screen.PICTURE) }
        }
        GameKind.SCENE -> model.scene?.let {
            GameCard("Continue", "Hidden Objects: ${describe(it, model)}", strong = true) { model.open(Screen.SCENE) }
        }
        null -> {}
    }
    // Two to a row, so Settings is still in reach without scrolling.
    for (pair in GAMES.chunked(2)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (game in pair) GameCard(game.title, game.detail, Modifier.weight(1f).fillMaxHeight(), titleSize = 19) { model.open(game.picker) }
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton("My Puzzles", Modifier.weight(1f)) { model.open(Screen.MY_PUZZLES) }
        TextButton("Settings", Modifier.weight(1f)) { model.open(Screen.SETTINGS) }
    }
}

private class GameEntry(val title: String, val detail: String, val picker: Screen)

private val GAMES = listOf(
    GameEntry("Word Search", "Find the hidden words", Screen.WORD_SEARCH_PICKER),
    GameEntry("Crossword", "Quick ones and big ones", Screen.CROSSWORD_PICKER),
    GameEntry("Sudoku", "Place the numbers 1 to 9", Screen.SUDOKU_PICKER),
    GameEntry("Word Scramble", "Put the letters in order", Screen.SCRAMBLE_PICKER),
    GameEntry("Picture Logic", "Numbers reveal a picture", Screen.PICTURE_PICKER),
    GameEntry("Hidden Objects", "Find things in a scene", Screen.SCENE_PICKER),
)

@Composable
private fun GameCard(
    title: String, detail: String, modifier: Modifier = Modifier.fillMaxWidth(), strong: Boolean = false, titleSize: Int = 22,
    onClick: () -> Unit,
) = Tile(onClick, modifier, strong, alignment = Alignment.CenterStart) { ink ->
    Column(Modifier.padding(6.dp)) {
        Text(title, color = ink, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = titleSize.sp)
        Text(detail, color = ink, fontSize = 15.sp)
    }
}

@Composable
fun PickerScreen(model: AppModel) {
    val difficulty = model.settings.difficulty
    WordListPicker(
        model, "Word Search", difficulty, difficulty.detail,
        unfinished = model.game?.let(::describe),
        onLevel = { model.update(model.settings.copy(difficulty = it)) },
        onContinue = { model.open(Screen.WORD_SEARCH) },
        onStart = { model.start(it, difficulty) },
    )
}

/** Chooses a difficulty and a word list. Shared by the games that are made from word lists. */
@Composable
fun WordListPicker(
    model: AppModel,
    heading: String,
    level: Difficulty,
    detail: String,
    unfinished: String?,
    onLevel: (Difficulty) -> Unit,
    onContinue: () -> Unit,
    onStart: (WordList) -> Unit,
) {
    var category by rememberSaveable { mutableStateOf(Category.ANIMALS) }
    var waiting by remember { mutableStateOf<WordList?>(null) }
    val lists = if (category == Category.MINE) model.library.lists else WordLists.inCategory(category)

    fun choose(list: WordList) {
        if (unfinished != null) waiting = list else onStart(list)
    }

    val list = waiting
    if (list != null && unfinished != null) {
        ReplaceWarning(
            unfinished,
            onStart = { waiting = null; onStart(list) },
            onContinue = onContinue,
            onCancel = { waiting = null },
        )
        return
    }

    Page {
        Header(heading, onBack = { model.open(Screen.HOME) })
        if (unfinished != null) TextButton("Continue $unfinished", Modifier.fillMaxWidth(), strong = true, onClick = onContinue)
        Choices(Difficulty.entries, level, { it.label }, onLevel)
        Note(detail)
        Spacer(Modifier.height(4.dp))
        Choices(Category.entries, category, { it.label }) { category = it }
        model.message?.let { Text(it, fontSize = 16.sp) }
        if (category == Category.MIXED || lists.isNotEmpty()) TextButton("Surprise me", Modifier.fillMaxWidth()) {
            choose(if (category == Category.MIXED) WordLists.mixed() else lists.random())
        }
        if (category == Category.MINE) {
            if (lists.isEmpty()) Note("Make your own word lists, or add a puzzle pack from a file.")
            TextButton("Make or add lists", Modifier.fillMaxWidth()) { model.open(Screen.MY_PUZZLES) }
        }
        if (category == Category.MIXED) Note("Animals and books, shuffled together.")
        for (pair in lists.chunked(2)) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (list in pair) {
                    val name = if (list.id in model.library.unplayed) "${list.title} (new)" else list.title
                    TextButton(name, Modifier.weight(1f).fillMaxHeight()) { choose(list) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun SettingsScreen(model: AppModel) {
    val s = model.settings
    var confirmLoad by remember { mutableStateOf(false) }
    val saver = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri -> uri?.let(model::saveToFile) }
    val loader = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let(model::loadFromFile) }
    fun pickFile(launch: () -> Unit) = try { launch() } catch (_: ActivityNotFoundException) { model.noFilePicker() }

    Page {
        Header("Settings", onBack = { model.open(Screen.HOME) })
        Title("Screen", size = 18)
        Choices(Look.entries, s.look, { it.label }) { model.update(s.copy(look = it)) }
        if (s.look == Look.COLOR) {
            Choices(Brightness.entries, s.brightness, { it.label }) { model.update(s.copy(brightness = it)) }
        }
        Title("Text size", size = 18)
        Choices(TextSize.entries, s.textSize, { it.label }) { model.update(s.copy(textSize = it)) }
        Title("Timer", size = 18)
        Choices(listOf(false, true), s.showTimer, { if (it) "On" else "Off" }) { model.update(s.copy(showTimer = it)) }
        Title("Point out Sudoku mistakes", size = 18)
        Choices(listOf(false, true), s.markMistakes, { if (it) "Yes" else "No" }) { model.update(s.copy(markMistakes = it)) }
        Title("Theme", size = 18)
        Choices(ThemeChoice.entries, s.theme, { it.label }) { model.update(s.copy(theme = it)) }
        if (s.theme == ThemeChoice.SEASONS) {
            Note("Changes by itself with the time of year. It only uses the date on this device.")
            Choices(listOf(false, true), s.southern, { if (it) "Winter in July" else "Winter in January" }) { model.update(s.copy(southern = it)) }
            Title("Holidays to decorate for", size = 18)
            for (pair in Holiday.entries.chunked(2)) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (holiday in pair) {
                        val on = holiday in s.holidays
                        Tile(
                            { model.update(s.copy(holidays = if (on) s.holidays - holiday else s.holidays + holiday)) },
                            Modifier.weight(1f).fillMaxHeight().semantics { selected = on }, strong = on, role = Role.Checkbox,
                        ) { ink -> Text(holiday.label, color = ink, fontSize = 15.sp, textAlign = TextAlign.Center) }
                    }
                }
            }
        }
        Title("Window on the home screen", size = 18)
        Choices(listOf(true, false), s.decorations, { if (it) "Show" else "Hide" }) { model.update(s.copy(decorations = it)) }
        Title("Move progress to another device", size = 18)
        if (confirmLoad) {
            Note("Loading a file replaces the progress on this device.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton("Choose file", Modifier.weight(1f), strong = true) {
                    confirmLoad = false
                    pickFile { loader.launch(PACK_TYPES) }
                }
                TextButton("Cancel", Modifier.weight(1f)) { confirmLoad = false }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton("Save to file", Modifier.weight(1f)) { pickFile { saver.launch("cozy-puzzles.json") } }
                TextButton("Load from file", Modifier.weight(1f)) { confirmLoad = true }
            }
        }
        model.message?.let { Text(it, fontSize = 16.sp) }
        Note("This app has no ads, no accounts and no internet access. Your progress stays on this device.")
    }
}
