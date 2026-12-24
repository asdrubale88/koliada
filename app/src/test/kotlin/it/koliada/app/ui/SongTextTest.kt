package it.koliada.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import it.koliada.app.data.Mode
import it.koliada.app.data.Songs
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
@Config(sdk = [36], application = Application::class, qualifiers = "w360dp-h760dp-xxhdpi")
class SongTextTest {
    @get:Rule val rule = createComposeRule()

    @Test fun sizesOfEveryLine() {
        var song by mutableStateOf(Songs.all[0])
        var mode by mutableStateOf(Mode.ALL)
        var sizes: List<LineSizes> = emptyList()
        rule.setContent { sizes = rememberLineSizes(song, mode, 1f, true, 328.dp) }
        for (s in Songs.all) {
            song = s; mode = Mode.ALL
            rule.waitForIdle()
            println("${s.id}: Cyrillic from ${sizes.minOf { it.cy.value }} to ${sizes.maxOf { it.cy.value }}")
            assertTrue(s.id, sizes.all { it.cy.value in 14f..22.01f && it.tr.value in 11.5f..18.5f })
            mode = Mode.CY
            rule.waitForIdle()
            assertTrue("${s.id} alone is not bigger", sizes.all { it.cy.value > 25f && it.tr.value > 24f && it.it.value > 22f })
        }
    }

    @Test fun rowsAreFewAndEven() {
        assertEquals(listOf(0..2), splitRows(listOf(10f, 10f, 10f), 2f, 40f))
        assertEquals(listOf(0..1, 2..3), splitRows(listOf(10f, 10f, 10f, 10f), 2f, 40f))
        assertEquals(listOf(0..0, 1..2), splitRows(listOf(30f, 5f, 10f), 2f, 40f))
        // A word that does not fit stays whole, on its own.
        assertEquals(listOf(0..0, 1..1), splitRows(listOf(50f, 30f), 2f, 40f))
    }

    /** Enlarged, every line grows: whole or divided, its words are all there, once and in order. */
    @Test fun enlargedLines() {
        var song by mutableStateOf(Songs.all[0])
        var scale by mutableStateOf(1f)
        var sizes: List<LineSizes> = emptyList()
        rule.setContent { sizes = rememberLineSizes(song, Mode.ALL, scale, true, 328.dp) }
        for (s in Songs.all) for (z in listOf(.8f, 1f, 1.3f, 2f)) {
            song = s; scale = z
            rule.waitForIdle()
            println("${s.id} x$z: Cyrillic from ${sizes.minOf { it.cy.value }}, up to ${sizes.maxOf { it.pieces.size }} rows")
            s.lines.zip(sizes).forEach { (line, size) ->
                if (z <= 1f) assertTrue(size.pieces.isEmpty())
                else if (size.pieces.isNotEmpty()) assertEquals(line.words.indices.toList(), size.pieces.flatten())
                if (z == 1.3f) assertTrue("${s.id}: ${line.cy} ${size.cy}", size.cy.value > 25f)
            }
        }
    }
}
