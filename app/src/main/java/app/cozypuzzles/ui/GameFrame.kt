package app.cozypuzzles.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.cozypuzzles.AppModel
import app.cozypuzzles.Screen
import kotlinx.coroutines.delay

/** What every game shares: the header, the optional timer, and room for the game itself. */
@Composable
fun GameScaffold(
    model: AppModel,
    title: String,
    seconds: Int,
    complete: Boolean,
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(1000)
                model.tick()
            }
        }
    }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(title, onBack = { model.open(Screen.HOME) }) {
            if (model.settings.showTimer) Text(clock(seconds, coarse = LocalEink.current && !complete), fontSize = 16.sp)
            actions()
        }
        content()
    }
}

/** For games with a square board: the rest goes below it, or beside it in landscape. */
@Composable
fun GameFrame(
    model: AppModel,
    title: String,
    seconds: Int,
    complete: Boolean,
    actions: @Composable () -> Unit = {},
    board: @Composable (Modifier) -> Unit,
    below: @Composable ColumnScope.() -> Unit,
) {
    val rest: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = below,
        )
    }
    GameScaffold(model, title, seconds, complete, actions) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth > maxHeight
            val side = if (wide) minOf(maxHeight, maxWidth * 0.6f) else minOf(maxWidth, maxHeight * 0.7f)
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    board(Modifier.size(side))
                    rest(Modifier.weight(1f))
                }
            } else {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    board(Modifier.size(side))
                    rest(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun FinishPanel(model: AppModel, text: String) {
    Title(text)
    TextButton("Another one", Modifier.fillMaxWidth(), strong = true) { model.another() }
    TextButton("Home", Modifier.fillMaxWidth()) { model.open(Screen.HOME) }
}

/** Shown before a new puzzle replaces an unfinished one. */
@Composable
fun ReplaceWarning(unfinished: String, onStart: () -> Unit, onContinue: () -> Unit, onCancel: () -> Unit) = Page {
    Header("Start a new puzzle?", onBack = onCancel)
    Text("You have an unfinished puzzle: $unfinished. Starting a new one will replace it.", fontSize = 18.sp)
    TextButton("Start new puzzle", Modifier.fillMaxWidth(), strong = true, onClick = onStart)
    TextButton("Continue the old one", Modifier.fillMaxWidth(), onClick = onContinue)
}

/** E-ink shows whole minutes so the screen isn't redrawn every second. */
private fun clock(seconds: Int, coarse: Boolean) =
    if (coarse) "${seconds / 60} min" else "%d:%02d".format(seconds / 60, seconds % 60)
