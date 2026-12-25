package it.koliada.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.koliada.app.data.Mark
import it.koliada.app.data.lineStarts
import kotlin.math.abs

/** One time a line is sung. The refrain gives a new pass every time it comes back. [t] is null for a line without a time. */
internal data class Pass(val line: Int, val t: Long?)

/**
 * The song written out as it is sung, so that reading only ever goes down. The recorded marks stay as they are:
 * every start of a line becomes a row. Lines that were never marked follow at the end, so that none is lost.
 */
internal fun passes(marks: List<Mark>, lineCount: Int): List<Pass> {
    val timed = lineStarts(marks).filter { it.line in 0 until lineCount }.map { Pass(it.line, it.t) }
    val seen = timed.mapTo(HashSet()) { it.line }
    return timed + (0 until lineCount).filter { it !in seen }.map { Pass(it, null) }
}

internal fun ease(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** Where the text has to be at each moment: the distance from the top of the song to the reading line, in pixels. */
internal class SongPath(private val starts: List<Long>, private val tops: List<Float>, private val end: Float) {
    private val n = starts.size
    private fun gap(i: Int) = (starts[i + 1] - starts[i]).coerceAtLeast(1).toFloat()

    /**
     * The corners of the broken line that joins the starts of the lines: when, and by how much the speed changes there.
     * The last line takes [LAST_MS] to leave room to the picture that closes the song, and there the text ends.
     */
    private val corners: List<Pair<Double, Double>>
    private val firstSpeed: Double

    init {
        var at = starts.firstOrNull()?.toDouble() ?: 0.0
        var speed = 0.0
        var first = 0.0
        corners = buildList {
            for (i in 0 until n) {
                val ms = if (i < n - 1) gap(i).toDouble() else LAST_MS
                val next = ((if (i < n - 1) tops[i + 1] else end) - tops[i]) / ms
                if (i == 0) first = next else add(at to next - speed)
                speed = next
                at += ms
            }
            add(at to -speed)
        }
        firstSpeed = first
    }

    fun passAt(t: Double): Int = starts.indexOfLast { it <= t }

    /**
     * The text never stops, and its speed changes too slowly to be noticed. If every line took exactly as long to go by
     * as it takes to sing, the text would brake and spurt between a long line and a short one. So the speed is the
     * average of the [EVEN_MS] before and after (the nearer, the more it counts): lines pass the reading line a little
     * early or late, by about half a row at most. Never goes back, because no line has a negative speed.
     */
    fun continuous(t: Double): Float {
        if (n == 0) return 0f
        val y = tops[0] + firstSpeed * (t - starts[0]) + corners.sumOf { (at, change) -> change * bend(t - at) }
        return y.toFloat().coerceIn(tops[0], maxOf(end, tops[0]))
    }

    /** From 0 to [x], as max(0, x), but with the corner rounded over [EVEN_MS] on each side. */
    private fun bend(x: Double): Double = when {
        x <= -EVEN_MS -> 0.0
        x >= EVEN_MS -> x
        else -> (EVEN_MS - abs(x)).let { it * it * it / (6 * EVEN_MS * EVEN_MS) } + maxOf(x, 0.0)
    }

    /** The text rests, and glides down across the start of each line. Two glides never overlap. */
    fun byLine(t: Double): Float {
        if (n == 0) return 0f
        val near = starts.indexOfLast { it <= t }
        for (i in listOf(near, near + 1)) {
            if (i !in 1 until n) continue
            val half = minOf(GLIDE_MS / 2, gap(i - 1) / 2, if (i < n - 1) gap(i) / 2 else GLIDE_MS / 2)
            if (abs(t - starts[i]) < half) return tops[i - 1] + (tops[i] - tops[i - 1]) * ease(((t - starts[i]) / (2 * half)).toFloat() + .5f)
        }
        return tops[near.coerceAtLeast(0)]
    }

    private companion object {
        const val GLIDE_MS = 900f
        /** How long the last line takes to leave room to the picture that closes the song. */
        const val LAST_MS = 9000.0
        const val EVEN_MS = 8000.0
    }
}

/**
 * Where the text is when its path is at [path] but it begins the song [rest] pixels further on, with the first line at the
 * top of the screen: it stays there until the singing starts, then sets off gently and has caught up with its path
 * after twice that distance. It never goes back.
 */
internal fun fromTheTop(path: Float, rest: Float): Float {
    if (rest <= 0f || path >= 2 * rest) return path
    val near = rest - abs(path - rest)
    return maxOf(path, rest) + if (near > 0) near * near / (4 * rest) else 0f
}

/**
 * Moves the text along its path. The player tells its position five times a second: in between, time runs on by itself
 * and small differences are recovered by going a little faster or slower, never backwards.
 */
internal class SongMotion(private val starts: List<Long>, private val byLine: Boolean) {
    /** The moment of the song the text is at, in milliseconds. */
    var now by mutableLongStateOf(0)
        private set
    private var path = SongPath(starts, List(starts.size) { 0f }, 0f)
    private var known: List<Float> = emptyList()
    private var rest = 0f
    private var low = 0f
    private var high = 0f
    private var time = Double.NaN
        set(v) { field = v; now = v.toLong() }
    private var sample = 0L
    private var age = 0.0
    private var blendFrom = 0f
    private var blendLeft = 0.0
    /** The person moved the text by hand: it stays where they left it until they ask to [follow] the song again. */
    var held by mutableStateOf(false)
        private set

    /** Pixels from the top of the song to the reading line. */
    var y by mutableFloatStateOf(0f)
        private set
    /** The pass being sung, -1 before the first. */
    var pass by mutableIntStateOf(-1)
        private set
    val settled: Boolean get() = blendLeft <= 0

    private fun place() = fromTheTop(if (byLine) path.byLine(time) else path.continuous(time), rest)

    private fun travel() { held = false; blendFrom = y; blendLeft = BLEND_MS }

    /**
     * The rows have (new) heights: [tops] of all of them, and where the song [end]s. [rest] is how far the first line is
     * above the reading line when it is at the top of the screen.
     */
    fun layout(tops: List<Float>, end: Float, rest: Float = 0f) {
        if (known == tops + end && this.rest == rest) return
        val old = known
        known = tops + end
        this.rest = rest
        path = SongPath(starts, tops.take(starts.size), if (tops.size > starts.size) tops[starts.size] else end)
        low = maxOf(tops.firstOrNull() ?: 0f, rest)
        high = maxOf(tops.lastOrNull() ?: 0f, low)
        blendLeft = 0.0
        // Text moved by hand stays on the same line in its new size.
        if (held && old.size > 1 && old.size == known.size) y = moved(y, old, known).coerceIn(low, high)
        else { held = false; if (!time.isNaN()) y = place() }
    }

    /** The point of the [new] rows that corresponds to [y] among the [old] ones. */
    private fun moved(y: Float, old: List<Float>, new: List<Float>): Float {
        val i = old.indexOfLast { it <= y }.coerceIn(0, old.lastIndex - 1)
        val share = (y - old[i]) / (old[i + 1] - old[i]).coerceAtLeast(1f)
        return new[i] + (new[i + 1] - new[i]) * share
    }

    /** The player is at [pos]. A jump (the person moved to another point) is covered in one eased motion. */
    fun position(pos: Long, playing: Boolean) {
        if (time.isNaN()) {
            time = pos.toDouble()
            sample = pos
            pass = path.passAt(time)
            y = place()
            return
        }
        if (pos != sample || !playing) { sample = pos; age = 0.0 }
        if (abs(sample + age - time) > if (playing) JUMP_MS else PAUSED_JUMP_MS) {
            time = sample + age
            pass = path.passAt(time)
            travel()
        }
    }

    fun frame(ms: Double, playing: Boolean, speed: Float) {
        if (time.isNaN()) return
        if (playing) {
            // Should the audio stall, the text waits for it.
            age = (age + ms * speed).coerceAtMost(STALL_MS)
            val behind = sample + age - time
            time += ms * (speed + (behind / 1000).coerceIn(-.2, .2)).coerceAtLeast(0.0)
            pass = path.passAt(time)
        }
        if (held) return
        val to = place()
        y = if (blendLeft > 0) {
            blendLeft -= ms
            blendFrom + (to - blendFrom) * ease((1 - blendLeft / BLEND_MS).toFloat())
        } else to
    }

    /** The person drags the text by [delta] pixels; returns how much of it was used. */
    fun drag(delta: Float): Float {
        val before = y
        held = true
        blendLeft = 0.0
        y = (y - delta).coerceIn(minOf(low, before), maxOf(high, before))
        return before - y
    }

    /** Back to the line being sung. */
    fun follow() { if (held) travel() }

    private companion object {
        const val BLEND_MS = 700.0
        const val JUMP_MS = 700.0
        /** More than the time between two positions told by the player, so that pausing moves nothing. */
        const val PAUSED_JUMP_MS = 250.0
        const val STALL_MS = 500.0
    }
}
