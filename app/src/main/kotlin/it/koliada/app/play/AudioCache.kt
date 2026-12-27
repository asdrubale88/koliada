package it.koliada.app.play

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import it.koliada.app.net.YouTube
import java.io.File

/**
 * Songs already listened to are kept on the phone, like SimpMusic does: they start at once and work offline.
 * The stream address changes every time, so entries are keyed by video and audio format instead.
 */
@OptIn(UnstableApi::class)
object AudioCache {
    /** A video that is completely on the phone. */
    data class Saved(val key: String, val title: String, val uploader: String)

    private const val MAX_BYTES = 500L * 1024 * 1024
    private const val PART_BYTES = 8L * 1024 * 1024
    private var cache: SimpleCache? = null

    private fun cache(ctx: Context): SimpleCache = synchronized(this) {
        cache ?: SimpleCache(
            File(ctx.applicationContext.filesDir, "audio"),
            LeastRecentlyUsedCacheEvictor(MAX_BYTES),
            StandaloneDatabaseProvider(ctx.applicationContext),
        ).also { cache = it }
    }

    private fun records(ctx: Context) = ctx.getSharedPreferences("audio_cache", Context.MODE_PRIVATE)

    /**
     * What the player reads from: the phone first, then the network, without writing.
     * Only [download] writes: a player that writes keeps the song locked while it plays, and the download would
     * have to wait almost until the end of the song.
     */
    fun playerSource(ctx: Context): CacheDataSource.Factory = dataSource(ctx).setCacheWriteDataSinkFactory(null)

    private fun dataSource(ctx: Context): CacheDataSource.Factory {
        // YouTube refuses a stream that is not fetched with the user agent it was issued for.
        val http = ResolvingDataSource.Factory(DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)) { spec ->
            spec.withAdditionalHeaders(mapOf("User-Agent" to YouTube.userAgentFor(spec.uri.toString())))
        }
        return CacheDataSource.Factory()
            .setCache(cache(ctx))
            .setUpstreamDataSourceFactory(http)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private fun complete(ctx: Context, key: String): Boolean {
        val c = cache(ctx)
        val length = ContentMetadata.getContentLength(c.getContentMetadata(key))
        return length > 0 && c.isCached(key, 0, length)
    }

    fun saved(ctx: Context, videoId: String): Saved? {
        val p = records(ctx).getString(videoId, null)?.split('\n') ?: return null
        return if (p.size == 3 && complete(ctx, p[0])) Saved(p[0], p[1], p[2]) else null
    }

    /** The videos that are completely on the phone. */
    fun savedIds(ctx: Context): Set<String> = records(ctx).all.keys.filterTo(mutableSetOf()) { saved(ctx, it) != null }

    /** Fetches whatever is missing of a song, at full speed (blocking: call it off the main thread). */
    fun download(ctx: Context, videoId: String, url: String, saved: Saved) {
        if (!complete(ctx, saved.key)) {
            val source = dataSource(ctx).createDataSourceForDownloading()
            val spec = DataSpec.Builder().setUri(url).setKey(saved.key)
            val total = lengthIn(url)
            if (total == null) {
                CacheWriter(source, spec.build(), null, null).cache()
            } else {
                // YouTube slows down requests for a whole file, not those for a limited part of it.
                for (at in 0 until total step PART_BYTES) {
                    CacheWriter(source, spec.setPosition(at).setLength(minOf(PART_BYTES, total - at)).build(), null, null).cache()
                }
                // The length is only recorded by itself when the whole file is asked for at once.
                cache(ctx).applyContentMetadataMutations(
                    saved.key, ContentMetadataMutations().also { ContentMetadataMutations.setContentLength(it, total) },
                )
            }
        }
        fun clean(s: String) = s.replace('\n', ' ')
        records(ctx).edit().putString(videoId, "${saved.key}\n${clean(saved.title)}\n${clean(saved.uploader)}").apply()
    }

    /** The size of the file, which YouTube writes in the address itself. */
    private fun lengthIn(url: String): Long? =
        Regex("[?&]clen=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()?.takeIf { it > 0 }

    fun forget(ctx: Context, videoId: String, key: String) {
        records(ctx).edit().remove(videoId).apply()
        cache(ctx).removeResource(key)
    }

    fun size(ctx: Context): Long = cache(ctx).cacheSpace

    fun clear(ctx: Context) {
        val c = cache(ctx)
        c.keys.toList().forEach(c::removeResource)
        records(ctx).edit().clear().apply()
    }
}
