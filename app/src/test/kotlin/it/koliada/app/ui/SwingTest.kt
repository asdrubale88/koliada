package it.koliada.app.ui

import android.app.Application
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import it.koliada.app.data.Decor
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h800dp-xxhdpi")
class SwingTest {
    @get:Rule val rule = createComposeRule()

    private fun header(touchable: Boolean) = rule.setContent {
        val swing = remember { Swing(Animatable(0f), touchable) }
        Box(Modifier.width(411.dp).height(112.dp).background(K.bg).testTag("header")) { HeaderArt(Decor.STELLA, 0.dp, swing = swing) }
    }

    private fun pixels(name: String? = null): IntArray {
        val b = rule.onNodeWithTag("header").captureToImage().asAndroidBitmap()
        if (name != null) File("build/screenshots/$name.png").also { it.parentFile.mkdirs() }.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        return IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    }

    /** The picture is 154 dp wide and ends 8 dp from the edge; its last ornament hangs at 130. */
    private fun tapStar() = rule.onNodeWithTag("header").performTouchInput { click(Offset((411 - 8 - 154 + 130).dp.toPx(), 55.dp.toPx())) }

    @Test fun everyTouchMakesItSwing() {
        header(true)
        val still = pixels("20-star-still")
        rule.mainClock.autoAdvance = false
        repeat(2) {
            tapStar()
            rule.mainClock.advanceTimeBy(200)
            assertFalse(still.contentEquals(pixels("20-star-touched")))
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertTrue(still.contentEquals(pixels()))
    }

    @Test fun stillWithoutAnimations() {
        header(false)
        val still = pixels()
        rule.mainClock.autoAdvance = false
        tapStar()
        rule.mainClock.advanceTimeBy(200)
        assertTrue(still.contentEquals(pixels()))
    }

    @Test fun goesAwayFromTheFinger() {
        assertTrue(flick(.9f, .5f, .5f) > 0) // Touched on the right: clockwise, so it moves to the left.
        assertEquals(-flick(.9f, .5f, .5f), flick(.1f, .5f, .5f), 0f)
        assertTrue(flick(.9f, .9f, .5f) > flick(.9f, .2f, .5f))
    }
}
