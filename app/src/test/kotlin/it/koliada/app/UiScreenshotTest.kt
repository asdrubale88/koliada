package it.koliada.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.graphics.asAndroidBitmap
import it.koliada.app.data.CarolStar
import it.koliada.app.data.Decor
import it.koliada.app.data.Lights
import it.koliada.app.data.Mark
import it.koliada.app.data.Mode
import it.koliada.app.data.Motions
import it.koliada.app.data.Opening
import it.koliada.app.data.Scroll
import it.koliada.app.data.TownVolumes
import it.koliada.app.data.Voices
import it.koliada.app.data.SongDecor
import it.koliada.app.data.SongIcons
import it.koliada.app.data.lineAt
import it.koliada.app.data.Songs
import it.koliada.app.play.PlayerActions
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status
import it.koliada.app.play.neighbour
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithContentDescription
import it.koliada.app.data.Song
import it.koliada.app.ui.Bed
import it.koliada.app.ui.City
import it.koliada.app.ui.K
import it.koliada.app.ui.KoliadaScreens
import it.koliada.app.ui.KoliadaTheme
import it.koliada.app.ui.Rynok
import it.koliada.app.ui.Say
import it.koliada.app.ui.TownVoices
import androidx.compose.ui.geometry.Offset
import it.koliada.app.ui.LibraryScreen
import it.koliada.app.ui.PlayerScreen
import it.koliada.app.ui.OptionsPage
import it.koliada.app.ui.SettingsScreen
import it.koliada.app.update.Release
import it.koliada.app.update.Step
import it.koliada.app.update.UpdateActions
import it.koliada.app.update.UpdateUi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** Renders the real screens on the JVM (no emulator) and writes PNGs to build/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w360dp-h760dp-xxhdpi")
class UiScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private class Fake(var state: () -> PlayerUi, val set: (PlayerUi) -> Unit) : PlayerActions {
        private val u get() = state()
        override fun pickVersion(videoId: String) = set(u.copy(index = u.candidates.indexOfFirst { it.videoId == videoId }, missed = null))
        override fun retryMissed() = set(u.copy(index = u.candidates.indexOfFirst { it.videoId == u.missed }, missed = null))
        override fun dismissMissed() = set(u.copy(missed = null))
        override fun retry() {}
        override fun togglePlay() = set(u.copy(isPlaying = !u.isPlaying))
        override fun seekTo(ms: Long) = set(u.copy(posMs = ms))
        override fun skip(deltaMs: Long) {}
        override fun tapLine(i: Int) = set(u.copy(current = i))
        override fun toggleSync() = set(u.copy(syncing = !u.syncing))
        override fun clearMarks() {}
        override fun undoMark() {}
        override fun setMode(m: Mode) = set(u.copy(mode = m))
        override fun setAccents(v: Boolean) = set(u.copy(showAccents = v))
        override fun setZoom(v: Int) = set(u.copy(zoom = v))
        override fun toggleRefine() = set(u.copy(refining = !u.refining))
        override fun tapWord() {}
        override fun skipPass() {}
        override fun selectWord(i: Int) {}
        override fun restoreMarks() {}
        override fun copyToRepeats() {}
        override fun setSpeed(v: Float) = set(u.copy(speed = v))
        override fun exportMarks() = ""
        override fun setTitleMode(m: Mode) = set(u.copy(titleMode = m))
        override fun playSong(song: Song) = set(u.copy(song = song, status = Status.READY, isPlaying = !(u.song?.id == song.id && u.isPlaying)))
        override fun clearCache() {}
        override fun setSnow(v: Boolean) = set(u.copy(snow = v))
        override fun setDecor(v: Decor) = set(u.copy(decor = v))
        override fun setScroll(v: Scroll) = set(u.copy(scroll = v))
        override fun setSongDecor(v: SongDecor) = set(u.copy(songDecor = v))
        override fun setSongIcons(v: SongIcons) = set(u.copy(songIcons = v))
        override fun setLights(v: Lights) = set(u.copy(lights = v))
        override fun setStar(v: CarolStar) = set(u.copy(star = v))
        override fun setOpening(v: Opening) = set(u.copy(opening = v))
        override fun setMotions(v: Motions) = set(u.copy(motions = v))
        override fun setVoices(v: Voices) = set(u.copy(voices = v))
        override fun setTownVolumes(v: TownVolumes) = set(u.copy(townVolumes = v))
        override fun setAutoNext(v: Boolean) = set(u.copy(autoNext = v))
        override fun move(by: Int) = set(u.copy(song = u.song!!.neighbour(by), nextIn = null))
        override fun cancelNext() = set(u.copy(nextIn = null))
        override fun close() = set(u.copy(song = null, status = Status.IDLE, isPlaying = false))
    }

    private fun shot(name: String, of: SemanticsNodeInteraction = rule.onRoot()) {
        val bmp = of.captureToImage().asAndroidBitmap()
        val f = File("build/screenshots/$name.png").also { it.parentFile.mkdirs() }
        f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(f.length() > 2000)
    }

    private val ready = PlayerUi(
        song = Songs.byId("shchedryk")!!, status = Status.READY, videoTitle = "Хор Львівської національної опери - \"Щедрик\"",
        uploader = "Lviv National Opera", isPlaying = true, posMs = 34_000, durMs = 99_000, current = 3,
        candidates = listOf(it.koliada.app.net.Candidate("a", "", "", 99), it.koliada.app.net.Candidate("b", "", "", 99)),
        marks = emptyList(),
    )

    /** The synced version did not start: the bar says so, and the list brings back the right one. */
    @Test fun choosingAVersion() {
        fun v(id: String, title: String, who: String, s: Long) = it.koliada.app.net.Candidate(id, title, who, s)
        val song = Songs.all[0]
        val list = listOf(
            v("k", "Добрий вечір тобі - KRISTONKO", "KRISTONKO LIVE", 198), v(song.videoId!!, "Добрий вечір тобі, пане господарю (колядка з текстом)", "Наше караоке", 201),
            v("p", "Піккардійська терція - Добрий вечір тобі пане господарю", "Соловейко", 123), v("d", "гурт Дзвони - Добрий вечір тобі, пане господарю. Українська колядка", "гурт Дзвони", 193),
        )
        var ui by mutableStateOf(ready.copy(song = song, current = 0, candidates = list, missed = song.videoId, onPhone = setOf("k"), timed = setOf("p"), snow = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { PlayerScreen(fake, ui, {}) } } }
        rule.onNodeWithText("Questa è un'altra versione").assertExists()
        shot("30-version-missed")
        rule.onNodeWithText("Scegli dall'elenco").performClick()
        rule.waitForIdle()
        shot("31-versions", rule.onNode(androidx.compose.ui.test.isDialog()))
        rule.onNodeWithText("Con i tuoi tempi").assertExists()
        rule.onNodeWithText("Sincronizzata col testo").performClick()
        rule.waitForIdle()
        assertEquals(song.videoId, ui.videoId)
        rule.onNodeWithText("Versioni del canto").assertDoesNotExist()
        rule.onNodeWithText("Questa è un'altra versione").assertDoesNotExist()
    }

    /** Lines repeat and verses come back: the line shown is the last one marked before the playhead. */
    @Test fun marksFollowRepeatsAndAnyOrder() {
        val m = listOf(Mark(13_000, 0), Mark(17_000, 1), Mark(20_000, 2), Mark(30_000, 3), Mark(34_000, 2), Mark(38_000, 3))
        assertTrue(lineAt(m, 5_000) == null)
        assertTrue(lineAt(m, 13_000) == 0)
        assertTrue(lineAt(m, 25_000) == 2)
        assertTrue(lineAt(m, 35_000) == 2) // refrain sung again
        assertTrue(lineAt(m, 200_000) == 3)
    }

    @Test fun markedLinesShowTheirTimes() {
        var ui by mutableStateOf(ready.copy(song = Songs.all[0], current = 2, marks = listOf(Mark(13_000, 0), Mark(17_000, 1), Mark(20_000, 2), Mark(30_000, 3), Mark(34_000, 2), Mark(38_000, 3))))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { PlayerScreen(fake, ui, {}) } } }
        // Once the times exist, the editing bar stays out of the way until "Tempi" is pressed.
        rule.onNodeWithText("Segue l'audio · 6 segni").assertDoesNotExist()
        shot("10-marked-times")
        rule.onNodeWithContentDescription("Tempi").performClick()
        rule.onNodeWithText("Segue l'audio · 6 segni").assertExists()
        rule.onNodeWithText("Affina").assertExists()
        shot("11-times-menu")
    }

    /** The song as it is sung, in every version and script, with the longest line of all the songs. */
    @Test fun insideTheSong() {
        val song = Songs.all.first { it.id == "dobryj-vechir" }
        val long = Songs.all.first { it.id == "boh-sia-rozhdaie" }
        val longMarks = long.lines.indices.map { Mark(8_000L + it * 7_000, it) }
        var ui by mutableStateOf(ready.copy(song = song, marks = song.presetMarks, posMs = 41_500, durMs = 200_000, isPlaying = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { PlayerScreen(fake, ui, {}) } } }
        // "Радуйся!" is sung after every verse: here it is written each time.
        assertTrue(rule.onAllNodesWithText("Радуйся!").fetchSemanticsNodes().size == 9)
        ui = ui.copy(posMs = 0)
        rule.waitForIdle()
        shot("16-song-intro")
        ui = ui.copy(posMs = 41_500)
        for (d in Decor.entries) for (s in SongDecor.entries) {
            ui = ui.copy(decor = d, songDecor = s)
            rule.waitForIdle()
            shot("13-song-${d.name.lowercase()}-${s.name.lowercase()}")
        }
        ui = ui.copy(song = long, marks = longMarks, posMs = 32_000, decor = Decor.STELLA, songDecor = SongDecor.RICH)
        for (m in Mode.entries) {
            ui = ui.copy(mode = m)
            rule.waitForIdle()
            shot("14-long-${m.name.lowercase()}")
        }
        ui = ui.copy(mode = Mode.ALL, posMs = 200_000)
        rule.waitForIdle()
        shot("15-song-end")
        // A tap on a word opens its card, one beside the words goes to that pass of the line.
        rule.onNodeWithText("щоб весело", substring = true).performTouchInput { click(centerLeft + androidx.compose.ui.geometry.Offset(30.dp.toPx(), 0f)) }
        rule.waitForIdle()
        rule.onNodeWithText("Ascolta la parola").assertExists()
    }

    /** The size changes from the menu, which stays open, and the text follows in every script. */
    @Test fun zoomInsideTheSong() {
        val song = Songs.all.first { it.id == "nova-radist" }
        var ui by mutableStateOf(ready.copy(song = song, marks = song.presetMarks, posMs = 23_000, durMs = 170_000, isPlaying = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { PlayerScreen(fake, ui, {}) } } }
        rule.onNodeWithContentDescription("Viste, dimensione del testo e lucine").performClick()
        rule.onNodeWithContentDescription("Testo più grande").performClick().performClick()
        rule.waitForIdle()
        assertTrue("zoom=${ui.zoom}", ui.zoom == 130)
        shot("23-zoom-menu", rule.onNode(isPopup()))
        rule.onNodeWithText("130%").performClick()
        rule.waitForIdle()
        assertTrue(ui.zoom == 100)
        rule.onNodeWithContentDescription("Testo più piccolo").performClick()
        rule.waitForIdle()
        assertTrue(ui.zoom == 90)
        rule.onNodeWithText("Tutto").performClick()
        for (z in listOf(80, 100, 130, 200)) for (m in Mode.entries) {
            ui = ui.copy(zoom = z, mode = m)
            rule.waitForIdle()
            shot("23-zoom-$z-${m.name.lowercase()}")
        }
    }

    /** With a very large system font the menu gets wider, and what is in it fills it. */
    @Test @Config(fontScale = 2f) fun menuWithALargeSystemFont() {
        var ui by mutableStateOf(ready)
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { PlayerScreen(fake, ui, {}) } } }
        rule.onNodeWithContentDescription("Viste, dimensione del testo e lucine").performClick()
        rule.waitForIdle()
        shot("24-menu-large-font", rule.onNode(isPopup()))
        val menu = rule.onNode(isPopup()).getUnclippedBoundsInRoot()
        val more = rule.onNodeWithContentDescription("Testo più grande").getUnclippedBoundsInRoot()
        assertTrue("$menu", menu.right - menu.left > 230.dp)
        assertTrue("$more in $menu", menu.right - more.right < 10.dp)
    }

    /** Moving the text by hand, or tapping a line by mistake, always leaves a button to go on as before. */
    @Test fun backToTheAutomaticScroll() {
        val song = Songs.all.first { it.id == "dobryj-vechir" }
        var ui by mutableStateOf(ready.copy(song = song, marks = song.presetMarks, posMs = 41_500, durMs = 200_000, isPlaying = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { PlayerScreen(fake, ui, {}) } } }
        rule.waitForIdle()
        fun line(text: String) = rule.onAllNodesWithText(text, substring = true)[0]
        val at = line("Та кладіть").getUnclippedBoundsInRoot().top
        rule.onNodeWithText("Riprendi lo scorrimento").assertDoesNotExist()
        line("Та кладіть").performTouchInput { swipeUp(startY = centerY, endY = centerY - 150.dp.toPx()) }
        rule.waitForIdle()
        assertTrue(line("Та кладіть").getUnclippedBoundsInRoot().top < at - 60.dp)
        shot("17-held")
        rule.onNodeWithText("Riprendi lo scorrimento").performClick()
        rule.waitForIdle()
        assertTrue((line("Та кладіть").getUnclippedBoundsInRoot().top - at).value in -1f..1f)
        rule.onNodeWithText("Riprendi lo scorrimento").assertDoesNotExist()
        assertTrue("the audio did not move", ui.posMs == 41_500L)

        // Beside the words: the song goes to that line, and can be sent back.
        // The clock moves by hand: left alone it would run past the time the button stays.
        fun settle() { rule.waitForIdle(); repeat(3) { rule.mainClock.advanceTimeBy(500); rule.waitForIdle() } }
        rule.mainClock.autoAdvance = false
        line("Та кладіть").performTouchInput { click(centerRight - androidx.compose.ui.geometry.Offset(30.dp.toPx(), 0f)) }
        settle()
        assertTrue("pos=${ui.posMs}", ui.posMs == 47_301L)
        shot("18-undo")
        rule.onNodeWithText("Torna a 0:41").performClick()
        settle()
        assertTrue(ui.posMs == 41_500L)
        rule.onNodeWithText("Torna a 0:41").assertDoesNotExist()
    }

    @Test fun library() {
        var ui by mutableStateOf(ready.copy(song = null, status = Status.IDLE, isPlaying = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { LibraryScreen(fake, ui, {}, {}) } } }
        shot("1-library")
        rule.onNodeWithContentDescription("Chiudi").assertDoesNotExist()
        rule.onNodeWithContentDescription("Ascolta Добрий вечір тобі").performClick()
        rule.onNodeWithContentDescription("Metti in pausa").assertExists()
        shot("1b-library-playing")
        rule.onNodeWithContentDescription("Metti in pausa").performClick()
        rule.onNodeWithContentDescription("Chiudi").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Chiudi").assertDoesNotExist()
        rule.onNodeWithText("Italiano").performClick()
        rule.onNodeWithText("Buona sera a te").assertExists()
    }

    /** Every set of decorations, at the top and at the end of the list. */
    @Test fun decorations() {
        var ui by mutableStateOf(ready.copy(song = null, status = Status.IDLE, isPlaying = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { LibraryScreen(fake, ui, {}, {}) } } }
        Decor.entries.forEach { d ->
            ui = ui.copy(decor = d)
            rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            shot("12-decor-${d.name.lowercase()}")
            rule.onNode(hasScrollToIndexAction()).performScrollToIndex(Songs.all.size)
            shot("12-decor-${d.name.lowercase()}-end")
        }
    }

    /** The houses at the end of the list feel the finger, but not when it only scrolls. */
    @Test fun housesAtTheEnd() {
        val ui = ready.copy(song = null, status = Status.IDLE, isPlaying = false)
        val row = Rynok(1)
        val notes = mutableListOf<Int>()
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { LibraryScreen(Fake({ ui }) { }, ui, {}, {}, row = row) } } }
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(Songs.all.size)
        rule.waitForIdle()
        row.onNote = { notes += it }
        val houses = rule.onNodeWithContentDescription("Case di piazza Rynok sotto la neve")
        houses.performTouchInput { down(center); moveBy(Offset(0f, 60f)); moveBy(Offset(0f, 200f)); up() }
        rule.waitForIdle()
        assertTrue("$notes", notes.isEmpty() && !row.awake)
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(Songs.all.size)
        rule.waitForIdle()
        // Out of sight the bells had been put away.
        row.onNote = { notes += it }
        // The fourth house, a little right of the middle.
        houses.performTouchInput { click(Offset(width * .58f, height * .6f)) }
        rule.waitForIdle()
        assertTrue("$notes", notes == listOf(Rynok.BELLS[3]))
        houses.performTouchInput { swipe(Offset(width * .05f, height * .6f), Offset(width * .95f, height * .6f), 600) }
        rule.waitForIdle()
        assertTrue("$notes", notes.drop(1) == Rynok.BELLS.toList())
    }

    /** Both sets of song pictures, at the top and at the end of the list. */
    @Test fun songIcons() {
        var ui by mutableStateOf(ready.copy(song = null, status = Status.IDLE, isPlaying = false, snow = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { LibraryScreen(fake, ui, {}, {}) } } }
        SongIcons.entries.forEach { icons ->
            ui = ui.copy(songIcons = icons)
            rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            shot("16-icons-${icons.name.lowercase()}")
            rule.onNode(hasScrollToIndexAction()).performScrollToIndex(5)
            shot("16-icons-${icons.name.lowercase()}-end")
        }
    }

    /** The launcher icon as the phone draws it, with a round mask, and the shape used for themed icons. */
    @Test fun launcherIcon() {
        rule.setContent {
            Row(Modifier.background(Color.White)) {
                Box(Modifier.size(144.dp).clip(CircleShape)) {
                    listOf(R.drawable.ic_bg, R.drawable.ic_fg).forEach { Image(painterResource(it), null, Modifier.requiredSize(216.dp)) }
                }
                Box(Modifier.size(144.dp).clip(CircleShape).background(K.card2)) { Image(painterResource(R.drawable.ic_mono), null, Modifier.requiredSize(216.dp)) }
            }
        }
        shot("17-launcher")
    }

    @Test fun christmasSettings() {
        var page by mutableStateOf<OptionsPage?>(OptionsPage.SNOW)
        var ui by mutableStateOf(ready)
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { SettingsScreen(fake, ui, page, { page = it }) } } }
        rule.onNodeWithText("Neve").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(!ui.snow)
        rule.onNodeWithText("Carta ritagliata").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(ui.decor == Decor.CARTA)
        rule.onNodeWithText("Ricamo").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(ui.songIcons == SongIcons.RICAMO)
        shot("7c-settings-icons")
        page = OptionsPage.TEXT
        rule.waitForIdle()
        rule.onNodeWithText("Riga per riga").performScrollTo().performClick()
        rule.waitForIdle()
        shot("7d-settings-text")
        page = OptionsPage.LIGHTS
        rule.waitForIdle()
        rule.onNodeWithText("Solo ghirlanda").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(ui.scroll == Scroll.BY_LINE && ui.songDecor == SongDecor.GARLAND)
        shot("7b-settings-song")
    }

    @Test fun playerAndInteractions() {
        var ui by mutableStateOf(ready)
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { PlayerScreen(fake, ui, {}) } } }
        shot("2-player-all")
        rule.onNodeWithText("Pronuncia").assertDoesNotExist()
        rule.onNodeWithContentDescription("Viste, dimensione del testo e lucine").performClick()
        rule.waitForIdle()
        shot("2b-views-menu", rule.onNode(isPopup()))
        rule.onNodeWithText("Pronuncia").performClick()
        rule.waitForIdle()
        assertTrue(ui.mode == Mode.TR)
        rule.onNodeWithText("Pronuncia").assertDoesNotExist()
        shot("3-player-pronunciation")
        rule.onNodeWithContentDescription("Viste, dimensione del testo e lucine").performClick()
        rule.onNodeWithText("Кирилиця").performClick()
        rule.waitForIdle()
        shot("4-player-cyrillic")
        rule.onNodeWithText("Sincronizza").performClick()
        rule.waitForIdle()
        assertTrue(ui.syncing)
        shot("5-player-sync")
    }

    /** Regression: while syncing, a tap on the words of a line must mark the line, not open the word sheet. */
    @Test fun syncTapOnWordMarksTheLine() {
        var ui by mutableStateOf(ready.copy(current = 3, syncing = true))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { PlayerScreen(fake, ui, {}) } } }
        rule.onNodeWithText("Segna: riga 4").assertExists()
        rule.onNodeWithText("господаря", substring = true).performClick() // line 3
        rule.waitForIdle()
        assertTrue("current=${ui.current}", ui.current == 3)
        rule.onNodeWithText("Ascolta la parola").assertDoesNotExist()
        shot("8-player-syncing")
    }

    @Test fun noteExpandsToItalianAndUkrainian() {
        var ui by mutableStateOf(ready)
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { PlayerScreen(fake, ui, {}) } } }
        rule.onNodeWithText("Українською").assertDoesNotExist()
        rule.onNodeWithText(Songs.byId("shchedryk")!!.title).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Українською").assertExists()
        rule.onNodeWithText(Songs.byId("shchedryk")!!.noteUk).assertExists()
        rule.onNodeWithText("Lviv National Opera", substring = true).assertExists()
        shot("9-note-expanded")
    }

    @Test fun loadingAndError() {
        var ui by mutableStateOf(ready.copy(status = Status.ERROR, error = "Nessun flusso audio disponibile"))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { PlayerScreen(fake, ui, {}) } } }
        rule.onNodeWithText("Audio non disponibile").assertExists()
        shot("6-player-error")
        ui = ready.copy(song = Songs.all.maxBy { it.title.length }, status = Status.LOADING)
        rule.waitForIdle()
        shot("6b-long-title-loading")
    }

    @Test fun settings() {
        var page by mutableStateOf<OptionsPage?>(null)
        var ui by mutableStateOf(ready)
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { SettingsScreen(fake, ui, page, { page = it }) } } }
        shot("7-settings")
        // Every page opens from its row, and its arrow comes back.
        OptionsPage.entries.forEach {
            rule.onNodeWithText(it.title).performScrollTo().performClick()
            rule.waitForIdle()
            assertTrue(page == it)
            shot("28-options-${it.name.lowercase()}")
            rule.onNodeWithContentDescription("Torna alle opzioni").performClick()
            rule.waitForIdle()
            assertTrue(page == null)
        }
    }

    private fun app(ui: PlayerUi): () -> PlayerUi {
        var state by mutableStateOf(ui)
        val fake = Fake({ state }) { state = it }
        rule.setContent { KoliadaTheme { KoliadaScreens(fake, state) { fake.playSong(it) } } }
        rule.waitForIdle()
        return { state }
    }

    /** The town and the bells of the houses, one at a time: down there the bells, up here the town. */
    @Test fun theTownIsSilentWhileTheBellsPlay() {
        var allowed = false
        val town = object : TownVoices by TownVoices.None { override fun allow(on: Boolean) { allowed = on } }
        val ui = ready.copy(song = null, status = Status.IDLE, isPlaying = false)
        rule.setContent { KoliadaTheme { KoliadaScreens(Fake({ ui }) { }, ui, sound = town) { } } }
        rule.waitForIdle()
        assertTrue("heard at the top", allowed)
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(Songs.all.size)
        rule.waitForIdle()
        assertTrue("the bells are not playing yet", allowed)
        rule.onNodeWithContentDescription("Case di piazza Rynok sotto la neve").performTouchInput { click(Offset(width * .58f, height * .6f)) }
        rule.waitForIdle()
        assertTrue("silent with the bells", !allowed)
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        rule.waitForIdle()
        assertTrue("heard again at the top", allowed)
    }

    /** The speaker opens the three volumes: each one changes its own, the town is heard meanwhile, and a second touch silences it. */
    @Test fun volumesOfTheTown() {
        var allowed = false
        val beds = FloatArray(Bed.entries.size)
        val said = mutableListOf<Pair<Say, Float>>()
        val town = object : TownVoices by TownVoices.None {
            override fun allow(on: Boolean) { allowed = on }
            override fun set(loud: FloatArray, sides: FloatArray) { loud.copyInto(beds) }
            override fun say(what: Say, side: Float, loud: Float) { said += what to loud }
        }
        var ui by mutableStateOf(ready.copy(song = null, status = Status.IDLE, isPlaying = false, voices = Voices.TOUCH))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { KoliadaScreens(fake, ui, sound = town) { } } }
        fun slide(name: String, to: Float) { rule.onNodeWithContentDescription(name).performSemanticsAction(SemanticsActions.SetProgress) { it(to) }; rule.mainClock.advanceTimeBy(200); rule.waitForIdle() }
        rule.onNodeWithContentDescription("Volumi della città").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        shot("30-town-volumes")
        val sliders = listOf("Rumori della città", "Cori e saluti", "Campanelle delle case")
        // From edge to edge beside each slider, a finger does not go back. The system grants 200 dp of height in all.
        val root = (rule.onRoot().fetchSemanticsNode().root as androidx.compose.ui.platform.ViewRootForTest).view
        val kept = root.systemGestureExclusionRects
        for (name in sliders) {
            val b = rule.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot
            assertTrue("$name $b $kept", kept.any { it.left <= 0 && it.right >= root.width && it.top <= b.center.y && it.bottom >= b.center.y })
        }
        // Beside a slider, inside the card, the finger takes it. Outside the card a finger that slides does nothing.
        fun drag(from: Offset, to: Offset) { rule.onRoot().performTouchInput { swipe(from, to, 300) }; rule.mainClock.advanceTimeBy(300); rule.waitForIdle() }
        val slider = rule.onNodeWithContentDescription("Cori e saluti").fetchSemanticsNode().boundsInRoot
        val dp = with(rule.density) { 1.dp.toPx() }
        drag(Offset(slider.right + 15 * dp, slider.center.y), slider.center)
        assertEquals(50f, ui.townVolumes.voices.toFloat(), 3f)
        drag(slider.center, Offset(slider.left - 15 * dp, slider.center.y))
        assertEquals(0, ui.townVolumes.voices)
        drag(Offset(slider.left - 15 * dp, slider.center.y), Offset(slider.right + 5 * dp, slider.center.y))
        assertEquals(100, ui.townVolumes.voices)
        for (x in listOf(5 * dp, root.width - 5 * dp)) drag(Offset(x, slider.center.y), slider.center)
        assertEquals(TownVolumes(), ui.townVolumes)
        rule.onNodeWithText("Cori e saluti").assertExists()
        assertTrue("$kept", kept.sumOf { it.height() } < with(rule.density) { 200.dp.toPx() })
        assertTrue("heard while the volumes are chosen, even when only touches are heard", beds[Bed.SQUARE.ordinal] > 0 && beds[Bed.FAR_CHOIR.ordinal] > 0)
        slide("Rumori della città", 0f)
        assertTrue("the noise alone goes away", beds[Bed.SQUARE.ordinal] == 0f && beds[Bed.FAR_CHOIR.ordinal] > 0)
        slide("Rumori della città", 35f)
        assertEquals(TownVolumes(noise = 35), ui.townVolumes)
        assertTrue(beds[Bed.SQUARE.ordinal] > 0)
        slide("Cori e saluti", 50f)
        assertEquals(.25f, said.last().second, .001f)
        slide("Campanelle delle case", 0f)
        assertEquals(TownVolumes(35, 50, 0), ui.townVolumes)
        rule.onNodeWithContentDescription("Spegni tutti i suoni della città").performClick()
        rule.waitForIdle()
        assertTrue(ui.voices == Voices.OFF && !allowed)
        shot("30-town-volumes-off")
        // Whoever moves a slider wants to hear it, as before.
        slide("Rumori della città", 60f)
        assertTrue(ui.voices == Voices.TOUCH && allowed)
        ui = ui.copy(isPlaying = true, song = Songs.all[0], status = Status.READY)
        rule.waitForIdle()
        rule.onNodeWithText("La città tace mentre suona un canto.").performScrollTo().assertExists()
        // A tap on the songs only closes it.
        rule.onRoot().performTouchInput { click(Offset(width / 2f, height * .8f)) }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithText("Cori e saluti").assertDoesNotExist()
        assertTrue(ui.song == Songs.all[0])
        rule.onNodeWithContentDescription("Volumi della città").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Chiudi i volumi").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithText("Cori e saluti").assertDoesNotExist()
    }

    private val singing = ready.copy(song = Songs.all[0], marks = Songs.all[0].presetMarks, posMs = 41_500, durMs = 200_000, isPlaying = false)

    /** The song is over: the next one is announced, and can be stopped, started at once, or avoided by leaving. */
    @Test fun nextSong() {
        var state by mutableStateOf(singing.copy(posMs = 200_000))
        val fake = Fake({ state }) { state = it }
        rule.setContent { KoliadaTheme { KoliadaScreens(fake, state) { fake.playSong(it) } } }
        state = state.copy(nextIn = 4)
        rule.waitForIdle()
        rule.onNodeWithText("Tra 4 s: ${Songs.all[1].title}").assertExists()
        shot("20-next-bar")
        rule.onNodeWithContentDescription("Chiudi").performTouchInput { click(androidx.compose.ui.geometry.Offset(-150.dp.toPx(), center.y)) }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        state = state.copy(nextIn = null)
        rule.mainClock.advanceTimeBy(500)
        state = state.copy(nextIn = 5)
        rule.mainClock.advanceTimeBy(1500)
        state = state.copy(nextIn = 4)
        rule.mainClock.advanceTimeBy(100)
        shot("20-next-song")
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("Annulla").performClick()
        rule.waitForIdle()
        assertTrue(state.nextIn == null)
        rule.onNodeWithText("Vai ora").assertDoesNotExist()
        state = state.copy(nextIn = 3)
        rule.waitForIdle()
        rule.onNodeWithText("Vai ora").performClick()
        rule.waitForIdle()
        assertTrue(state.song == Songs.all[1])
        rule.onNodeWithContentDescription("Canto successivo").performClick()
        rule.waitForIdle()
        assertTrue(state.song == Songs.all[2])
        state = state.copy(nextIn = 5)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Torna ai canti").performClick()
        rule.waitForIdle()
        assertTrue("leaving the song stops the countdown", state.nextIn == null)
    }

    /** Every opening, frame by frame, from the bar and back. */
    @Test fun openingsFromTheBar() {
        var state by mutableStateOf(singing)
        val fake = Fake({ state }) { state = it }
        rule.setContent { KoliadaTheme { KoliadaScreens(fake, state) { fake.playSong(it) } } }
        for (o in Opening.entries) {
            state = state.copy(opening = o)
            rule.waitForIdle()
            rule.onNodeWithContentDescription("Tempi").assertDoesNotExist()
            rule.mainClock.autoAdvance = false
            rule.onNodeWithContentDescription("Chiudi").performTouchInput { click(androidx.compose.ui.geometry.Offset(-150.dp.toPx(), center.y)) }
            for ((i, ms) in listOf(120L, 100L, 100L, 150L).withIndex()) { rule.mainClock.advanceTimeBy(ms); shot("17-open-${o.name.lowercase()}-$i") }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()
            rule.onNodeWithContentDescription("Tempi").assertExists()
            rule.onNodeWithText("Opzioni").assertDoesNotExist()
            shot("17-open-${o.name.lowercase()}-end")
            rule.onNodeWithContentDescription("Torna ai canti").performClick()
            rule.waitForIdle()
            rule.onNodeWithContentDescription("Tempi").assertDoesNotExist()
            rule.onNodeWithText("Opzioni").assertExists()
        }
    }

    /** Frame by frame, the screen left behind never comes back for a moment while the other one settles. */
    @Test fun noFlashOfTheOtherScreen() {
        var state by mutableStateOf(singing.copy(snow = false, motions = Motions.CALM))
        val fake = Fake({ state }) { state = it }
        rule.setContent { KoliadaTheme { KoliadaScreens(fake, state) { fake.playSong(it) } } }
        fun frame(): IntArray = rule.onRoot().captureToImage().asAndroidBitmap().let { b -> IntArray(b.width / 9 * (b.height / 9)) { i -> b.getPixel(i % (b.width / 9) * 9, i / (b.width / 9) * 9) } }
        fun check(name: String, tap: () -> Unit) {
            rule.mainClock.autoAdvance = false
            tap()
            val frames = List(75) { rule.mainClock.advanceTimeByFrame(); frame() }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()
            val end = frame()
            val far = frames.map { f -> f.indices.count { kotlin.math.abs((f[it] shr 8 and 255) - (end[it] shr 8 and 255)) > 40 } / f.size.toFloat() }
            for (i in 1 until far.size) assertTrue("$name, frame $i: ${far[i - 1]} then ${far[i]}", i < 25 || far[i] < far[i - 1] + .03f)
        }
        for (o in Opening.entries) {
            state = state.copy(opening = o)
            rule.waitForIdle()
            check("$o open") { rule.onNodeWithContentDescription("Chiudi").performTouchInput { click(androidx.compose.ui.geometry.Offset(-150.dp.toPx(), center.y)) } }
            check("$o close") { rule.onNodeWithContentDescription("Torna ai canti").performClick() }
        }
    }

    /** Back leaves a page of the options for their list. */
    @Test fun backInTheOptions() {
        lateinit var back: androidx.activity.OnBackPressedDispatcher
        var ui by mutableStateOf(singing)
        val fake = Fake({ ui }) { ui = it }
        rule.setContent {
            back = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            KoliadaTheme { KoliadaScreens(fake, ui) {} }
        }
        rule.onNodeWithText("Opzioni").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Animazioni").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Apertura del canto").assertExists()
        rule.runOnUiThread { back.onBackPressed() }
        rule.waitForIdle()
        rule.onNodeWithText("Apertura del canto").assertDoesNotExist()
        rule.onNodeWithText("Neve e decorazioni").assertExists()
    }

    /** The pill flows to the page just chosen, and the last lines of both pages clear the bar. */
    @Test fun theBarBetweenThePages() {
        app(singing)
        shot("21-bar-songs")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Opzioni").performClick()
        for (i in 0..2) { rule.mainClock.advanceTimeBy(64); shot("21-bar-moving-$i") }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        shot("21-bar-options")
        rule.onNodeWithText("Testo e pronuncia").performClick()
        rule.waitForIdle()
        val bar = rule.onNodeWithText("Canti").fetchSemanticsNode().boundsInRoot.top
        repeat(8) { rule.onRoot().performTouchInput { swipe(androidx.compose.ui.geometry.Offset(4f, height * .7f), androidx.compose.ui.geometry.Offset(4f, height * .1f), 80) }; rule.waitForIdle() }
        val last = rule.onNodeWithText("L'accento tonico", substring = true).fetchSemanticsNode().boundsInRoot.bottom
        assertTrue("$last under $bar", last < bar)
        shot("21-bar-options-end")
        // Touching the tab again goes back to the list of the options.
        rule.onNodeWithText("Opzioni").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Aggiornamenti").assertExists()
        rule.onAllNodesWithText("Canti")[1].performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Canti di Natale").assertExists()
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(Songs.all.size + 1)
        rule.waitForIdle()
        shot("21-bar-songs-end")
    }

    @Test fun openingFromARow() {
        val ui = app(ready.copy(song = null, status = Status.IDLE, isPlaying = false))
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Нова радість стала").performClick()
        rule.mainClock.advanceTimeBy(250)
        shot("18-open-row")
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertTrue(ui().song?.id == Songs.all[1].id)
        rule.onNodeWithContentDescription("Versioni del canto").assertExists()
        rule.onNodeWithText("Opzioni").assertDoesNotExist()
    }

    /** A title that takes two lines in the song has one in the bar and in the row: it must leave them on one line. */
    @Test fun openingWithALongTitle() {
        val song = Songs.all.maxBy { it.title.length }
        var state by mutableStateOf(singing.copy(song = song, marks = song.presetMarks, snow = false))
        val fake = Fake({ state }) { state = it }
        rule.setContent { KoliadaTheme { KoliadaScreens(fake, state) { fake.playSong(it) } } }
        fun frames(name: String) {
            for ((i, ms) in listOf(48L, 48L, 64L, 64L, 80L).withIndex()) { rule.mainClock.advanceTimeBy(ms); shot("22-long-$name-$i") }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Chiudi").performTouchInput { click(androidx.compose.ui.geometry.Offset(-150.dp.toPx(), center.y)) }
        frames("bar")
        rule.onNodeWithContentDescription("Torna ai canti").performClick()
        rule.waitForIdle()
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(4)
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onAllNodesWithText(song.title)[0].performClick()
        frames("row")
        rule.onNodeWithContentDescription("Tempi").assertExists()
    }

    /** The finger opens the song by pulling the bar up and closes it by pulling the title down; a short pull goes back. */
    @Test fun pullingTheBarAndTheTitle() {
        app(singing)
        fun pull(from: Float, to: Float, ms: Long) { rule.onRoot().performTouchInput { swipe(androidx.compose.ui.geometry.Offset(width * .4f, height * from), androidx.compose.ui.geometry.Offset(width * .4f, height * to), ms) }; rule.waitForIdle() }
        pull(.84f, .75f, 900)
        rule.onNodeWithContentDescription("Tempi").assertDoesNotExist()
        pull(.84f, .3f, 500)
        rule.onNodeWithContentDescription("Tempi").assertExists()
        rule.onNodeWithText("Opzioni").assertDoesNotExist()
        pull(.03f, .08f, 900)
        rule.onNodeWithContentDescription("Tempi").assertExists()
        pull(.03f, .7f, 500)
        rule.onNodeWithContentDescription("Tempi").assertDoesNotExist()
        // Pulled down, the bar goes away with the song.
        pull(.84f, .95f, 300)
        rule.onNodeWithContentDescription("Chiudi").assertDoesNotExist()
    }

    @Test fun withoutAnimationsTheSongOpensAtOnce() {
        app(singing.copy(motions = Motions.NONE))
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Chiudi").performTouchInput { click(androidx.compose.ui.geometry.Offset(-150.dp.toPx(), center.y)) }
        rule.mainClock.advanceTimeBy(64)
        rule.onNodeWithContentDescription("Tempi").assertExists()
        rule.onNodeWithText("Opzioni").assertDoesNotExist()
        rule.mainClock.autoAdvance = true
    }

    @Test fun motionSettings() {
        var ui by mutableStateOf(ready)
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { Box(Modifier.fillMaxSize().background(K.bg)) { SettingsScreen(fake, ui, OptionsPage.MOTION, {}) } } }
        rule.onNodeWithText("Folata").performScrollTo().performClick()
        rule.onNodeWithText("Sobrie").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(ui.opening == Opening.GUST && ui.motions == Motions.CALM)
        shot("19-settings-motions")
    }

    /** The star of the header: each touch brings another, and it is remembered. */
    @Test fun starsTakeTurns() {
        var ui by mutableStateOf(singing.copy(song = null, status = Status.IDLE, isPlaying = false, snow = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { LibraryScreen(fake, ui, {}, {}, city = City(3)) } }
        for (next in CarolStar.entries.drop(1) + CarolStar.ZVIZDA) {
            rule.onNodeWithContentDescription("Stella dei cantori").performClick()
            rule.waitForIdle()
            assertTrue("$next", ui.star == next)
            shot("25-star-${next.name.lowercase()}")
        }
    }

    /** In a song the town is under the text: taps and sideways drags are its own, up and down the text still scrolls. */
    @Test fun theTownBehindTheText() {
        val city = City(4)
        var ui by mutableStateOf(singing.copy(isPlaying = false, snow = false, motions = Motions.CALM))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { PlayerScreen(fake, ui, {}, city = city) } }
        val line = ui.current
        val town = rule.onNodeWithContentDescription("Leopoli sotto la neve")
        rule.mainClock.autoAdvance = false
        town.performTouchInput { click(center) }
        assertTrue(city.awake && ui.current == line)
        rule.mainClock.advanceTimeBy(600)
        shot("26-song-town-touched")
        val from = city.camera
        town.performTouchInput { swipe(center, center.copy(x = center.x - 300), 200) }
        assertTrue("${city.camera} from $from", city.camera > from + 40)
        rule.onNodeWithText("Riprendi lo scorrimento").assertDoesNotExist()
        rule.mainClock.autoAdvance = true
        town.performTouchInput { swipe(center, center.copy(y = center.y - 500), 300) }
        rule.waitForIdle()
        rule.onNodeWithText("Riprendi lo scorrimento").assertExists()
    }

    @Test fun lightsInTheMenu() {
        var ui by mutableStateOf(singing)
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { PlayerScreen(fake, ui, {}) } }
        rule.onNodeWithContentDescription("Viste, dimensione del testo e lucine").performClick()
        rule.onNodeWithText("Lucciole").performScrollTo().performClick()
        assertTrue(ui.lights == Lights.FIREFLIES)
    }

    @Test fun updateIsProposedAboveTheSongs() {
        val release = Release("0.14.0", listOf("Aggiornamenti: Koliada trova da sola le nuove versioni.", "Città: le finestre si accendono."), "", 13_629_976, "")
        var update by mutableStateOf(UpdateUi(Step.AVAILABLE, release))
        var tapped = 0
        val updates = object : UpdateActions {
            override fun update() { tapped++ }
            override fun dismiss() { update = update.copy(hidden = true) }
        }
        var ui by mutableStateOf(ready.copy(song = null, status = Status.IDLE, isPlaying = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { KoliadaScreens(fake, ui, update, updates) {} } }
        rule.waitForIdle()
        shot("24-update-card")
        rule.onNodeWithText("Aggiorna").performClick()
        assertTrue(tapped == 1)
        update = update.copy(step = Step.DOWNLOADING, percent = 43)
        rule.waitForIdle()
        // The drawer follows the download; put away, the card goes on.
        rule.onNodeWithContentDescription("Nascondi l'avanzamento").performClick()
        rule.waitForIdle()
        shot("25-update-download")
        update = update.copy(step = Step.AVAILABLE)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Aggiorna più tardi").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Koliada 0.14.0").assertDoesNotExist()
        rule.onNodeWithContentDescription("Nuova versione").assertExists()
        shot("27-update-dot")
        rule.onNodeWithText("Opzioni").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Nuova versione: 0.14.0").assertExists()
        shot("26-update-index")
        rule.onNodeWithText("Aggiornamenti").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Città: le finestre si accendono.").performScrollTo()
        shot("26-update-options")
    }

    @Test fun pullingTheLibraryDownLooksForANewVersion() {
        var update by mutableStateOf(UpdateUi())
        var checks = 0
        val updates = object : UpdateActions {
            override fun check() { checks++; update = update.copy(step = Step.CHECKING, error = null) }
        }
        var ui by mutableStateOf(ready.copy(song = null, status = Status.IDLE, isPlaying = false, snow = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { KoliadaScreens(fake, ui, update, updates) {} } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        fun frames(ms: Long) { rule.mainClock.advanceTimeBy(ms) }
        fun pull(from: Float, by: Float, shot: String? = null) {
            rule.onRoot().performTouchInput { down(androidx.compose.ui.geometry.Offset(width * .6f, height * from)) }
            repeat(10) { rule.onRoot().performTouchInput { moveBy(androidx.compose.ui.geometry.Offset(0f, by.dp.toPx() / 10)) }; frames(16) }
            frames(32)
            shot?.let { shot(it) }
            rule.onRoot().performTouchInput { up() }
            frames(32)
        }
        // A short pull is only a pull.
        pull(.5f, 70f, "28-pull-short")
        frames(600)
        assertTrue(checks == 0)
        rule.onNodeWithText("Tira per cercare una nuova versione").assertDoesNotExist()
        // From the songs.
        pull(.5f, 190f, "28-pull-far")
        assertTrue(checks == 1)
        frames(400)
        rule.onNodeWithText("Cerco una nuova versione…").assertExists()
        shot("28-pull-checking")
        update = update.copy(step = Step.CURRENT)
        frames(400)
        rule.onNodeWithText("Hai già l'ultima versione", substring = true).assertExists()
        shot("28-pull-current")
        frames(5000)
        rule.onNodeWithText("Hai già l'ultima versione", substring = true).assertDoesNotExist()
        // From the title, where there is nothing to scroll; without network.
        pull(.03f, 190f)
        assertTrue(checks == 2)
        update = update.copy(step = Step.NONE, error = "Non riesco a controllare. Verifica la rete e riprova.")
        frames(400)
        rule.onNodeWithText("Non riesco a controllare", substring = true).assertExists()
        shot("28-pull-offline")
        // Again while the answer is still there; this time there is one, and the card is the answer.
        pull(.5f, 190f)
        assertTrue(checks == 3)
        update = UpdateUi(Step.AVAILABLE, Release("99.0.0", listOf("Novità: tante."), "", 13_629_976, ""))
        frames(800)
        rule.onNodeWithText("Koliada 99.0.0").assertExists()
        rule.onNodeWithText("Cerco una nuova versione…").assertDoesNotExist()
        shot("28-pull-found")
        // The list still scrolls.
        rule.mainClock.autoAdvance = true
        rule.onRoot().performTouchInput { swipe(androidx.compose.ui.geometry.Offset(width * .5f, height * .7f), androidx.compose.ui.geometry.Offset(width * .5f, height * .3f), 200) }
        rule.waitForIdle()
        assertTrue(checks == 3)
    }

    @Test fun aNewVersionDropsItsDrawer() {
        val release = Release("0.18.0", listOf(
            "La città si sente sempre: segue il volume della musica, anche con il telefono in silenzioso o in vibrazione. In chiamata tace.",
            "Una musica alla volta: la città tace mentre suonano le campanelle delle case e riprende quando torni in cima alla lista.",
            "Più voce, meno pause: la città suona più forte e le pause tra una scena e l'altra sono più brevi.",
        ), "", 13_629_976, "")
        var update by mutableStateOf(UpdateUi(Step.AVAILABLE, release))
        var offers = 0
        val updates = object : UpdateActions {
            override fun offer() = offers++ == 0
            override fun update() { update = update.copy(step = Step.DOWNLOADING, percent = 0) }
            override fun dismiss() { update = if (update.step == Step.DOWNLOADING) update.copy(step = Step.AVAILABLE) else update.copy(hidden = true) }
        }
        var ui by mutableStateOf(ready.copy(isPlaying = false))
        val fake = Fake({ ui }) { ui = it }
        rule.setContent { KoliadaTheme { KoliadaScreens(fake, ui, update, updates) {} } }
        rule.mainClock.advanceTimeBy(1500)
        rule.waitForIdle()
        rule.onNodeWithText("NUOVA VERSIONE").assertExists()
        shot("29-drawer-news")
        rule.onNodeWithText("Più tardi").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("NUOVA VERSIONE").assertDoesNotExist()
        rule.onNodeWithText("Koliada 0.18.0").performClick()
        rule.waitForIdle()
        // Behind it nothing answers: a finger there closes it, and the compact bar must not open its song.
        rule.onRoot().performTouchInput { swipe(androidx.compose.ui.geometry.Offset(width * .4f, height * .86f), androidx.compose.ui.geometry.Offset(width * .4f, height * .4f), 200) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Tempi").assertDoesNotExist()
        rule.onNodeWithText("NUOVA VERSIONE").assertDoesNotExist()
        // The card stays, and opens it again.
        rule.onNodeWithText("Koliada 0.18.0").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("NUOVA VERSIONE").assertExists()
        rule.onNodeWithText("La città tace mentre", substring = true).performTouchInput { swipeUp() }
        rule.waitForIdle()
        rule.onNodeWithText("NUOVA VERSIONE").assertDoesNotExist()
        rule.onNodeWithText("Koliada 0.18.0").performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("Aggiorna")[1].performClick()
        update = update.copy(percent = 43)
        rule.waitForIdle()
        rule.onNodeWithText("43%").assertExists()
        shot("29-drawer-download")
        // Only a band at the top: the notes are gone, and the songs below answer.
        rule.onNodeWithText("Più tardi").assertDoesNotExist()
        rule.onNodeWithContentDescription("Chiudi e torna ai canti").assertDoesNotExist()
        rule.onNodeWithText("Koliada 0.18.0").assertDoesNotExist()
        rule.onNodeWithText("Annulla").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Più tardi").assertExists()
        rule.onAllNodesWithText("Aggiorna")[1].performClick()
        update = update.copy(percent = 43)
        rule.waitForIdle()
        update = update.copy(step = Step.INSTALLING)
        rule.waitForIdle()
        shot("29-drawer-install")
        update = update.copy(step = Step.AVAILABLE, error = "Download non riuscito. Controlla la rete e riprova.")
        rule.waitForIdle()
        shot("29-drawer-error")
        rule.onNodeWithContentDescription("Non mostrare più questa versione").performClick()
        rule.waitForIdle()
        assertTrue(update.hidden)
        rule.onNodeWithText("NUOVA VERSIONE").assertDoesNotExist()
        rule.onNodeWithContentDescription("Nuova versione").assertExists()
    }

    /** Many notes and a huge system font: the buttons are always there. */
    @Test @Config(qualifiers = "w360dp-h640dp-xxhdpi", fontScale = 1.8f) fun theDrawerKeepsItsButtons() {
        val release = Release("0.18.0", List(9) { "Novità numero $it: una frase piuttosto lunga che racconta che cosa è cambiato in questa versione." }, "", 13_629_976, "")
        val updates = object : UpdateActions { override fun offer() = true }
        rule.setContent { KoliadaTheme { KoliadaScreens(Fake({ ready }) {}, ready.copy(song = null, status = Status.IDLE, isPlaying = false), UpdateUi(Step.AVAILABLE, release), updates) {} } }
        rule.mainClock.advanceTimeBy(1500)
        rule.waitForIdle()
        shot("29-drawer-long")
        val later = rule.onNodeWithText("Più tardi").getUnclippedBoundsInRoot()
        assertTrue("$later", later.bottom < 640.dp)
    }

    /** Dropping, it never goes past its place: the page would show above it. */
    @Test fun theDrawerStopsAtTheTop() {
        var offers = 0
        val updates = object : UpdateActions { override fun offer() = offers++ == 0 }
        val state = ready.copy(song = null, status = Status.IDLE, isPlaying = false, snow = false)
        rule.mainClock.autoAdvance = false
        rule.setContent { KoliadaTheme { KoliadaScreens(Fake({ state }) {}, state, UpdateUi(Step.AVAILABLE, Release("99.0.0", listOf("Novità: tante."), "", 13_629_976, "")), updates) {} } }
        val tops = List(150) {
            rule.mainClock.advanceTimeByFrame()
            rule.onAllNodesWithText("NUOVA VERSIONE").fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y
        }.filterNotNull()
        assertTrue("$tops", tops.size > 20 && tops.first() < tops.last() && tops.max() <= tops.last() + .5f)
    }

    /** With huge letters too the band keeps its percentage and its button. */
    @Test @Config(qualifiers = "w360dp-h640dp-xxhdpi", fontScale = 1.8f) fun theBandFitsHugeLetters() {
        val release = Release("0.18.0", listOf("Novità: tante."), "", 13_629_976, "")
        val updates = object : UpdateActions { override fun offer() = true }
        var update by mutableStateOf(UpdateUi(Step.AVAILABLE, release))
        rule.setContent { KoliadaTheme { KoliadaScreens(Fake({ ready }) {}, ready.copy(song = null, status = Status.IDLE, isPlaying = false), update, updates) {} } }
        rule.mainClock.advanceTimeBy(1500)
        rule.waitForIdle()
        update = update.copy(step = Step.DOWNLOADING, percent = 100)
        rule.waitForIdle()
        shot("29-band-large")
        rule.onNodeWithText("Annulla").assertExists()
        rule.onNodeWithText("100%").assertExists()
    }
}
