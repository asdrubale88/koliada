package it.koliada.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import it.koliada.app.data.Mark
import it.koliada.app.data.Prefs
import it.koliada.app.data.Songs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    /** Versions kept by older releases may never have been chosen: they step aside once, unless timed by hand. */
    @Test fun onlyChosenVersionsAreKept() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val sp = app.getSharedPreferences("koliada", Context.MODE_PRIVATE)
        val (a, b) = Songs.all.map { it.id }
        Prefs(app).saveMarks(b, "mine", listOf(Mark(1, 0)))
        sp.edit().remove("onlyChosenVideos").putString("vid.$a", "stand-in").putString("vid.$b", "mine").commit()

        assertNull(Prefs(app).savedVideo(a))
        assertEquals("mine", Prefs(app).savedVideo(b))
        Prefs(app).saveVideo(a, "chosen")
        assertEquals("chosen", Prefs(app).savedVideo(a))
        Prefs(app).saveVideo(a, null)
        assertNull(Prefs(app).savedVideo(a))
        assertTrue(Prefs(app).hasOwnMarks(b, "mine"))
        assertFalse(Prefs(app).hasOwnMarks(a, "stand-in"))
    }
}
