package it.koliada.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.koliada.app.data.RowIdea
import it.koliada.app.data.Song
import it.koliada.app.data.Songs
import it.koliada.app.data.Tune
import it.koliada.app.data.Tunes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/*
 * The six coloured houses at the end of the songs, and the two ways they come to life. As in City.kt there is only what
 * happens here, in units of the drawing (274 wide, with the street at 96); how it looks is in RynokArt.kt.
 */

internal const val ROW_WIDTH = 274f
/** What is over the houses, for what flies out of them, and where the picture ends. */
internal const val ROW_TOP = -30f
internal const val ROW_FOOT = 118f
internal const val GROUND_Y = 96f

internal class Pane(val x: Float, val y: Float, var on: Boolean) {
    var level = if (on) 1f else 0f
    var flash = 0f
    /** Its shutters are open. */
    var open = false
}

internal class RowHouse(val i: Int, val x: Float, val width: Float, val eave: Float, val steps: Boolean, val color: Int, firstPane: Float, floor: Float, lit: String) {
    val middle = x + width / 2
    val top = eave - if (steps) 17 else 18
    /** Three to a floor; where the door is there is none. */
    val panes = lit.mapIndexedNotNull { k, c -> if (k == 7) null else Pane(x + width * PLACES[k % 3], firstPane + floor * (k / 3) + 4.25f, c == '1') }
    var squash = 0f
    var squashSpeed = 0f
    var snow = 1f
    /** Seconds left with somebody at the door. */
    var door = 0f
    /** The door is open for the carollers, and how much light comes out of it. */
    var doorway = false
    var glow = 0f
    /** The party inside, from 0 to 1. */
    var party = 0f
    var walls: Sprite? = null
    var roof: Sprite? = null

    private companion object { val PLACES = floatArrayOf(.2f, .5f, .8f) }
}

internal class RowBall(val x0: Float, val target: RowHouse) { var t = 0f }
/** The name of the [song] played over the house in [x]. */
internal class Heard(val song: Song, val x: Float) { var t = 0f; var end = 4.5f }

/** What the carollers are doing. */
internal enum class Stage { WALKING, ENTERING, INSIDE, LEAVING, STREET }

internal class Served(val dish: Int, val x: Float, val y: Float) { var t = 0f }

@Stable
internal class Rynok(idea: RowIdea, seed: Long = Random.nextLong(), private val songs: List<Song> = Songs.all) {
    private val r = Random(seed)
    var idea by mutableStateOf(idea); private set
    var houses = emptyList<RowHouse>(); private set
    val specks = mutableListOf<Speck>()
    val balls = mutableListOf<RowBall>()
    var cat = Cat<RowHouse?>(null, 0f, 0f); private set
    var carollers = Carollers(0f); private set
    /** The house the carollers are singing at. */
    private var host: RowHouse? = null
    private var guests: RowHouse? = null
    private var wait = 0f
    val visited = mutableSetOf<Int>()
    val found = mutableSetOf<Int>()
    var served: Served? = null; private set
    /** The first star of Christmas Eve is up by this much. */
    var star = 0f; private set
    var time = 0f; private set

    /** Somebody has touched them lately. */
    var awake by mutableStateOf(false); private set
    private var left = 0f
    /** The houses, and whoever lives there, are to be drawn again. */
    var backFrames by mutableIntStateOf(0); private set
    var frames by mutableIntStateOf(0); private set
    private var ticks = 0
    private var lastFrame = 0L

    private var held: RowHouse? = null

    /** Sounds the bell of that pitch. */
    var onNote: (Int) -> Unit = {}
    private var tune: Tune? = null
    private var tuneAt = 0
    private var tuneNext = 0f
    /** The next of the [songs] to be played in a house. */
    private var songAt = 0
    /** The song of the party, for its name to be read over the house. */
    var playing: Heard? = null; private set
    /** The tunes are heard once somebody has touched the houses: until then the carollers go round in silence. */
    private var heard = false
    var stage = Stage.WALKING; private set

    init { start(idea) }

    fun start(with: RowIdea) {
        idea = with
        houses = listOf(
            RowHouse(0, 4f, 44f, 48f, true, 0, 55f, 12.667f, "110101011"), RowHouse(1, 49f, 40f, 38f, false, 1, 45f, 16f, "110101001"),
            RowHouse(2, 90f, 48f, 44f, true, 2, 51f, 14f, "011110101"), RowHouse(3, 139f, 42f, 34f, false, 3, 41f, 17.333f, "110101001"),
            RowHouse(4, 182f, 46f, 46f, true, 4, 53f, 13.333f, "101011100"), RowHouse(5, 229f, 40f, 40f, false, 5, 47f, 15.333f, "110101001"),
        )
        specks.clear(); balls.clear(); visited.clear(); found.clear()
        cat = houses[3].let { Cat(it, it.middle, it.top) }
        carollers = Carollers(-26f)
        host = null; guests = null; served = null; held = null
        heard = false; stage = Stage.WALKING; tune = null; playing = null; songAt = 0
        wait = 1.5f; star = 0f
        frames++; backFrames++
    }

