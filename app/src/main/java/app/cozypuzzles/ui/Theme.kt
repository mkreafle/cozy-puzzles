package app.cozypuzzles.ui

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.cozypuzzles.content.Palette
import app.cozypuzzles.data.Brightness
import app.cozypuzzles.data.Look
import app.cozypuzzles.data.Settings

/** True on the e-ink look: pure black and white, outlines instead of fills, no motion. */
val LocalEink = staticCompositionLocalOf { false }

/** Highlighter colors for found words. */
val LocalMarkers = staticCompositionLocalOf { emptyList<Color>() }

private val EinkColors = lightColorScheme(
    primary = Color.Black, onPrimary = Color.White,
    background = Color.White, onBackground = Color.Black,
    surface = Color.White, onSurface = Color.Black,
    onSurfaceVariant = Color.Black, outline = Color.Black, error = Color.Black,
)

/** The few colors that make up a theme. Text is dark on light and the other way around. */
internal class Shades(primary: Long, onPrimary: Long, background: Long, surface: Long, ink: Long, softInk: Long, outline: Long) {
    val primary = Color(primary)
    val onPrimary = Color(onPrimary)
    val background = Color(background)
    val surface = Color(surface)
    val ink = Color(ink)
    val softInk = Color(softInk)
    val outline = Color(outline)
}

internal fun shades(palette: Palette, dark: Boolean): Shades = when (palette) {
    Palette.SAGE ->
        if (dark) Shades(0xFF9AD1BD, 0xFF0E2A22, 0xFF121816, 0xFF1D2623, 0xFFE3EBE7, 0xFFA9B8B1, 0xFF43524C)
        else Shades(0xFF2F5D50, 0xFFFFFFFF, 0xFFF1F5F2, 0xFFFFFFFF, 0xFF1B2622, 0xFF50605A, 0xFFB9C7C0)
    Palette.LIBRARY ->
        if (dark) Shades(0xFFE0B184, 0xFF3A2310, 0xFF1A1410, 0xFF271E18, 0xFFEFE4D6, 0xFFBCAA96, 0xFF54453A)
        else Shades(0xFF7A4A2B, 0xFFFFFFFF, 0xFFF6EFE3, 0xFFFFFBF3, 0xFF2B2018, 0xFF6B5A4A, 0xFFCDBBA3)
    Palette.MIDNIGHT ->
        if (dark) Shades(0xFFA9B8F2, 0xFF1A2350, 0xFF0E1220, 0xFF191F33, 0xFFE4E8F6, 0xFFA9B1CB, 0xFF3E4766)
        else Shades(0xFF34467E, 0xFFFFFFFF, 0xFFEEF0F8, 0xFFFFFFFF, 0xFF1B2036, 0xFF565D78, 0xFFB9C0D8)
    Palette.ROSE ->
        if (dark) Shades(0xFFF0A9BE, 0xFF4A1529, 0xFF1B1215, 0xFF291C20, 0xFFF4E3E8, 0xFFC6A9B1, 0xFF5A4149)
        else Shades(0xFF9C3F5D, 0xFFFFFFFF, 0xFFFBF0F2, 0xFFFFFFFF, 0xFF2E1C22, 0xFF76565F, 0xFFDDBFC7)
    Palette.SPRING ->
        if (dark) Shades(0xFFB5D69A, 0xFF1F3610, 0xFF131810, 0xFF1F261A, 0xFFE6EDDF, 0xFFB0BBA4, 0xFF48543E)
        else Shades(0xFF47682F, 0xFFFFFFFF, 0xFFF4F8EC, 0xFFFFFFFF, 0xFF20281A, 0xFF58644D, 0xFFC1CDB2)
    Palette.SUMMER ->
        if (dark) Shades(0xFF8FD3D9, 0xFF00363B, 0xFF101819, 0xFF1A2627, 0xFFE0EDED, 0xFFA5B9BA, 0xFF3D5254)
        else Shades(0xFF1F6570, 0xFFFFFFFF, 0xFFFDF7E6, 0xFFFFFFFF, 0xFF1A2729, 0xFF55625F, 0xFFD3CBAE)
    Palette.AUTUMN ->
        if (dark) Shades(0xFFF0AE7A, 0xFF462000, 0xFF1A130D, 0xFF281E15, 0xFFF1E4D7, 0xFFC2AB95, 0xFF594638)
        else Shades(0xFF8F4513, 0xFFFFFFFF, 0xFFFBF2E6, 0xFFFFFDF9, 0xFF2D2016, 0xFF6E5945, 0xFFD8C0A2)
    Palette.WINTER ->
        if (dark) Shades(0xFF9CCBE6, 0xFF0C2C3F, 0xFF10161B, 0xFF1A232A, 0xFFE1EAF0, 0xFFA6B5BF, 0xFF3F4E59)
        else Shades(0xFF2F5F7D, 0xFFFFFFFF, 0xFFEEF4F8, 0xFFFFFFFF, 0xFF1A252C, 0xFF50616C, 0xFFB7C7D2)
    Palette.FESTIVE ->
        if (dark) Shades(0xFFF2A6A0, 0xFF4A1010, 0xFF121813, 0xFF1D261F, 0xFFE8EDE4, 0xFFB0BBAD, 0xFF47543F)
        else Shades(0xFF9B2C2C, 0xFFFFFFFF, 0xFFF3F7EF, 0xFFFFFFFF, 0xFF1F2A1F, 0xFF53624F, 0xFFBACBB2)
    Palette.PUMPKIN ->
        if (dark) Shades(0xFFF3A862, 0xFF442200, 0xFF16121C, 0xFF231D2C, 0xFFECE5F2, 0xFFB7ABC4, 0xFF4E4360)
        else Shades(0xFF5E3C82, 0xFFFFFFFF, 0xFFFCF2E5, 0xFFFFFDFA, 0xFF271D30, 0xFF665870, 0xFFDCC5A8)
}

