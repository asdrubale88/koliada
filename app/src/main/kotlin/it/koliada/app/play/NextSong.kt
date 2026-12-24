package it.koliada.app.play

import android.app.Application
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import it.koliada.app.data.Song
import it.koliada.app.data.Songs

/** How long the next song waits, once one is over, for the person to stop it. */
const val NEXT_AFTER_S = 5

/** A song this far in starts again with the "previous" button, instead of leaving its place to the one before. */
private const val RESTART_AFTER_MS = 3_000L

/** The song [by] places further down the list, which starts again from the other end. */
internal fun Song.neighbour(by: Int): Song = Songs.all[(Songs.all.indexOfFirst { it.id == id } + by).mod(Songs.all.size)]

/** The song that follows by itself when this one is over. After the last of the list the music rests. */
internal fun PlayerUi.follower(): Song? = when {
    !autoNext || status != Status.READY || syncing || refining -> null
    song == null || song.id == Songs.all.last().id -> null
    else -> song.neighbour(1)
}

/**
 * The one [PlayerViewModel] of the app. It lasts as long as the music and not as the screens: closed those,
 * the next song still has to be found, and the buttons of the notification have to work.
 */
object PlayerHost {
    private val store = ViewModelStore()

    fun get(app: Application): PlayerViewModel =
        ViewModelProvider.create(store, ViewModelProvider.AndroidViewModelFactory.getInstance(app))[PlayerViewModel::class]

    fun release() = store.clear()
}

/**
 * The player as the notification, the lock screen and the headphones see it: one song at a time, but always with one
 * before and one after. Their audio has to be looked up, so changing song is left to [move].
 */
@OptIn(UnstableApi::class)
internal class SongListPlayer(player: Player, private val move: (Int) -> Unit) : ForwardingSimpleBasePlayer(player) {
    override fun getState(): State {
        val state = super.getState()
        return state.buildUpon().setAvailableCommands(state.availableCommands.buildUpon().addAll(*NEXT, *PREVIOUS).build()).build()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        when (seekCommand) {
            in NEXT -> move(1)
            in PREVIOUS -> if (player.currentPosition > RESTART_AFTER_MS) player.seekTo(0) else move(-1)
            else -> return super.handleSeek(mediaItemIndex, positionMs, seekCommand)
        }
        return Futures.immediateVoidFuture()
    }

    private companion object {
        val NEXT = intArrayOf(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        val PREVIOUS = intArrayOf(Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
    }
}
