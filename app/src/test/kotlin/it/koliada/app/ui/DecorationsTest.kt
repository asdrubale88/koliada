package it.koliada.app.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import it.koliada.app.data.Decor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h900dp-420dpi")
class DecorationsTest {
    @get:Rule val rule = createComposeRule()

    /** The real header is lower than the ornaments: they must not shrink, nor go up into the status bar. */
    @Test fun hangingOrnamentsKeepTheirSizeBelowTheStatusBar() {
        val bar = 52.dp
        rule.setContent {
            Column {
                for (d in listOf(Decor.STELLA, Decor.PAGLIA)) for (room in listOf(d.style.minHeight, 160.dp)) {
                    Box(Modifier.width(411.dp).height(bar + room).background(K.bg).testTag("$d$room")) { HeaderArt(d, bar) }
                }
            }
        }
        for (d in listOf(Decor.STELLA, Decor.PAGLIA)) {
            val real = rule.onNodeWithTag("$d${d.style.minHeight}").captureToImage().toPixelMap()
            val ample = rule.onNodeWithTag("${d}160.0.dp").captureToImage().toPixelMap()
            val barPx = with(rule.density) { bar.toPx().toInt() }
            var drawn = 0
            for (y in 0 until real.height - 4) for (x in 0 until real.width) {
                if (y < barPx - 1) assertEquals("$d $x,$y in the status bar", K.bg, real[x, y])
                assertTrue("$d $x,$y", close(real[x, y].red, ample[x, y].red) && close(real[x, y].blue, ample[x, y].blue))
                if (real[x, y] != K.bg) drawn++
            }
            assertTrue("$d drawn=$drawn", drawn > 3000)
        }
    }

    private fun close(a: Float, b: Float) = kotlin.math.abs(a - b) < .15f
}
