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

    /** «Щедрик» gets its own recording: the one found before steps aside once, unless it was timed by hand. */
    @Test fun shchedrykMovesToItsRecordingOnlyOnce() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val sp = app.getSharedPreferences("koliada", Context.MODE_PRIVATE)
        fun update() { sp.edit().remove("shchedrykPinned").commit() }

        update()
        sp.edit().putString("vid.shchedryk", "old").commit()
        assertNull(Prefs(app).savedVideo("shchedryk"))
        Prefs(app).saveVideo("shchedryk", "other")
        assertEquals("other", Prefs(app).savedVideo("shchedryk"))

        update()
        Prefs(app).run {
            saveMarks("shchedryk", "mine", listOf(Mark(1, 0)))
            saveVideo("shchedryk", "mine")
        }
        update()
        val prefs = Prefs(app)
        assertEquals("mine", prefs.savedVideo("shchedryk"))
        assertTrue(prefs.hasOwnMarks("shchedryk", "mine"))
        assertFalse(prefs.hasOwnMarks("shchedryk", "old"))
    }
}
