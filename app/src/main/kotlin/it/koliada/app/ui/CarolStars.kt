package it.koliada.app.ui

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import it.koliada.app.data.CarolStar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * The stars that Ukrainian carollers carry, drawn with the centre at 0,0 and their tips 40 units away. The wheel turns;
 * the hub in the middle, the bells and the ribbons stay upright. None has five points, which there recall the Soviet star.
 */

/** From the centre of a star to its tips, and to the end of its ribbons, in units. */
internal const val STAR_RADIUS = 40f
internal const val RIBBON_END = 54f

private val red = Color(0xFFD8344A)
private val darkRed = Color(0xFFA11F35)
private val yellow = Color(0xFFF2C94C)
private val darkYellow = Color(0xFFC99A24)
private val blue = Color(0xFF4A90D9)
private val green = Color(0xFF3FA66B)
private val cream = Color(0xFFFFF3D0)
private val paper = Color(0xFFF3EEE2)
private val wine = Color(0xFFC22F48)
private val wood = Color(0xFF8A5A2C)
private val strawLight = Color(0xFFE6CC82)
private val strawDark = Color(0xFFB8923C)

private fun polygon(vararg xy: Float) = Path().apply {
    moveTo(xy[0], xy[1])
    for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
    close()
}

/** A point of a star, folded along the middle: one half in the light and one in the shade. */
private class Ray(length: Float, width: Float, base: Float) {
    val light = polygon(0f, -length, -width, -base, 0f, -base + 5)
    val shade = polygon(0f, -length, width, -base, 0f, -base + 5)
}

private fun DrawScope.ray(r: Ray, light: Color, shade: Color) {
    drawPath(r.light, light)
    drawPath(r.shade, shade)
}

/** Draws [draw] [n] times around the centre, the first one [degrees] from the top. */
private inline fun DrawScope.around(n: Int, degrees: Float, draw: DrawScope.(Int) -> Unit) {
    for (i in 0 until n) rotate(degrees + i * 360f / n, Offset.Zero) { draw(i) }
}

private fun DrawScope.dot(color: Color, r: Float, x: Float = 0f, y: Float = 0f, alpha: Float = 1f) = drawCircle(color, r, Offset(x, y), alpha)

private val zvizdaRay = Ray(36f, 6.5f, 15f)
private val innerRay = Ray(29f, 7f, 12f)
private val outerRay = Ray(39f, 6f, 13f)
private val lanternRay = Ray(37f, 8f, 14f)
private val sieveRay = Ray(33f, 6.2f, 18f)
private val petal = polygon(0f, -10f, 2f, -3.5f, 0f, 0f, -2f, -3.5f)
private val fold = polygon(0f, -8f, 3.2f, -3.2f, 0f, 0f, -3.2f, -3.2f)
private val stitch = polygon(0f, -18.4f, 2.1f, -16f, 0f, -13.6f, -2.1f, -16f)
private val frame = Path().apply { moveTo(-8f, -14f); lineTo(0f, -37f); lineTo(8f, -14f); moveTo(0f, -37f); lineTo(0f, -10f) }
private val bell = Path().apply { moveTo(-3.6f, 6.5f); quadraticTo(-2.6f, 0f, 0f, 0f); quadraticTo(2.6f, 0f, 3.6f, 6.5f); close() }
private val backLeaf = leaf(38f)
private val frontLeaf = leaf(33f)

/** A petal of cut paper, with a hole in it. */
private fun leaf(l: Float) = Path().apply {
    fillType = PathFillType.EvenOdd
    moveTo(0f, -4f); lineTo(8f, -l * .52f); lineTo(4.6f, -l); lineTo(-4.6f, -l); lineTo(-8f, -l * .52f); close()
    moveTo(0f, -l * .36f); lineTo(-3.4f, -l * .6f); lineTo(0f, -l * .84f); lineTo(3.4f, -l * .6f); close()
}

/** A light with a soft edge, painted once: afterwards the frames only copy it, at any size. */
internal class Glow(color: Color) {
    val image: Bitmap = ImageBitmap(64, 64).also {
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(64f, 64f)) {
            drawCircle(Brush.radialGradient(0f to color.copy(alpha = .8f), .35f to color.copy(alpha = .33f), 1f to color.copy(alpha = 0f)))
        }
    }.asAndroidBitmap()
}

internal fun DrawScope.halo(glow: Glow, x: Float, y: Float, r: Float, alpha: Float) {
    if (alpha <= .01f) return
    val tools = TOOLS.get()!!
    tools.paint.alpha = (alpha * 255).toInt().coerceAtMost(255)
    tools.paint.colorFilter = null
    tools.box.set(x - r, y - r, x + r, y + r)
    drawContext.canvas.nativeCanvas.drawBitmap(glow.image, null, tools.box, tools.paint)
}