    private fun rnd(a: Float, b: Float) = a + (b - a) * r.nextFloat()

    // --- What moves ---

    fun frame(dt: Float, alone: Boolean, at: Long) {
        if (at == lastFrame) return
        lastFrame = at
        step(dt.coerceAtMost(.06f), alone)
        frames++
        ticks++
        // Lights that only fade do not need as many frames as what moves.
        if (awake || ticks % 3 == 0 || houses.any { abs(it.squashSpeed) > .02f || it.door > 0 || it.party > 0 || it.doorway || it.glow > 0 }) backFrames++
    }

    /** [alone]: they move by themselves; otherwise only what a touch has set off. */
    fun step(dt: Float, alone: Boolean = true) {
        time += dt
        left -= dt
        if (left <= 0 && held == null) awake = false
        moveHouses(dt, alone)
        if (idea == RowIdea.CAROLS) moveCat(dt, alone)
        moveSpecks(dt)
        served?.let { it.t += dt; if (it.t > SERVED_S) served = null }
        if (star > 0) { star = minOf(1f, star + dt * .5f); if (star == 1f && r.nextFloat() < dt * 5) gold(STAR_X + rnd(-14f, 14f), STAR_Y + rnd(-14f, 14f), 1) }
        if (idea == RowIdea.CAROLS) { goRound(dt, alone); tune(dt) }
    }

    private fun moveHouses(dt: Float, alone: Boolean) {
        for (h in houses) {
            h.squashSpeed += (-h.squash * 190 - h.squashSpeed * 8) * dt
            h.squash += h.squashSpeed * dt
            h.snow = minOf(1f, h.snow + dt * .14f)
            h.door = maxOf(0f, h.door - dt)
            h.glow = (h.glow + if (h.doorway) dt * 4 else -dt * 3).coerceIn(0f, 1f)
            for (p in h.panes) { p.flash = maxOf(0f, p.flash - dt * 2); p.level += ((if (p.on) 1f else 0f) - p.level) * minOf(1f, dt * 9) }
        }
        if (!alone) return
        if (r.nextFloat() < dt * 1.6f) {
            val p = houses.random(r).panes.random(r)
            val lit = houses.sumOf { h -> h.panes.count { it.on } }
            if (!p.open) p.on = if (lit < 24) true else if (lit > 36) false else !p.on
        }
        if (r.nextFloat() < dt * 3) { val h = houses.random(r); specks += Speck(Bit.SMOKE, h.x + h.width * .76f, h.top + 3, rnd(1f, 4f), rnd(-10f, -6f), 3f, 1.1f) }
    }

    private fun moveCat(dt: Float, alone: Boolean) {
        val c = cat
        val h = c.house!!
        c.t += dt
        val from = c.from
        if (from == null) {
            c.x = h.middle
            c.y = h.top + h.squash * (GROUND_Y - h.top)
            if (c.t > 7 && alone) leap()
            return
        }
        val k = (c.t / .75f).coerceAtMost(1f)
        c.x = from.first + (h.middle - from.first) * k
        c.y = from.second + (h.top - from.second) * k - 80 * k * (1 - k)
        if (k >= 1) { c.from = null; c.t = 0f; h.squashSpeed += 2; shed(h) }
    }

    private fun leap() {
        val c = cat
        val to = houses.filter { abs(it.i - c.house!!.i) == 1 }.random(r)
        c.from = c.x to c.y
        c.way = if (to.middle > c.x) 1 else -1
        c.house = to
        c.t = 0f
    }

