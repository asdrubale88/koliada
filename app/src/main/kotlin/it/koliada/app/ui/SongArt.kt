package it.koliada.app.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.koliada.app.R
import it.koliada.app.data.Decor
import kotlin.math.ceil

/** Decorations of the song screen, in the same set the person chose for the library. */

internal val GARLAND = 46.dp
internal val GROUND = 90.dp
private val straw = Color(0xFFE6CC82)
private val red = Color(0xFFD8344A)
private val lights = listOf(Color(0xFFF2C94C), Color(0xFFE4556A), Color(0xFF6FB1F0))

/** A garland along the upper edge of the text, leaving the last [free] of it without pendants. As [lit] goes from 0 to 1 it comes down and its lights turn on one by one. */
@Composable
internal fun Garland(decor: Decor, modifier: Modifier = Modifier, free: Dp = 0.dp, lit: () -> Float = { 1f }) {
    if (decor == Decor.NONE) return
    @Suppress("NAME_SHADOWING") val modifier = modifier.graphicsLayer { translationY = -GARLAND.toPx() * (1 - ease(lit() / .25f)) }
    if (decor == Decor.CARTA) { Frieze(R.drawable.deco_carta, modifier, startAt = (-12).dp); return }
    val star = painterResource(R.drawable.deco_notte_star)
    Canvas(modifier.fillMaxWidth().height(GARLAND).clipToBounds()) {
        val swag = 86.dp.toPx()
        // An odd number, so that no ornament ends up cut by the edges of a phone.
        val count = ceil(size.width / swag).toInt() or 1
        val left = (size.width - count * swag) / 2
        val top = 4.dp.toPx()
        val cord = Path().apply {
            moveTo(left, top)
            repeat(count) { relativeQuadraticTo(swag / 2, 26.dp.toPx(), swag, 0f) }
        }
        drawPath(cord, when (decor) { Decor.NOTTE -> Color(0xFF3D5F8D); Decor.PAGLIA -> Color(0xFFB8923C); else -> Color(0xFF8A7A4A) }, style = Stroke(1.3.dp.toPx()))
        repeat(count) { i ->
            val x = left + i * swag
            if (decor != Decor.PAGLIA) listOf(.2f to 12.4f, .5f to 17f, .8f to 12.4f).forEachIndexed { k, (along, y) ->
                val at = Offset(x + swag * along, y.dp.toPx())
                val color = lights[(i + k) % lights.size]
                val on = ease((lit() - .2f - .55f * (3 * i + k) / (3 * count)) / .25f)
                drawCircle(color.copy(alpha = .18f * on), 7.dp.toPx(), at)
                drawCircle(color.copy(alpha = .15f + .85f * on), 3.dp.toPx(), at)
            }
            if (i > 0 && x < size.width - free.toPx()) when (decor) {
                Decor.STELLA -> {
                    val s = Size(30.dp.toPx(), 37.5.dp.toPx())
                    translate(x - s.width / 2, top + 2.dp.toPx()) { with(star) { draw(s) } }
                }
                Decor.PAGLIA -> if (i % 2 == 1) strawStar(Offset(x, top + 17.dp.toPx())) else octahedron(Offset(x, top), 12.dp.toPx())
                else -> Unit
            }
        }
    }
}

/** An ornament on a thread beside the title. */
@Composable
internal fun HangingOrnament(decor: Decor, modifier: Modifier = Modifier, swing: Swing? = null) {
    when (decor) {
        Decor.NONE -> Unit
        Decor.STELLA, Decor.NOTTE -> Box(modifier.size(76.dp, 88.dp).hung(swing)) {
            Canvas(Modifier.fillMaxSize()) { thread(38.dp.toPx(), 12.dp.toPx()) }
            Image(painterResource(R.drawable.deco_notte_star), null, Modifier.offset(5.dp, 5.dp).size(66.dp, 82.5.dp))
        }
        Decor.PAGLIA -> Canvas(modifier.size(76.dp, 88.dp).hung(swing)) {
            fun at(x: Int, y: Float) = Offset(x.dp.toPx(), y.dp.toPx())
            thread(14.dp.toPx(), 17.dp.toPx())
            strawStar(at(14, 30f))
            thread(48.dp.toPx(), 8.dp.toPx())
            octahedron(at(48, 8f), 13.dp.toPx())
            octahedron(at(35, 23.6f), 6.dp.toPx())
            octahedron(at(61, 23.6f), 6.dp.toPx())
            octahedron(at(48, 39.2f), 7.dp.toPx())
        }
        Decor.CARTA -> Image(painterResource(R.drawable.deco_carta_star), null, modifier.padding(4.dp).size(66.dp).hung(swing))
    }
}

/** The landscape at the foot of the screen, behind the text and faint. The text fades out before reaching it. */
@Composable
internal fun BoxScope.Ground(decor: Decor) {
    if (decor == Decor.NONE) return
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(GROUND).alpha(.6f)) {
        if (decor == Decor.NOTTE) { Frieze(R.drawable.deco_notte, Modifier.align(Alignment.BottomCenter), centered = true); return@Box }
        if (decor != Decor.CARTA) Canvas(Modifier.fillMaxSize()) {
            hill(Color(0xFF294A75), .3f, .58f, .4f, .42f)
            hill(Color(0xFFC9D9EC), .15f, .38f, .26f, .24f)
        }
        val tree = decor == Decor.CARTA
        Image(
            painterResource(if (tree) R.drawable.deco_tree else R.drawable.deco_didukh), null,
            Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = if (tree) 0.dp else 6.dp).height(75.dp),
        )
    }
}

/** A snowy slope as wide as the screen; the heights are shares of the box, from its foot. */
private fun DrawScope.hill(color: Color, left: Float, bend: Float, middle: Float, right: Float) {
    fun y(share: Float) = size.height * (1 - share)
    drawPath(Path().apply {
        moveTo(0f, size.height)
        lineTo(0f, y(left))
        quadraticTo(size.width * .25f, y(bend), size.width * .5f, y(middle))
        quadraticTo(size.width * .75f, y(2 * middle - bend), size.width, y(right))
        lineTo(size.width, size.height)
        close()
    }, color)
}

private fun DrawScope.thread(x: Float, length: Float) = drawLine(Color(0xFF8A7A4A), Offset(x, 0f), Offset(x, length), .8.dp.toPx())

private fun DrawScope.strawStar(at: Offset) {
    repeat(12) {
        rotate(it * 30f, at) { drawLine(straw, at, at.copy(y = at.y - (if (it % 2 == 0) 13 else 9).dp.toPx()), 1.5.dp.toPx(), StrokeCap.Round) }
    }
    drawCircle(red, 5.dp.toPx(), at, style = Stroke(1.3.dp.toPx()))
}

/** A diamond of straw hanging from [at], [s] pixels to each side. */
private fun DrawScope.octahedron(at: Offset, s: Float) {
    fun Path.to(x: Float, y: Float) = lineTo(at.x + x * s, at.y + y * s)
    val shape = Path().apply {
        moveTo(at.x, at.y); to(-1f, 1.2f); to(0f, 2.4f); to(1f, 1.2f); close()
        moveTo(at.x, at.y); to(-.3f, 1.45f); to(0f, 2.4f)
        moveTo(at.x - s, at.y + 1.2f * s); to(-.3f, 1.45f); to(1f, 1.2f)
    }
    drawPath(shape, straw, style = Stroke(1.1.dp.toPx(), join = StrokeJoin.Round))
    drawCircle(red, 1.5.dp.toPx(), at.copy(y = at.y + 2.4f * s))
}
