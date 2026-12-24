package it.koliada.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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

    // Monotone cubic (Fritsch-Carlson): it meets the start of every line and never goes back in between.
    private val slopes: List<Float> = run {
        val d = List((n - 1).coerceAtLeast(0)) { (tops[it + 1] - tops[it]) / gap(it) }
        List(n) { i ->
            when {
                n < 2 || i == n - 1 -> 0f
                i == 0 -> d[0]
                d[i - 1] + d[i] <= 0f -> 0f
                else -> 2 * d[i - 1] * d[i] / (d[i - 1] + d[i])
            }
        }
    }

    fun passAt(t: Double): Int = starts.indexOfLast { it <= t }

    /** The text never stops: each line takes as long to go by as it takes to sing. */
    fun continuous(t: Double): Float {
        if (n == 0) return 0f
        val i = passAt(t)
        if (i < 0) return tops[0] - (((starts[0] - t) * slopes[0]).toFloat()).coerceAtMost(LEAD_IN * (end / n))
        if (i == n - 1) return tops[i] + (end - tops[i]) * ease(((t - starts[i]) / LAST_MS).toFloat())
        val h = gap(i)
        val u = ((t - starts[i]) / h).toFloat()
        val u2 = u * u
        val u3 = u2 * u
        return tops[i] * (2 * u3 - 3 * u2 + 1) + slopes[i] * h * (u3 - 2 * u2 + u) +
            tops[i + 1] * (3 * u2 - 2 * u3) + slopes[i + 1] * h * (u3 - u2)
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
        /** Before the first line the text waits lower down by this share of a line. */
        const val LEAD_IN = .7f
    }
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
    private var low = 0f
    private var high = 0f
    private var time = Double.NaN
        set(v) { field = v; now = v.toLong() }
    private var sample = 0L
    private var age = 0.0
    private var blendFrom = 0f
    private var blendLeft = 0.0
    /** The person is looking around: how long ago they last moved the text, or null when it follows the song. */
    private var idle: Double? = null

    /** Pixels from the top of the song to the reading line. */
    var y by mutableFloatStateOf(0f)
        private set
    /** The pass being sung, -1 before the first. */
    var pass by mutableIntStateOf(-1)
        private set
    val settled: Boolean get() = blendLeft <= 0

    private fun place() = if (byLine) path.byLine(time) else path.continuous(time)

    private fun travel() { idle = null; blendFrom = y; blendLeft = BLEND_MS }

    /** The rows have (new) heights: [tops] of all of them, and where the song [end]s. */
    fun layout(tops: List<Float>, end: Float) {
        if (known == tops + end) return
        known = tops + end
        path = SongPath(starts, tops.take(starts.size), if (tops.size > starts.size) tops[starts.size] else end)
        low = tops.firstOrNull() ?: 0f
        high = tops.lastOrNull() ?: 0f
        idle = null
        blendLeft = 0.0
        if (!time.isNaN()) y = place()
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
            idle?.let { if (it + ms > LOOK_MS) travel() else idle = it + ms }
        }
        if (idle != null) return
        val to = place()
        y = if (blendLeft > 0) {
            blendLeft -= ms
            blendFrom + (to - blendFrom) * ease((1 - blendLeft / BLEND_MS).toFloat())
        } else to
    }

    /** The person drags the text by [delta] pixels; returns how much of it was used. */
    fun drag(delta: Float): Float {
        val before = y
        idle = 0.0
        blendLeft = 0.0
        y = (y - delta).coerceIn(minOf(low, before), maxOf(high, before))
        return before - y
    }

    /** Back to the line being sung. */
    fun follow() { if (idle != null) travel() }

    private companion object {
        const val BLEND_MS = 700.0
        const val JUMP_MS = 700.0
        /** More than the time between two positions told by the player, so that pausing moves nothing. */
        const val PAUSED_JUMP_MS = 250.0
        const val STALL_MS = 500.0
        const val LOOK_MS = 2500.0
    }
}