    private fun moveSpecks(dt: Float) {
        for (i in specks.indices.reversed()) {
            val p = specks[i]
            p.left -= dt
            if (p.left <= 0) { specks.removeAt(i); continue }
            when (p.kind) {
                Bit.SNOW -> { p.vy += 75 * dt; if (p.y > GROUND_Y + 1) { p.vy = 0f; p.vx = 0f } }
                Bit.TREAT -> p.vy += 60 * dt
                Bit.NOTE, Bit.HEART -> p.vx += sin(p.left * 7) * 30 * dt
                else -> Unit
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
        for (i in balls.indices.reversed()) {
            val b = balls[i]
            b.t += dt / .6f
            if (b.t < 1) continue
            balls.removeAt(i)
            b.target.squashSpeed += 4
            shed(b.target)
            b.target.panes.forEach { it.on = true }
        }
    }

    /** From door to door: in every house there is a party, with the beginning of another song. After the sixth the whole street plays. */
    private fun goRound(dt: Float, alone: Boolean) {
        val c = carollers
        c.dance = maxOf(0f, c.dance - dt)
        for (h in houses) h.party = (h.party + if (h === host && stage == Stage.INSIDE || stage == Stage.STREET) dt * 2.5f else -dt * 1.4f).coerceIn(0f, 1f)
        val h = host
        when (stage) {
            Stage.WALKING -> {
                if (c.singing > 0) { c.singing -= dt; c.walk(dt, 0f); if (r.nextFloat() < dt * 4) note(c.x + rnd(-18f, 18f), 76f); return }
                if (guests == null && alone) { wait -= dt; if (wait < 0) guests = houses.filter { it.i !in visited }.minByOrNull { abs(it.middle - c.x) } }
                val to = guests
                if (to == null) c.walk(dt, 0f)
                else if (c.walkTo(dt, to.middle, 36f)) { host = to; guests = null; stage = Stage.ENTERING; to.squashSpeed -= 2.5f; to.doorway = true }
            }
            Stage.ENTERING -> {
                c.walk(dt, 0f)
                if (c.goIn(dt)) { h!!.doorway = false; stage = Stage.INSIDE; sing(h) }
            }
            Stage.INSIDE -> {
                c.walk(dt, 0f)
                if (r.nextFloat() < dt * 5) heart(h!!.middle + rnd(-14f, 14f), h.top - 2)
                if (tune == null) {
                    visited += h!!.i
                    h.door = DOOR_S
                    repeat(4) { specks += Speck(Bit.TREAT, h.middle, 84f, rnd(-9f, 9f), rnd(-42f, -30f), 1.3f, rnd(-1f, 1f), r.nextInt(4)) }
                    leave()
                }
            }
            Stage.LEAVING -> {
                c.walk(dt, 0f)
                if (c.comeOut(dt)) {
                    h!!.doorway = false
                    host = null
                    wait = rnd(.6f, 1.4f)
                    stage = Stage.WALKING
                    if (visited.size == houses.size) {
                        visited.clear()
                        if (guests == null) { stage = Stage.STREET; c.dance = 3.2f; c.singing = STREET_S; play(STREET_TUNE); houses.forEach { light(it); heart(it.middle, it.top - 4) } }
                    }
                }
            }
            Stage.STREET -> {
                c.walk(dt, 0f)
                c.singing -= dt
                if (r.nextFloat() < dt * 4) note(c.x + rnd(-18f, 18f), 76f)
                if (c.singing <= 0) { stage = Stage.WALKING; tune = null }
            }
        }
    }

    private fun leave() { stage = Stage.LEAVING; tune = null; host!!.doorway = true }

    /** The party in the house, with the next song: from the first to the last, and then again. */
    private fun sing(h: RowHouse) {
        val song = songs[songAt++ % songs.size]
        light(h)
        shed(h)
        gold(h.middle, h.top, 14)
        playing = Heard(song, h.middle)
        play(Tunes.of(song.id)!!)
    }

    // --- The bells ---

    private fun play(t: Tune) { tune = t; tuneAt = 0; tuneNext = .25f }

    private fun tune(dt: Float) {
        // The name goes away with the carollers.
        playing?.let { it.t += dt; if (stage != Stage.INSIDE) it.end = minOf(it.end, it.t + .35f); if (it.t > it.end) playing = null }
        val t = tune ?: return
        tuneNext -= dt
        while (tuneNext <= 0) {
            if (tuneAt == t.pitches.size) { tune = null; return }
            val pitch = t.pitches[tuneAt]
            if (heard) onNote(pitch)
            tuneNext += t.seconds[tuneAt++]
            val low = t.pitches.min()
            val place = (pitch - low) / (t.pitches.max() - low + 1f)
            // In the street every note has its house; inside a house, its window.
            if (stage == Stage.STREET) bounce(houses[(place * houses.size).toInt()])
            else host?.let { h ->
                h.squashSpeed -= 2.6f
                h.panes[h.panes.size - 1 - (place * h.panes.size).toInt()].flash = 1f
                if (tuneAt % 2 == 0) note(h.middle + rnd(-12f, 12f), h.top - 6)
            }
        }
    }

    private fun bounce(h: RowHouse) {
        h.squashSpeed -= 5
        h.panes.forEach { it.flash = 1f }
        note(h.middle + rnd(-5f, 5f), h.top - 6)
    }

    /** A house touched plays its note, and the carollers come to it. From then on they are heard, until the houses are out of sight. */
    private fun call(h: RowHouse) {
        heard = true
        if (h === host && stage != Stage.LEAVING) { h.squashSpeed -= 5; gold(h.middle, h.top, 10); heart(h.middle, h.top - 4); return }
        bounce(h)
        onNote(BELLS[h.i])
        if (stage == Stage.INSIDE || stage == Stage.ENTERING) leave()
        if (stage == Stage.STREET) { stage = Stage.WALKING; tune = null }
        carollers.singing = 0f
        guests = h
    }

    /** They are out of sight. */
    fun hush() { heard = false }

    // --- Small things ---

    private fun light(h: RowHouse) = h.panes.forEach { it.on = true }
    private fun note(x: Float, y: Float) { specks += Speck(Bit.NOTE, x, y, rnd(-6f, 6f), rnd(-24f, -16f), 1.8f, 1.5f, r.nextInt(3)) }
    private fun heart(x: Float, y: Float) { specks += Speck(Bit.HEART, x, y, rnd(-7f, 7f), rnd(-20f, -12f), 1.7f, 1.2f, r.nextInt(3)) }
    private fun gold(x: Float, y: Float, n: Int) = repeat(n) { val a = rnd(0f, 2 * PI.toFloat()); val v = rnd(8f, 34f); specks += Speck(Bit.SPARK, x, y, cos(a) * v, sin(a) * v - 8, rnd(.7f, 1.5f), 2.6f, r.nextInt(2)) }

    private fun shed(h: RowHouse) {
        if (h.snow < .6f) return
        h.snow = 0f
        repeat(16) { val f = r.nextFloat(); specks += Speck(Bit.SNOW, h.x + f * h.width, h.top + abs(f - .5f) * 2 * (h.eave - h.top), rnd(-9f, 9f), rnd(-18f, 2f), 1.4f, rnd(1f, 2.3f)) }
    }

    // --- Fingers ---

    private fun houseAt(x: Float, y: Float) = if (y > GROUND_Y + 3) null else houses.find { x >= it.x - .5f && x <= it.x + it.width + .5f && y > it.top - 10 }

    fun press(x: Float, y: Float) {
        awake = true
        left = 9f
        val h = houseAt(x, y)
        held = h
        if (idea == RowIdea.CAROLS && stage == Stage.WALKING && y > 74 && abs(x - carollers.x) < 24) {
            carollers.dance = 3.2f
            carollers.singing = maxOf(carollers.singing, 3.2f)
            repeat(3) { heart(carollers.x - 24 * carollers.way, 78f) }
            held = null
            return
        }
        if (idea == RowIdea.CAROLS && cat.from == null && hypot(x - cat.x, y - cat.y + 6) < 11) { leap(); heart(cat.x, cat.y - 12); held = null; return }
        if (h == null) { if (y >= GROUND_Y - 2) balls += RowBall(x, houses.random(r)) else gold(x, y, 7); return }
        when (idea) {
            RowIdea.SUPPER -> serve(h, x, y)
            RowIdea.CAROLS -> { call(h); if (r.nextFloat() < .4f) shed(h) }
        }
    }

    /** Sliding over the houses plays them one after the other. */
    fun slide(x: Float, y: Float) {
        left = 9f
        if (idea != RowIdea.CAROLS) return
        val h = houseAt(x, y) ?: return
        if (h !== held) { held = h; call(h) }
    }

    fun release() { held = null }

    /** Behind every window there is one of the twelve dishes of Christmas Eve. With the last one the first star comes up. */
    private fun serve(h: RowHouse, x: Float, y: Float) {
        h.squashSpeed -= 2.4f
        val p = h.panes.minBy { hypot(it.x - x, it.y - y) }
        p.on = true
        p.open = true
        p.flash = 1f
        if (found.size == DISHES) { found.clear(); star = 0f; houses.forEach { q -> q.panes.forEach { it.open = it === p } } }
        val dish = (0 until DISHES).filter { it !in found }.random(r)
        found += dish
        served = Served(dish, p.x.coerceIn(46f, 228f), p.y)
        gold(p.x, p.y, 8)
        if (found.size == DISHES) { star = .001f; houses.forEach { q -> q.panes.forEach { it.on = true; it.flash = 1f } } }
    }

    internal companion object {
        const val DISHES = 12
        const val SERVED_S = 2.8f
        const val DOOR_S = 2.4f
        const val STAR_X = 137f
        const val STAR_Y = -9f
        /** G, A, B flat, C, D, F: what each house plays when touched. */
        val BELLS = intArrayOf(67, 69, 70, 72, 74, 77)
        const val STREET_S = 5.6f
        /** For the whole street, the beginning of «Щедрик» over and over, higher at the end. */
        val STREET_TUNE = Tune(
            List(2) { listOf(70, 69, 70, 67) }.flatten() + List(2) { listOf(77, 76, 77, 74) }.flatten(),
            List(4) { listOf(.42f, .21f, .21f, .42f) }.flatten(),
        )
    }
}
