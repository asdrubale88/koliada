package it.koliada.app.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.TimeUnit

data class Candidate(val videoId: String, val title: String, val uploader: String, val seconds: Long)
/** YouTube refused the request ("confirm you're not a bot") and no mirror could help. */
class YouTubeBlocked(cause: Throwable? = null) : Exception("YouTube ha bloccato la richiesta", cause)

/** One way of getting the audio of a video; [format] tells the encodings apart. */
data class Stream(val url: String, val format: String)
/** Best stream first: the others are there for when it fails. */
data class Audio(val streams: List<Stream>, val title: String, val uploader: String)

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
        try {
            val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
            val streams = info.audioStreams
                .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
                .sortedByDescending { it.averageBitrate }
                .map { Stream(it.content, it.itag.toString()) }
                .distinctBy { it.format }
            if (streams.isEmpty()) throw IllegalStateException("Nessun flusso audio disponibile")
            Audio(streams, info.name, info.uploaderName ?: "")
        } catch (e: Exception) {
            if (!isBotCheck(e)) throw e
            android.util.Log.w("Koliada", "YouTube asked for a bot check; trying mirrors for $videoId")
            mirrorAudio(videoId) ?: throw YouTubeBlocked(e)
        }
    }

    /** The user agent a stream address must be fetched with (YouTube answers 403 to the wrong one). */
    fun userAgentFor(url: String): String =
        if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) YoutubeParsingHelper.getVisionOsUserAgent(Localization("it", "IT")) else UA

    /** The same audio through a public mirror, when YouTube's own addresses do not work. */
    suspend fun mirrors(videoId: String): Audio? = withContext(Dispatchers.IO) { mirrorAudio(videoId) }

    fun isBotCheck(e: Throwable): Boolean =
        e is SignInConfirmNotBotException || e is YouTubeBlocked ||
            e.message?.contains("not a bot", ignoreCase = true) == true

    // --- Fallback: public Piped / Invidious mirrors (often dead, so: few, quick, best effort) ---

    private val mirrorClient = client.newBuilder().callTimeout(6, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true }

    private fun get(url: String): String? = runCatching {
        mirrorClient.newCall(okhttp3.Request.Builder().url(url).header("User-Agent", UA).build()).execute().use { r ->
            if (r.isSuccessful) r.body.string() else null
        }
    }.getOrNull()

    private fun pipedInstances(): List<String> = get("https://piped-instances.kavin.rocks/")?.let { body ->
        runCatching {
            json.parseToJsonElement(body).jsonArray
                .mapNotNull { it.jsonObject["api_url"]?.jsonPrimitive?.contentOrNull }
        }.getOrNull()
    }.orEmpty()

    private fun invidiousInstances(): List<String> = get("https://api.invidious.io/instances.json?sort_by=type,users")?.let { body ->
        runCatching {
            json.parseToJsonElement(body).jsonArray.mapNotNull { e ->
                val o = e.jsonArray[1].jsonObject
                val api = o["api"]?.jsonPrimitive?.contentOrNull == "true"
                val uri = o["uri"]?.jsonPrimitive?.contentOrNull
                if (api && o["type"]?.jsonPrimitive?.contentOrNull == "https") uri else null
            }
        }.getOrNull()
    }.orEmpty()

    private fun mirrorAudio(videoId: String): Audio? {
        for (api in pipedInstances().take(4)) {
            val o = get("${api.trimEnd('/')}/streams/$videoId")?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() } ?: continue
            val best = (o["audioStreams"] as? JsonArray)?.map { it.jsonObject }
                ?.maxByOrNull { it["bitrate"]?.jsonPrimitive?.longOrNull ?: 0 }
            val url = best?.get("url")?.jsonPrimitive?.contentOrNull ?: continue
            return mirrored(url, o["title"]?.jsonPrimitive?.contentOrNull ?: "", o["uploader"]?.jsonPrimitive?.contentOrNull ?: "")
        }
        for (base in invidiousInstances().take(4)) {
            val o = get("${base.trimEnd('/')}/api/v1/videos/$videoId?fields=title,author,adaptiveFormats")
                ?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() } ?: continue
            val best = (o["adaptiveFormats"] as? JsonArray)?.map { it.jsonObject }
                ?.filter { it["type"]?.jsonPrimitive?.contentOrNull?.startsWith("audio/") == true }
                ?.maxByOrNull { it["bitrate"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0 }
            val url = best?.get("url")?.jsonPrimitive?.contentOrNull ?: continue
            return mirrored(url, o["title"]?.jsonPrimitive?.contentOrNull ?: "", o["author"]?.jsonPrimitive?.contentOrNull ?: "")
        }
        return null
    }

    private fun mirrored(url: String, title: String, uploader: String) =
        Audio(listOf(Stream(url, "m" + (Regex("[?&]itag=(\\d+)").find(url)?.groupValues?.get(1) ?: ""))), title, uploader)

    private fun videoIdOf(url: String): String =
        Regex("[?&]v=([\\w-]{11})").find(url)?.groupValues?.get(1) ?: url.substringAfterLast('/')
}