private val candle = Glow(Color(0xFFFFCF5A))
private val panes = listOf(Color(0xFFFFD76A) to Color(0xFFF08A35), Color(0xFFFF8496) to Color(0xFFCF2F49), Color(0xFF8FE3B4) to Color(0xFF2F9A65), Color(0xFF9FD0FF) to Color(0xFF3A7FD0))
private val sieve = listOf(green to Color(0xFF28784A), red to darkRed, yellow to darkYellow)

/** The ring of straw is slightly wavy. */
private fun ring(r: Float) = Path().apply {
    for (i in 0..16) {
        val t = i * PI.toFloat() / 8
        val q = r + if (i % 2 == 1) 2.4f else 0f
        if (i == 0) moveTo(0f, -q) else lineTo(sin(t) * q, -cos(t) * q)
    }
}

private val rings = listOf(ring(9f), ring(19f))

/** A part of a wheel, ready to be turned: by [pace] times as much as the wheel, starting from [from] degrees. */
private class Turning(val pace: Float = 1f, val from: Float = 0f, paint: DrawScope.() -> Unit) { val sprite = Sprite(-43f, -43f, 86f, 86f, paint = paint) }

private val wheels: Map<CarolStar, List<Turning>> = mapOf(
    CarolStar.ZVIZDA to listOf(
        Turning {
            around(8, 0f) { i ->
                val gold = i % 2 == 1
                ray(zvizdaRay, if (gold) yellow else red, if (gold) darkYellow else darkRed)
                dot(if (gold) red else cream, 2.6f, y = -37f)
            }
            dot(yellow, 15.5f)
        },
    ),
    CarolStar.WHEELS to listOf(
        Turning(-.7f, 22.5f) { around(8, 0f) { ray(outerRay, blue, Color(0xFF2A5F9E)); dot(Color(0xFFEAF0F8), 1.9f, y = -38f) } },
        Turning {
            around(8, 0f) { i -> if (i % 2 == 1) ray(innerRay, yellow, darkYellow) else ray(innerRay, Color(0xFFE85D9A), Color(0xFFAE3468)) }
            around(16, 0f) { dot(cream, 1.6f, y = -15f) }
        },
    ),
    CarolStar.LANTERN to listOf(
        Turning {
            around(8, 0f) { i ->
                val (light, shade) = panes[i % 4]
                ray(lanternRay, light, shade)
                drawPath(frame, Color(0xFF5A3518), style = Stroke(1.1f, join = StrokeJoin.Round))
            }
            dot(Color(0xFF5A3518), 16f)
        },
    ),
    CarolStar.SIEVE to listOf(
        Turning {
            around(12, 0f) { i -> val (light, shade) = sieve[i % 3]; ray(sieveRay, light, shade) }
            dot(wood, 21f)
            dot(Color(0xFFF6EBD2), 19f)
            around(12, 0f) { drawPath(stitch, red) }
        },
    ),
    CarolStar.STRAW to listOf(
        Turning {
            around(16, 0f) { i ->
                val long = i % 2 == 0
                val l = if (long) 38f else 27f
                val color = if (long) strawLight else strawDark
                drawLine(color, Offset.Zero, Offset(0f, -l), 2f, StrokeCap.Round)
                for (side in -1..1 step 2) drawLine(color, Offset(0f, -l + 9), Offset(4f * side, -l + 1), 1.3f, StrokeCap.Round)
            }
            rings.forEach { drawPath(it, red, style = Stroke(1.6f)) }
        },
    ),
    CarolStar.PAPER to listOf(Turning(-.6f, 22.5f) { around(8, 0f) { drawPath(backLeaf, wine) } }, Turning { around(8, 0f) { drawPath(frontLeaf, paper) } }),
)

private fun DrawScope.wheel(star: CarolStar, degrees: Float, speed: Float, time: Float, alpha: Float) {
    if (star == CarolStar.LANTERN) halo(candle, 0f, 0f, 49f, alpha * (.82f + .09f * sin(time * 9) + .05f * sin(time * 23)))
    for (part in wheels.getValue(star)) rotate(part.from + degrees * part.pace, Offset.Zero) { copy(part.sprite, alpha) }
    // The bells hang from the tips and always point down.
    if (star == CarolStar.SIEVE) for (i in 0 until 6) {
        val t = (degrees + i * 60) * PI.toFloat() / 180
        val sway = (speed * .12f).coerceIn(-1f, 1f) + sin(time * 4 + i * 2) * .12f
        translate(sin(t) * 33, -cos(t) * 33) {
            rotate(sway * 57.3f, Offset.Zero) { drawPath(bell, Color(0xFFFFD95E), alpha); dot(wood, 1.3f, -sway * 2, 7.2f, alpha) }
        }
    }
}