private fun colorScheme(palette: Palette, dark: Boolean) = with(shades(palette, dark)) {
    (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = primary, onPrimary = onPrimary, background = background, onBackground = ink,
        surface = surface, onSurface = ink, onSurfaceVariant = softInk, outline = outline,
    )
}

private val LightMarkers = listOf(0xFFBFE3D0, 0xFFF6D58E, 0xFFF3BFC9, 0xFFBCD7F2, 0xFFD9C8F0, 0xFFF5C7A5).map(::Color)
private val DarkMarkers = listOf(0xFF2F6B54, 0xFF7A5C17, 0xFF7E3F4E, 0xFF2F5A85, 0xFF5B4685, 0xFF84502A).map(::Color)

@Composable
fun PuzzleTheme(settings: Settings, palette: Palette, content: @Composable () -> Unit) {
    val eink = settings.look == Look.EINK
    val dark = !eink && when (settings.brightness) {
        Brightness.SYSTEM -> isSystemInDarkTheme()
        Brightness.LIGHT -> false
        Brightness.DARK -> true
    }
    val view = LocalView.current
    SideEffect {
        // The app is silent by design, so the system's tap clicks and vibration are off too.
        view.isSoundEffectsEnabled = false
        view.isHapticFeedbackEnabled = false
        val window = (view.context as Activity).window
        window.isNavigationBarContrastEnforced = false // no pale strip behind the system buttons
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalEink provides eink,
        LocalMarkers provides if (dark) DarkMarkers else LightMarkers,
        LocalDensity provides Density(density.density, density.fontScale * settings.textSize.scale),
    ) {
        MaterialTheme(colorScheme = if (eink) EinkColors else colorScheme(palette, dark)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
        }
    }
}

private val Shape = RoundedCornerShape(12.dp)

/** Clickable without a ripple on e-ink, where the animation would smear. */
@Composable
fun Modifier.tap(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier = clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = if (LocalEink.current) null else ripple(),
    enabled = enabled, role = role, onClick = onClick,
)

/** The one box used for buttons, cards and choices. Strong means filled in. */
@Composable
fun Tile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    enabled: Boolean = true,
    role: Role = Role.Button,
    alignment: Alignment = Alignment.Center,
    sidePadding: Dp = 12.dp,
    content: @Composable (Color) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val ink = when {
        strong -> colors.onPrimary
        enabled -> colors.onSurface
        LocalEink.current -> Color(0xFF8A8A8A)
        else -> colors.onSurfaceVariant
    }
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(Shape)
            .background(if (strong) colors.primary else if (enabled) colors.surface else colors.background)
            .border(BorderStroke(if (LocalEink.current) 1.5.dp else 1.dp, if (strong) colors.primary else colors.outline), Shape)
            .tap(enabled, role, onClick)
            .padding(horizontal = sidePadding, vertical = 8.dp),
        contentAlignment = alignment,
    ) { content(ink) }
}

@Composable
fun TextButton(text: String, modifier: Modifier = Modifier, strong: Boolean = false, onClick: () -> Unit) =
    Tile(onClick, modifier, strong) { ink ->
        Text(text, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }

/** A row of options where exactly one is chosen. */
@Composable
fun <T> Choices(options: List<T>, chosen: T, label: (T) -> String, onChoose: (T) -> Unit) {
    // Four or more options go two by two, so the labels still fit at the largest text size.
    for (row in options.chunked(if (options.size >= 4) 2 else options.size)) Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (option in row) {
            Tile(
                onClick = { onChoose(option) },
                modifier = Modifier.weight(1f).fillMaxHeight().semantics { selected = option == chosen },
                strong = option == chosen,
                role = Role.RadioButton,
            ) { ink -> Text(label(option), color = ink, fontSize = 15.sp, maxLines = 1, softWrap = false) }
        }
        if (options.size >= 4 && row.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
fun Title(text: String, modifier: Modifier = Modifier, size: Int = 24) = Text(
    text, modifier.semantics { heading() },
    fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = size.sp, lineHeight = (size * 1.2).sp,
)

@Composable
fun Note(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) = Text(
    text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp, textAlign = align,
)

/** A message set apart from the rest of the page. */
@Composable
fun Card(title: String, text: String, action: @Composable () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().background(colors.surface, Shape)
            .border(BorderStroke(if (LocalEink.current) 2.5.dp else 2.dp, colors.primary), Shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title.isNotEmpty()) Title(title, size = 20)
        if (text.isNotEmpty()) Text(text, fontSize = 17.sp, lineHeight = 24.sp)
        action()
    }
}
