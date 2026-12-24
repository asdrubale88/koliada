package it.koliada.app.ui

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnowTest {
    @Test fun flakesAreSplitAmongTheThreeDepths() {
        val by = flakes().groupingBy { it.depth }.eachCount()
        assertEquals(mapOf(Depth.NEAR to 6, Depth.MID to 12, Depth.FAR to 18), by)
    }

    /** Flakes always fall, and those that leave at the bottom come back at the top. */
    @Test fun flakesFallAndComeBack() {
        flakes().forEach { f ->
            var last = f.y(0f, 700f)
            var returns = 0
            for (i in 1..6000) {
                val y = f.y(i / 30f, 700f)
                assertTrue(y in -FLAKE_MARGIN..700f + FLAKE_MARGIN)
                if (y < last) returns++ else assertTrue(y - last < 3f)
                last = y
            }
            assertTrue("returns=$returns", returns in 3..16)
        }
    }

    /** On a 120 Hz screen the snow moves about 30 times a second and asks for no other frame. */
    @Test fun ticksThirtyTimesASecondOnAFastScreen() = runBlocking {
        val clock = BroadcastFrameClock()
        var ticks = 0
        var seconds = 0f
        var asked = 0
        val job = launch(clock, CoroutineStart.UNDISPATCHED) { snowTicks { ticks++; seconds += it } }
        val start = System.nanoTime()
        while (System.nanoTime() - start < 2_000_000_000) {
            if (clock.hasAwaiters) asked++
            clock.sendFrame(System.nanoTime())
            delay(8)
        }
        job.cancel()
        assertTrue("ticks=$ticks", ticks in 35..76)
        assertTrue("seconds=$seconds", seconds in 1.7f..2.05f)
        assertTrue("asked=$asked ticks=$ticks", asked <= ticks + 1)
    }
}
