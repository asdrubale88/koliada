package it.koliada.app.ui

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import it.koliada.app.data.CarolStar
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class)
class CityTest {
    private fun City.run(seconds: Float, alone: Boolean = true) = repeat((seconds * 30).toInt()) { step(1 / 30f, alone) }

    /** Pictures of the town, one above the other. */
    private fun sheet(name: String, towns: List<City>, width: Int = 411, hours: List<Float> = listOf(21f), height: Int = 190) {
        val k = 2f
        val image = ImageBitmap((width * k).toInt(), (height * k * towns.size).toInt())
        CanvasDrawScope().draw(Density(k), LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
            towns.forEachIndexed { i, c ->
                translate(0f, height * k * i) {
                    drawContext.canvas.save()
                    drawContext.canvas.clipRect(0f, 0f, width * k, height * k)
                    scale(k, Offset.Zero) {
                        val colors = SkyColors(hours[i % hours.size])
                        c.show(width.toFloat())
                        c.sky(height - 24f)
                        sky(c, colors, width.toFloat(), height.toFloat(), 24f)
                        translate(0f, height - CITY_FOOT) { town(c, colors); townsfolk(c, CarolStar.entries[i % CarolStar.entries.size]) }
                    }
                    drawContext.canvas.restore()
                }
            }
        }
        File("build/screenshots/$name.png").also { it.parentFile!!.mkdirs() }.outputStream().use { image.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun everyTownIsWellLaidOut() {
        val plans = mutableSetOf<String>()
        for (seed in 0L until 400) {
            val c = City(seed)
            assertEquals("seed $seed", Kind.entries.size - 1, c.buildings.map { it.kind }.filter { it != Kind.HOUSE }.toSet().size)
            c.buildings.zipWithNext { a, b -> assertTrue("seed $seed: ${a.kind} over ${b.kind}", b.x >= a.x + a.width - .01f) }
            assertEquals("seed $seed", Prop.entries.toSet(), c.props.map { it.prop }.toSet())
            c.props.zipWithNext { a, b -> assertTrue("seed $seed: ${a.prop} over ${b.prop}", b.x - b.prop.width / 2 >= a.x + a.prop.width / 2 - .01f) }
            assertTrue("seed $seed", c.props.first().run { x - prop.width / 2 } >= 0 && c.props.last().run { x + prop.width / 2 } <= c.width)
            // On a narrow phone the tree and at least one thing to play with are seen at once.
            c.show(360f)
            assertTrue("seed $seed: tree at ${c.tree.x - c.camera}", c.tree.x - c.camera in 12f..348f)
            assertTrue("seed $seed", c.props.any { it.x - c.camera in 30f..330f })
            plans += c.buildings.filter { it.kind != Kind.HOUSE }.joinToString { it.kind.name }
        }
        assertTrue("${plans.size} plans", plans.size > 300)
    }

    @Test fun anotherTownEveryTime() {
        val c = City(1)
        c.show(400f)
        c.run(20f)
        val before = c.buildings.map { it.kind to it.x }
        c.rebuild(2)
        assertNotEquals(before, c.buildings.map { it.kind to it.x })
        assertTrue(c.specks.isEmpty() && c.visits.isEmpty())
        assertTrue(c.tree.x - c.camera in 29f..371f)
    }

    /** A child who taps everywhere for ten minutes, over a song. */
    @Test fun nothingPilesUp() {
        val c = City(7)
        val hand = kotlin.random.Random(7)
        c.show(411f)
        c.sky(170f)
        c.dancing = true
        var most = 0
        repeat(10 * 60 * 30) {
            c.step(1 / 30f, true)
            if (it % 8 == 0) c.tap(hand.nextFloat() * 411, hand.nextFloat() * 190 - 82)
            if (it % 15 == 0) c.beat(it % 60 == 0)
            if (it % 300 == 0) { c.hold(); c.pull(hand.nextFloat() * 600 - 300); c.release(hand.nextFloat() * 4000 - 2000) }
            if (it % 500 == 0) c.tapMoon()
            most = maxOf(most, c.specks.size + c.visits.size + c.gifts.size)
            assertTrue(c.camera.isFinite() && c.buildings.all { b -> b.hop.isFinite() && b.hop < 1 })
        }
        assertTrue("$most things at once", most < 400)
        c.run(6f)
        assertTrue(c.camera in -1f..c.width - 410)
    }

    @Test fun everyTouchWakesSomethingUp() {
        for (seed in 0L until 20) {
            val c = City(seed)
            c.show(c.width)
            for (b in c.buildings) {
                val was = b.hopSpeed
                c.tap(b.middle - c.camera, b.top + 6)
                assertTrue("seed $seed ${b.kind}", b.hopSpeed > was || c.tree.shake > 0 || c.firs.any { it.shake > 0 } || c.specks.isNotEmpty())
            }
            for (p in c.props) assertTrue("seed $seed ${p.prop}", c.tap(p.x - c.camera, 97f))
            assertTrue(c.tap(c.tree.x - c.camera, 60f))
            assertTrue(c.spider > 0)
        }
        val c = City(3)
        c.show(411f)
        c.tap(200f, -40f)
        assertTrue(c.shooting > 0)
        c.tapMoon()
        assertTrue(c.sled != null)
        assertTrue(c.awake)
        c.run(8f, alone = false)
        assertTrue("it goes back to rest", !c.awake)
    }

    @Test fun pictures() {
        sheet("30-city-layouts", (1L..6).map { City(it).apply { show(411f); run(4f + it) } }, hours = listOf(21f, 7.3f, 12f, 16.8f, 21f, 23f))
        sheet("31-city-narrow", (11L..13).map { City(it).apply { show(360f); run(5f) } }, 360)
        // The whole town at once, right after touching each of its buildings, and everything in front of them.
        val touched = (0..5).map { i ->
            City(5).apply {
                show(width); run(5f)
                if (i < 3) buildings.forEachIndexed { j, b -> if (j % 3 == i) tap(b.middle - camera, b.top + 6) }
                else { props.forEach { tap(it.x - camera, 97f) }; tap(tree.x - camera, 60f); firs.forEach { tap(it.x - camera, 66f) }; tap(carollers.x - camera, 84f); tapMoon(); tap(300f, -60f) }
                run(if (i < 3) .9f else .5f + (i - 3) * .9f)
            }
        }
        sheet("32-city-touched", touched, touched[0].width.toInt())
    }

    /** Opened, the town stands still: only a finger moves it. */
    @Test fun theTownStaysWhereItIs() {
        val c = City(8)
        c.show(400f)
        val at = c.camera
        c.dancing = true
        repeat(30 * 60) { c.step(1 / 60f, true); if (it % 40 == 0) c.beat(it % 160 == 0); if (it % 200 == 0) c.tap(200f, 60f); assertEquals(at, c.camera, 0f) }
        c.hold(); c.pull(-80f); c.release(0f)
        c.run(2f)
        assertTrue(c.camera > at + 60)
    }

    /** Behind a text the people move at every frame, and the houses hop with half of them. */
    @Test fun theHousesOfASongAreDrawnLess() {
        fun drawn(behindText: Boolean): Pair<Int, Int> {
            val c = City(6)
            c.show(411f)
            c.dancing = true
            repeat(600) { if (it % 25 == 0) c.beat(it % 100 == 0); c.frame(1 / 60f, true, it.toLong(), behindText) }
            return c.frames to c.backFrames
        }
        val (people, houses) = drawn(true)
        assertEquals(600, people)
        assertTrue("$houses", houses in 150..300)
        assertTrue(drawn(false).second > houses * 1.6f)
    }

    /** What is painted in the background is what the frames copy, even while they are already copying it. */
    @Test fun paintedAheadOfTime() {
        val c = City(9)
        c.show(411f)
        val plain = City(9)
        val other = Thread { prepare(c, CarolStar.LANTERN, 2f) }.apply { start() }
        fun picture(town: City) = ImageBitmap(822, 220).also { image ->
            CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr, Canvas(image), Size(822f, 220f)) { scale(2f, Offset.Zero) { town.show(411f); town(town, null); townsfolk(town, CarolStar.LANTERN) } }
        }.asAndroidBitmap().let { b -> IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) } }
        val first = picture(c)
        other.join()
        assertTrue(first.contentEquals(picture(plain)))
    }

    /** How long the app takes to describe a frame, without the drawing, which on a phone is done by its graphics chip. */
    @Test fun aFrameIsCheap() {
        val c = City(5)
        c.show(411f)
        c.dancing = true
        val scope = CanvasDrawScope()
        val colors = SkyColors(21f)
        val spent = LongArray(3)
        fun timed(i: Int, work: () -> Unit) { val t = System.nanoTime(); work(); spent[i] += System.nanoTime() - t }
        fun record(draw: DrawScope.() -> Unit) {
            val p = android.graphics.Picture()
            scope.draw(Density(2.6f), LayoutDirection.Ltr, Canvas(p.beginRecording(1080, 480)), Size(1080f, 480f)) { scale(2.6f, Offset.Zero) { draw() } }
            p.endRecording()
        }
        repeat(1200) {
            if (it == 600) spent.fill(0)
            if (it % 30 == 0) c.beat(false)
            timed(0) { c.step(1 / 60f) }
            timed(1) { record { sky(c, colors, 411f, 180f, 24f); translate(0f, 72f) { town(c, colors) } } }
            timed(2) { record { translate(0f, 72f) { townsfolk(c, CarolStar.WHEELS) } } }
        }
        println("City: step, houses, people: ${spent.map { it / 600 / 1000 }} µs")
        assertTrue(spent.sum() / 600 < 8_000_000)
    }
}
