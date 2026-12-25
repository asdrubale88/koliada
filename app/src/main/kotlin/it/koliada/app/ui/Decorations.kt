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
import androidx.compose.foundation.layout.wrapContentSize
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
    @param:DrawableRes val foot: Int?,
)

internal val Decor.style: DecorStyle
    get() = when (this) {
        Decor.NONE -> DecorStyle(foot = null)
        Decor.STELLA -> DecorStyle(titleEnd = 122.dp, minHeight = 106.dp, foot = R.drawable.deco_didukh)
        Decor.PAGLIA -> DecorStyle(titleEnd = 122.dp, minHeight = 106.dp, foot = R.drawable.deco_didukh)
        Decor.NOTTE -> DecorStyle(titleEnd = 84.dp, titleBottom = 104.dp, foot = R.drawable.deco_rynok)
        Decor.CARTA -> DecorStyle(titleEnd = 66.dp, titleTop = 36.dp, foot = R.drawable.deco_tree)
    }

/** Where the carollers' star hangs in the header: how far from the right edge, how long its thread is and how big it is. */
internal class StarPlace(val end: Dp, val thread: Dp, val radius: Dp)

internal val Decor.starPlace: StarPlace?
    get() = when (this) {
        // Between the two other threads of the picture, which is 154 dp wide and 8 dp from the edge: this one hangs at 68.
        Decor.STELLA -> StarPlace(52.dp, 50.dp, 40.dp)
        Decor.NOTTE -> StarPlace(16.dp, 44.dp, 32.dp)
        else -> null
    }

/** The pictures around the title, without the carollers' star, which turns and is drawn on its own. They fill the header, which reaches under the status bar ([top] tall). */
@Composable
internal fun HeaderArt(decor: Decor, top: Dp, modifier: Modifier = Modifier, swing: Swing? = null) {
    when (decor) {
        Decor.NONE -> Unit
        Decor.STELLA -> Hanging(R.drawable.deco_stella, listOf(Thread(108, 130, 154)), R.drawable.deco_stella_small, Thread(0, 14, 28), top, modifier, swing)
        Decor.PAGLIA -> Hanging(R.drawable.deco_paglia, listOf(Thread(25, 38, 52), Thread(52, 86, 121), Thread(121, 136, 154)), R.drawable.deco_paglia_small, Thread(0, 12, 25), top, modifier, swing)
        // The town is alive: see [CityView].
        Decor.NOTTE -> Unit
        Decor.CARTA -> Box(modifier.fillMaxSize()) {
            Frieze(R.drawable.deco_carta, Modifier.padding(top = top), startAt = (-12).dp)
            Image(painterResource(R.drawable.deco_carta_star), null, Modifier.align(Alignment.TopEnd).padding(top = top).offset((-18).dp, 46.dp).size(50.dp).hung(swing))
        }
    }
}

/** Ornaments on threads, hung from the lower edge of the status bar so that they never cross its icons. */
@Composable
private fun Hanging(@DrawableRes art: Int, threads: List<Thread>, @DrawableRes small: Int, outermost: Thread, top: Dp, modifier: Modifier, swing: Swing?) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // The outermost star would touch the title on a narrow screen or with large text.
        val roomy = maxWidth >= 355.dp && LocalDensity.current.fontScale <= 1.05f
        // The ornaments may be a little taller than the header: they keep their size instead of shrinking into it.
        val place = Modifier.align(Alignment.TopEnd).padding(top = top, end = 8.dp)
            .wrapContentHeight(Alignment.Top, unbounded = true).size(154.dp, 112.dp)
        Box(place) {
            threads.forEach { Hung(art, it, swing) }
            if (roomy) Hung(small, outermost, swing)
        }
    }
}

/** One of the threads of a picture: the strip of it, from [left] to [right], with what hangs at [x]. */
private class Thread(val left: Int, val x: Int, val right: Int)

/** That strip alone, free to swing by itself. */
@Composable
private fun Hung(@DrawableRes art: Int, thread: Thread, swing: Swing?) {
    Box(
        Modifier.offset(thread.left.dp).size((thread.right - thread.left).dp, 112.dp)
            .hung(swing, (thread.x - thread.left).toFloat() / (thread.right - thread.left)).clipToBounds(),
    ) {
        Image(painterResource(art), null, Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).offset((-thread.left).dp).size(154.dp, 112.dp))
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
