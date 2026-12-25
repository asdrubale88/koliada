package it.koliada.app.ui

import it.koliada.app.data.Mark
import it.koliada.app.data.Songs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SongMotionTest {
    private val row = 100f

    private fun tops(n: Int) = List(n) { it * row }

    /** The text at every frame of the whole song, with the player telling its position every 200 ms. */
    private fun play(motion: SongMotion, seconds: Int, jitter: (Int) -> Long = { 0 }): List<Float> {
        val ys = mutableListOf<Float>()
        for (f in 0 until seconds * 60) {
            val t = f * 1000.0 / 60
            motion.position((t.toLong() / 200 * 200 + jitter(f / 12)).coerceAtLeast(0), true)
            motion.frame(1000.0 / 60, true, 1f)
            ys += motion.y
        }
        return ys
    }

    @Test fun refrainIsWrittenAgainAndMarksAreKept() {
        val marks = listOf(Mark(1000, 0), Mark(2000, 1, 0), Mark(2500, 1, 1), Mark(3000, 0), Mark(4000, 3))
        assertEquals(listOf(Pass(0, 1000), Pass(1, 2000), Pass(0, 3000), Pass(3, 4000), Pass(2, null)), passes(marks, 4))
        assertEquals(listOf(Pass(0, null), Pass(1, null)), passes(emptyList(), 2))
    }

    /** What the person asked for: in every song with times, the text never goes back, not even by a pixel. */
    @Test fun textOnlyGoesDown() {
        for (song in Songs.all.filter { it.presetMarks.isNotEmpty() }) for (byLine in listOf(false, true)) for (rest in listOf(0f, 65f)) {
            val starts = passes(song.presetMarks, song.lines.size).mapNotNull { it.t }
            val motion = SongMotion(starts, byLine)
            motion.layout(tops(starts.size), starts.size * row, rest)
            // The position told by the player wobbles a little.
            val ys = play(motion, song.seconds!!) { (it * 37 % 90 - 45).toLong() }
            val steps = ys.zipWithNext { a, b -> b - a }
            assertTrue("${song.id} goes back: ${steps.min()}", steps.min() >= -.001f)
            assertTrue("${song.id} jumps: ${steps.max()}", steps.max() <= row * .06f)
            assertEquals("${song.id} stops early", starts.size - 1, motion.pass)
        }
    }

    /**
     * What the person asked for: no spurts between one line and the next. In every song, also with rows of different
     * heights (lines that wrap), the speed changes little by little, and the line being sung stays by the reading line.
     */
    @Test fun speedIsEvenInEverySong() {
        for (song in Songs.all.filter { it.presetMarks.isNotEmpty() }) for (heights in listOf(listOf(1f), listOf(1f, 1.6f, 1f, 1f, 1.6f))) {
            val rows = passes(song.presetMarks, song.lines.size)
            val starts = rows.mapNotNull { it.t }
            val tops = rows.runningFold(0f) { y, p -> y + row * heights[p.line % heights.size] }
            val motion = SongMotion(starts, false)
            motion.layout(tops.dropLast(1), tops.last(), 150f)
            val ys = play(motion, song.seconds!!)
            // Pixels per second, over each half second.
            val speeds = ys.windowed(31, 6) { (it.last() - it.first()) * 2 }
            val change = speeds.windowed(6) { abs(it.last() - it.first()) * 2 }.max()
            println("${song.id}: speed up to ${speeds.max()} px/s, changes by ${change} px/s in a second")
            assertTrue("${song.id} spurts: $change", change < row * .08f)
            val path = SongPath(starts, tops, tops.last())
            starts.forEachIndexed { i, t -> assertEquals("${song.id}, row $i", tops[i], path.continuous(t.toDouble()), row * .6f) }
        }
    }

    @Test fun continuousNeverStopsAndEndsAtTheEnd() {
        val path = SongPath(listOf(1000, 3000, 8000, 9000), tops(4), 400f)
        assertEquals(0f, path.continuous(0.0), 0f)
        for (t in 1500..18_000 step 100) assertTrue("stops at $t", path.continuous(t + 50.0) > path.continuous(t.toDouble()))
        assertEquals(400f, path.continuous(30_000.0), .01f)
        // Two lines marked at the same moment, or a single one, make no jump either.
        for (p in listOf(SongPath(listOf(0, 5000, 5000, 9000), tops(4), 400f), SongPath(listOf(2000), tops(1), 100f))) {
            val steps = (0..40_000 step 16).map { p.continuous(it.toDouble()) }.zipWithNext { a, b -> b - a }
            assertTrue(steps.min() >= 0f && steps.max() < 1f)
        }
    }

    /** A long introduction: the first line waits at the top, and the text sets off only with the singing. */
    @Test fun introductionWaitsAtTheTop() {
        for (byLine in listOf(false, true)) {
            val motion = SongMotion(List(10) { 12_000L + it * 5000 }, byLine)
            motion.layout(tops(10), 1000f, 70f)
            val ys = play(motion, 40)
            assertTrue("moves during the introduction", ys.take(12 * 60 - 40).all { it == 70f })
            val steps = ys.zipWithNext { a, b -> b - a }
            assertTrue("goes back", steps.min() >= 0f)
            if (!byLine) assertTrue("sets off abruptly", steps.zipWithNext { a, b -> b - a }.max() < .03f)
            // Once it has caught up, the text is where it would have been anyway.
            assertEquals(SongPath(List(10) { 12_000L + it * 5000 }, tops(10), 1000f).let { if (byLine) it.byLine(35_000.0) else it.continuous(35_000.0) }, ys[35 * 60 - 1], 1f)
            motion.drag(99_999f)
            assertEquals("dragged above the first line", 70f, motion.y, 0f)
        }
    }

    @Test fun byLineRestsWhileTheLineIsSung() {
        val path = SongPath(listOf(1000, 3000, 8000), tops(3), 300f)
        assertEquals(path.byLine(4000.0), path.byLine(7000.0), 0f)
        assertEquals(150f, path.byLine(8000.0), .01f)
        // Lines closer than a glide: still no jump.
        val quick = SongPath(listOf(1000, 1300, 1500, 1500, 2600), tops(5), 500f)
        val ys = (0..4000 step 10).map { quick.byLine(it.toDouble()) }
        assertTrue(ys.zipWithNext { a, b -> b - a }.min() >= 0f)
        assertEquals(400f, ys.last(), 0f)
    }

    @Test fun jumpToAnotherPointIsEased() {
        val motion = SongMotion(List(20) { it * 5000L }, false)
        motion.layout(tops(20), 2000f)
        motion.position(1000, true)
        val from = motion.y
        motion.position(60_000, true)
        val ys = List(60) { motion.frame(1000.0 / 60, true, 1f); motion.y }
        assertTrue("starts abruptly", ys.first() - from < 20f)
        assertEquals(12, motion.pass)
        assertTrue(ys.last() > 1200f)
        assertTrue(ys.zipWithNext { a, b -> b - a }.min() >= 0f)
    }

    @Test fun lookingAroundThenBackToTheSong() {
        val motion = SongMotion(List(20) { it * 5000L }, false)
        motion.layout(tops(20), 2000f)
        motion.position(10_000, true)
        motion.drag(-500f)
        val looked = motion.y
        fun run(s: Int, playing: Boolean) = repeat(s * 60) { f -> motion.position(motion.now, playing); motion.frame(1000.0 / 60, playing, 1f) }
        run(5, false)
        assertEquals("paused, it waits", looked, motion.y, 0f)
        // A line being drawn again (the word mark moved on) must not bring the text back.
        motion.layout(tops(20), 2000f)
        run(20, true)
        assertEquals("only the button brings it back", looked, motion.y, 0f)
        assertTrue(motion.held)
        motion.follow()
        assertTrue(!motion.held)
        run(2, true)
        assertTrue("${motion.y}", motion.y in 600f..700f)
        assertEquals("cannot be dragged past the end", 1900f, motion.run { drag(-99_999f); y }, 0f)
    }

    @Test fun aNewSizeKeepsTheSameLine() {
        val motion = SongMotion(List(20) { it * 5000L }, false)
        motion.layout(tops(20), 2000f)
        motion.position(10_000, true)
        val sung = motion.y
        motion.layout(tops(20).map { it * 2 }, 4000f)
        assertEquals("following the song", sung * 2, motion.y, 1f)
        motion.drag(-450f)
        val looked = motion.y
        motion.layout(tops(20), 2000f)
        assertTrue(motion.held)
        assertEquals("moved by hand", looked / 2, motion.y, 1f)
    }

    @Test fun pausingMovesNothing() {
        val motion = SongMotion(List(20) { it * 5000L }, false)
        motion.layout(tops(20), 2000f)
        play(motion, 12)
        val y = motion.y
        motion.position(11_900, false)
        assertTrue(motion.settled)
        assertEquals(y, motion.y, 0f)
    }
}
