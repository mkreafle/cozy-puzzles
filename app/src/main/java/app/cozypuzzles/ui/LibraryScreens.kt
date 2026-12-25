package app.cozypuzzles.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cozypuzzles.AppModel
import app.cozypuzzles.Screen
import app.cozypuzzles.data.Pack
import app.cozypuzzles.data.Personal
import app.cozypuzzles.data.WordRules
import app.cozypuzzles.engine.Difficulty
import app.cozypuzzles.engine.WordSearchGenerator

val PACK_TYPES = arrayOf("application/json", "application/octet-stream", "text/plain")

@Composable
fun MyPuzzlesScreen(model: AppModel) {
    val loader = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let(model::openPack) }
    val saver = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri -> uri?.let(model::saveOwnLists) }
    fun pickFile(launch: () -> Unit) = try { launch() } catch (_: ActivityNotFoundException) { model.noFilePicker() }
    var removing by remember { mutableStateOf<Pack?>(null) }
    var removingPersonal by remember { mutableStateOf(false) }

    model.pendingPack?.let { pack ->
        BackHandler { model.answerPack(add = false) }
        val updating = model.library.packs.any { it.id == pack.id }
        Page {
            Header(if (updating) "Update this pack?" else "Add this pack?", onBack = { model.answerPack(add = false) })
            Title(pack.title, size = 20)
            Text(pack.summary, fontSize = 18.sp)
            Note(pack.puzzleTitles.joinToString(", "))
            TextButton(if (updating) "Update" else "Add", Modifier.fillMaxWidth(), strong = true) { model.answerPack(add = true) }
            TextButton("Cancel", Modifier.fillMaxWidth()) { model.answerPack(add = false) }
        }
        return
    }
    model.pendingPersonal?.let { file ->
        BackHandler { model.answerPersonal(add = false) }
        Page {
            Header("Add this personal file?", onBack = { model.answerPersonal(add = false) })
            Title(file.title, size = 20)
            // Nothing from inside is shown, so checking the file doesn't spoil the surprise.
            Text(
                listOfNotNull(
                    "A welcome message".takeIf { file.welcome.isNotEmpty() },
                    "Special dates: ${file.dates.size}".takeIf { file.dates.isNotEmpty() },
                    "Word lists: ${file.lists.size}".takeIf { file.lists.isNotEmpty() },
                    "Holidays to decorate for".takeIf { file.holidays != null },
                ).joinToString("\n"),
                fontSize = 18.sp, lineHeight = 26.sp,
            )
            if (model.personal != null) Note("This replaces the personal file that is here now.")
            Note("It stays on this device.")
            TextButton("Add", Modifier.fillMaxWidth(), strong = true) { model.answerPersonal(add = true) }
            TextButton("Cancel", Modifier.fillMaxWidth()) { model.answerPersonal(add = false) }
        }
        return
    }
    if (removingPersonal) {
        BackHandler { removingPersonal = false }
        Page {
            Header("Remove the personal file?", onBack = { removingPersonal = false })
            Text("Its messages, dates and word lists will be removed from this device.", fontSize = 18.sp)
            TextButton("Remove", Modifier.fillMaxWidth(), strong = true) { model.removePersonal(); removingPersonal = false }
            TextButton("Keep it", Modifier.fillMaxWidth()) { removingPersonal = false }
        }
        return
    }
    removing?.let { pack ->
        BackHandler { removing = null }
        Page {
            Header("Remove this pack?", onBack = { removing = null })
            Text("${pack.title} will be removed from this device. You can add it again from its file.", fontSize = 18.sp)
            TextButton("Remove", Modifier.fillMaxWidth(), strong = true) { model.removePack(pack.id); removing = null }
            TextButton("Keep it", Modifier.fillMaxWidth()) { removing = null }
        }
        return
    }

    Page {
        Header("My Puzzles", onBack = { model.open(Screen.HOME) })
        model.message?.let { Text(it, fontSize = 16.sp) }
        Title("My word lists", size = 18)
        for (list in model.library.own) {
            TextButton("${list.title}, ${list.words.size} words", Modifier.fillMaxWidth()) { model.edit(list) }
        }
        TextButton("Make a word list", Modifier.fillMaxWidth(), strong = true) { model.edit(null) }
        if (model.library.own.isNotEmpty()) {
            TextButton("Save my lists to a file", Modifier.fillMaxWidth()) { pickFile { saver.launch("my-word-lists.json") } }
            Note("To use your lists on another device, open that file there with “Add from a file”.")
        }
        Title("Puzzle packs", size = 18)
        if (model.library.packs.none { it.id != Personal.PACK_ID }) Note("A pack is a file with extra puzzles in it.")
        for (pack in model.library.packs.filter { it.id != Personal.PACK_ID }) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(pack.title, fontSize = 18.sp)
                    Note(pack.summary)
                }
                TextButton("Remove") { removing = pack }
            }
        }
        model.personal?.let {
            Title("Personal file", size = 18)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(it.title, Modifier.weight(1f), fontSize = 18.sp)
                TextButton("Remove") { removingPersonal = true }
            }
        }
        TextButton("Add from a file", Modifier.fillMaxWidth()) { pickFile { loader.launch(PACK_TYPES) } }
    }
}

