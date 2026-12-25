package it.koliada.app.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import it.koliada.app.data.CarolStar
import it.koliada.app.data.RowIdea
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/* How the row of houses of Rynok.kt looks. */

private val white = Color(0xFFF1F6FC)
private val dark = Color(0xFF3A2430)
private val litPane = Color(0xFFFFE39A)
private val brightPane = Color(0xFFFFF6D8)
private val unlitPane = Color(0xFF2A3A55)
private val scarlet = Color(0xFFD8344A)
private val yellow = Color(0xFFF2C94C)
private val leaf = Color(0xFF3FA66B)
private val china = Color(0xFFF3EEE2)
private val fronts = listOf(0xFFB8505A, 0xFFD9A84A, 0xFF4F8A74, 0xFF5C7FB8, 0xFFC7825A, 0xFF8A6BA3).map { Color(it) }

/** The row is seen about this much bigger than it is drawn. */
private const val DETAIL = 1.4f

private fun RowHouse.walls() = walls ?: Sprite(x - 2, top - 5, width + 4, GROUND_Y - top + 5, DETAIL) {
    val r = x + width
    box(x + width * .7f, top - 1, 5f, 16f, dark)
    box(x + width * .7f - .8f, top - 2.5f, 6.6f, 2.6f, white)
    if (steps) poly(fronts[color], x, GROUND_Y, x, eave, x + 7, eave, x + 7, eave - 9, x + 14, eave - 9, x + 14, top, r - 14, top, r - 14, eave - 9, r - 7, eave - 9, r - 7, eave, r, eave, r, GROUND_Y)
    else poly(fronts[color], x, GROUND_Y, x, eave, middle, top, r, eave, r, GROUND_Y)
    for (p in panes) drawRoundRect(unlitPane, Offset(p.x - 3, p.y - 4.25f), Size(6f, 8.5f), CornerRadius(1f))
}.also { walls = it }

private fun RowHouse.roof() = roof ?: Sprite(x - 2, top - 5, width + 4, eave - top + 8, DETAIL) {
    val r = x + width
    curve(white, 3.5f) {
        if (steps) for ((a, b, y) in listOf(Triple(x + 1, x + 6, eave - 1), Triple(x + 8, x + 13, eave - 10), Triple(x + 15, r - 15, top - 1), Triple(r - 13, r - 8, eave - 10), Triple(r - 6, r - 1, eave - 1))) { moveTo(a, y); lineTo(b, y) }
        else { moveTo(x + 1, eave - 1); lineTo(middle, top); lineTo(r - 1, eave - 1) }
    }
}.also { roof = it }

/** Paints ahead of time all that the frames will copy. */
internal fun prepare(row: Rynok, density: Float) {
    for (h in row.houses) { h.walls().prepare(density); h.roof().prepare(density) }
    if (row.idea == RowIdea.SUPPER) dishes.forEach { it.picture.prepare(density) }
}

/** The houses and the snow they stand on. */
internal fun DrawScope.row(row: Rynok) {
    if (row.star > 0) {
        val k = ease(row.star)
        val y = 60 + (Rynok.STAR_Y - 60) * k
        halo(warm, Rynok.STAR_X, y, 42f, k)
        translate(Rynok.STAR_X, y) { rotate(row.time * 46, Offset.Zero) { for (i in 0 until 8) rotate(i * 45f, Offset.Zero) { poly(if (i % 2 == 1) yellow else scarlet, 0f, -16f * k, -3.2f * k, -6.4f * k, 0f, 0f, 3.2f * k, -6.4f * k) } }; disc(0f, 0f, 5.4f * k, Color(0xFF2F6FC0)); disc(0f, 0f, 2.2f * k, brightPane) }
    }
    val canvas = drawContext.canvas
    for (h in row.houses) {
        canvas.save()
        canvas.translate(h.middle, GROUND_Y)
        canvas.scale(1 + h.squash * .5f, 1 - h.squash)
        canvas.skew(-h.lean, 0f)
        canvas.translate(-h.middle, -GROUND_Y)
        house(h, row)
        canvas.restore()
    }
    line(4f, 98.5f, 270f, 98.5f, white, 5f)
}

