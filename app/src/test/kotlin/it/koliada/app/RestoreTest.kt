package it.koliada.app

import androidx.test.core.app.ApplicationProvider
import it.koliada.app.data.Mark
import it.koliada.app.data.Prefs
import it.koliada.app.data.Songs
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RestoreTest {
    @Test fun restoreGoesBackToFactoryTimes() {
        val prefs = Prefs(ApplicationProvider.getApplicationContext())
        val song = Songs.all[0]
        val vid = song.videoId!!
        assertEquals(song.presetMarks, prefs.marks(song.id, vid, song.presetMarks))
        prefs.saveMarks(song.id, vid, listOf(Mark(1, 0)))
        assertEquals(listOf(Mark(1, 0)), prefs.marks(song.id, vid, song.presetMarks))
        prefs.resetMarks(song.id, vid)
        assertEquals(song.presetMarks, prefs.marks(song.id, vid, song.presetMarks))
    }
}
