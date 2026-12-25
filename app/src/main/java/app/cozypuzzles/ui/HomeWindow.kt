package app.cozypuzzles.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.cozypuzzles.content.Dressing
import app.cozypuzzles.engine.ArtStroke
import app.cozypuzzles.engine.SceneBook

private val FRAME = parseArt(listOf(ArtStroke('l', "M60 24 H940 V250 H60Z M353 24 V250 M647 24 V250")))
private val CURTAINS = parseArt(
    listOf(
        ArtStroke('b', "M34 18 H186 C190 110 160 180 92 236 H34Z M966 18 H814 C810 110 840 180 908 236 H966Z"),
        ArtStroke('l', "M78 18 C82 100 74 170 58 232 M130 18 C132 110 112 176 76 234 M922 18 C918 100 926 170 942 232 M870 18 C868 110 888 176 924 234"),
        ArtStroke('w', "M14 6 H986 V20 H14Z M14 266 H986 V286 H14Z"),
    )
)

/** A window with a view and a few things on the sill. It is a still picture, drawn once. */
@Composable
fun HomeWindow(book: SceneBook, dressing: Dressing) {
    val eink = LocalEink.current
    val colors = MaterialTheme.colorScheme
    val tints = LocalMarkers.current
    val view = book.windows.getValue(dressing.view)
    val outside = remember(dressing.view) { parseArt(view.art) }
    val garland = remember(dressing.garland) { dressing.garland?.let { parseArt(book.windows.getValue(it).art) } }
    val sill = remember(dressing.sill) { dressing.sill.map { id -> book.objects.getValue(id).let { it to parseArt(it.art) } } }
    Canvas(Modifier.fillMaxWidth().aspectRatio(1000f / 290f).semantics { contentDescription = "Window: ${dressing.view}" }) {
        val unit = size.width / 1000f
        val pens = Pens(colors.onSurface, colors.surface, if (eink) null else tints)
        val cloth = if (eink) colors.surface else colors.outline
        withTransform({ scale(unit, unit, Offset.Zero) }) {
            drawRect(colors.surface, Offset(60f, 24f), Size(880f, 226f))
            if (!eink) view.sky?.let { drawRect(tints[it].copy(alpha = 0.45f), Offset(60f, 24f), Size(880f, 226f)) }
            clipRect(60f, 24f, 940f, 250f) { drawArt(outside, colors.surface, 3f, pens) }
            drawArt(FRAME, cloth, 4f, pens)
            garland?.let { drawArt(it, colors.surface, 3f, pens) }
            drawArt(CURTAINS, cloth, 3f, pens)
            sill.forEachIndexed { i, (thing, art) ->
                val height = 104f * thing.size.coerceAtMost(1.15f)
                val scale = height / thing.height
                val center = 210f + 580f * (i + 0.5f) / sill.size
                withTransform({
                    translate(center - thing.width * scale / 2, 268f - height)
                    scale(scale, scale, Offset.Zero)
                }) { drawArt(art, if (eink) colors.surface else tints[thing.tint], 3f / scale, pens) }
            }
        }
    }
}
