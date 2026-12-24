package it.koliada.app.play

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

/**
 * What the app has to know about the audio that is on. It travels with the audio itself, in the playback service,
 * so that the app can find the song again after its screens were closed. (The address of a [MediaItem] does not come back.)
 */
internal data class NowPlaying(
    val songId: String, val videoId: String, val key: String, val url: String, val fromCache: Boolean, val title: String, val uploader: String,
) {
    fun toMediaItem(songTitle: String): MediaItem = MediaItem.Builder().setMediaId(songId).setUri(Uri.parse(url)).setCustomCacheKey(key).setMediaMetadata(
        MediaMetadata.Builder().setTitle(songTitle).setArtist(uploader.ifBlank { "Koliada" }).setExtras(
            Bundle().apply {
                putString("video", videoId); putString("key", key); putString("url", url); putBoolean("cached", fromCache)
                putString("title", title); putString("uploader", uploader)
            },
        ).build(),
    ).build()

    companion object {
        fun of(item: MediaItem): NowPlaying? {
            val e = item.mediaMetadata.extras ?: return null
            return NowPlaying(
                item.mediaId, e.getString("video") ?: return null, e.getString("key") ?: return null, e.getString("url") ?: return null,
                e.getBoolean("cached"), e.getString("title").orEmpty(), e.getString("uploader").orEmpty(),
            )
        }
    }
}
