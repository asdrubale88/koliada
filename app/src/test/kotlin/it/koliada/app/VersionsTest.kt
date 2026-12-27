package it.koliada.app

import it.koliada.app.data.Songs
import it.koliada.app.net.Candidate
import it.koliada.app.play.nextToTry
import it.koliada.app.play.versionsOf
import org.junit.Assert.assertEquals
import org.junit.Test

class VersionsTest {
    private val song = Songs.all[0]
    private val synced = song.videoId!!
    private fun v(id: String) = Candidate(id, "Video $id", "", 100)
    private fun ids(l: List<Candidate>) = l.map { it.videoId }

    @Test fun theSyncedOneIsAlwaysThere() {
        assertEquals(listOf(synced, "a", "b"), ids(versionsOf(song, synced, listOf(v("a"), v(synced), v("b")))))
        assertEquals(listOf("b", synced, "a"), ids(versionsOf(song, "b", listOf(v("a"), v("b")))))
        // No network: the way back is still in the list, and what is known keeps its title.
        val offline = versionsOf(song, "b", emptyList(), listOf(v("b")))
        assertEquals(listOf("b", synced), ids(offline))
        assertEquals("Video b", offline[0].title)
    }

    @Test fun theSyncedOneStandsInFirst() {
        val list = versionsOf(song, "b", listOf(v("a"), v("b"), v("c")))
        assertEquals(1, nextToTry(song, list, setOf("b")))
        assertEquals(2, nextToTry(song, list, setOf("b", synced)))
        assertEquals(0, nextToTry(song, list, setOf("c", synced)))
        assertEquals(null, nextToTry(song, list, setOf("a", "b", "c", synced)))
    }
}