private fun DrawScope.house(h: RowHouse, row: Rynok) {
    val curious = row.idea == RowIdea.CURIOUS
    copy(h.walls())
    for ((k, p) in h.panes.withIndex()) {
        if (curious && (k == 0 || k == 2)) continue
        val l = maxOf(p.level, p.flash).coerceAtMost(1f)
        if (l > .02f) {
            halo(warm, p.x, p.y, 10 + 6 * p.flash, l * .5f)
            drawRoundRect(if (p.flash > .3f) brightPane else litPane, Offset(p.x - 3, p.y - 4.25f), Size(6f, 8.5f), CornerRadius(1f), alpha = l)
        }
        if (p.open) for (s in 0..1) { val x = if (s == 0) p.x - 6 else p.x + 3.4f; box(x, p.y - 4.6f, 2.6f, 9.2f, china); box(x + .8f, p.y - 1.2f, 1f, 2.4f, scarlet) }
    }
    if (curious) face(h, row) else {
        val k = doorOpen(h)
        halo(warm, h.middle, 88f, 18f, k)
        curveFill(if (k > .05f) Color(0xFFFFD98A) else dark, h.middle)
    }
    copy(h.roof(), .12f + .88f * h.snow)
}

private fun doorOpen(h: RowHouse) = if (h.door <= 0) 0f else ease(minOf(1f, h.door * 3, (Rynok.DOOR_S - h.door) * 3))

private fun DrawScope.curveFill(color: Color, m: Float) {
    box(m - 4.5f, 84f, 9f, 12f, color)
    drawArc(color, 180f, 180f, true, Offset(m - 4.5f, 80.8f), Size(9f, 6.6f))
}

/** Two windows are the eyes and the door is the mouth. */
private fun DrawScope.face(h: RowHouse, row: Rynok) {
    val o = h.surprise
    if (o > .05f) { oval(h.middle, 88 - o, 4.6f + o * 1.4f, 3 + o * 4.5f, dark); oval(h.middle, 90f, 1 + 2.6f * o, 1.6f * o, Color(0xFFFF9FAE)) }
    else drawArc(dark, 0f, 180f, true, Offset(h.middle - 4.6f, 85f), Size(9.2f, 6f))
    for (k in 0..2 step 2) {
        val p = h.panes[k]
        val r = 5.4f + o * 1.2f
        var dx = row.lookX - p.x
        var dy = row.lookY - p.y
        // With nobody there they look around.
        if (row.looking <= 0) { dx = sin(row.time * .5f + h.i) * 30; dy = 8f }
        val far = hypot(dx, dy).coerceAtLeast(1f)
        val m = minOf(2.6f, far * .1f) / far
        scale(1f, if (h.blink < 0) .12f else 1f, Offset(p.x, p.y)) {
            disc(p.x, p.y, r, brightPane)
            disc(p.x + dx * m, p.y + dy * m, 2.7f + o * .5f, Color(0xFF22304A))
            disc(p.x + dx * m + 1, p.y + dy * m - 1, .8f, Color.White)
        }
    }
    for (s in -1..1 step 2) oval(h.middle + s * h.width * .33f, h.panes[0].y + 10, 3f, 1.8f, Color(0x59FFB4B4))
}

private fun DrawScope.oval(x: Float, y: Float, rx: Float, ry: Float, color: Color) = drawOval(color, Offset(x - rx, y - ry), Size(2 * rx, 2 * ry))

/** Who is in the street and on the roofs, and all that flies about. */
internal fun DrawScope.rowFolk(row: Rynok, star: CarolStar) {
    val t = row.time
    if (row.idea != RowIdea.SUPPER) cat(row.cat, t)
    when (row.idea) {
        RowIdea.CURIOUS -> if (row.snowman > 0) translate(Rynok.SNOWMAN_X, -1f) { scale(.8f, Offset(0f, 103f)) { snowman(row.snowman, 0f, t) } }
        RowIdea.SUPPER -> candles(row)
        RowIdea.CAROLS -> {
            for (h in row.houses) {
                disc(h.middle, 114f, 1.8f, if (h.i in row.visited) yellow else Color(0xFF2B4466))
                val k = doorOpen(h)
                if (k > 0) translate(h.middle, GROUND_Y + 2 * k) { scale(k.coerceAtLeast(.01f), Offset.Zero) { person(if (h.i % 2 == 1) childSprite else grandmotherSprite, abs(sin(t * 6)) * 1.6f, 0f) } }
            }
            translate(row.carollers.x, 103f) { scale(1.2f, Offset.Zero) { carolGroup(row.carollers, star, t) } }
        }
    }
    for (b in row.balls) disc(b.x0 + (b.target.middle - b.x0) * b.t, 98 + (b.target.top - 78) * b.t - 90 * b.t * (1 - b.t), 2.6f, Color.White)
    for (p in row.specks) speck(p, t)
    row.served?.let { served(it) }
}

