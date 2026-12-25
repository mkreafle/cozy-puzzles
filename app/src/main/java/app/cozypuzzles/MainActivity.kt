package app.cozypuzzles

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.cozypuzzles.ui.CrosswordPickerScreen
import app.cozypuzzles.ui.CrosswordScreen
import app.cozypuzzles.ui.HomeScreen
import app.cozypuzzles.ui.ListEditorScreen
import app.cozypuzzles.ui.MyPuzzlesScreen
import app.cozypuzzles.ui.PickerScreen
import app.cozypuzzles.ui.PicturePickerScreen
import app.cozypuzzles.ui.PictureScreen
import app.cozypuzzles.ui.PuzzleTheme
import app.cozypuzzles.ui.ScenePickerScreen
import app.cozypuzzles.ui.SceneScreen
import app.cozypuzzles.ui.ScramblePickerScreen
import app.cozypuzzles.ui.ScrambleScreen
import app.cozypuzzles.ui.SettingsScreen
import app.cozypuzzles.ui.SudokuPickerScreen
import app.cozypuzzles.ui.SudokuScreen
import app.cozypuzzles.ui.WordSearchScreen

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PuzzleTheme(model.settings, model.dressing.palette) {
                BackHandler(enabled = model.screen != Screen.HOME) { model.open(Screen.HOME) }
                when (model.screen) {
                    Screen.HOME -> HomeScreen(model)
                    Screen.WORD_SEARCH_PICKER -> PickerScreen(model)
                    Screen.WORD_SEARCH -> WordSearchScreen(model)
                    Screen.SUDOKU_PICKER -> SudokuPickerScreen(model)
                    Screen.SUDOKU -> SudokuScreen(model)
                    Screen.SCRAMBLE_PICKER -> ScramblePickerScreen(model)
                    Screen.SCRAMBLE -> ScrambleScreen(model)
                    Screen.CROSSWORD_PICKER -> CrosswordPickerScreen(model)
                    Screen.CROSSWORD -> CrosswordScreen(model)
                    Screen.PICTURE_PICKER -> PicturePickerScreen(model)
                    Screen.PICTURE -> PictureScreen(model)
                    Screen.SCENE_PICKER -> ScenePickerScreen(model)
                    Screen.SCENE -> SceneScreen(model)
                    Screen.MY_PUZZLES -> MyPuzzlesScreen(model)
                    Screen.LIST_EDITOR -> ListEditorScreen(model)
                    Screen.SETTINGS -> SettingsScreen(model)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        model.refreshDate()
    }

    override fun onStop() {
        super.onStop()
        model.save()
    }
}