private val hubs: Map<CarolStar, Sprite> = CarolStar.entries.associateWith { star ->
    Sprite(-16f, -16f, 32f, 32f) {
        when (star) {
            CarolStar.ZVIZDA -> { dot(Color(0xFF2F6FC0), 13f); around(8, 0f) { drawPath(petal, cream) }; dot(red, 2f) }
            CarolStar.WHEELS -> { dot(cream, 11.5f); dot(wine, 9.5f); around(4, 0f) { drawPath(fold, cream) }; dot(yellow, 1.8f) }
            CarolStar.LANTERN -> { dot(Color(0xFFFFB347), 14.5f); dot(Color(0xFFFFD98A), 11f); drawRect(Color(0xFFF7F0DF), Offset(-2.6f, 2f), Size(5.2f, 11f)) }
            CarolStar.SIEVE -> {
                dot(Color(0xFF23508C), 12f)
                around(8, 0f) { i -> drawOval(if (i % 2 == 1) yellow else Color.White, Offset(-1.7f, -10f), Size(3.4f, 7.2f)) }
                dot(red, 2.6f)
            }
            CarolStar.STRAW -> { dot(red, 4.4f); dot(cream, 2f) }
            CarolStar.PAPER -> { dot(paper, 5f); dot(wine, 2.4f) }
        }
    }
}

private fun DrawScope.hub(star: CarolStar, time: Float) {
    copy(hubs.getValue(star))
    if (star != CarolStar.LANTERN) return
    val lean = sin(time * 11) * .6f + sin(time * 7.3f) * .5f
    fun flame(top: Float, side: Float, x: Float) = Path().apply { moveTo(x, top); quadraticTo(side, -1f, 0f, 2f); quadraticTo(-side, -1f, x, top); close() }
    drawPath(flame(-11f, 5f, lean), Color(0xFFFF7A2A))
    drawPath(flame(-6f, 2.4f, lean * .6f), Color(0xFFFFF6C8))
}

/** The star alone, small, on the pole of a caroller. */
private val heads: Map<CarolStar, Sprite> = CarolStar.entries.associateWith { star -> Sprite(-8f, -8f, 16f, 16f) { scale(HEAD, Offset.Zero) { wheel(star, 0f, 0f, 0f, 1f); hub(star, 0f) } } }
private const val HEAD = .17f

private val ribbonColors = mapOf(
    CarolStar.ZVIZDA to listOf(red, yellow, blue, green), CarolStar.WHEELS to listOf(Color(0xFFE85D9A), yellow, blue),
    CarolStar.LANTERN to listOf(red, yellow), CarolStar.SIEVE to listOf(red, yellow, blue, green),
    CarolStar.STRAW to listOf(red, strawLight), CarolStar.PAPER to listOf(paper, red, paper),
)

/** They hang from the hub, and the turning wheel drags them along. */
private fun DrawScope.ribbons(star: CarolStar, speed: Float, time: Float, path: Path) {
    val colors = ribbonColors.getValue(star)
    colors.forEachIndexed { i, color ->
        val x = (i - (colors.size - 1) / 2f) * 6
        val pull = (speed * 1.1f).coerceIn(-16f, 16f) + sin(time * 2.1f + i * .9f) * 2.2f
        path.rewind()
        path.moveTo(x, 16f)
        path.cubicTo(x - 2, 28f, x + pull * .35f + 3, 34f, x * 1.35f + pull + sin(time * 3 + i) * 1.2f, RIBBON_END - 2 - abs(pull) * .35f - if (i % 3 == 0) 0 else 5)
        drawPath(path, color, style = Stroke(2.6f, cap = StrokeCap.Round))
    }
}

/** Paints ahead of time what the frames will copy: all of [star], and the small star of the carollers. */
internal fun prepareStar(star: CarolStar, density: Float) {
    wheels.getValue(star).forEach { it.sprite.prepare(density) }
    hubs.getValue(star).prepare(density)
    heads.getValue(star).prepare(density)
}

internal fun DrawScope.starHead(star: CarolStar, degrees: Float) = rotate(degrees, Offset.Zero) { copy(heads.getValue(star)) }

/** The whole star. [speed] is in radians per second; over a certain speed the wheel leaves a trail behind. */
internal fun DrawScope.carolStar(star: CarolStar, degrees: Float, speed: Float, time: Float, ribbon: Path) {
    ribbons(star, speed, time, ribbon)
    if (abs(speed) > 7) {
        for (n in 3 downTo 1) wheel(star, degrees - speed * .011f * n * 57.3f, speed, time, .3f)
        wheel(star, degrees, speed, time, .75f)
    } else wheel(star, degrees, speed, time, 1f)
    hub(star, time)
}
