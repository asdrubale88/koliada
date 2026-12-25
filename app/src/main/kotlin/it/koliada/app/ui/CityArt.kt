package it.koliada.app.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import it.koliada.app.data.CarolStar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/* How the town of City.kt looks. Everything is in dp: the canvas is scaled before coming here. */

private val snowWhite = Color(0xFFE9F1FB)
private val ink = Color(0xFF0B1628)
private val black = Color(0xFF04090F)
private val skin = Color(0xFFF3C9A5)
private val red = Color(0xFFD8344A)
private val wine = Color(0xFFC22F48)
private val gold = Color(0xFFF2C94C)
private val pale = Color(0xFFFFE39A)
private val green = Color(0xFF3FA66B)
private val blue = Color(0xFF4A90D9)
private val cream = Color(0xFFF6EBD2)
private val wood = Color(0xFF6D4930)
private val fur = Color(0xFFEFE6D4)
private val wheat = Color(0xFFD9B65C)

internal val warm = Glow(Color(0xFFFFCF5A))
private val moonlight = Glow(Color.White)
private val haze = Glow(Color(0xFFC9D9EC))

private val houseColors = listOf(0xFF1D3860, 0xFF21406B, 0xFF1D3860, 0xFF2D3D66, 0xFF3A3A60, 0xFF45365A, 0xFF27495A).map { Color(it) }
private val paneColors = listOf(0xFFFFD45E, 0xFFFFD45E, 0xFFFFE39A, 0xFFFFB454).map { Color(it) }
private val coats = listOf(red, gold, green)

private fun path(d: String) = PathParser().parsePathString(d).toPath()

/** The pictures of a building: [body], the snow on it, and how far left of its own zero they were drawn. */
internal class BuildingLook(val body: Path, val snow: Path, val zero: Float) {
    /** Everything but the snow and the lights, and the snow alone. */
    var walls: Sprite? = null
    var roof: Sprite? = null
}

private fun sightLook(kind: Kind) = SIGHTS.getValue(kind).let { BuildingLook(it.body, it.snow, it.zero) }

private val SIGHTS = mapOf(
    Kind.DOMINICANS to BuildingLook(path("M88 87V56H94V50Q94 34 112 32V26H116V32Q134 34 134 50V56H140V87Z"), path("M96 43Q101 33 114 32Q127 33 132 43M89 56H94M134 56H139"), 88f),
    Kind.TOWN_HALL to BuildingLook(path("M178 87V60H190V18H188V14H192V10H199.3V0H200.7V10H208V14H212V18H210V60H224V87Z"), path("M192 10H208M179 60H190M210 60H223"), 178f),
    Kind.CATHEDRAL to BuildingLook(path("M262 87V58L282 44V26H280Q281 18 287 15V6H288.5V15Q295 18 296 26H294V44L310 56V87Z"), path("M282 24Q283 18 287.8 16Q293 18 294 24M262 58L282 44M294 44L310 56"), 262f),
    Kind.TOWER to BuildingLook(path("M340 87V34H338L341 28Q342 20 348 17V9H349.3V17Q355 20 356 28L359 34H357V87Z"), path("M342 26Q343 20 348.6 18Q354 20 355 26"), 338f),
    Kind.OPERA to BuildingLook(path("M-190 87V50H-176V40H-162V44H-156V34Q-130 12 -104 34V44H-98V40H-84V50H-70V87Z"), path("M-190 50H-176V40H-162M-156 34Q-130 12 -104 34M-98 40H-84V50H-70"), -190f),
    Kind.SAINT_GEORGE to BuildingLook(
        path("M432 87V60H438V40Q440 34 446 32V26H447.5V32Q453 34 454 40V46H458V34Q458 22 466 20V11H467V20Q475 22 475 34V46H479V40Q480 34 485.5 32V26H487V32Q493 34 494 40V60H500V87Z"),
        path("M439 39Q441 34 446.7 32Q452 34 453 39M459 32Q460 22 466.5 20Q473 22 474 32M480 39Q481 34 486.3 32Q492 34 493 39M438 60H434M498 60H494"), 432f,
    ),
    Kind.WOODEN_CHURCH to BuildingLook(
        path("M584 87V68L589 60H592V54L597 46L602 54V60H606V44H603L609 36H611V28H609L615 20H617L619 8L621 20H623L629 28H627V36H629L635 44H632V60H636V54L641 46L646 54V60H649L654 68V87Z"),
        path("M584 68L589 60M592 54L597 46L602 54M603 44L609 36M609 28L615 20H623L629 28M629 36L635 44M636 54L641 46L646 54M649 60L654 68"), 584f,
    ),
)

private fun Building.houseLook(): BuildingLook {
    val w = width
    val m = w / 2
    val e = eave
    val (body, snow) = when (roof) {
        Roof.GABLE -> "M0 87V${e}L$m ${e - 10}L$w ${e}V87Z" to "M0 ${e}L$m ${e - 10}L$w $e"
        // The old houses of the market square.
        Roof.STEPS -> "M0 87V${e}H4V${e - 4}H8V${e - 8}H${m - 4}V${e - 10}H${m + 4}V${e - 8}H${w - 8}V${e - 4}H${w - 4}V${e}H${w}V87Z" to
            "M0 ${e}H4M4 ${e - 4}H8M8 ${e - 8}H${m - 4}M${m - 4} ${e - 10}H${m + 4}M${m + 4} ${e - 8}H${w - 8}M${w - 8} ${e - 4}H${w - 4}M${w - 4} ${e}H$w"
        Roof.MANSARD -> "M0 87V${e}L4 ${e - 9}Q$m ${e - 11} ${w - 4} ${e - 9}L$w ${e}V87Z" to "M0 ${e}L4 ${e - 9}Q$m ${e - 11} ${w - 4} ${e - 9}L$w $e"
    }
    return BuildingLook(path(body), path(snow), 0f)
}

private val FAR = path("M-900 88V40Q-800 14 -700 36Q-600 52 -500 30Q-400 10 -300 36Q-240 50 -170 36Q-90 52 -20 30Q60 12 150 38Q240 52 330 30Q420 10 510 24Q600 6 720 30Q820 50 900 26Q1000 6 1100 34Q1200 50 1300 24Q1400 10 1500 40V88Z")
private val NEAR = path("M-900 88V56Q-780 40 -660 60Q-560 32 -460 52Q-360 66 -260 46Q-150 54 -60 60Q-20 58 0 56Q34 30 62 34L63 24H64.5L65 34Q100 42 130 62Q260 66 390 58Q470 60 540 44Q600 26 660 40Q760 60 860 46Q960 30 1060 54Q1160 66 1280 44Q1400 34 1500 56V88Z")
private val farHills = Sprite(-900f, 0f, 2400f, 88f, .5f) { drawPath(FAR, Color.White) }
private val nearHills = Sprite(-900f, 20f, 2400f, 68f, .5f) { drawPath(NEAR, Color(0xFF152A47)) }
private val BELL = path("M-2.8 5.5Q-2 0 0 0Q2 0 2.8 5.5Z")
private val HEART = path("M0 4C-6 -1 -3 -5 0 -2C3 -5 6 -1 0 4Z")
private val NOTE = path("M.8 1.6V-5Q1.6 -3 3.4 -2.6")

private val pen get() = TOOLS.get()!!.pen

internal fun DrawScope.poly(color: Color, vararg xy: Float, alpha: Float = 1f) {
    val pen = pen
    pen.rewind()
    pen.moveTo(xy[0], xy[1])
    for (i in 2 until xy.size step 2) pen.lineTo(xy[i], xy[i + 1])
    pen.close()
    drawPath(pen, color, alpha)
}

internal fun DrawScope.disc(x: Float, y: Float, r: Float, color: Color, alpha: Float = 1f) = drawCircle(color, r, Offset(x, y), alpha.coerceIn(0f, 1f))
internal fun DrawScope.box(x: Float, y: Float, w: Float, h: Float, color: Color, alpha: Float = 1f) = drawRect(color, Offset(x, y), Size(w, h), alpha)
internal fun DrawScope.line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, width: Float, alpha: Float = 1f) =
    drawLine(color, Offset(x1, y1), Offset(x2, y2), width, StrokeCap.Round, alpha = alpha)
