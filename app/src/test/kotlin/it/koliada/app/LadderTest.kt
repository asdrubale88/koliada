package it.koliada.app

import android.app.Application
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.test.core.app.ApplicationProvider
import com.sun.net.httpserver.HttpServer
import it.koliada.app.play.AudioCache
import it.koliada.app.play.Ladder
import it.koliada.app.play.Ladder.Step
import it.koliada.app.play.RefusalPolicy
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger

/** What happens when YouTube refuses the address of a song. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class LadderTest {
    @Test fun aRefusalAsksForNewAddressesBeforeTheOtherFormats() {
        val l = Ladder()
        assertEquals(Step.NEW_ADDRESS, l.next(refused = true, formatsLeft = true))
        assertEquals(Step.NEW_ADDRESS, l.next(refused = true, formatsLeft = true))
        assertEquals(Step.NEXT_FORMAT, l.next(refused = true, formatsLeft = true))
        assertEquals(Step.MIRROR, l.next(refused = true, formatsLeft = false))
        assertEquals(Step.NEXT_VIDEO, l.next(refused = true, formatsLeft = false))
    }

    @Test fun otherErrorsTryTheOtherFormatsFirst() {
        val l = Ladder()
        assertEquals(Step.NEXT_FORMAT, l.next(refused = false, formatsLeft = true))
        assertEquals(Step.NEW_ADDRESS, l.next(refused = false, formatsLeft = false))
        assertEquals(Step.MIRROR, l.next(refused = false, formatsLeft = false))
        assertEquals(Step.NEXT_VIDEO, l.next(refused = false, formatsLeft = false))
    }

    @Test fun thePlayerAsksOnlyOnceForARefusedAddress() {
        val asked = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { x -> asked.incrementAndGet(); x.sendResponseHeaders(403, -1); x.close() }
        server.start()
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val player = ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(DefaultMediaSourceFactory(AudioCache.playerSource(ctx)).setLoadErrorHandlingPolicy(RefusalPolicy()))
            .build()
        try {
            player.setMediaItem(MediaItem.fromUri("http://127.0.0.1:${server.address.port}/audio"))
            player.prepare()
            val end = System.nanoTime() + 15_000_000_000
            while (player.playerError == null && System.nanoTime() < end) {
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
                Thread.sleep(20)
            }
            assertEquals(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, player.playerError?.errorCode)
            assertEquals(1, asked.get())
        } finally {
            player.release()
            server.stop(0)
        }
    }
}