@Composable
fun ListEditorScreen(model: AppModel) {
    val original = model.editing
    val originalWords = original?.words?.joinToString("\n").orEmpty()
    var title by rememberSaveable { mutableStateOf(original?.title.orEmpty()) }
    var words by rememberSaveable { mutableStateOf(originalWords) }
    var question by rememberSaveable { mutableStateOf<String?>(null) }
    val checked = remember(words) { WordRules.check(words) }
    val changed = title != original?.title.orEmpty() || words != originalWords
    fun leave() { if (changed) question = "discard" else model.open(Screen.MY_PUZZLES) }

    BackHandler { if (question != null) question = null else leave() }

    if (question != null) {
        val deleting = question == "delete"
        Page {
            Header(if (deleting) "Delete this list?" else "Leave without saving?", onBack = { question = null })
            Text(if (deleting) "${original?.title} will be gone for good." else "Your changes will be lost.", fontSize = 18.sp)
            TextButton(if (deleting) "Delete" else "Leave", Modifier.fillMaxWidth(), strong = true) {
                if (deleting) model.deleteList() else model.open(Screen.MY_PUZZLES)
            }
            TextButton(if (deleting) "Keep it" else "Keep editing", Modifier.fillMaxWidth()) { question = null }
        }
        return
    }

    val missing = when {
        title.isBlank() -> "Give your list a name to save it."
        checked.problems.isNotEmpty() -> "Fix the words above to save."
        checked.words.size < WordRules.MIN_WORDS -> "Add at least ${WordRules.MIN_WORDS} words to save."
        else -> null
    }

    Page {
        // Save sits at the top so the keyboard never covers it.
        Header(if (original == null) "New List" else "Edit List", onBack = ::leave) {
            if (missing == null) TextButton("Save", strong = true) { model.saveList(title.trim(), checked.words) }
        }
        Title("Name", size = 18)
        Field(title, "List name", singleLine = true) { title = it.take(WordRules.MAX_TITLE) }
        Title("Words", size = 18)
        Note("Put each word on its own line, or separate them with commas.")
        Field(words, "Words", minHeight = 200) { words = it.take(6000) }
        Text(summary(checked.words), fontSize = 16.sp)
        for (problem in checked.problems.take(3)) Text(problem, fontSize = 16.sp)
        if (checked.problems.size > 3) Note("And ${checked.problems.size - 3} more to fix.")
        if (missing != null) Note(missing)
        if (original != null) TextButton("Delete list", Modifier.fillMaxWidth()) { question = "delete" }
    }
}

/** Tells the player how far the list stretches, since harder puzzles use more words. */
private fun summary(words: List<String>): String {
    val count = if (words.size == 1) "1 word" else "${words.size} words"
    val full = Difficulty.entries.filter { WordSearchGenerator.usable(words, it).size >= it.wordCount }
    return when {
        words.isEmpty() -> "No words yet."
        full.size == Difficulty.entries.size -> "$count. Enough for every difficulty."
        else -> "$count. Easy uses up to ${Difficulty.EASY.wordCount}, Medium ${Difficulty.MEDIUM.wordCount} " +
            "and Hard ${Difficulty.HARD.wordCount}. Shorter lists still work."
    }
}

@Composable
private fun Field(
    value: String, label: String, singleLine: Boolean = false, minHeight: Int = 48, onChange: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value, onChange,
        Modifier.fillMaxWidth().heightIn(min = minHeight.dp)
            .background(colors.surface, shape).border(1.5.dp, colors.outline, shape).padding(12.dp)
            .semantics { contentDescription = label },
        textStyle = TextStyle(color = colors.onSurface, fontSize = 18.sp, lineHeight = 26.sp),
        cursorBrush = SolidColor(colors.primary),
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
    )
}
