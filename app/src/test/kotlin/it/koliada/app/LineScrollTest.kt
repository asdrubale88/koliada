package it.koliada.app

import android.app.Application
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import it.koliada.app.ui.glideMillis
import it.koliada.app.ui.glideToLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Follows the list frame by frame while it travels, as the eye does. Pixels are dp here (mdpi). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w360dp-h760dp-mdpi")
class LineScrollTest {
    @get:Rule val rule = createComposeRule()

    private val lines = 21
    // Uneven on purpose: long lines wrap, so the distance to a far line can only be estimated.
    private fun heightOf(i: Int) = if (i >= lines) 500 else 80 + (i * 37) % 70
    private fun top(s: LazyListState) = (0 until s.firstVisibleItemIndex).sumOf { heightOf(it) } + s.firstVisibleItemScrollOffset

    /** Positions of the list, one per 16 ms frame, while line [to] is brought to the top starting from line [from]. */
    private fun travel(from: Int, to: Int, move: suspend LazyListState.(Int) -> Unit = { glideToLine(it, lines) }): List<Int> {
        val state = LazyListState(from)
        var target by mutableIntStateOf(from)
        rule.setContent {
            LaunchedEffect(target) { if (target != from) state.move(target) }
            LazyColumn(Modifier.fillMaxWidth().height(400.dp), state) {
                items(lines + 1) { Spacer(Modifier.fillMaxWidth().height(heightOf(it).dp)) }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { target = to }
        val path = mutableListOf(top(state))
        repeat(90) { rule.mainClock.advanceTimeByFrame(); path += rule.runOnIdle { top(state) } }
        println("$from -> $to: ${path.zipWithNext { a, b -> b - a }.dropLastWhile { it == 0 }}")
        assertEquals("line $to is not at the top", (0 until to).sumOf { heightOf(it) }, path.last())
        return path
    }

    /** [peak]: the largest share of the way one frame may cover; a short glide lasts fewer frames, so each covers more. */
    private fun assertSmooth(path: List<Int>, peak: Float = .08f) {
        val total = kotlin.math.abs(path.last() - path.first())
        val sign = if (path.last() < path.first()) -1 else 1
        val steps = path.zipWithNext { a, b -> (b - a) * sign }
        assertTrue("goes the wrong way: $steps", steps.all { it >= 0 })
        assertTrue("a frame jumps too far: $steps", steps.max() <= total * peak)
        val moving = steps.dropWhile { it == 0 }.dropLastWhile { it == 0 }
        assertTrue("starts abruptly: $steps", moving.first() <= total * .02f)
        assertTrue("stops abruptly: $steps", moving.last() <= total * .02f)
        assertTrue("jerks: $steps", moving.zipWithNext { a, b -> kotlin.math.abs(a - b) }.max() <= maxOf(total * .025f, 3f))
    }

    @Test fun backToTheRefrain() = assertSmooth(travel(18, 2))
    @Test fun backFromTheLastLineWithTheSpacerInView() = assertSmooth(travel(20, 2))
    @Test fun aheadToTheNextVerse() = assertSmooth(travel(4, 19))
    @Test fun nextLine() = assertSmooth(travel(3, 4), peak = .11f)

    @Test fun farJumpsTakeLongerButNotTooLong() {
        assertEquals(500, glideMillis(1))
        assertEquals(620, glideMillis(4))
        assertEquals(900, glideMillis(18))
        assertEquals(900, glideMillis(60))
    }
}
