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
import androidx.test.core.app.ApplicationProvider
import it.koliada.app.data.CarolStar
import it.koliada.app.data.Prefs
import it.koliada.app.data.RowIdea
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
        sheet("rynok-curious", listOf({ run(3f) }, { press(110f, 70f); run(.1f) }, { slide(150f, 70f); run(.5f) }, { release(); repeat(4) { press(262f, 104f); release() }; run(.35f) }), Rynok(RowIdea.CURIOUS, 1))
        sheet("rynok-supper", (0 until 12).map<Int, Rynok.() -> Unit> { i -> { press(20f + i * 21, 70f); release(); run(1.2f) } } + listOf({ run(4f) }), Rynok(RowIdea.SUPPER, 2))
        // They turn back at the third picture.
        sheet("rynok-carols", listOf<Rynok.() -> Unit>({ press(160f, 70f); release(); run(4f) }, { press(20f, 70f); release(); run(.25f) }) + List(6) { { run(.2f) } } + listOf({ run(5.2f) }, { run(1.2f) }), Rynok(RowIdea.CAROLS, 3))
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

    @Test fun carollersVisitEveryHouse() {
        val row = Rynok(RowIdea.CAROLS, 5)
        val notes = mutableListOf<Int>()
        row.onNote = { notes += it }
        row.run(60f)
        assertTrue("by themselves they go round in silence", notes.isEmpty())
        val called = Rynok(RowIdea.CAROLS, 6)
        called.onNote = { notes += it }
        called.press(30f, 70f); called.release()
        assertEquals(listOf(0), notes)
        called.run(6f, alone = false)
        assertEquals("the beginning of the carol, twice", listOf(0, 2, 1, 2, 0, 2, 1, 2, 0), notes)
        assertEquals(setOf(0), called.visited)
        // All the others: then the street plays and the goat dances.
        var danced = false
        for (h in called.houses.drop(1)) { called.press(h.middle, 60f); called.release(); repeat(500) { called.step(1 / 60f, false); if (called.carollers.dance > 0) danced = true } }
        assertTrue(danced)
    }

    @Test fun slidingPlaysTheHousesInARow() {
        val row = Rynok(RowIdea.CAROLS, 7)
        val notes = mutableListOf<Int>()
        row.onNote = { notes += it }
        row.press(20f, 60f)
        for (x in 21..265) row.slide(x.toFloat(), 60f)
        row.release()
        assertEquals((0..5).toList(), notes)
    }

    @Test fun twelveDishesAndThenTheStar() {
        val row = Rynok(RowIdea.SUPPER, 8)
        repeat(11) { row.press(160f, 60f); row.release(); row.run(.2f) }
        assertEquals(11, row.found.size)
        assertEquals(0f, row.star)
        row.press(160f, 60f); row.release(); row.run(3f)
        assertEquals((0 until 12).toSet(), row.found)
        assertEquals(1f, row.star)
        row.press(160f, 60f); row.release()
        assertEquals("a new supper", 1, row.found.size)
    }

    @Test fun nothingMovesByItselfWhenCalm() {
        for (idea in RowIdea.entries) {
            val row = Rynok(idea, 9)
            row.run(20f, alone = false)
            assertTrue(row.specks.isEmpty())
            assertEquals(-26f, row.carollers.x)
            row.press(110f, 60f); row.release()
            assertTrue(row.awake)
            row.run(10f, alone = false)
            assertFalse(row.awake)
        }
    }

    /** Fingers everywhere for ten minutes, at uneven frames. */
    @Test fun nothingBreaks() {
        val r = java.util.Random(4)
        for (idea in RowIdea.entries) {
            val row = Rynok(idea, 10)
            repeat(20_000) {
                if (it % 40 == 0) { row.press(r.nextFloat() * 300 - 10, r.nextFloat() * 150 - 30); if (r.nextBoolean()) row.release() }
                row.slide(r.nextFloat() * 300, r.nextFloat() * 100)
                row.step(r.nextFloat() * .06f)
                for (h in row.houses) assertTrue("squash ${h.squash}", h.squash in -1f.. .8f && abs(h.lean) < 1)
                assertTrue(row.specks.size < 1500)
                assertTrue(row.carollers.x in -60f..300f)
            }
        }
    }

    @Test fun anotherIdeaAtEveryOpening() {
        val prefs = Prefs(ApplicationProvider.getApplicationContext())
        assertEquals(RowIdea.entries + RowIdea.entries, List(6) { prefs.nextRowIdea() })
    }

    @Test fun aBellRisesAndDiesOut() {
        for (p in Carillon.PITCHES) {
            val s = Carillon.bellSound(p)
            assertEquals(0, s.first().toInt())
            assertTrue(abs(s.last().toInt()) < 20)
            assertTrue(s.maxOf { abs(it.toInt()) } in 8_000..20_000)
        }
    }
}