internal inline fun DrawScope.curve(color: Color, width: Float, alpha: Float = 1f, build: Path.() -> Unit) {
    val pen = pen
    pen.rewind()
    pen.build()
    drawPath(pen, color, alpha, Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
/** The upper half of a disc: caps, moustaches of snow, parachutes. */
internal fun DrawScope.dome(x: Float, y: Float, r: Float, color: Color, alpha: Float = 1f) = drawArc(color, 180f, 180f, true, Offset(x - r, y - r), Size(2 * r, 2 * r), alpha)

// --- The sky ---

private class Hour(val at: Float, val high: Color, val low: Color, val hills: Color, val stars: Float)

private val night = Hour(0f, Color(0xFF0B1A33), Color(0xFF14305A), Color(0xFF16294A), 1f)
private val hours = listOf(
    night, Hour(5.5f, night.high, night.low, night.hills, 1f), Hour(7.3f, Color(0xFF16305C), Color(0xFF7A5A7E), Color(0xFF34406A), .55f),
    Hour(9.5f, Color(0xFF1B4A7C), Color(0xFF3F709F), Color(0xFF315C89), .1f), Hour(15f, Color(0xFF1B4A7C), Color(0xFF3F709F), Color(0xFF315C89), .1f),
    Hour(16.8f, Color(0xFF1B2350), Color(0xFF6B3A68), Color(0xFF3B3560), .55f), Hour(18.5f, night.high, night.low, night.hills, 1f), Hour(24f, night.high, night.low, night.hills, 1f),
)

/** The colours of the sky at an hour of the day, from 0 to 24. The title is white: even at noon the sky is a deep blue. */
internal class SkyColors(hour: Float) {
    private val i = hours.indexOfLast { it.at <= hour }.coerceIn(0, hours.size - 2)
    private val a = hours[i]
    private val b = hours[i + 1]
    private val k = ((hour - a.at) / (b.at - a.at)).coerceIn(0f, 1f)
    val high = lerp(a.high, b.high, k)
    val low = lerp(a.low, b.low, k)
    val hills = lerp(a.hills, b.hills, k)
    val stars = a.stars + (b.stars - a.stars) * k
    var height = 0f
    private var brush: Brush? = null
    fun brush(h: Float): Brush = brush?.takeIf { height == h } ?: Brush.verticalGradient(0f to high, 1f to low, endY = h).also { brush = it; height = h }
}

private val songHills = Color(0xFF12243D)

/** Where the moon is, from the right edge and from the top of the sky below the status bar. */
internal const val MOON_X = 126f
internal const val MOON_Y = 34f

/** The sky, [w] by [h], with the moon and Saint Nicholas passing by. [top] is as tall as the status bar. */
internal fun DrawScope.sky(city: City, colors: SkyColors, w: Float, h: Float, top: Float) {
    drawRect(colors.brush(h), size = Size(w, h))
    val t = city.time
    for (i in 0 until 40) {
        // Scattered, but always the same.
        val x = (i * 97.3f % (w + 60)) - city.camera * .05f % 60
        val y = i * 61.7f % (h - 70).coerceAtLeast(20f)
        disc(x, y, .5f + i % 5 * .17f, Color.White, colors.stars * (.35f + .6f * abs(sin(t * .8f + i * 1.7f))))
    }
    val mx = w - MOON_X
    val my = top + MOON_Y
    halo(moonlight, mx, my, 40f, .35f)
    disc(mx, my, 13f, Color(0xFFFFF1C9))
    disc(mx - 4, my - 3, 2.6f, Color(0xFFE3CF9A), .5f)
    disc(mx + 4, my + 4, 2f, Color(0xFFE3CF9A), .5f)
    disc(mx + 3, my - 6, 1.4f, Color(0xFFE3CF9A), .5f)
    city.sled?.let { translate(it.x, top + it.y) { sled(it, t) } }
}

private fun DrawScope.sled(s: Sled, t: Float) = scale(s.way.toFloat(), 1f, Offset.Zero) {
    for (i in 1..7) disc(-18f - i * 7, 5 + sin(s.t * 5 - i) * 2.5f, 1.9f - i * .2f, if (i % 2 == 0) gold else cream, 1 - i * .12f)
    rotate(cos(s.t * 1.6f) * 5.7f, Offset.Zero) {
        val l = sin(t * 13) * 3
        val horse = Color(0xFFE9DCC6)
        drawOval(horse, Offset(14.5f, -3f), Size(13f, 6f))
        curve(horse, 1.8f) {
            moveTo(26f, -1f); lineTo(30f, -7f); lineTo(33.5f, -5.5f)
            moveTo(17f, 2f); lineTo(15 - l, 7f); moveTo(19f, 2f); lineTo(18 + l, 7f)
            moveTo(24f, 2f); lineTo(26 + l, 6f); moveTo(25f, 2f); lineTo(29 - l, 6f)
            moveTo(15f, -1f); quadraticTo(11f, -1f, 10f, 3f)
        }
        curve(gold, .8f) { moveTo(30f, -5f); quadraticTo(14f, -4f, 2f, -3f) }
        pen.rewind()
        pen.apply { moveTo(-15f, -6f); quadraticTo(-14f, 5f, -6f, 5f); lineTo(6f, 5f); quadraticTo(9f, 3f, 8f, -2f); lineTo(-6f, -1f); quadraticTo(-10f, -2f, -10f, -8f); close() }
        drawPath(pen, Color(0xFF8F1F33))
        curve(gold, 1.3f) { moveTo(-13f, 8f); lineTo(9f, 8f); quadraticTo(13f, 7f, 12f, 3f) }
        poly(Color(0xFF4A7A3A), -9f, -3f, -12f, -10f, -5f, -9f, -5f, -3f)
        poly(wine, -5f, -1f, -3f, -10f, 3f, -10f, 5f, -1f)
        disc(0f, -12f, 3f, skin)
        drawArc(Color.White, 0f, 180f, true, Offset(-3f, -14f), Size(6f, 6f))
        // A bishop's mitre: here Saint Nicholas brings the gifts.
        poly(gold, -3f, -13.5f, -2.6f, -18f, 0f, -21f, 2.6f, -18f, 3f, -13.5f)
        line(0f, -19f, 0f, -15f, wine, .8f)
        line(-1.4f, -17.4f, 1.4f, -17.4f, wine, .8f)
    }
}

// --- The town ---

/** The part of the town that hardly moves, as wide as [City.seen], with its left edge at 0. [colors] is null where there is no sky behind it. */
internal fun DrawScope.town(city: City, colors: SkyColors?) {
    val from = city.camera - 40
    val to = city.camera + city.seen + 40
    translate(-city.camera, 0f) {
        if (city.shooting > 0) {
            val k = 1 - city.shooting / City.SHOOTING_S
            val x = city.shootingX + k * 200
            val y = -6 + k * 40
            val a = sin(k * PI.toFloat())
            for (i in 0 until 6) line(x - 9f * i - 9, y - 1.8f * i - 1.8f, x - 9f * i, y - 1.8f * i, Color.White, 2f - i * .25f, a * (1 - i / 6f))
            halo(moonlight, x, y, 11f, a)
        }
        translate(city.camera * .6f + city.hills) { copy(farHills, tint = colors?.hills ?: songHills) }
        translate(city.camera * .3f + city.hills / 2) { copy(nearHills) }
        buildings(city, from, to)
        for (f in city.firs) if (f.x in from..to) fir(f)
        if (city.tree.x in from..to) christmasTree(city)
        strings(city, from, to)
        drawRect(snowGround, Offset(from, STREET + .5f), Size(to - from, CITY_FOOT - STREET - .5f))
        var lamp = 24f
        while (lamp < city.width) { if (lamp in from..to) lampPost(lamp); lamp += 46f }
    }
}

/** Who and what moves in front of [town]. */
internal fun DrawScope.townsfolk(city: City, star: CarolStar) {
    val t = city.time
    val from = city.camera - 40
    val to = city.camera + city.seen + 40
    translate(-city.camera, 0f) {
        for (v in city.visits) visit(v, t)
        cat(city.cat, t)
        city.tram?.let { tram(it, t) }
        // Behind what is in front of the houses, so that nobody walks on the ice.
        carollers(city, star)
        ring(city)
        for (p in city.props) if (p.x > from - 40 && p.x < to + 40) translate(p.x, 0f) {
            when (p.prop) {
                Prop.MARKET -> city.stalls.forEachIndexed { i, s -> stall(s, i, t, city.beat) }
                Prop.RINK -> rink(city)
                Prop.SNOWMAN -> snowman(city.snowman, city.snowmanHop, t)
                Prop.VERTEP -> vertep(city.vertep, t)
                Prop.DIDUKH -> didukh(city.sheaf, t)
                Prop.CHOIR -> choir(city)
                Prop.SNOWBALLS -> snowballers(city)
            }
        }
        for (b in city.snowballs) disc(b.x0 + (b.target.middle - b.x0) * b.t, b.y0 + (b.target.top + 8 - b.y0) * b.t - 80 * b.t * (1 - b.t), 2.4f, Color.White)
        for (g in city.gifts) gift(g)
        for (s in city.specks) speck(s, t)
        if (city.swallow > 0) swallow(city)
        if (city.watched) for (b in city.bubbles) bubble(b, city.camera, city.camera + city.seen)
    }
}

private val snowGround = Brush.verticalGradient(0f to Color(0xFFDFEAF7), .25f to Color(0xFFB4C7E0), 1f to Color(0xFF7F98BB), startY = STREET, endY = CITY_FOOT)

/** Its look, made the first time. */
private fun Building.dressed(): BuildingLook = synchronized(this) {
    look ?: (if (kind == Kind.HOUSE) houseLook() else sightLook(kind)).also { l ->
        l.walls = Sprite(-2f, -2f, width + 4, STREET + 3) { walls(this@dressed, l) }
        l.roof = Sprite(-2f, -2f, width + 4, STREET + 3) { translate(-l.zero, 0f) { drawPath(l.snow, snowWhite, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
        look = l
    }
}

/** Paints ahead of time, away from the frames, all that they will copy. The houses in the middle, which are seen first, come first. */
internal fun prepare(city: City, star: CarolStar, density: Float) {
    listOf(farHills, nearHills, firSprite, treeSprite, treeStar, sheafSprite, closedTheatre, ice, tramSprite, sittingCat, leapingCat).forEach { it.prepare(density) }
    (kids + singers + stalls + snowmen + carolCoats + goats + vendors + buyers + skaterCoats + listOf(childSprite, grandmotherSprite)).forEach { it.prepare(density) }
    prepareStar(star, density)
    for (b in city.buildings.sortedBy { abs(it.middle - city.width / 2) }) b.dressed().let { it.walls!!.prepare(density); it.roof!!.prepare(density) }
}

private fun DrawScope.buildings(city: City, from: Float, to: Float) {
    for (b in city.buildings) {
        if (b.x > to || b.x + b.width < from) continue
        val look = b.dressed()
        // Shy, from behind the wooden church.
        if (b.kind == Kind.WOODEN_CHURCH && city.deer > 0) deer(b.x + 4 - 15 * minOf(1f, city.deer, City.DEER_S - city.deer), city.time)
        if (b.kind == Kind.DOMINICANS && city.domeLight > 0) translate(b.middle, 34f) {
            val k = minOf(1f, city.domeLight, (City.DOME_S - city.domeLight) * 3)
            for (i in -3..3) rotate(i * 19f + sin(city.time * 1.5f) * 6, Offset.Zero) { drawPath(BEAM, beam, k) }
        }
        translate(b.x, 0f) {
            scale(1f, 1 + b.hop.coerceIn(-.2f, .35f) * .6f, Offset(0f, STREET)) {
                copy(look.walls!!)
                copy(look.roof!!, .15f + .85f * b.snow)
                val dim = if (city.dancing) .45f + .55f * city.beat else 1f
                for (w in b.windows) {
                    val l = w.level * dim
                    if (l > .02f) { halo(warm, w.x + 1.6f, w.y + 2.4f, 8.5f, l * .5f); box(w.x, w.y, 3.2f, 4.8f, paneColors[w.shade], l) }
                }
                when (b.kind) {
                    Kind.TOWN_HALL -> clock(city)
                    Kind.CATHEDRAL -> translate(26f, 27f) { rotate(city.bellAngle * 57.3f, Offset.Zero) { drawPath(BELL, gold) } }
                    Kind.OPERA -> { halo(warm, 60f, 12f, 10f, .6f); halo(warm, 60f, 43f, 11f, .4f) }
                    else -> Unit
                }
            }
        }
    }
}

/** All of a building but its snow and its lights. */
private fun DrawScope.walls(b: Building, look: BuildingLook) {
    if (b.chimney) box(b.width / 2 + 3.4f, b.top - 1, 3.4f, 9f, Color(0xFF16294A))
    translate(-look.zero, 0f) {
        drawPath(look.body, when (b.kind) { Kind.HOUSE -> houseColors[b.color]; Kind.WOODEN_CHURCH -> Color(0xFF4A3226); Kind.OPERA -> Color(0xFF28507F); else -> Color(0xFF24446F) })
    }
    if (b.kind == Kind.OPERA) opera()
    if (b.kind == Kind.WOODEN_CHURCH) for (y in 64..80 step 4) line(5f, y.toFloat(), 65f, y.toFloat(), Color(0xFF33211A), .6f)
    for (w in b.windows) box(w.x - .2f, w.y - .2f, 3.6f, 5.2f, Color(0xFF0F2038))
    if (b.kind == Kind.HOUSE) { val m = b.width / 2; drawRoundRect(Color(0xFF122440), Offset(m - 2.6f, 78.5f), Size(5.2f, 8f), CornerRadius(1.5f)); disc(m + 1.3f, 83f, .5f, gold) }
}

private val BEAM = path("M-1 0L-6 -44H6L1 0Z")
private val beam = Brush.verticalGradient(0f to pale.copy(alpha = 0f), 1f to pale.copy(alpha = .6f), startY = -44f, endY = 0f)

private fun DrawScope.clock(city: City) {
    halo(warm, 22f, 27f, 13f, .45f + city.bell * .3f)
    disc(22f, 27f, 5f, gold)
    val a = city.clock
    line(22f, 27f, 22 + sin(a) * 3.8f, 27 - cos(a) * 3.8f, Color(0xFF3A2A08), .9f)
    line(22f, 27f, 22 + sin(a / 12 + 1) * 2.5f, 27 - cos(a / 12 + 1) * 2.5f, Color(0xFF3A2A08), .9f)
    if (city.bell > 0) for (i in 0..2) {
        val k = (1.6f - city.bell) * .9f - i * .165f
        if (k > 0 && k < 1) drawCircle(gold, 6 + k * 34, Offset(22f, 27f), 1 - k, Stroke(1.4f))
    }
}

/** The theatre: columns, a lit arch and the golden statues on the roof. */
private fun DrawScope.opera() {
    for (i in 0 until 6) box(36 + i * 9.2f, 56f, 1.8f, 31f, Color(0xFFB9CCE6))
    box(33f, 53.5f, 54f, 2f, Color(0xFFB9CCE6))
    poly(gold, 59f, 20f, 59.5f, 13f, 56f, 8f, 60f, 10f, 64f, 8f, 60.5f, 13f, 61f, 20f)
    for (x in listOf(21f, 99f)) poly(gold, x - 1, 40f, x - .6f, 35f, x - 3, 32f, x, 33f, x + 3, 32f, x + .6f, 35f, x + 1, 40f)
    dome(60f, 46f, 9f, Color(0xFF16294A))
    dome(60f, 46f, 7f, Color(0xFFFFD45E))
}

private val firSprite = Sprite(-11f, -40f, 22f, 42f) {
    val c = Color(0xFF173D3A)
    poly(c, -9f, 0f, 9f, 0f, 0f, -19f)
    poly(c, -7f, -11f, 7f, -11f, 0f, -29f)
    poly(c, -5f, -21f, 5f, -21f, 0f, -38f)
    curve(snowWhite, 1.1f) { moveTo(-2.6f, -29f); lineTo(0f, -38f); lineTo(2.6f, -29f) }
    line(-7f, -11f, -4f, -12.5f, snowWhite, 1.1f)
    line(9f, 0f, 5f, -1.5f, snowWhite, 1.1f)
}

private fun DrawScope.fir(f: Tree) = translate(f.x, STREET) {
    rotate(sin(f.shake * 28) * f.shake * 7, Offset.Zero) {
        scale(f.size, Offset.Zero) {
            copy(firSprite)
        }
    }
}

private val BAUBLES = floatArrayOf(0f, 60f, -3f, 65f, 3f, 66f, -5f, 73f, 0f, 71f, 5f, 74f, -7f, 83f, -2f, 80f, 3f, 82f, 7f, 85f)

private val treeSprite = Sprite(-13f, 50f, 26f, 39f) {
    poly(Color(0xFF1F6B47), 0f, 53f, 7f, 66f, -7f, 66f)
    poly(Color(0xFF1B5E3E), 0f, 59f, 9f, 76f, -9f, 76f)
    poly(Color(0xFF17523A), 0f, 67f, 11f, 87f, -11f, 87f)
    line(-7f, 66f, -4f, 65f, snowWhite, 1.3f); line(-9f, 76f, -5f, 75f, snowWhite, 1.3f); line(8f, 76f, 6f, 75f, snowWhite, 1.3f)
}
private val treeStar = Sprite(-6f, 46f, 12f, 12f) {
    // Eight points, like the star of the carollers.
    for (i in 0 until 4) rotate(i * 45f, Offset(0f, 52f)) { poly(pale, 0f, 47f, 1f, 52f, 0f, 57f, -1f, 52f) }
}

/** The tree of the square. Touched, the spider of the legend comes down on its thread. */
private fun DrawScope.christmasTree(city: City) = translate(city.tree.x, 0f) {
    val t = city.time
    rotate(sin(city.tree.shake * 25) * city.tree.shake * 5, Offset(0f, 87f)) {
        copy(treeSprite)
        val web = city.spider
        if (web > 0) {
            val a = minOf(1f, web, (City.SPIDER_S - web) * 2)
            for (i in 0..3) curve(gold, .8f, a) { val y = 62f + i * 6.5f; val w = 2.8f + i * 2.2f; moveTo(-w, y); quadraticTo(0f, y + 4, w, y - 1) }
        }
        for (i in 0 until 10) {
            val x = BAUBLES[2 * i]
            val y = BAUBLES[2 * i + 1]
            val wave = when (city.treeLights) { 0 -> sin(t * 2.2f + i * 1.7f); 1 -> if (((t * 3).toInt() + i) % 2 == 0) 1f else -1f; else -> sin(t * 4 - y * .35f) }
            val a = (.55f + .5f * wave + city.tree.shake).coerceIn(0f, 1f)
            val (color, glow) = LIGHTS[(if (city.treeLights == 2) (y / 9).toInt() else i) % 3]
            halo(glow, x, y, 5.5f, a)
            disc(x, y, 1.25f, color, .3f + .7f * a)
        }
        halo(warm, 0f, 52f, 9f, .7f + .3f * sin(t * 3))
        copy(treeStar)
        if (web > 0) {
            val down = 14 * ease(minOf(1f, web, City.SPIDER_S - web))
            val x = 13.5f
            val y = 54 + down + sin(t * 3)
            curve(gold, .6f) { moveTo(0f, 52f); quadraticTo(9f, 49f, x, y) }
            for (s in -1..1 step 2) for (i in 0..2) curve(gold, .6f) { moveTo(x, y); quadraticTo(x + s * 3, y - 3 + i * 2, x + s * 4, y + i * 2 + sin(t * 9 + i) * .6f) }
            disc(x, y, 2f, gold)
            disc(x, y - 2.2f, 1.3f, gold)
            disc(x - .5f, y - 2.4f, .35f, black)
            disc(x + .5f, y - 2.4f, .35f, black)
        }
    }
}

private val cordStroke = Stroke(.7f, cap = StrokeCap.Round)

private fun DrawScope.strings(city: City, from: Float, to: Float) {
    if (city.strings.isEmpty()) city.strings = city.cords.zipWithNext { (a, b), (c, d) -> Path().apply { moveTo(a, b); quadraticTo((a + c) / 2, (b + d) / 2 + 18, c, d) } }
    for (i in 0 until city.cords.size - 1) {
        val (a, b) = city.cords[i]
        val (c, d) = city.cords[i + 1]
        if (a > to || c < from) continue
        val n = ((c - a) / 9).toInt().coerceAtLeast(2)
        drawPath(city.strings[i], Color(0xFF3D5F8D), style = cordStroke)
        for (j in 1 until n) {
            val f = j.toFloat() / n
            val x = a + (c - a) * f
            if (x < from || x > to) continue
            val y = b + (d - b) * f + 36 * f * (1 - f) + 1.2f
            val (color, glow) = LIGHTS[(j + i) % 3]
            val l = (.45f + .4f * sin(city.time * 2.4f - x * .09f) + if (city.dancing) city.beat * .6f else 0f).coerceIn(0f, 1f)
            halo(glow, x, y, 5.5f, l * .8f)
            disc(x, y, 1.25f, color, .35f + .65f * l)
        }
    }
}

private fun DrawScope.lampPost(x: Float) {
    halo(warm, x, 74f, 11f, .75f)
    line(x, 88f, x, 76f, ink, 1.2f)
    box(x - 1.3f, 72.5f, 2.6f, 3.5f, pale)
    box(x - 2, 71.5f, 4f, 1.2f, ink)
}

// --- Who lives there ---

/** Seen from the side while turning round: thinner, never a line. */
private fun slim(v: Float) = if (abs(v) < .35f) (if (v < 0) -.35f else .35f) else v

/** Somebody about 17 dp tall, with their feet at 0,0: [body] is made by [figure]. */
internal fun DrawScope.person(body: Sprite, lift: Float, stride: Float) = translate(0f, -lift) {
    line(-1.2f, -5f, -1.2f + stride, lift, ink, 1.8f)
    line(1.2f, -5f, 1.2f - stride, lift, ink, 1.8f)
    copy(body)
}

/** All but the legs. */
private fun figure(coat: Color, head: DrawScope.() -> Unit) = Sprite(-7f, -21f, 14f, 19f, 1.7f) {
    poly(coat, -2.2f, -12f, 2.2f, -12f, 3.8f, -3f, -3.8f, -3f)
    disc(0f, -14f, 2.5f, skin)
    head()
}

private fun DrawScope.cap(color: Color) { dome(0f, -14.6f, 2.8f, color); box(-3f, -15f, 6f, 1.4f, color) }
private fun DrawScope.scarf(color: Color) { drawArc(color, 160f, 220f, true, Offset(-3f, -17.2f), Size(6f, 6f)); poly(color, -2f, -12.4f, 2f, -12.4f, 0f, -10.4f) }

private val WREATH = listOf(red, gold, Color(0xFFFF9FAE), blue, red)
private fun DrawScope.wreath() { for (i in 0 until 5) disc(-2.6f + i * 1.3f, -16f - if (i % 4 == 0) .3f else 1f, 1.1f, WREATH[i]) }

private fun DrawScope.goatHead(way: Int) {
    disc(0f, -14f, 2.8f, fur)
    curve(Color(0xFFCAA24A), 1.2f) { moveTo(-1f, -16f); quadraticTo(-3f, -20f, -5f, -19f); moveTo(1f, -16f); quadraticTo(3f, -20f, 5f, -19f) }
    disc(1.2f * way, -14.3f, .6f, black)
    poly(fur, way * 1f, -12f, 2.4f * way, -12f, 1.8f * way, -9f)
}

private val carolCoats = listOf(figure(red) { cap(Color(0xFF2A2F3A)) }, figure(blue) { cap(Color(0xFF7A4A22)) }, figure(green) { wreath() })
/** The goat looking left, looking right, and with a bell. */
private val goats = listOf(figure(fur) { goatHead(-1) }, figure(fur) { goatHead(1) }, figure(fur) { goatHead(1); disc(0f, -10.5f, 1.2f, gold) })
internal val childSprite = figure(gold) { cap(red); disc(0f, -18f, 1f, Color.White); disc(.4f, -13f, .7f, Color(0xFF7A1B2E)) }
private val KID_COLORS = listOf(red, gold, blue, green, Color(0xFFE85D9A), Color(0xFFFF9D5C), Color(0xFF9B7BE0), Color(0xFF59C3C3))
private fun DrawScope.woolHat(color: Color) { cap(color); disc(0f, -18f, 1f, Color.White) }
private val kids = List(8) { figure(KID_COLORS[it]) { woolHat(KID_COLORS[(it + 3) % 8]) } }
/** Those of the choir, with their book: blue hats behind, red ones in front. */
private val singers = List(8) { i -> figure(KID_COLORS[(i * 3 + 1) % 8]) { woolHat(if (i < 4) Color(0xFF23508C) else Color(0xFF8F1F33)); poly(cream, -3f, -9.4f, 0f, -8.6f, 3f, -9.4f, 3f, -6f, 0f, -5.2f, -3f, -6f) } }

/** They come out of the nearest house, one after the other: 0 is at the door, 1 at their place. */
private fun arrival(out: Float, i: Int, of: Int) = ease(((out * 1.6f - i * .6f / of)).coerceIn(0f, 1f))
private fun City.door(x: Float) = buildings.filter { it.kind == Kind.HOUSE }.minBy { abs(it.middle - x) }.middle

/** One child who runs from the door at [door] to [x], [y], where [here] draws it. */
private inline fun DrawScope.child(door: Float, x: Float, y: Float, k: Float, t: Float, body: Sprite, here: DrawScope.() -> Unit) {
    if (k <= 0f) return
    if (k >= 1f) { translate(x, y) { scale(KID, Offset.Zero) { here() } }; return }
    val size = KID * minOf(1f, .55f + k)
    translate(door + (x - door) * k, STREET + 1 + (y - STREET - 1) * k) { scale(size, Offset.Zero) { person(body, abs(sin(t * 11)) * 1.6f, sin(t * 11) * 2) } }
}

private const val KID = .86f

/** The ring around the tree. Those behind it are drawn first, then the tree again, then the others. */
private fun DrawScope.ring(city: City) {
    val out = city.out[Game.RING.ordinal]
    if (out <= 0f) return
    val x = city.tree.x
    val t = city.time
    val pace = if (city.ringFun > 0) 11f else 6f
    val high = if (city.ringFun > 0) 3f else 1.6f
    val door = city.door(x)
    for (front in 0..1) {
        for (i in 0 until 7) {
            val a = city.ringAngle + i * 2 * PI.toFloat() / 7
            if ((sin(a) >= 0) != (front == 1)) continue
            val lift = abs(sin(t * pace + i)) * high
            child(door, x + cos(a) * City.RING_W, 95f + sin(a) * 5.5f, arrival(out, i, 7), t + i, kids[i]) {
                for (s in -1..1 step 2) line(0f, -10f - lift, s * 7.5f, -9f - lift, KID_COLORS[i], 1.8f)
                person(kids[i], lift, sin(t * pace + i) * 1.8f)
            }
        }
        if (front == 0) christmasTree(city)
    }
}

/** The choir on its step: the mouths follow the sound. */
private fun DrawScope.choir(city: City) {
    val out = city.out[Game.CHOIR.ordinal]
    if (out <= 0f) return
    box(-24f, 88.6f, 48f, 3.2f, Color(0xFF8197B8).copy(alpha = minOf(1f, out * 3)))
    box(-24f, 87.6f, 48f, 1.4f, snowWhite.copy(alpha = minOf(1f, out * 3)))
    val t = city.time
    val open = city.mouths
    val door = city.door(city.choirX) - city.choirX
    for (i in 0 until 8) {
        val behind = i < 4
        val x = if (behind) (i - 1.5f) * 10 else (i - 5.5f) * 11.5f
        val sway = if (open > .1f) sin(t * 2.9f) * .9f else 0f
        val lift = if (open > .1f) abs(sin(t * 2.9f + i * .1f)) * .8f else 0f
        child(door, x + sway, if (behind) 89f else 97f, arrival(out, i, 8), t + i, singers[i]) {
            person(singers[i], lift, 0f)
            if (open > .1f) { val h = .5f + open.coerceAtMost(1f) * 1.3f * (1 + .35f * sin(t * 9 + i * 2)); drawOval(Color(0xFF7A1B2E), Offset(-.8f, -13f - lift - h / 2), Size(1.6f, h)) }
        }
    }
}

private fun DrawScope.snowballers(city: City) {
    val out = city.out[Game.SNOWBALLS.ordinal]
    if (out <= 0f) return
    val door = city.door(city.throwX) - city.throwX
    city.throwers.forEachIndexed { i, k ->
        val lift = if (k.hit > 0) abs(sin(k.hit * 2 * PI.toFloat())) * 2.4f else 0f
        val arm = k.arm / .35f
        child(door, -k.way * City.THROW, 98f, arrival(out, i, 2), city.time + i, kids[4 + i]) {
            line(0f, -10f - lift, k.way * 6f, -9f - lift - arm * 8, KID_COLORS[4 + i], 1.8f)
            line(0f, -10f - lift, -k.way * 4.5f, -7f - lift, KID_COLORS[4 + i], 1.8f)
            person(kids[4 + i], lift, 0f)
        }
    }
    val b = city.ball
    if (b >= 0) { val way = city.throwers[city.ballFrom].way; disc(way * (-City.THROW + 5 + (2 * City.THROW - 5) * b), 82f + 5 * b - 52 * b * (1 - b), 1.9f, Color.White) }
}

private val said = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textAlign = android.graphics.Paint.Align.CENTER }
private val sayBold = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)

/** Words in Ukrainian, with the Italian under them. They stay inside what is seen, [from]..[to]. */
private fun DrawScope.bubble(b: Bubble, from: Float, to: Float) {
    val k = ease((b.t / .22f).coerceIn(0f, 1f)) * ease(((b.life - b.t) / .3f).coerceIn(0f, 1f))
    if (k <= 0f) return
    val canvas = drawContext.canvas.nativeCanvas
    said.typeface = sayBold; said.textSize = 14f
    val first = said.measureText(b.text.first)
    said.typeface = android.graphics.Typeface.DEFAULT; said.textSize = 13f
    val w = maxOf(first, said.measureText(b.text.second)) + 20
    val h = 42f
    val x = if (to - from < w + 12) (from + to) / 2 else b.x.coerceIn(from + w / 2 + 6, to - w / 2 - 6)
    val y = b.y - 10 - h
    scale(k, Offset(b.x, b.y)) {
        drawRoundRect(BUBBLE, Offset(x - w / 2, y), Size(w, h), CornerRadius(12f))
        val q = b.x.coerceIn(x - w / 2 + 16, x + w / 2 - 16)
        poly(BUBBLE, q - 6, y + h - 1, q + 6, y + h - 1, b.x, b.y - 1)
        said.typeface = sayBold; said.textSize = 14f; said.color = 0xFF8F1F33.toInt()
        canvas.drawText(b.text.first, x, y + 18, said)
        said.typeface = android.graphics.Typeface.DEFAULT; said.textSize = 13f; said.color = 0xFF2B3648.toInt()
        canvas.drawText(b.text.second, x, y + 34, said)
    }
}
private val BUBBLE = Color(0xFFFFF7E2)

internal val grandmotherSprite = figure(Color(0xFF8A6BA3)) { scarf(red) }

private fun DrawScope.carollers(city: City, star: CarolStar) = translate(city.carollers.x, 93f) { carolGroup(city.carollers, star, city.time) }

/** How far up the street the doors are. */
private const val DOORSTEP = 5.5f

private val PLACES = floatArrayOf(12f, 1f, -9f, -19f)

/** The carollers around 0,0. Turning back each of them goes round the middle of the group: those in the lead pass in front, the others behind. */
internal fun DrawScope.carolGroup(c: Carollers, star: CarolStar, t: Float) {
    val singing = c.singing > 0
    for (i in 3 downTo 0) {
        val a = c.face[i] * PI.toFloat() / 2
        val f = sin(a)
        val lift = if (singing) abs(sin(t * 7 + i)) * 2.4f else abs(sin(c.step + i * 1.3f)) * 1.1f
        val stride = if (singing && !c.turning(i)) 0f else sin(c.step + i * 1.3f) * 2
        // To go into a house each walks to its door, a little farther away, and is lost in its light.
        val q = c.inside[i]
        if (q == 1f) continue
        val near = 1 - ease(q / .7f)
        val size = 1 - .2f * (1 - near) - .8f * ease((q - .65f) / .35f)
        translate(PLACES[i] * f * near, cos(a) * (if (i < 2) 1.8f else -1.8f) - DOORSTEP * (1 - near)) { scale(size.coerceAtLeast(.01f), Offset.Zero) {
            if (i == 3) {
                // As in the old play: the goat dances, falls down, and gets up again.
                val fallen = if (c.dance > 0) ease(((2f - abs(c.dance - 1.2f) * 2.4f)).coerceIn(0f, 1f)) else 0f
                val twirl = if (c.dance > 2) cos((c.dance - 2) * 16) else 1f
                rotate(-82f * fallen * f, Offset.Zero) { scale(slim(twirl), 1f, Offset.Zero) { person(goats[if (f < 0) 0 else 1], lift, stride) } }
                return@scale
            }
            person(carolCoats[i], lift, stride)
            if (singing) disc(.5f * f, -13f - lift, .75f, Color(0xFF7A1B2E))
            if (i == 0) {
                line(2f * f, -8 - lift, 4f * f, -27 - lift, Color(0xFF8A5A2C), 1.2f)
                halo(warm, 4f * f, -29 - lift, 17f, .8f)
                translate(4f * f, -29 - lift) { starHead(star, if (singing) t * 340 else c.step * 46) }
            } else if (i == 1) {
                halo(warm, -4f * f, -7f, 9f, .9f)
                box(-5.4f * f - 1.2f, -9f, 2.4f, 3.4f, pale)
            }
        } }
    }
}

/** The door opens and somebody comes out for a moment. */
private fun DrawScope.visit(v: Visit, t: Float) {
    val k = ease(minOf(1f, v.t * 3, (City.VISIT_S - v.t) * 3))
    translate(v.house.middle, 0f) {
        halo(warm, 0f, 82f, 16f, k)
        drawRoundRect(Color(0xFFFFD98A), Offset(-3.4f, 77.5f), Size(6.8f, 9.5f), CornerRadius(1.5f), alpha = k)
        translate(0f, STREET + 5 * k) {
            scale(k.coerceAtLeast(.01f), Offset.Zero) {
                val lift = abs(sin(t * 6)) * 1.6f
                when (v.guest) {
                    Guest.CHILD -> scale(.82f, Offset.Zero) {
                        person(childSprite, lift, 0f)
                        line(2.4f, -10f - lift, 6.5f, -15f - lift + sin(t * 14) * 2, gold, 1.6f)
                    }
                    // With a bowl of kutia, the wheat pudding of Christmas Eve.
                    Guest.GRANDMOTHER -> {
                        person(grandmotherSprite, lift * .4f, 0f)
                        dome(0f, -6.4f, 3.2f, wheat)
                        drawArc(Color(0xFF8A4B2C), 0f, 180f, true, Offset(-4f, -10.4f), Size(8f, 8f))
                        for (i in -1..1) curve(Color.White, .7f, .6f) { val x = i * 1.8f; moveTo(x, -10.5f); quadraticTo(x + sin(t * 4 + i) * 2, -13f, x, -16f) }
                    }
                    Guest.GOAT -> person(goats[2], lift * 1.5f, 0f)
                    Guest.SHEAF -> rotate(sin(t * 5) * 6, Offset.Zero) { scale(.62f, Offset.Zero) { sheaf(t) } }
                }
            }
        }
    }
}

/** The didukh: the sheaf of the ancestors, brought into the house on Christmas Eve. Its foot is at 0,0. */
private val sheafSprite = Sprite(-18f, -34f, 36f, 36f) {
    for (i in -4..4) {
        val x = i * 2.6f
        val y = -25f + abs(i) * 1.3f
        val c = if (i % 2 == 0) wheat else Color(0xFFB8923C)
        curve(c, 1.2f) { moveTo(i * .7f, -11f); quadraticTo(i * .8f, -18f, x, y) }
        line(i * .7f, -11f, i * 1.7f, 0f, c, 1.3f)
        rotate(i * 9f, Offset(x, y)) { drawOval(if (i % 2 == 0) Color(0xFFF0D58A) else wheat, Offset(x - 1.4f, y - 5), Size(2.8f, 6.5f)) }
    }
    box(-3.8f, -12.5f, 7.6f, 3.4f, cream)
    for (i in -1..1) poly(red, i * 2.3f, -12f, i * 2.3f + 1, -10.8f, i * 2.3f, -9.6f, i * 2.3f - 1, -10.8f)
}

private fun DrawScope.sheaf(t: Float) = rotate(sin(t * 1.6f) * 1.4f, Offset.Zero) { copy(sheafSprite) }

private fun DrawScope.didukh(touched: Float, t: Float) = translate(0f, FRONT + 1) {
    halo(warm, 0f, -12f, 20f, .35f + touched * .4f)
    rotate(sin(touched * 12) * touched * 6, Offset.Zero) { sheaf(t) }
}

/** The vertep: a puppet theatre in two storeys, that the carollers carried from house to house. */
private fun DrawScope.vertep(open: Float, t: Float) = translate(0f, FRONT) {
    val k = if (open > 0) ease(minOf(1f, open * 2, (City.VERTEP_S - open) * 3)) else 0f
    halo(warm, 0f, -13f, 25f, .3f + .5f * k)
    if (k > 0) theatre(k, t) else copy(closedTheatre)
}

private val closedTheatre = Sprite(-17f, -35f, 34f, 36f) { theatre(0f, 0f) }

/** Its curtains are open by [k]. */
private fun DrawScope.theatre(k: Float, t: Float) {
    box(-13f, -22f, 26f, 22f, wine)
    poly(Color(0xFF7A1B2E), -15f, -22f, 0f, -33f, 15f, -22f)
    curve(Color.White, 2f) { moveTo(-15f, -22.5f); lineTo(0f, -33f); lineTo(15f, -22.5f) }
    box(-10.5f, -20f, 21f, 8.5f, Color(0xFF1B2F55))
    box(-10.5f, -10f, 21f, 9f, Color(0xFFFFCF7A))
    val hop = if (k > 0) abs(sin(t * 6)) * 1.4f * k else 0f
    // Above, the angel and the cradle under the star.
    disc(0f, -13f, 2f, wheat); disc(0f, -14.2f, 1.2f, skin)
    disc(0f, -18f, 1.3f, pale); halo(warm, 0f, -18f, 6f, .5f + k * .5f)
    for (s in -1..1 step 2) translate(6.4f * s, -11.6f - hop) { puppet(Color.White); poly(Color.White, -s * .5f, -4f, s * 3f, -6f, s * 2.4f, -2.4f); disc(0f, -7.4f, .6f, gold) }
    // Below, the shepherd, the goat and the king.
    translate(-5.8f + sin(t * 3) * 1.6f * k, -1f - hop) { puppet(green) }
    translate(0f, -1f - hop * 1.6f) { puppet(fur); curve(Color(0xFF9A7428), .7f) { moveTo(-.7f, -7f); lineTo(-1.8f, -8.6f); moveTo(.7f, -7f); lineTo(1.8f, -8.6f) } }
    translate(5.8f - sin(t * 3) * 1.6f * k, -1f - hop) { puppet(blue); poly(gold, -1.4f, -6.8f, -1.4f, -8.8f, -.5f, -7.8f, 0f, -9f, .5f, -7.8f, 1.4f, -8.8f, 1.4f, -6.8f) }
    // The curtains, drawn until somebody touches it.
    val w = 10.5f * (1 - .86f * k)
    for (y in listOf(-20f to 8.5f, -10f to 9f)) for (s in 0..1) {
        val x = if (s == 0) -10.5f else 10.5f - w
        box(x, y.first, w, y.second, if (y.first < -15) Color(0xFF2F6FC0) else green)
        box(if (s == 0) x + w - .8f else x, y.first, .8f, y.second, gold)
    }
    box(-13f, -11.7f, 26f, 1.5f, gold)
}

private fun DrawScope.puppet(c: Color) { poly(c, -1f, -5f, 1f, -5f, 1.9f, 0f, -1.9f, 0f); disc(0f, -6f, 1.4f, skin) }

private val leapingCat = Sprite(-13f, -13f, 25f, 16f, 1.4f) {
    rotate(-14f, Offset(0f, -4f)) { drawOval(black, Offset(-6f, -6.4f), Size(12f, 4.8f)) }
    disc(6.5f, -7f, 2.7f, black)
    poly(black, 4.4f, -8f, 5f, -11.5f, 6.6f, -9.4f)
    poly(black, 7f, -9.4f, 8.4f, -11.5f, 9f, -8f)
    curve(black, 1.6f) { moveTo(-5f, -4f); quadraticTo(-10f, -4f, -11f, -9f); moveTo(4f, -3f); lineTo(9f, -1f); moveTo(-4f, -3f); lineTo(-8f, 1f) }
    disc(7.6f, -7.3f, .8f, Color(0xFFC8FF7A))
}
private val sittingCat = Sprite(-5f, -15f, 11f, 18f, 1.4f) {
    drawOval(black, Offset(-3.4f, -8.2f), Size(6.8f, 9.2f))
    disc(1.4f, -9f, 2.9f, black)
    poly(black, -1.2f, -10f, -.8f, -13.6f, 1.2f, -11.6f)
    poly(black, 1.8f, -11.6f, 3.8f, -13.6f, 4f, -10f)
}

internal fun DrawScope.cat(cat: Cat<*>, t: Float) = translate(cat.x, cat.y) {
    scale(cat.way.toFloat(), 1f, Offset.Zero) {
        if (cat.from != null) {
            copy(leapingCat)
        } else {
            copy(sittingCat)
            val w = sin(t * 2.4f) * 2
            curve(black, 1.6f) { moveTo(-3f, -1f); quadraticTo(-8f, 0f, -7 + w * .4f, -5 - w) }
            if (t % 4 > .15f) { disc(.6f, -9.2f, .8f, Color(0xFFC8FF7A)); disc(2.9f, -9.2f, .8f, Color(0xFFC8FF7A)) }
        }
    }
}

private val riders = listOf(wine, Color(0xFF3A5F8F), Color(0xFF7A4A22))

private fun DrawScope.rider(i: Int) {
    val x = -22 + i * 7.6f
    disc(x + 2.9f, -11.6f, 1.7f, riders[i % 3])
    box(x + 1.4f, -10.6f, 3f, 1.2f, ink, .5f)
}

private val tramSprite = Sprite(-26f, -29f, 52f, 32f) {
    drawRoundRect(Color(0xFF8F1F33), Offset(-25f, -8f), Size(50f, 7f), CornerRadius(2f))
    drawRoundRect(Color(0xFFF3EAD4), Offset(-25f, -17f), Size(50f, 10f), CornerRadius(3f))
    box(-23f, -18.4f, 46f, 2f, wine)
    for (i in 0 until 6) { box(-22 + i * 7.6f, -15f, 5.8f, 5.6f, Color(0xFFFFD45E)); if (i % 2 == 1) rider(i) }
    disc(-15f, -.6f, 2f, ink); disc(15f, -.6f, 2f, ink)
    curve(Color(0xFF8EA3BD), .9f) { moveTo(-3f, -18f); lineTo(3f, -24f); lineTo(-2f, -27f) }
}

/** Everybody comes to the window and waves when it rings. */
private fun DrawScope.tram(tram: Tram, t: Float) = translate(tram.x, 91f) {
    halo(warm, 26f * tram.way, -5f, 20f, .6f)
    copy(tramSprite)
    if (tram.bell <= 0) return@translate
    for (i in 0 until 6) {
        if (i % 2 == 0) rider(i)
        line(-18 + i * 7.6f, -11f, -17 + i * 7.6f, -13.6f + sin(t * 16 + i) * 1, wine, 1f)
    }
    val r = (1.4f - tram.bell) * 22 + 4
    drawArc(gold, 207f, 126f, false, Offset(-r, -20 - r), Size(r * 2, r * 2), tram.bell / 1.4f, Stroke(1f))
}

private fun DrawScope.deer(x: Float, t: Float) = translate(x, STREET) {
    val c = Color(0xFFB98A5A)
    line(4f, 0f, 5f, -9f, c, 1.6f); line(1f, 0f, 2f, -9f, c, 1.6f)
    drawOval(c, Offset(-1f, -14f), Size(14f, 7f))
    line(1.5f, -11f, -2f, -18f, c, 3f)
    rotate(sin(t * 3) * 5, Offset(-2f, -18f)) {
        drawOval(c, Offset(-7.5f, -20.5f), Size(7f, 4.4f))
        disc(-3.6f, -19f, .6f, black); disc(-7.3f, -18.4f, .8f, black)
        curve(Color(0xFFE2C9A0), .9f) { moveTo(-1.4f, -20f); lineTo(-2.4f, -26f); moveTo(-1.9f, -23f); lineTo(-4.6f, -25f); moveTo(-.6f, -20f); lineTo(1.4f, -25.5f); moveTo(.4f, -23f); lineTo(3f, -24.5f) }
    }
}

private val AWNINGS = listOf(red, blue, green)
private val vendors = listOf(Color(0xFF7A4A22), red, blue).map { figure(it) { cap(it) } }
private val buyers = listOf(green, Color(0xFF8A6BA3), Color(0xFFC7825A)).map { figure(it) { cap(it); disc(0f, -18f, .9f, Color.White) } }

/** The counter with what is on sale, and the awning over it. */
private val stalls = AWNINGS.mapIndexed { color, c ->
    Sprite(-15f, -24f, 30f, 20f) {
        box(-12f, -8f, 24f, 2f, wood)
        for (j in 0 until 5) disc(-8f + j * 4, -9f, 1.5f, if (color == 1) Color(0xFFC5432F) else if (j % 2 == 0) Color(0xFFE0A550) else cream)
        for (j in 0 until 6) {
            val stripe = if (j % 2 == 1) cream else c
            val x = -13 + j * 4.333f
            val u = -11 + j * 3.667f
            poly(stripe, x, -15f, u, -21f, u + 3.7f, -21f, x + 4.4f, -15f)
            drawArc(stripe, 0f, 180f, true, Offset(x, -17.2f), Size(4.4f, 4.4f))
        }
        line(-11f, -21.5f, 11f, -21.5f, Color.White, 1.8f)
    }
}

private fun DrawScope.stall(s: Stall, i: Int, t: Float, beat: Float) = translate(s.dx, 97f) {
    scale(1f, 1 + s.hop.coerceIn(-.2f, .35f) * .7f, Offset.Zero) {
        halo(warm, 0f, -9f, 19f, .7f)
        box(-11f, -7f, 22f, 7f, Color(0xFF5A3B27))
        box(-10f, -15f, 20f, 8f, Color(0xFFFFD98A))
        translate(0f, -4.5f) { scale(.62f, Offset.Zero) { person(vendors[s.color], abs(sin(t * 2 + i)) * .8f, 0f) } }
        copy(stalls[s.color])
    }
    translate(if (i % 2 == 1) -7f else 7f, 6f) { scale(.85f, Offset.Zero) { person(buyers[s.color], abs(sin(t * 3 + i * 2)) * if (s.hopSpeed > 1 || beat > .4f) 4f else .5f, 0f) } }
}

private val ice = Sprite(-42f, -8f, 84f, 16f) {
    drawOval(Color(0xFF5F7FAE), Offset(-41f, -7f), Size(82f, 14f))
    drawOval(Color(0xFFCFE6FB), Offset(-39.5f, -6.7f), Size(79f, 12f))
    drawArc(Color.White, 23f, 126f, false, Offset(-27f, -4.5f), Size(54f, 7.6f), .7f, Stroke(.6f))
    drawArc(Color.White, 195f, 126f, false, Offset(-20f, -3.3f), Size(40f, 5.2f), .7f, Stroke(.6f))
}

private val skaterCoats = coats.map { c ->
    Sprite(-4f, -17f, 8f, 14f) {
        poly(c, -1.8f, -11f, 1.8f, -11f, 3f, -4f, -3f, -4f)
        disc(.3f, -13f, 2.3f, skin)
        box(-2.2f, -15.6f, 4.8f, 1.6f, Color.White)
    }
}

private fun DrawScope.rink(city: City) = translate(0f, 100f) {
    copy(ice)
    // The farther ones first.
    for (pass in 0..1) for (s in city.skaters) if ((sin(s.angle) >= 0) == (pass == 1)) translate(cos(s.angle) * 31, sin(s.angle) * 4) {
        val c = coats[s.color]
        val spins = s.twirl > 0
        val side = if (spins) cos(s.twirl * 16) else if (sin(s.angle) > 0) -1f else 1f
        scale(slim(side), 1f, Offset.Zero) {
            rotate(if (spins) 0f else 9f, Offset.Zero) {
                line(-.6f, -5f, -1f, 0f, ink, 1.5f)
                line(.6f, -5f, if (spins) 1f else -3.5f, if (spins) 0f else -2f, ink, 1.5f)
                if (spins) { line(0f, -10f, 1f, -16f, c, 1.7f); line(0f, -10f, -1f, -16f, c, 1.7f) } else { line(0f, -10f, 5f, -9f, c, 1.7f); line(0f, -10f, -4.5f, -10f, c, 1.7f) }
                copy(skaterCoats[s.color])
            }
        }
    }
}

/** As it is with one, two, three or four touches. */
private val snowmen = List(4) { made ->
    val pieces = made + 1
    Sprite(-12f, -34f, 24f, 36f) {
        if (pieces >= 1) { disc(0f, -6f, 7f, Color.White); disc(2f, -4.5f, 5f, Color(0xFF6F8FBE), .25f) }
        if (pieces >= 2) disc(0f, -16f, 5.2f, Color.White)
        if (pieces >= 3) {
            disc(0f, -23.5f, 3.8f, Color.White)
            disc(-1.2f, -24.5f, .6f, black); disc(1.4f, -24.5f, .6f, black)
            poly(Color(0xFFFF8A3A), 0f, -23.7f, 4.5f, -22.8f, 0f, -22.4f)
            disc(0f, -17.5f, .6f, black); disc(0f, -14.8f, .6f, black)
            line(-5f, -17f, -10f, -21f, wood, 1.1f)
        }
        if (pieces >= 4) {
            // A Cossack hat and an embroidered scarf.
            drawRoundRect(Color(0xFF2A2F3A), Offset(-3.6f, -32f), Size(7.2f, 6f), CornerRadius(1.6f))
            poly(red, 3.2f, -31.6f, 6f, -28f, 2.6f, -28.4f)
            box(-4f, -20.7f, 8f, 1.8f, cream); box(2f, -20.5f, 1.9f, 6f, cream)
            for (i in 0..2) disc(-2.6f + i * 2.4f, -19.8f, .6f, red)
            disc(2.95f, -15.6f, .7f, red)
        }
    }
}

private fun DrawScope.snowman(pieces: Int, hop: Float, t: Float) = translate(0f, 103 - abs(sin(hop * 4 * PI.toFloat())) * 3) {
    copy(snowmen[pieces - 1])
    if (pieces >= 3) line(5f, -17f, 10f, -22 - if (hop > 0) sin(t * 18) * 4 else 0f, wood, 1.1f)
}

private val GIFTS = listOf(red, blue, green)

private fun DrawScope.gift(g: Gift) = translate(g.x, g.y) {
    rotate(sin(g.t * 2.4f) * 14, Offset.Zero) {
        dome(0f, -7f, 5.5f, cream)
        curve(cream, .6f) { moveTo(-5.5f, -7f); lineTo(0f, 0f); lineTo(5.5f, -7f) }
        box(-3f, -1f, 6f, 5f, GIFTS[g.color])
        box(-.6f, -1f, 1.2f, 5f, gold)
    }
}

/** The swallow of «Щедрик» goes round the theatre with something good to tell. */
private fun DrawScope.swallow(city: City) {
    val b = city.buildings.find { it.kind == Kind.OPERA } ?: return
    val k = 1 - city.swallow / City.SWALLOW_S
    val a = k * 4 * PI.toFloat() - PI.toFloat() / 2
    val flap = sin(city.time * 17) * 4
    val x = b.middle + cos(a) * 46
    val y = 34 + sin(a) * 15
    val alpha = minOf(1f, city.swallow * 3, k * 14)
    translate(x, y) {
        scale(if (sin(a) < 0) 1f else -1f, 1f, Offset.Zero) {
            val dark = Color(0xFF26406F)
            poly(dark, 0f, 0f, -4f, -5 - flap, 3f, -1f, alpha = alpha)
            poly(dark, 0f, 0f, -5f, 4 + flap * .4f, 3f, 0f, alpha = alpha)
            poly(dark, 5f, -1f, -4f, -1.6f, -11f, -4f, -6f, 0f, -10f, 2f, -3f, 1.2f, alpha = alpha)
            disc(4.4f, -.8f, 1.7f, dark, alpha)
            disc(4.6f, .1f, 1f, red, alpha)
            curve(cream, 1f, alpha) { moveTo(2f, .8f); lineTo(-3f, .8f) }
        }
    }
}

private val NOTES = listOf(gold, Color(0xFFFF9FAE), Color(0xFF9FD0FF))
private val HEARTS = listOf(red, Color(0xFFFF9FAE), gold)
private val BIRDS = listOf(snowWhite, red, Color(0xFFB98A5A))

internal fun DrawScope.speck(p: Speck, t: Float) {
    val k = p.left / p.life
    val out = (k * 2).coerceAtMost(1f)
    when (p.kind) {
        Bit.SMOKE -> halo(haze, p.x + sin(p.left * 2) * 1.5f, p.y, (3 + (1 - k) * 8) * p.size, .6f * minOf(1f, k * 1.3f) * minOf(1f, (1 - k) * 6))
        Bit.SNOW -> disc(p.x, p.y, p.size, Color.White, out)
        Bit.NOTE -> translate(p.x, p.y) { scale(p.size, Offset.Zero) { rotate(-23f, Offset(-1f, 2f)) { drawOval(NOTES[p.color], Offset(-3f, .5f), Size(4f, 3f), out) }; drawPath(NOTE, NOTES[p.color], out, Stroke(1f)) } }
        Bit.HEART -> translate(p.x, p.y) { scale(p.size * minOf(1f, (1 - k) * 6 + .2f), Offset.Zero) { drawPath(HEART, HEARTS[p.color], out) } }
        Bit.BIRD -> {
            val f = sin(t * 16 + p.size) * 3
            val c = BIRDS[p.color]
            curve(c, 1.3f, (k * 3).coerceAtMost(1f)) { moveTo(p.x - 4, p.y - f); quadraticTo(p.x - 1.5f, p.y - 1, p.x, p.y); quadraticTo(p.x + 1.5f, p.y - 1, p.x + 4, p.y - f) }
            // A bullfinch: red breast and black head.
            if (p.color > 0) { disc(p.x, p.y + .6f, 1.7f, c, out); disc(p.x + if (p.vx > 0) 1.6f else -1.6f, p.y - .4f, 1f, if (p.color == 1) black else wood, out) }
        }
        Bit.TREAT -> translate(p.x, p.y) {
            rotate(p.size * p.left * 170, Offset.Zero) {
                when (p.color) {
                    0 -> { drawPath(HEART, Color(0xFFC5432F), out); disc(0f, 0f, .9f, Color.White, out) }
                    // A kolach, the plaited ring of bread.
                    1 -> { drawCircle(Color(0xFFD99A4A), 2.6f, Offset.Zero, out, Stroke(2f)); for (i in 0..5) disc(cos(i * 1.047f) * 2.6f, sin(i * 1.047f) * 2.6f, .6f, cream, out) }
                    // A pampushka, with sugar on it.
                    2 -> { disc(0f, 0f, 3.2f, Color(0xFFE0A550), out); disc(-.6f, -.8f, 1.8f, cream, out) }
                    // A varenyk.
                    else -> { drawArc(cream, 180f, 180f, true, Offset(-3.8f, -3f), Size(7.6f, 7f), out); for (i in -2..2) disc(i * 1.6f, .5f, .8f, cream, out) }
                }
            }
        }
        Bit.SPARK -> translate(p.x, p.y) { val z = p.size * k; poly(if (p.color == 0) gold else cream, 0f, -z, z * .28f, -z * .28f, z, 0f, z * .28f, z * .28f, 0f, z, -z * .28f, z * .28f, -z, 0f, -z * .28f, -z * .28f, alpha = out) }
        Bit.ANGEL -> translate(p.x + sin(t * 1.6f) * 3, p.y) {
            val a = minOf(1f, k * 3, (1 - k) * 4)
            val w = sin(t * 7) * 2
            halo(warm, 0f, -7f, 19f, a * .9f)
            for (s in -1..1 step 2) poly(Color.White, 0f, -8f, s * 8f, -13 - w, s * 9f, -8 - w, s * 4f, -4f, alpha = a * .9f)
            poly(Color(0xFFF6F1E2), -1.8f, -9f, 1.8f, -9f, 4f, 1f, -4f, 1f, alpha = a)
            line(-2.6f, -1f, 2.6f, -1f, red, 1f, a)
            disc(0f, -11f, 2.2f, skin, a)
            drawOval(gold, Offset(-2.4f, -15.5f), Size(4.8f, 1.8f), a, Stroke(.8f))
        }
        Bit.STAR -> translate(p.x, p.y) {
            val a = minOf(1f, k * 3, (1 - k) * 4)
            halo(warm, 0f, 0f, 24f, a)
            for (i in 0 until 8) rotate(i * 45f + t * 20, Offset.Zero) { poly(if (i % 2 == 0) pale else gold, 0f, if (i % 2 == 0) -11f else -7f, 1.8f, -1.8f, 0f, 0f, -1.8f, -1.8f, alpha = a) }
        }
    }
}
