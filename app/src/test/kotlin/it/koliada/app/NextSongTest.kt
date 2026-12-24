package it.koliada.app

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.session.MediaSessionService
import androidx.test.core.app.ApplicationProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import it.koliada.app.data.Songs
import it.koliada.app.play.NowPlaying
import it.koliada.app.play.PlaybackService
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.PlayerViewModel
import it.koliada.app.play.SongListPlayer
import it.koliada.app.play.Status
import it.koliada.app.play.follower
import it.koliada.app.play.neighbour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** From one song to the next: by itself after a countdown, and with the buttons of the notification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class NextSongTest {
    private class On(private val item: MediaItem, var at: Long) : SimpleBasePlayer(Looper.getMainLooper()) {
        // As ExoPlayer with one song: there is nothing after it.
        private val commands = Player.Commands.Builder().addAllCommands().remove(Player.COMMAND_SEEK_TO_NEXT).remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM).build()
        override fun getState(): State = State.Builder().setAvailableCommands(commands)
            .setPlaylist(listOf(MediaItemData.Builder("a").setMediaItem(item).setDurationUs(200_000_000).build()))
            .setPlaybackState(Player.STATE_READY).setContentPositionMs(at).build()
        override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
            at = positionMs
            return Futures.immediateVoidFuture()
        }
    }

    private val controller = Robolectric.buildService(PlaybackService::class.java)

    /** The real service, which the ViewModel looks for as soon as it is made. */
    @Before fun service() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val name = ComponentName(app, PlaybackService::class.java)
        val service = controller.create().get()
        val bind = Intent(MediaSessionService.SERVICE_INTERFACE).setComponent(name)
        shadowOf(app).setComponentNameAndServiceForBindService(name, service.onBind(bind))
    }

    @After fun stop() { controller.destroy() }

    private val songs = Songs.all
    private fun item(i: Int) = NowPlaying(songs[i].id, songs[i].videoId ?: "v", "k", "https://cache.invalid/v", true, "", "").toMediaItem(songs[i].title)
    private fun idle(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun singing(i: Int) = PlayerViewModel(ApplicationProvider.getApplicationContext()).also { assertTrue(it.resume(On(item(i), 0))) }

    @Test fun theListGoesRound() {
        assertEquals(songs[1], songs[0].neighbour(1))
        assertEquals(songs[0], songs.last().neighbour(1))
        assertEquals(songs.last(), songs[0].neighbour(-1))
    }

    @Test fun whoFollows() {
        val ui = PlayerUi(song = songs[0], status = Status.READY)
        assertEquals(songs[1], ui.follower())
        assertEquals("the music rests after the last one", null, ui.copy(song = songs.last()).follower())
        assertEquals(null, ui.copy(autoNext = false).follower())
        assertEquals("times are being recorded", null, ui.copy(syncing = true).follower())
        assertEquals(null, ui.copy(refining = true).follower())
        assertEquals(null, ui.copy(status = Status.ERROR).follower())
    }

    @Test fun theNextSongStartsAfterFiveSeconds() {
        val vm = singing(0)
        vm.songOver(playing = true)
        idle(100)
        assertEquals(5, vm.ui.value.nextIn)
        idle(4_000)
        assertEquals(1, vm.ui.value.nextIn)
        assertEquals(songs[0], vm.ui.value.song)
        idle(1_000)
        assertEquals(null, vm.ui.value.nextIn)
        assertEquals(songs[1], vm.ui.value.song)
    }

    @Test fun theCountdownCanBeStopped() {
        val vm = singing(0)
        vm.songOver(playing = true)
        idle(2_000)
        vm.cancelNext()
        idle(10_000)
        assertEquals(null, vm.ui.value.nextIn)
        assertEquals(songs[0], vm.ui.value.song)
        vm.songOver(playing = false)
        idle(10_000)
        assertEquals("moved to the end while paused", songs[0], vm.ui.value.song)
    }

    @Test fun aSongChosenByHandWins() {
        val vm = singing(0)
        vm.songOver(playing = true)
        idle(2_000)
        vm.open(songs[4])
        idle(10_000)
        assertEquals(songs[4], vm.ui.value.song)
        assertEquals(null, vm.ui.value.nextIn)
    }

    @Test fun theNotificationHasBothArrows() {
        val moves = mutableListOf<Int>()
        val on = On(item(0), 41_500)
        val p = SongListPlayer(on) { moves += it }
        assertTrue(p.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT) && p.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM))
        p.seekToNext()
        p.seekToNextMediaItem()
        assertEquals(listOf(1, 1), moves)
        p.seekToPrevious()
        idle(0)
        assertEquals("well into the song it starts again", 0L, on.at)
        assertEquals(2, moves.size)
        p.seekToPrevious()
        assertEquals(listOf(1, 1, -1), moves)
        p.seekTo(30_000)
        assertEquals(30_000L, on.at)
    }
}
