package it.koliada.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.koliada.app.R
import it.koliada.app.data.Decor

/** What a set of decorations changes in the library, besides the pictures around the title. */
internal class DecorStyle(
    /** Room for the pictures over, under and beside the title. */
    val titleTop: Dp = 0.dp,
    val titleBottom: Dp = 0.dp,
    val titleEnd: Dp = 0.dp,
    val minHeight: Dp = 0.dp,
    @param:DrawableRes val star: Int,
    @param:DrawableRes val foot: Int?,
)

internal val Decor.style: DecorStyle
    get() = when (this) {
        Decor.NONE -> DecorStyle(star = R.drawable.ph_star_fill, foot = null)
        Decor.STELLA -> DecorStyle(titleEnd = 122.dp, minHeight = 106.dp, star = R.drawable.ic_star_stella, foot = R.drawable.deco_didukh)
        Decor.PAGLIA -> DecorStyle(titleEnd = 122.dp, minHeight = 106.dp, star = R.drawable.ic_star_paglia, foot = R.drawable.deco_didukh)
        Decor.NOTTE -> DecorStyle(titleEnd = 66.dp, titleBottom = 64.dp, star = R.drawable.ic_star_stella, foot = R.drawable.deco_rynok)
        Decor.CARTA -> DecorStyle(titleEnd = 66.dp, titleTop = 36.dp, star = R.drawable.ic_star_carta, foot = R.drawable.deco_tree)
    }

/** The pictures around the title. They fill the header, which reaches under the status bar ([top] tall). */
@Composable
internal fun HeaderArt(decor: Decor, top: Dp, modifier: Modifier = Modifier) {
    when (decor) {
        Decor.NONE -> Unit
        Decor.STELLA -> Hanging(R.drawable.deco_stella, R.drawable.deco_stella_small, top, modifier)
        Decor.PAGLIA -> Hanging(R.drawable.deco_paglia, R.drawable.deco_paglia_small, top, modifier)
        Decor.NOTTE -> Box(modifier.fillMaxSize()) {
            Frieze(R.drawable.deco_notte, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp), centered = true)
            Image(painterResource(R.drawable.deco_notte_star), null, Modifier.align(Alignment.TopEnd).padding(top = top).offset((-16).dp, 2.dp).size(56.dp, 70.dp))
        }
        Decor.CARTA -> Box(modifier.fillMaxSize()) {
            Frieze(R.drawable.deco_carta, Modifier.padding(top = top), startAt = (-12).dp)
            Image(painterResource(R.drawable.deco_carta_star), null, Modifier.align(Alignment.TopEnd).padding(top = top).offset((-18).dp, 46.dp).size(50.dp))
        }
    }
}

/** Ornaments on threads, hung from the lower edge of the status bar so that they never cross its icons. */
@Composable
private fun Hanging(@DrawableRes art: Int, @DrawableRes small: Int, top: Dp, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // The outermost star would touch the title on a narrow screen or with large text.
        val roomy = maxWidth >= 355.dp && LocalDensity.current.fontScale <= 1.05f
        // The ornaments may be a little taller than the header: they keep their size instead of shrinking into it.
        val place = Modifier.align(Alignment.TopEnd).padding(top = top, end = 8.dp)
            .wrapContentHeight(Alignment.Top, unbounded = true).size(154.dp, 112.dp)
        Image(painterResource(art), null, place)
        if (roomy) Image(painterResource(small), null, place)
    }
}

/** A strip as wide as the screen: the picture keeps its size and repeats where the screen is wider. */
@Composable
internal fun Frieze(@DrawableRes id: Int, modifier: Modifier, startAt: Dp = 0.dp, centered: Boolean = false) {
    val art = painterResource(id)
    val h = with(LocalDensity.current) { art.intrinsicSize.height.toDp() }
    Canvas(modifier.fillMaxWidth().height(h).clipToBounds()) {
        val tile: Size = art.intrinsicSize
        var x = if (centered) (size.width - tile.width) / 2 else startAt.toPx()
        while (x > 0) x -= tile.width
        while (x < size.width) {
            translate(left = x) { with(art) { draw(tile) } }
            x += tile.width
        }
    }
}
