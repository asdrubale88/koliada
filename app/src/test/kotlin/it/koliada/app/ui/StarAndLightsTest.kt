package it.koliada.app.ui

import android.app.Application
import it.koliada.app.data.CarolStar
import it.koliada.app.data.Lights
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
class StarAndLightsTest {
    private fun StarMotion.run(seconds: Float, idle: Boolean) = List((seconds * 60).toInt()) { frame(1 / 60f, idle) }.filterNotNull()

    @Test fun everyTouchBringsTheNextStarAndTheyGoRound() {
        val m = StarMotion(CarolStar.ZVIZDA)
        val seen = List(CarolStar.entries.size) { m.push(1); m.run(1f, true).single() }
        assertEquals(CarolStar.entries.drop(1) + CarolStar.ZVIZDA, seen)
    }

    @Test fun quickTouchesAreAllCounted() {
        val m = StarMotion(CarolStar.ZVIZDA)
        repeat(3) { m.push(1); m.frame(1 / 60f, true) }
        assertEquals(CarolStar.entries[3], m.run(1f, true).single())
        assertTrue(abs(m.speed) <= 34)
    }

    @Test fun calmItComesToRestLivelyItNeverStops() {
        val calm = StarMotion(CarolStar.PAPER)
        calm.push(-1)
        assertTrue(calm.speed < 0)
        calm.run(6f, false)
        assertFalse(calm.busy)
        val lively = StarMotion(CarolStar.PAPER)
        lively.run(5f, true)
        assertTrue(abs(lively.speed) > .5f)
    }

    private fun lights() = LightsMotion().apply { layout(411f) }
    private fun LightsMotion.run(seconds: Float, kind: Lights) = repeat((seconds * 30).toInt()) { frame(1 / 30f, kind) }

    @Test fun aLightForEveryWordAndAllAtTheEndOfALine() {
        val m = lights()
        m.run(4f, Lights.WORDS)
        assertTrue(m.bulbs.all { it.level < .6f })
        m.word(false)
        assertEquals(1, m.bulbs.count { it.level > 1 })
        m.word(true)
        m.run(.2f, Lights.WORDS)
        assertTrue(m.bulbs.all { it.level > .7f })
    }

    @Test fun theTrailRunsAndATouchRecolours() {
        val m = lights()
        m.run(3f, Lights.TRAIL)
        assertTrue(m.bulbs.any { it.level > .6f } && m.bulbs.any { it.level < .5f })
        val was = m.bulbs.map { it.color }
        m.touch(m.nearest(200f)!!, Lights.TRAIL, false)
        m.run(3f, Lights.TRAIL)
        assertTrue(m.bulbs.zip(was).all { (b, c) -> b.color != c })
    }

    @Test fun firefliesComeBack() {
        val m = lights()
        m.touch(m.nearest(200f)!!, Lights.FIREFLIES, false)
        m.run(1f, Lights.FIREFLIES)
        assertTrue(m.bulbs.count { it.dy > 10 } > 3)
        // Changed to another kind, they go back to their places.
        m.run(4f, Lights.WORDS)
        assertTrue(m.bulbs.none { it.flying })
        repeat(60) { i -> m.touch(m.bulbs[i % m.bulbs.size], Lights.FIREFLIES, i % 2 == 0); m.run(.3f, Lights.FIREFLIES); assertTrue(m.bulbs.all { it.dx.isFinite() && abs(it.dx) < 600 && it.dy < 900 }) }
    }
}
