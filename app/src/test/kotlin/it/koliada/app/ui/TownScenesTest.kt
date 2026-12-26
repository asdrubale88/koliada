package it.koliada.app.ui

import it.koliada.app.data.TownPart
import it.koliada.app.data.TownVolumes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TownScenesTest {
    private fun City.run(seconds: Float, alone: Boolean = true) = repeat((seconds * 30).toInt()) { step(1 / 30f, alone) }
    private fun City.heard(): Map<Bed, Float> {
        val loud = FloatArray(Bed.entries.size)
        hear(loud, FloatArray(Bed.entries.size))
        return Bed.entries.associateWith { loud[it.ordinal] }
    }

    @Test fun scenesTakeTurnsAndNeverComeTwiceInARow() {
        for (seed in 0L until 50) {
            val c = City(seed)
            c.show(400f)
            val seen = mutableListOf(c.scene)
            repeat(40) {
                c.newScene()
                assertNotEquals(seen.last(), c.scene)
                seen += c.scene
                assertTrue(c.games.isNotEmpty() && c.scene.games.containsAll(c.games))
            }
            assertEquals("all have their turn", Scene.entries.toSet(), seen.take(8).toSet())
        }
        // At the opening too it is not always the same.
        assertEquals(Scene.entries.toSet(), (0L until 60).map { City(it).scene }.toSet())
    }

    @Test fun aSceneIsHeardThenRestsThenAnotherOneComes() {
        val c = City(4)
        c.show(400f)
        val first = c.scene
        c.run(6f)
        assertTrue(c.heard().values.any { it > .05f })
        c.run(SCENE_HEARD - 5)
        assertEquals(first, c.scene)
        assertTrue("it rests", c.heard().filterKeys { it != Bed.SLEIGH }.values.all { it == 0f })
        c.run(30f)
        assertNotEquals(first, c.scene)
    }

    @Test fun childrenComeOutAndGoHome() {
        val c = City(2)
        c.show(400f)
        for (g in Game.entries) assertEquals(if (g in c.games) 1f else 0f, c.out[g.ordinal], 0f)
        repeat(12) {
            c.newScene()
            c.run(4f)
            for (g in Game.entries) assertEquals(if (g in c.games) 1f else 0f, c.out[g.ordinal], 0f)
        }
    }

    /** Back at the top during a rest, a scene begins at once; one that is being heard goes on. */
    @Test fun comingBackWakesItUp() {
        val c = City(4)
        c.show(400f)
        c.run(5f)
        val first = c.scene
        c.wakeUp()
        assertEquals(first, c.scene)
        c.run(SCENE_HEARD - 3)
        c.wakeUp()
        assertNotEquals(first, c.scene)
        c.run(4f)
        assertTrue(c.heard().values.any { it > .05f })
    }

    /** While the volumes are chosen the town does not rest, and there is something to hear of each kind. */
    @Test fun neverRestsWhileTheVolumesAreChosen() {
        val c = City(4)
        c.show(400f)
        c.run(SCENE_HEARD + 1)
        c.tune(true)
        for (i in 0 until 6) {
            val loud = c.heard()
            for (p in listOf(TownPart.NOISE, TownPart.VOICES)) assertTrue("$p after ${i * 10} s", loud.any { (b, v) -> b.part == p && v > .1f })
            c.run(10f)
        }
        c.tune(false)
        c.run(SCENE_HEARD)
        assertTrue("then it rests as before", c.heard().filterKeys { it != Bed.SLEIGH }.values.all { it == 0f })
        val said = mutableListOf<Say>()
        c.onSay = { what, _ -> said += what }
        c.sample()
        assertEquals(TownPart.VOICES, said.single().part)
    }

    @Test fun volumes() {
        val v = TownVolumes()
        assertEquals("the noise begins at about half its strength", .49f, v.gain(TownPart.NOISE), .001f)
        assertEquals(1f, v.gain(TownPart.VOICES), 0f)
        assertEquals(TownVolumes(noise = 100, bells = 0), v.with(TownPart.NOISE, 130).with(TownPart.BELLS, -4))
    }

    /** With the voices only at a touch, only what is touched is heard. */
    @Test fun silentUntilTouched() {
        val c = City(6)
        c.talkative = false
        c.show(c.width)
        val said = mutableListOf<Say>()
        c.onSay = { what, _ -> said += what }
        c.run(3f)
        assertTrue(c.heard().filterKeys { it != Bed.SLEIGH }.values.all { it == 0f })
        c.run(1f)
        c.tap(c.choirX, 97f)
        c.run(.5f)
        assertTrue(c.heard().getValue(Bed.CHOIR) > .3f)
        c.run(16f, alone = false)
        assertEquals(0f, c.heard().getValue(Bed.CHOIR), 0f)
        assertTrue(!c.awake)
        val home = c.buildings.first { it.kind == Kind.HOUSE }
        said.clear()
        c.tap(home.middle, home.top + 6)
        assertEquals(1, said.size)
        assertTrue(c.bubbles.isNotEmpty())
    }

    /** Two minutes without touching: the greetings are only written. */
    @Test fun neverSpeaksByItselfWhenOnlyTouchesAreHeard() {
        for (seed in 0L until 10) {
            val c = City(seed)
            c.talkative = false
            c.show(400f)
            c.onSay = { what, _ -> throw AssertionError("$what by itself, seed $seed") }
            var written = 0
            repeat(120) { c.run(1f); written += c.bubbles.size; assertTrue(c.heard().values.all { it == 0f }) }
            assertTrue(written > 0)
            // If one is just passing by itself, let it go first.
            while (c.sled != null) c.run(.5f)
            c.tapMoon()
            c.run(3f)
            assertTrue(c.heard().getValue(Bed.SLEIGH) > 0)
        }
    }

    /** Nobody speaks over somebody else, however much one taps. */
    @Test fun oneAtATime() {
        val c = City(8)
        c.show(c.width)
        val at = mutableListOf<Pair<Float, Say>>()
        var t = 0f
        c.onSay = { what, side -> assertTrue(side in -1f..1f); at += t to what }
        val hand = kotlin.random.Random(1)
        repeat(30 * 120) { c.step(1 / 30f, true); t += 1 / 30f; if (it % 6 == 0) c.tap(hand.nextFloat() * c.width, hand.nextFloat() * 110) }
        assertTrue("${at.size}", at.size > 15)
        at.zipWithNext { a, b -> assertTrue("$a then $b", b.first - a.first >= a.second.seconds - .5f) }
        assertTrue(at.any { it.second == Say.RHYME } && at.any { it.second == Say.PRAISE })
        assertTrue(c.bubbles.size < 6)
    }

    // --- The mixer ---

    private val hum = ShortArray(TownMix.RATE) { (8000 * kotlin.math.sin(it * .05)).toInt().toShort() }
    private fun TownMix.next(seconds: Float) = ShortArray((TownMix.RATE * seconds).toInt() * 2).also { fill(it) { hum } }
    private fun loud(s: ShortArray, channel: Int) = (channel until s.size step 2).maxOf { abs(s[it].toInt()) }

    @Test fun soundsComeAndGoWithoutAJump() {
        val m = TownMix()
        assertTrue(m.silent)
        m.set(Bed.CHOIR, .8f, 0f)
        val rise = m.next(1f)
        assertTrue("it begins from nothing", (0 until 200).all { abs(rise[it].toInt()) < 200 })
        for (i in 2 until rise.size) assertTrue(abs(rise[i] - rise[i - 2]) < 500)
        assertTrue(m.choir > 0)
        m.hush()
        val fall = m.next(2f)
        for (i in 2 until fall.size) assertTrue(abs(fall[i] - fall[i - 2]) < 500)
        assertTrue(loud(fall.copyOfRange(fall.size - 2000, fall.size), 0) < 5)
        assertTrue(m.silent)
        m.next(.1f)
        assertEquals(-1f, m.choir, 0f)
    }

    /** Put away while it was still playing: it must not wait for it forever. */
    @Test fun aForgottenSoundIsSilent() {
        val m = TownMix()
        m.set(Bed.BELLS, .5f, 0f)
        m.next(1f)
        m.hush()
        m.fill(ShortArray(640)) { null }
        assertTrue(m.silent)
    }

    @Test fun everySoundFromItsSide() {
        val m = TownMix()
        m.set(Bed.SQUARE, .8f, -.7f)
        m.next(1f)
        val s = m.next(.2f)
        assertTrue(loud(s, 0) > 3 * loud(s, 1))
    }

    @Test fun manyTogetherAreNotCut() {
        val m = TownMix()
        for (b in Bed.entries) m.set(b, 1f, 0f)
        repeat(8) { m.say(hum, 0f) }
        val s = m.next(1f)
        assertTrue(loud(s, 0) in 30_000..32_767)
        m.hush()
        m.next(3f)
        assertTrue(m.silent)
    }
}
