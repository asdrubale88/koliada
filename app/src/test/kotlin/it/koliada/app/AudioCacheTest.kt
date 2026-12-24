package it.koliada.app

import android.app.Application
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import androidx.test.core.app.ApplicationProvider
import com.sun.net.httpserver.HttpServer
import it.koliada.app.play.AudioCache
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** A song has to be saved while the player is still at its beginning, and then play without a network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class AudioCacheTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()
    private val song = Random(1).nextBytes(9 * 1024 * 1024)
    private val ranges = CopyOnWriteArrayList<String>()
    private val threads = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)

    @Before fun serve() {
        server.executor = threads
        server.createContext("/") { x ->
            val range = x.requestHeaders.getFirst("Range")
            val (from, to) = range?.removePrefix("bytes=")?.split('-')
                ?.let { it[0].toInt() to (it[1].toIntOrNull() ?: song.lastIndex) } ?: (0 to song.lastIndex)
            range?.let(ranges::add)
            if (range != null) x.responseHeaders.add("Content-Range", "bytes $from-$to/${song.size}")
            x.sendResponseHeaders(if (range != null) 206 else 200, (to - from + 1).toLong())
            runCatching { x.responseBody.use { it.write(song, from, to - from + 1) } }
        }
        server.start()
    }

    @After fun stop() { server.stop(0); threads.shutdownNow() }

    private fun url(query: String) = "http://127.0.0.1:${server.address.port}/audio$query"

    private fun savedWhilePlaying(video: String, url: String) {
        val key = "$video.251"
        val player = AudioCache.playerSource(ctx).createDataSource()
        player.open(DataSpec.Builder().setUri(url).setKey(key).build())
        assertEquals(1000, readFully(player, ByteArray(1000)))

        // The player is still holding the song open here.
        threads.submit { AudioCache.download(ctx, video, url, AudioCache.Saved(key, "Titolo", "Coro")) }.get(20, TimeUnit.SECONDS)
        assertNotNull(AudioCache.saved(ctx, video))

        // What the player goes on reading is still the same song.
        val rest = ByteArray(song.size - 1000)
        assertEquals(rest.size, readFully(player, rest))
        assertArrayEquals(song.copyOfRange(1000, song.size), rest)
        player.close()

        server.stop(0)
        val offline = AudioCache.playerSource(ctx).createDataSource()
        assertEquals(song.size.toLong(), offline.open(DataSpec.Builder().setUri("https://cache.invalid/$video").setKey(key).build()))
        val all = ByteArray(song.size)
        assertEquals(all.size, readFully(offline, all))
        assertArrayEquals(song, all)
        offline.close()
    }

    private fun readFully(source: androidx.media3.datasource.DataSource, into: ByteArray): Int {
        var n = 0
        while (n < into.size) {
            val r = source.read(into, n, into.size - n)
            if (r == C.RESULT_END_OF_INPUT) break
            n += r
        }
        return n
    }

    @Test fun savedWhileThePlayerIsStillAtTheBeginning() {
        savedWhilePlaying("withLength", url("?clen=${song.size}"))
        val part = 8 * 1024 * 1024
        assertEquals(listOf("bytes=0-${part - 1}", "bytes=$part-${song.lastIndex}"), ranges.toList())
    }

    @Test fun savedAlsoWhenTheAddressDoesNotSayTheLength() = savedWhilePlaying("noLength", url(""))
}
