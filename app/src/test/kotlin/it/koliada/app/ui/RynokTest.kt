package it.koliada.app.ui

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import it.koliada.app.data.CarolStar
import it.koliada.app.data.Tunes
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class)
class RynokTest {
    private fun Rynok.run(seconds: Float, alone: Boolean = true) = repeat((seconds * 60).toInt()) { step(1 / 60f, alone) }

    /** Moments of the row, one after the other in two columns. */
    private fun sheet(name: String, moments: List<Rynok.() -> Unit>, row: Rynok) {
        val k = 2.6f
        val w = 290f
        val h = ROW_FOOT - ROW_TOP + 6
        val image = ImageBitmap((2 * w * k).toInt(), (h * k * ((moments.size + 1) / 2)).toInt())
        CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
            drawRect(K.bg)
            moments.forEachIndexed { i, m ->
                row.m()
                translate((8 + i % 2 * w) * k, (i / 2 * h - ROW_TOP) * k) { scale(k, Offset.Zero) { row(row); rowFolk(row, CarolStar.ZVIZDA) } }
            }
        }
        File("build/screenshots/$name.png").also { it.parentFile!!.mkdirs() }.outputStream().use { image.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun pictures() {
        val row = Rynok(3)
        row.press(110f, 70f); row.release()
        while (row.stage != Stage.ENTERING) row.step(1 / 60f)
        sheet("rynok-carols", listOf<Rynok.() -> Unit>({ run(.3f) }, { run(.5f) }, { run(.5f) }, { run(1.5f) }, { run(2f) }, { run(3f) }) +
            listOf<Rynok.() -> Unit>({ while (stage != Stage.LEAVING) step(1 / 60f); run(.5f) }, { run(.7f) }, { while (stage != Stage.STREET) step(1 / 60f); run(1.5f) }, { run(2f) }), row)
    }

    @Test fun carollersTurnBackLittleByLittle() {
        val c = Carollers(0f)
        repeat(120) { c.walkTo(1 / 60f, 1000f, 46f) }
        assertEquals(46f, c.speed, .5f)
        var speed = c.speed
        var frames = 0
        val before = c.face.copyOf()
        while (c.turning(3) || frames == 0) {
            c.walkTo(1 / 60f, -1000f, 46f)
            assertTrue("jerk", abs(c.speed - speed) < 2f)
            for (i in c.face.indices) { assertTrue("sudden turn", abs(c.face[i] - before[i]) < .05f); before[i] = c.face[i] }
            speed = c.speed
            frames++
        }
        assertTrue("$frames frames", frames in 45..100)
        // And they stop where they were called, without going back and forth.
        val at = c.x
        var n = 0
        while (!c.walkTo(1 / 60f, at - 80, 46f)) assertTrue(n++ < 300)
        assertEquals(at - 80, c.x, 2f)
    }

    @Test fun carollersGoIntoEveryHouse() {
        val row = Rynok(5)
        val notes = mutableListOf<Int>()
        row.onNote = { notes += it }
        row.run(30f)
        assertTrue("until somebody touches them they go round in silence", notes.isEmpty())
        val c = Rynok(6)
        c.onNote = { notes += it }
        c.press(30f, 70f); c.release()
        assertEquals(listOf(Rynok.BELLS[0]), notes)
        val played = mutableListOf<String>()
        val houses = mutableListOf<Int>()
        var street = 0
        var before = c.stage
        // By themselves from then on, house after house, in another order at every round, until all the songs have been heard.
        for (n in 0 until 60 * 900) {
            c.step(1 / 60f)
            if (c.stage == before) continue
            before = c.stage
            when (c.stage) {
                Stage.INSIDE -> { played += c.playing!!.song.id; houses += c.houses.indexOf(c.houses.minBy { abs(it.middle - c.carollers.x) }); notes.clear(); assertTrue(c.carollers.inside.all { it == 1f }) }
                Stage.LEAVING -> { assertEquals(Tunes.of(played.last())!!.pitches, notes); if (played.size == 19) break }
                Stage.STREET -> street++
                Stage.WALKING -> assertTrue(c.carollers.inside.all { it == 0f })
                else -> Unit
            }
        }
        val songs = Tunes.famous.map { it.id }
        assertEquals("from the first to the last, and again", List(19) { songs[it % songs.size] }, played)
        val rounds = houses.take(18).chunked(6)
        for (round in rounds) assertEquals("every house, before going back to one", (0..5).toSet(), round.toSet())
        assertEquals("never the same round", 3, rounds.toSet().size)
        assertTrue("never the house they have just left", houses.zipWithNext().all { (a, b) -> a != b })
        assertEquals(3, street)
    }

    @Test fun calledElsewhereTheyComeOutAndGo() {
        for (after in listOf(.2f, .9f, 1.6f, 3f, 5f)) {
            val row = Rynok(6)
            row.press(26f, 70f); row.release()
            while (row.stage == Stage.WALKING) row.step(1 / 60f, false)
            row.run(after, alone = false)
            row.press(250f, 60f); row.release()
            assertEquals(Stage.LEAVING, row.stage)
            var n = 0
            while (row.stage != Stage.INSIDE) { row.step(1 / 60f, false); assertTrue(n++ < 60 * 20) }
            assertEquals(249f, row.carollers.x, 3f)
            assertEquals(0f, row.houses[0].party)
        }
    }

    @Test fun theFamousTunes() {
        assertEquals(6, Tunes.famous.size)
        for (s in Tunes.famous) {
            val t = Tunes.of(s.id)!!
            assertTrue("${s.id}: ${t.length} s", t.length in 6f..13.5f)
            assertTrue(s.id, t.pitches.min() == 67 && t.pitches.max() <= 86 && t.pitches.size == t.seconds.size)
        }
    }

    @Test fun slidingPlaysTheHousesInARow() {
        val row = Rynok(7)
        val notes = mutableListOf<Int>()
        row.onNote = { notes += it }
        row.press(20f, 60f)
        for (x in 21..265) row.slide(x.toFloat(), 60f)
        row.release()
        assertEquals(Rynok.BELLS.toList(), notes)
    }

    @Test fun nothingMovesByItselfWhenCalm() {
        val row = Rynok(9)
        row.run(20f, alone = false)
        assertTrue(row.specks.isEmpty())
        assertEquals(-26f, row.carollers.x)
        row.press(110f, 60f); row.release()
        assertTrue(row.awake)
        row.run(10f, alone = false)
        assertFalse(row.awake)
    }

    /** Fingers everywhere for ten minutes, at uneven frames. */
    @Test fun nothingBreaks() {
        val r = java.util.Random(4)
        val row = Rynok(10)
        repeat(20_000) {
            if (it % 40 == 0) { row.press(r.nextFloat() * 300 - 10, r.nextFloat() * 150 - 30); if (r.nextBoolean()) row.release() }
            row.slide(r.nextFloat() * 300, r.nextFloat() * 100)
            row.step(r.nextFloat() * .06f)
            for (h in row.houses) assertTrue("squash ${h.squash}", h.squash in -1f.. .8f)
            assertTrue(row.specks.size < 1500)
            assertTrue(row.carollers.x in -60f..300f && row.houses.all { it.party in 0f..1f })
        }
    }

    @Test fun aBellRisesAndDiesOut() {
        for (p in listOf(67, 76, 86)) {
            val s = Carillon.bellSound(p)
            assertEquals(0, s.first().toInt())
            assertTrue(abs(s.last().toInt()) < 20)
            assertTrue(s.maxOf { abs(it.toInt()) } in 8_000..20_000)
        }
    }
}
