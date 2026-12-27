package it.koliada.app

import android.app.Application
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.test.core.app.ApplicationProvider
import it.koliada.app.data.Songs
import it.koliada.app.play.NowPlaying
import it.koliada.app.play.PlayerViewModel
import it.koliada.app.play.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Leaving the app with Back while a song plays, and opening it again: a new ViewModel meets a player that is already on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ResumeTest {
    private class On(private val item: MediaItem?) : SimpleBasePlayer(Looper.getMainLooper()) {
        override fun getState(): State = State.Builder().setAvailableCommands(Player.Commands.Builder().addAllCommands().build()).apply {
            if (item != null) {
                setPlaylist(listOf(MediaItemData.Builder("a").setMediaItem(item).setDurationUs(200_000_000).build()))
                setPlaybackState(Player.STATE_READY).setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                setContentPositionMs(41_500).setPlaybackParameters(PlaybackParameters(.75f))
            }
        }.build()
    }

    private val song = Songs.all[0]
    private val now = NowPlaying(song.id, song.videoId!!, "k", "https://cache.invalid/v", true, "Il video", "Il coro")
    private fun viewModel() = PlayerViewModel(ApplicationProvider.getApplicationContext())

    @Test fun theSongIsFoundAgain() {
        // As it comes back from the service: without the address.
        val item = MediaItem.fromBundle(now.toMediaItem(song.title).toBundle())
        assertEquals(null, item.localConfiguration)
        assertEquals(now, NowPlaying.of(item))
        val vm = viewModel()
        assertTrue(vm.resume(On(item)))
        val ui = vm.ui.value
        assertEquals(song, ui.song)
        assertEquals(Status.READY, ui.status)
        assertTrue(ui.isPlaying)
        assertEquals(song.videoId, ui.videoId)
        assertEquals("Il video", ui.videoTitle)
        assertEquals(song.presetMarks, ui.marks)
        assertEquals(200_000, ui.durMs)
        assertTrue(ui.posMs >= 41_500)
        assertEquals(.75f, ui.speed)
    }

    /** A stand-in is still a stand-in after the app was left, and choosing it from the list makes it the right one. */
    @Test fun aStandInIsToldUntilChosen() {
        val vm = viewModel()
        assertTrue(vm.resume(On(now.copy(videoId = "other").toMediaItem(song.title))))
        assertEquals(song.videoId, vm.ui.value.missed)
        assertEquals(listOf("other", song.videoId), vm.ui.value.candidates.map { it.videoId })
        assertEquals(null, vm.prefs.savedVideo(song.id))
        vm.pickVersion("other")
        assertEquals(null, vm.ui.value.missed)
        assertEquals("other", vm.prefs.savedVideo(song.id))
        val again = viewModel()
        assertTrue(again.resume(On(now.copy(videoId = "other").toMediaItem(song.title))))
        assertEquals(null, again.ui.value.missed)
    }

    @Test fun nothingToFind() {
        val vm = viewModel()
        assertFalse(vm.resume(On(null)))
        assertFalse(vm.resume(On(MediaItem.fromUri("https://example.com/a"))))
        assertEquals(null, vm.ui.value.song)
    }

    @Test fun aSongJustChosenWins() {
        val vm = viewModel()
        vm.open(Songs.all[1])
        assertFalse(vm.resume(On(now.toMediaItem(song.title))))
        assertEquals(Songs.all[1], vm.ui.value.song)
    }
}
