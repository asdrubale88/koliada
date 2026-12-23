package it.koliada.app.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.TimeUnit

data class Candidate(val videoId: String, val title: String, val uploader: String, val seconds: Long)
data class Audio(val url: String, val title: String, val uploader: String)

/** Finds and resolves YouTube audio on the device itself with NewPipeExtractor (no Piped/Invidious server). */
object YouTube {
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0"
    private val client = OkHttpClient.Builder()
        .readTimeout(30, TimeUnit.SECONDS)
        .connectTimeout(20, TimeUnit.SECONDS)
        .build()

    private val downloader = object : Downloader() {
        override fun execute(request: Request): Response {
            val body = request.dataToSend()?.toRequestBody()
            val builder = okhttp3.Request.Builder()
                .method(request.httpMethod(), body ?: if (request.httpMethod() == "POST") ByteArray(0).toRequestBody() else null)
                .url(request.url())
                .addHeader("User-Agent", UA)
            request.headers().forEach { (name, values) ->
                builder.removeHeader(name)
                values.forEach { builder.addHeader(name, it) }
            }
            client.newCall(builder.build()).execute().use { r ->
                val headers = r.headers.toMultimap()
                return Response(r.code, r.message, headers, r.body.string(), r.request.url.toString())
            }
        }
    }

    @Volatile private var ready = false
    private fun init() {
        if (!ready) synchronized(this) {
            if (!ready) { NewPipe.init(downloader, Localization("it", "IT")); ready = true }
        }
    }

    suspend fun search(query: String): List<Candidate> = withContext(Dispatchers.IO) {
        init()
        val yt = ServiceList.YouTube
        val handler = yt.searchQHFactory.fromQuery(query, listOf(YoutubeSearchQueryHandlerFactory.VIDEOS), "")
        val extractor = yt.getSearchExtractor(handler)
        extractor.fetchPage()
        extractor.initialPage.items.filterIsInstance<StreamInfoItem>()
            .filter { it.duration in 60..900 }
            .map { Candidate(videoIdOf(it.url), it.name, it.uploaderName ?: "", it.duration) }
    }

    suspend fun audio(videoId: String): Audio = withContext(Dispatchers.IO) {
        init()
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
        val best = info.audioStreams
            .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            .maxByOrNull { it.averageBitrate }
            ?: throw IllegalStateException("Nessun flusso audio disponibile")
        Audio(best.content, info.name, info.uploaderName ?: "")
    }

    private fun videoIdOf(url: String): String =
        Regex("[?&]v=([\\w-]{11})").find(url)?.groupValues?.get(1) ?: url.substringAfterLast('/')
}
