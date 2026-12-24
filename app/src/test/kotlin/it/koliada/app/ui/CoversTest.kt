package it.koliada.app.ui

import it.koliada.app.data.SongIcons
import it.koliada.app.data.Songs
import org.junit.Assert.assertEquals
import org.junit.Test

class CoversTest {
    /** A song added without its pictures would show the app star. */
    @Test fun everySongHasItsOwnPictures() {
        val pictures = Songs.all.flatMap { s -> SongIcons.entries.mapNotNull { pictureOf(s.id, it) } }
        assertEquals(Songs.all.size * SongIcons.entries.size, pictures.toSet().size)
    }
}
