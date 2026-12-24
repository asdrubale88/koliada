package it.koliada.app

import it.koliada.app.data.Songs
import it.koliada.app.net.YouTube
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class YouTubeLiveTest {
    @Test fun songsAreWellFormed() {
        Songs.all.forEach { s ->
            s.lines.forEach { l -> assertTrue("${s.id}: ${l.cy}", l.words.all { it.cy.isNotBlank() && it.tr.isNotBlank() }) }
        }
    }

    @Test fun presetMarksAreValid() {
        Songs.all.filter { it.presetMarks.isNotEmpty() }.forEach { s ->
            assertTrue("${s.id}: needs a videoId", s.videoId != null)
            assertTrue("${s.id}: lines out of range", s.presetMarks.all { it.line in s.lines.indices })
            assertTrue("${s.id}: marks not sorted", s.presetMarks.map { it.t }.zipWithNext().all { (a, b) -> a <= b })
            assertTrue("${s.id}: every line is marked", s.lines.indices.all { i -> s.presetMarks.any { it.line == i } })
        }
    }

    /** The recordings we pin to a song must resolve (otherwise the app silently falls back to a search result). */
    @Test fun pinnedVideosResolve() = runBlocking {
        assumeTrue(System.getProperty("koliada.live") == "true" || System.getenv("KOLIADA_LIVE") == "true")
        for (s in Songs.all.filter { it.videoId != null }) {
            val a = YouTube.audio(s.videoId!!)
            val c = URL(a.streams.first().url).openConnection() as HttpURLConnection
            c.setRequestProperty("Range", "bytes=0-1023")
            c.setRequestProperty("User-Agent", YouTube.userAgentFor(a.streams.first().url))
            println("${s.id}: pinned ${s.videoId} -> ${a.title} HTTP ${c.responseCode} ${c.contentType}")
            assertTrue(c.responseCode in 200..206)
        }
    }

    /** Needs the network (and YouTube not blocking this IP): run with -Dkoliada.live=true. */
    @Test fun searchAndResolve() = runBlocking {
        assumeTrue(System.getProperty("koliada.live") == "true" || System.getenv("KOLIADA_LIVE") == "true")
        for (s in Songs.all) {
            val found = YouTube.search(s.query)
            println("${s.id}: ${found.size} results; first = ${found.firstOrNull()}")
            assertTrue(found.isNotEmpty())
            val a = YouTube.audio(found.first().videoId)
            val c = URL(a.streams.first().url).openConnection() as HttpURLConnection
            c.setRequestProperty("Range", "bytes=0-1023")
            c.setRequestProperty("User-Agent", YouTube.userAgentFor(a.streams.first().url))
            println("  audio ${a.title} -> HTTP ${c.responseCode} ${c.contentType}")
            assertTrue(c.responseCode in 200..206)
        }
    }
}