private fun DrawScope.candles(row: Rynok) {
    for (i in 0 until Rynok.DISHES) {
        val x = 27f + i * 20
        val on = i < row.found.size
        box(x - 1.2f, 107f, 2.4f, 8f, if (on) brightPane else Color(0xFF31496B))
        if (on) { halo(warm, x, 104.5f, 10f, .8f + .2f * sin(row.time * 9 + i * 2)); oval(x + sin(row.time * 8 + i) * .3f, 104.4f, 1.3f, 2.4f, Color(0xFFFFB347)) }
    }
}

// --- The twelve dishes of Christmas Eve ---

private class Dish(val name: String, val italian: String, paint: DrawScope.() -> Unit) { val picture = Sprite(-15f, -14f, 30f, 26f, 1.8f, paint) }

private fun DrawScope.bowl(inside: Color, vararg bits: Triple<Float, Float, Color>, r: Float = 1.6f) {
    oval(0f, -1f, 11f, 3.6f, inside)
    for ((x, y, c) in bits) disc(x, y - 1, r, c)
    curveBowl()
    curve(yellow, 1.1f) { moveTo(-7f, 5.8f); for (i in 1..7) lineTo(-7f + 2 * i, if (i % 2 == 1) 3.8f else 5.8f) }
}

private fun DrawScope.curveBowl() {
    val p = TOOLS.get()!!.pen
    p.rewind()
    p.moveTo(-12f, -1f); p.quadraticTo(-10f, 10f, 0f, 10f); p.quadraticTo(10f, 10f, 12f, -1f); p.quadraticTo(0f, 5f, -12f, -1f)
    drawPath(p, Color(0xFF9A4A2C))
}

private fun DrawScope.plate(food: DrawScope.() -> Unit) {
    oval(0f, 5f, 14f, 4.4f, china)
    drawOval(Color(0xFF4A90D9), Offset(-11f, 2f), Size(22f, 6f), style = Stroke(1f))
    food()
}

private fun c(argb: Long) = Color(argb)
private fun bit(x: Float, y: Float, argb: Long) = Triple(x, y, Color(argb))

