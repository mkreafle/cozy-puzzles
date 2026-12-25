package app.cozypuzzles.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import app.cozypuzzles.engine.ArtStroke

/** Line art from tools/scenes, ready to draw. */
class DrawnStroke(val kind: Char, val path: Path, val tint: Int?)

fun parseArt(art: List<ArtStroke>) = art.map { DrawnStroke(it.kind, PathParser().parsePathString(it.path).toPath(), it.tint) }

/** Tints are null on e-ink, where shapes with their own tint are left white. */
class Pens(val ink: Color, val paper: Color, val tints: List<Color>?)

fun DrawScope.drawArt(art: List<DrawnStroke>, tint: Color, line: Float, pens: Pens) {
    for (stroke in art) {
        val fill = when (stroke.kind) {
            'b' -> if (stroke.tint == null) tint else pens.tints?.get(stroke.tint) ?: pens.paper
            'w' -> pens.paper
            'k' -> pens.ink
            else -> null
        }
        if (fill != null) drawPath(stroke.path, fill, style = Fill)
        drawPath(stroke.path, pens.ink, style = Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