private val dishes = listOf(
    Dish("Кутя", "kutia, grano e papavero") { bowl(c(0xFFD9B65C), bit(-6f, 0f, 0xFF33241C), bit(-2f, -1f, 0xFF33241C), bit(3f, 1f, 0xFF33241C), bit(6f, -1f, 0xFF33241C), bit(0f, 1f, 0xFFFFF0C4), bit(-4f, 1f, 0xFFFFF0C4), r = 1.2f) },
    Dish("Борщ", "borsc con i ravioletti") { bowl(c(0xFFB3213C), bit(-6f, 0f, 0xFFF6EBD2), bit(-1f, 1f, 0xFFF6EBD2), bit(4f, -.6f, 0xFFF6EBD2), r = 1.9f); disc(7.5f, -.6f, 1f, leaf); disc(-3f, -2.4f, .9f, leaf); disc(1.4f, -2.4f, .9f, leaf) },
    Dish("Вареники", "varenyky, ravioli") { plate { for ((x, y) in listOf(-6f to 3f, 5f to 3f, -1f to 0f)) { dome(x, y + 1, 5f, c(0xFFF6E6BF)); for (i in -2..2) disc(x + i * 2, y + 1, .8f, c(0xFFD9BD84)) } } },
    Dish("Голубці", "involtini di cavolo") { plate { oval(-5f, 2f, 5f, 3.2f, c(0xFF8FB86A)); oval(5f, 2f, 5f, 3.2f, c(0xFF7AA758)); oval(0f, -1f, 5f, 3.2f, c(0xFFA5C97E)) } },
    Dish("Риба", "pesce") { plate { oval(0f, 1f, 9f, 3.8f, c(0xFF9DB7CC)); poly(c(0xFF9DB7CC), 7f, 1f, 13f, -3f, 13f, 5f); disc(-5f, 0f, .9f, c(0xFF111122)) } },
    Dish("Пампушки", "pampushky, bomboloni") { plate { for ((x, y) in listOf(-6f to 2f, 5f to 2f, 0f to -2f)) { oval(x, y, 4.6f, 4f, c(0xFFD9963F)); oval(x - .6f, y - 1.4f, 3f, 1.8f, c(0xFFFFF3D8)) } } },
    Dish("Гриби", "funghi") { bowl(c(0xFF6B4A33), bit(-5f, -1f, 0xFFC79A6B), bit(1f, 0f, 0xFFD9B083), bit(6f, -1f, 0xFFC79A6B), r = 2.4f) },
    Dish("Квасоля", "fagioli") { bowl(c(0xFF7A2F2A), bit(-6f, 0f, 0xFFC26A55), bit(-2f, -1f, 0xFFA84A3D), bit(2f, .8f, 0xFFC26A55), bit(6f, -.6f, 0xFFA84A3D)) },
    Dish("Капуста", "cavolo stufato") { bowl(c(0xFFCDD58C), bit(-6f, -1f, 0xFFF0F3C3), bit(-1f, 1f, 0xFFA9B765), bit(4f, -1f, 0xFFF0F3C3), bit(7f, 0f, 0xFFE08A3C)) },
    Dish("Картопля", "patate all'aneto") { plate { for ((x, y) in listOf(-6f to 2f, 1f to 1f, 7f to 3f, -2f to -2f)) { oval(x, y, 4f, 3.2f, c(0xFFECC668)); disc(x + 1, y - 1, .7f, leaf) } } },
    Dish("Калач", "kolach, pane intrecciato") {
        plate {
            drawOval(c(0xFFC98435), Offset(-7f, -4.4f), Size(14f, 8.8f), style = Stroke(5f))
            for (i in 0..8) oval(cos(i * .7f) * 7, sin(i * .7f) * 4.4f, 1.1f, .8f, c(0xFFF0C070))
            box(-1.2f, -9f, 2.4f, 9f, brightPane); oval(0f, -11f, 1.4f, 2.4f, c(0xFFFFB347))
        }
    },
    Dish("Узвар", "uzvar, frutta cotta da bere") {
        box(-6f, -9f, 12f, 18f, Color(0x55E9F1FB)); box(-5f, -5f, 10f, 13f, c(0xFFA8552C)); disc(-1.6f, 3f, 2.2f, c(0xFFD98C4A)); disc(2f, 0f, 1.8f, c(0xFF7A2F2A))
        drawRect(white, Offset(-6f, -9f), Size(12f, 18f), style = Stroke(1.3f)); drawArc(white, -80f, 160f, false, Offset(3f, -4f), Size(8f, 8f), style = Stroke(1.3f))
    },
)

private fun pen(size: Float, bold: Boolean, outline: Boolean, color: Color) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    textSize = size
    typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    this.color = color.toArgb()
    if (outline) { style = Paint.Style.STROKE; strokeWidth = 3f; strokeJoin = Paint.Join.ROUND }
}
private val namePens = listOf(pen(10f, true, true, K.bg), pen(10f, true, false, Color.White))
private val italianPens = listOf(pen(8.8f, false, true, K.bg), pen(8.8f, false, false, yellow))

/** Out of its window, the dish rises over the roofs and tells its name. */
private fun DrawScope.served(s: Served) {
    val k = ease(minOf(1f, s.t * 3, (Rynok.SERVED_S - s.t) * 3))
    if (k <= 0) return
    val y = s.y + (14 - s.y) * ease(s.t * 2)
    val dish = dishes[s.dish]
    translate(s.x, y) {
        scale(.4f + .6f * k, Offset.Zero) {
            halo(warm, 0f, 0f, 32f, .9f * k)
            scale(1.2f, Offset.Zero) { copy(dish.picture, k) }
            val canvas = drawContext.canvas.nativeCanvas
            for (p in namePens) { p.alpha = (255 * k).toInt(); canvas.drawText(dish.name, 0f, -27.5f, p) }
            for (p in italianPens) { p.alpha = (255 * k).toInt(); canvas.drawText(dish.italian, 0f, -17f, p) }
        }
    }
}
