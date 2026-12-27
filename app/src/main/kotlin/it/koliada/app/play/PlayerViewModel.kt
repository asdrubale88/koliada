package it.koliada.app.play

import it.koliada.app.data.TownVolumes
import it.koliada.app.data.Voices
import it.koliada.app.data.Motions
import it.koliada.app.data.CarolStar
import it.koliada.app.data.Lights
import it.koliada.app.data.Opening
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import it.koliada.app.data.Decor
import it.koliada.app.data.Scroll
import it.koliada.app.data.SongDecor
import it.koliada.app.data.SongIcons
import it.koliada.app.data.Mark
import it.koliada.app.data.Mode
import it.koliada.app.data.applyWordMark
import it.koliada.app.data.hasWordMarks
import it.koliada.app.data.nearestPass
import it.koliada.app.data.lineAt
import it.koliada.app.data.lineStarts
import it.koliada.app.data.marksAsKotlin
import it.koliada.app.data.Prefs
import it.koliada.app.data.Song
import it.koliada.app.data.Songs
import it.koliada.app.net.Candidate
import it.koliada.app.net.Audio
import it.koliada.app.net.Stream
import it.koliada.app.net.YouTube
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException

enum class Status { IDLE, LOADING, READY, ERROR }

data class PlayerUi(
    val song: Song? = null,
    val status: Status = Status.IDLE,
    val error: String? = null,
    val candidates: List<Candidate> = emptyList(),
    val index: Int = 0,
    /** The video that should be playing but did not start: the one that is on stands in for it. */
    val missed: String? = null,
    /** Videos with times recorded by the person, and videos kept on the phone. */
    val timed: Set<String> = emptySet(),
    val onPhone: Set<String> = emptySet(),
    val videoTitle: String = "",
    val uploader: String = "",
    val isPlaying: Boolean = false,
    val posMs: Long = 0,
    val durMs: Long = 0,
    val current: Int = 0,
    val mode: Mode = Mode.ALL,
    val syncing: Boolean = false,
    val marks: List<Mark> = emptyList(),
    val showAccents: Boolean = true,
    /** Size of the song text, in percent. */
    val zoom: Int = 100,
    val refining: Boolean = false,
    /** While refining: the word the person has to mark next. */
    val refineWord: Int = 0,
    /** While refining: a line whose word timing could be copied onto its other passes. */
    val copyLine: Int? = null,
    val speed: Float = 1f,
    val titleMode: Mode = Mode.CY,
    val snow: Boolean = true,
    val decor: Decor = Decor.NOTTE,
    val scroll: Scroll = Scroll.CONTINUOUS,
    val songDecor: SongDecor = SongDecor.RICH,
    val songIcons: SongIcons = SongIcons.SCENE,
    val lights: Lights = Lights.WORDS,
    val star: CarolStar = CarolStar.ZVIZDA,
    val opening: Opening = Opening.GROW,
    val motions: Motions = Motions.LIVELY,
    /** Whether a song that is over leaves its place to the next one. */
    val autoNext: Boolean = true,
    val voices: Voices = Voices.AUTO,
    val townVolumes: TownVolumes = TownVolumes(),
    /** The song is over: seconds left before the next one starts. */
    val nextIn: Int? = null,
    /** Space taken by the songs kept on the phone. */
    val cacheBytes: Long = 0,
) {
    /** Buttons and pages move at all, or also with the livelier extras. */
    val calm: Boolean get() = motions != Motions.NONE
    val lively: Boolean get() = motions == Motions.LIVELY
    val videoId: String? get() = candidates.getOrNull(index)?.videoId
}

/** What the screens can ask of the player; the ViewModel implements it, tests use a fake. */
const val NO_AUDIO_MESSAGE = "Non riesco a scaricare l'audio. Controlla la connessione e riprova."
const val BLOCKED_MESSAGE = "YouTube ha bloccato la richiesta (\"conferma che non sei un bot\"). Di solito passa in pochi minuti: riprova, oppure apri il video su YouTube."

const val OFFLINE_MESSAGE = "Sembra che manchi la connessione. Senza rete partono solo le canzoni già salvate sul telefono."

/** What to tell the person about a failure: never the technical, English text of the libraries. */
fun errorMessage(e: Throwable): String {
    val causes = generateSequence(e) { it.cause }.take(10).toList()
    return when {
        YouTube.isBotCheck(e) -> BLOCKED_MESSAGE
        causes.any { it is UnknownHostException || it is ConnectException || it is NoRouteToHostException } -> OFFLINE_MESSAGE
        else -> NO_AUDIO_MESSAGE
    }
}

interface PlayerActions {
    /** The person chose this version from the list: from now on the song opens with it. */
    fun pickVersion(videoId: String)
    /** Tries again the version that did not start. */
    fun retryMissed()
    fun dismissMissed()
    fun retry()
    fun togglePlay()
    fun seekTo(ms: Long)
    fun skip(deltaMs: Long)
    fun tapLine(i: Int)
    fun toggleSync()
    fun clearMarks()
    fun undoMark()
    fun setMode(m: Mode)
    fun setAccents(v: Boolean)
    fun setZoom(v: Int)
    fun toggleRefine()
    fun tapWord()
    fun skipPass()
    fun selectWord(i: Int)
    fun restoreMarks()
    fun copyToRepeats()
    fun setSpeed(v: Float)
    fun exportMarks(): String
    fun setTitleMode(m: Mode)
    /** The play button in the library: start this song, or pause and resume it if it is already on. */
    fun playSong(song: Song)
    fun close()
    fun clearCache()
    fun setSnow(v: Boolean)
    fun setDecor(v: Decor)
    fun setScroll(v: Scroll)
    fun setSongDecor(v: SongDecor)
    fun setSongIcons(v: SongIcons)
    fun setLights(v: Lights)
    fun setStar(v: CarolStar)
    fun setOpening(v: Opening)
    fun setMotions(v: Motions)
    fun setAutoNext(v: Boolean)
    fun setVoices(v: Voices)
    fun setTownVolumes(v: TownVolumes)
    /** To the song [by] places further down the list, now. */
    fun move(by: Int)
    /** Stops the countdown: the person wants to choose. */
    fun cancelNext()
}

class PlayerViewModel(app: Application) : AndroidViewModel(app), PlayerActions {
    val prefs = Prefs(app)
    private val _ui = MutableStateFlow(
        PlayerUi(mode = prefs.mode, showAccents = prefs.showAccents, zoom = prefs.zoom, titleMode = prefs.titleMode,
            snow = prefs.snow, decor = prefs.decor, scroll = prefs.scroll, songDecor = prefs.songDecor, songIcons = prefs.songIcons,
            lights = prefs.lights, star = prefs.star, opening = prefs.opening, motions = prefs.motions, autoNext = prefs.autoNext, voices = prefs.voices, townVolumes = prefs.townVolumes),
    )
    val ui: StateFlow<PlayerUi> = _ui.asStateFlow()

    private var controller: Player? = null
    private var loadJob: Job? = null
    private var nextJob: Job? = null
    private val awake = app.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "koliada:next").apply { setReferenceCounted(false) }

    // The fallback ladder of the video being played: other formats, a fresh address, mirrors, then another video.
    private val queue = ArrayDeque<Stream>()
    private var audio: Audio? = null
    private var playingKey: String? = null
    private var playingUrl = ""
    private var fromCache = false
    private var ladder = Ladder()
    private val tried = mutableSetOf<String>()
    /** The version this song should play; null once the person knows that it is another one. */
    private var wanted: String? = null
    private val downloading = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
            val c = MediaController.Builder(app, token).buildAsync().await()
            controller = c
            if (resume(c)) loadJob = launch { findOthers() }
            c.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) keepForOffline()
                    _ui.update { it.copy(isPlaying = isPlaying) }
                }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) songOver(c.playWhenReady) else cancelNext()
                }
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    if (!isOn(c)) return // the song before, while this one is being looked up
                    android.util.Log.w("Koliada", "playback: ${error.errorCodeName} ${error.cause?.message} (format $playingKey)")
                    val at = controller?.currentPosition ?: 0
                    loadJob?.cancel()
                    val refused = error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
                    loadJob = viewModelScope.launch { recover(at, refused) }
                }
            })
            refreshCacheSize()
            while (true) {
                controller?.let { c ->
                    _ui.update { u ->
                        val on = isOn(c)
                        val pos = if (on) c.currentPosition else 0
                        u.copy(posMs = pos, durMs = if (on) c.duration.coerceAtLeast(0) else 0, isPlaying = c.isPlaying, current = followLine(u, pos))
                    }
                }
                delay(200)
            }
        }
    }

    /**
     * The audio outlives the screens: leaving the app with Back throws this object away while the song goes on.
     * Picks up the song that [c] is on, unless the person has already chosen another. True if there was one.
     */
    internal fun resume(c: Player): Boolean {
        if (_ui.value.song != null) return false
        val on = NowPlaying.of(c.currentMediaItem ?: return false) ?: return false
        val song = Songs.byId(on.songId) ?: return false
        audio = Audio(emptyList(), on.title, on.uploader)
        playingKey = on.key; playingUrl = on.url; fromCache = on.fromCache
        val failed = c.playerError != null
        wanted = prefs.savedVideo(song.id) ?: song.videoId
        val versions = versionsOf(song, on.videoId, emptyList(), listOf(Candidate(on.videoId, on.title, on.uploader, 0)))
        _ui.update {
            it.copy(
                song = song, status = if (failed) Status.ERROR else Status.READY, error = if (failed) NO_AUDIO_MESSAGE else null,
                candidates = versions, index = 0, missed = wanted?.takeIf { w -> w != on.videoId }, timed = timedOf(song, versions), videoTitle = on.title, uploader = on.uploader,
                marks = marksOf(song, on.videoId), isPlaying = c.isPlaying, posMs = c.currentPosition, durMs = c.duration.coerceAtLeast(0),
                speed = c.playbackParameters.speed,
            )
        }
        if (c.isPlaying) keepForOffline()
        return true
    }

    private fun marksOf(song: Song, videoId: String) = prefs.marks(song.id, videoId, if (videoId == song.videoId) song.presetMarks else emptyList())

    private fun PlayerUi.withVersions(list: List<Candidate>) =
        copy(candidates = list, index = list.indexOfFirst { it.videoId == videoId }.coerceAtLeast(0), timed = timedOf(song, list))

    /** The versions the person has timed. */
    private fun timedOf(song: Song?, list: List<Candidate>) =
        if (song == null) emptySet() else list.map { it.videoId }.filterTo(mutableSetOf()) { prefs.marks(song.id, it).isNotEmpty() }

    /** The other versions of a song that is already on, looked up without hurry. */
    private suspend fun findOthers() {
        val song = _ui.value.song ?: return
        val found = runCatching { YouTube.search(song.query) }.getOrDefault(emptyList())
        currentCoroutineContext().ensureActive()
        _ui.update { u -> u.withVersions(versionsOf(song, u.videoId, found, u.candidates)) }
    }

    /** With recorded line times the current line follows the audio; otherwise it stays where the person tapped. */
    private fun followLine(u: PlayerUi, pos: Long): Int {
        if (u.syncing || u.refining || u.marks.isEmpty() || u.status != Status.READY) return u.current
        return lineAt(u.marks, pos) ?: 0
    }

    /** While a song is being looked up, the player still holds the one before. */
    private fun isOn(c: Player) = c.currentMediaItem?.mediaId == _ui.value.song?.id

    /** The song came to its end by itself ([playing]) or was moved there while paused. */
    internal fun songOver(playing: Boolean) {
        val next = _ui.value.follower() ?: return
        if (!playing || nextJob?.isActive == true) return
        stayAwake()
        nextJob = viewModelScope.launch {
            for (s in NEXT_AFTER_S downTo 1) {
                _ui.update { it.copy(nextIn = s) }
                delay(1000)
            }
            nextJob = null // from here on it is no longer a countdown to stop
            open(next)
        }
    }

    override fun cancelNext() {
        nextJob?.cancel(); nextJob = null
        _ui.update { it.copy(nextIn = null) }
    }

    override fun move(by: Int) {
        val song = _ui.value.song ?: return
        stayAwake()
        open(song.neighbour(by))
    }

    /** With the screen off nothing else keeps the phone awake between two songs. Lets go by itself. */
    private fun stayAwake() = awake.acquire(60_000)

    fun open(song: Song) {
        if (_ui.value.song?.id == song.id && _ui.value.status != Status.ERROR) return
        _ui.update { it.copy(song = song, status = Status.LOADING, error = null, current = 0, candidates = emptyList(), index = 0, missed = null, syncing = false, refining = false, copyLine = null, speed = 1f, marks = emptyList(), posMs = 0, durMs = 0) }
        cancelNext()
        // The song before stays in the player until this one is ready: an empty player loses the notification, and
        // Android does not let an app without one start the music again from the background.
        controller?.let { if (it.playbackState != Player.STATE_ENDED) it.pause(); it.setPlaybackSpeed(1f) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                // A song already on the phone starts at once, even offline; the other versions are looked up afterwards.
                val preferred = prefs.savedVideo(song.id) ?: song.videoId
                wanted = preferred
                tried.clear()
                val local = preferred?.let { withContext(Dispatchers.IO) { AudioCache.saved(getApplication(), it) } }
                if (preferred != null && local != null) {
                    val first = Candidate(preferred, local.title, local.uploader, 0)
                    _ui.update { it.withVersions(versionsOf(song, preferred, emptyList(), listOf(first))) }
                    playIndex(0)
                    findOthers()
                    return@launch
                }
                val found = if (preferred != null) runCatching { YouTube.search(song.query) }.getOrDefault(emptyList()) else YouTube.search(song.query)
                val list = versionsOf(song, preferred, found)
                if (list.isEmpty()) {
                    fail("Nessun video trovato")
                    return@launch
                }
                _ui.update { it.withVersions(list) }
                playIndex(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Koliada", "open: ${e.javaClass.simpleName}: ${e.message}")
                fail(errorMessage(e))
            }
        }
    }

    private fun fail(message: String) {
        controller?.let { if (!isOn(it)) { it.stop(); it.clearMediaItems() } }
        _ui.update { it.copy(status = Status.ERROR, error = message) }
    }

    private suspend fun playIndex(start: Int) {
        val song = _ui.value.song ?: return
        val list = _ui.value.candidates
        var next: Int? = start
        var lastErr: Exception? = null
        // Skip videos that cannot be resolved (region lock, age gate, ...) and try the next one.
        while (next != null) {
            val i = next
            _ui.update { it.copy(index = i, status = Status.LOADING, error = null) }
            queue.clear(); ladder = Ladder(); fromCache = false; playingKey = null
            val vid = list[i].videoId
            tried += vid
            try {
                val local = withContext(Dispatchers.IO) { AudioCache.saved(getApplication(), vid) }
                if (local != null) {
                    fromCache = true
                    audio = Audio(emptyList(), local.title, local.uploader)
                    start("https://cache.invalid/$vid", local.key, 0)
                } else {
                    val a = YouTube.audio(vid)
                    audio = a
                    queue.addAll(a.streams)
                    next(vid, 0)
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A bot check hits every video the same way: do not hammer YouTube with the rest of the list.
                if (YouTube.isBotCheck(e)) {
                    fail(BLOCKED_MESSAGE)
                    return
                }
                android.util.Log.w("Koliada", "skip $vid: ${e.javaClass.simpleName}: ${e.message}")
                lastErr = e; next = nextToTry(song, list, tried)
            }
        }
        fail(lastErr?.let(::errorMessage) ?: NO_AUDIO_MESSAGE)
    }

    private fun next(videoId: String, at: Long) {
        val s = queue.removeFirst()
        start(s.url, "$videoId.${s.format}", at)
    }

    private fun start(url: String, key: String, at: Long) {
        val song = _ui.value.song ?: return
        val vid = _ui.value.videoId ?: return
        val a = audio ?: return
        val c = controller ?: throw IllegalStateException("Player non pronto")
        playingKey = key; playingUrl = url
        // Refused in the background, where the service is already running and looks after itself.
        runCatching { ContextCompat.startForegroundService(getApplication(), Intent(getApplication(), PlaybackService::class.java)) }
        c.setMediaItem(NowPlaying(song.id, vid, key, url, fromCache, a.title, a.uploader).toMediaItem(song.title), at)
        c.prepare(); c.play()
        _ui.update {
            // Times being recorded right now must survive a change of address.
            val marks = if (at > 0) it.marks else marksOf(song, vid)
            it.copy(status = Status.READY, videoTitle = a.title, uploader = a.uploader, marks = marks, missed = wanted?.takeIf { w -> w != vid })
        }
    }

    /** The player gave up on an address: move down the ladder without bothering the person. */
    private suspend fun recover(at: Long, refused: Boolean) {
        val u = _ui.value
        val vid = u.videoId ?: return
        _ui.update { it.copy(status = Status.LOADING, error = null) }
        try {
            if (fromCache) {
                // A damaged copy: throw it away and fetch the song again.
                playingKey?.let { withContext(Dispatchers.IO) { AudioCache.forget(getApplication(), vid, it) } }
                playIndex(u.index)
                return
            }
            tried += vid
            var step = ladder.next(refused, queue.isNotEmpty())
            while (step == Ladder.Step.NEW_ADDRESS || step == Ladder.Step.MIRROR) {
                android.util.Log.i("Koliada", "recover: $step")
                val found = if (step == Ladder.Step.MIRROR) YouTube.mirrors(vid) else runCatching { YouTube.audio(vid) }.getOrNull()
                currentCoroutineContext().ensureActive()
                if (found != null) { audio = found; queue.clear(); queue.addAll(found.streams) }
                step = ladder.next(refused = false, formatsLeft = queue.isNotEmpty())
            }
            val other = u.song?.let { nextToTry(it, _ui.value.candidates, tried) }
            if (step == Ladder.Step.NEXT_FORMAT) next(vid, at)
            else if (other != null) playIndex(other)
            else _ui.update { it.copy(status = Status.ERROR, error = NO_AUDIO_MESSAGE) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _ui.update { it.copy(status = Status.ERROR, error = NO_AUDIO_MESSAGE) }
        }
    }

    /** Once a song plays, fetch the whole of it, so that next time it needs no network. */
    private fun keepForOffline() {
        val vid = _ui.value.videoId ?: return
        val key = playingKey ?: return
        val a = audio ?: return
        if (fromCache || !downloading.add(key)) return
        val url = playingUrl
        android.util.Log.i("Koliada", "saving $key")
        viewModelScope.launch {
            // A short network drop should not cost the copy: what was already fetched is kept between attempts.
            for (wait in listOf(0L, 5_000L, 20_000L)) {
                delay(wait)
                val done = withContext(Dispatchers.IO) {
                    runCatching { AudioCache.download(getApplication(), vid, url, AudioCache.Saved(key, a.title, a.uploader)) }
                        .onSuccess { android.util.Log.i("Koliada", "saved $key") }
                        .onFailure { android.util.Log.w("Koliada", "not saved $key: ${it.message}") }
                        .isSuccess
                }
                if (done) break
            }
            downloading.remove(key)
            refreshCacheSize()
        }
    }

    private suspend fun refreshCacheSize() {
        val (bytes, ids) = withContext(Dispatchers.IO) { AudioCache.size(getApplication()) to AudioCache.savedIds(getApplication()) }
        _ui.update { it.copy(cacheBytes = bytes, onPhone = ids) }
    }

    override fun clearCache() {
        close()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { AudioCache.clear(getApplication()) }
            refreshCacheSize()
        }
    }

    override fun pickVersion(videoId: String) {
        val u = _ui.value
        val song = u.song ?: return
        // The synced one needs no memory: it is what the song opens with anyway.
        prefs.saveVideo(song.id, videoId.takeIf { it != song.videoId })
        // Already on, standing in for another: now it is the right one.
        if (videoId == u.videoId && u.status == Status.READY) dismissMissed() else play(videoId)
    }

    override fun retryMissed() { _ui.value.missed?.let(::play) }

    override fun dismissMissed() { wanted = null; _ui.update { it.copy(missed = null) } }

    private fun play(videoId: String) {
        val i = _ui.value.candidates.indexOfFirst { it.videoId == videoId }
        if (i < 0) return
        cancelNext()
        loadJob?.cancel()
        wanted = videoId
        tried.clear()
        _ui.update { it.copy(syncing = false, refining = false, copyLine = null, current = 0) }
        loadJob = viewModelScope.launch {
            playIndex(i)
            // The choice may have come before the search was over.
            if (_ui.value.candidates.size <= 2) findOthers()
        }
    }

    override fun retry() { val s = _ui.value.song ?: return; _ui.update { it.copy(song = null) }; open(s) }

    override fun setTitleMode(m: Mode) { prefs.titleMode = m; _ui.update { it.copy(titleMode = m) } }

    override fun playSong(song: Song) {
        val u = _ui.value
        if (u.song?.id == song.id && u.status != Status.ERROR) togglePlay() else open(song)
    }

    override fun close() {
        cancelNext()
        loadJob?.cancel()
        controller?.let { it.stop(); it.clearMediaItems(); it.setPlaybackSpeed(1f) }
        _ui.update {
            it.copy(song = null, status = Status.IDLE, error = null, candidates = emptyList(), index = 0, missed = null, isPlaying = false, posMs = 0, durMs = 0,
                current = 0, syncing = false, refining = false, copyLine = null, speed = 1f, marks = emptyList())
        }
    }

    override fun togglePlay() {
        val c = controller ?: return
        when {
            !isOn(c) -> return // still being looked up: it will start by itself
            c.isPlaying -> c.pause()
            else -> { if (c.playbackState == Player.STATE_ENDED) c.seekTo(0); c.play() }
        }
    }
    override fun seekTo(ms: Long) { controller?.seekTo(ms) }
    override fun skip(deltaMs: Long) { controller?.let { it.seekTo((it.currentPosition + deltaMs).coerceAtLeast(0)) } }

    override fun tapLine(i: Int) {
        val u = _ui.value
        val song = u.song ?: return
        if (u.syncing) {
            // A mark is "from now on, this line is sung". Lines may repeat and come in any order.
            val marks = (u.marks + Mark(u.posMs, i)).sortedBy { it.t }
            persist(marks)
            _ui.update { it.copy(marks = marks, current = (i + 1) % song.lines.size) }
        } else if (u.refining) {
            val k = nearestPass(refineSeq, i, u.posMs)
            if (k >= 0) startPass(k)
        } else {
            _ui.update { it.copy(current = i) }
            u.marks.firstOrNull { it.line == i }?.let { controller?.seekTo(it.t) }
        }
    }

    override fun toggleSync() {
        val starting = !_ui.value.syncing
        if (starting) {
            // New pass: forget the old times, restart from the beginning and play.
            val song = _ui.value.song ?: return
            val empty = emptyList<Mark>()
            persist(empty)
            controller?.let { it.seekTo(0); it.play() }
            _ui.update { it.copy(syncing = true, current = 0, marks = empty, posMs = 0) }
        } else {
            _ui.update { it.copy(syncing = false) }
        }
    }

    override fun undoMark() {
        val u = _ui.value
        if (u.refining) {
            val step = refineLog.removeLastOrNull() ?: return
            val marks = (u.marks - step.added + step.removed).sortedBy { it.t }
            persist(marks)
            refinePass = step.pass
            _ui.update { it.copy(marks = marks, refineWord = step.word, current = refineSeq[step.pass].line, copyLine = null) }
            controller?.seekTo((step.added.t - 1500).coerceAtLeast(0))
            return
        }
        val last = u.marks.lastOrNull() ?: return
        val marks = u.marks.dropLast(1)
        persist(marks)
        _ui.update { it.copy(marks = marks, current = last.line) }
        controller?.seekTo((last.t - 1500).coerceAtLeast(0))
    }

    // --- Refine: mark the start of each word, one pass of a line after the other ---

    private data class Step(val removed: List<Mark>, val added: Mark, val pass: Int, val word: Int)
    private var refineSeq: List<Mark> = emptyList()
    private var refinePass = 0
    private val refineLog = ArrayDeque<Step>()

    private fun startPass(k: Int) {
        refinePass = k
        _ui.update { it.copy(refining = true, refineWord = 0, current = refineSeq[k].line) }
        controller?.let { it.seekTo((refineSeq[k].t - 1500).coerceAtLeast(0)); it.play() }
    }

    override fun toggleRefine() {
        val u = _ui.value
        if (u.refining) {
            controller?.setPlaybackSpeed(1f)
            _ui.update { it.copy(refining = false, copyLine = null, speed = 1f) }
            return
        }
        if (u.marks.isEmpty() || u.syncing) return
        refineSeq = lineStarts(u.marks)
        refineLog.clear()
        controller?.setPlaybackSpeed(0.75f)
        _ui.update { it.copy(speed = 0.75f, copyLine = null) }
        startPass(refineSeq.indexOfLast { it.t <= u.posMs }.coerceAtLeast(0))
    }

    override fun tapWord() {
        val u = _ui.value
        val song = u.song ?: return
        if (!u.refining || refinePass !in refineSeq.indices) return
        val line = refineSeq[refinePass].line
        val mark = Mark(u.posMs, line, u.refineWord)
        val corrected = hasWordMarks(u.marks, refineSeq, refinePass)
        val (marks, removed) = applyWordMark(u.marks, refineSeq, refinePass, mark)
        refineLog.addLast(Step(removed, mark, refinePass, u.refineWord))
        persist(marks)
        val pass = refinePass
        refineSeq = lineStarts(marks) // the pass may have moved a little
        val last = song.lines[line].words.size - 1
        when {
            u.refineWord < last -> _ui.update { it.copy(marks = marks, refineWord = it.refineWord + 1) }
            corrected -> _ui.update { it.copy(marks = marks, refineWord = 0) } // a correction: stay on this pass
            else -> {
                val hasRepeats = refineSeq.withIndex().any { (j, st) -> j != pass && st.line == line }
                _ui.update { it.copy(marks = marks, copyLine = line.takeIf { hasRepeats }) }
                lastDonePass = pass
                if (pass + 1 < refineSeq.size) {
                    refinePass = pass + 1
                    _ui.update { it.copy(refineWord = 0, current = refineSeq[refinePass].line) }
                } else toggleRefine()
            }
        }
    }
    private var lastDonePass = 0

    override fun selectWord(i: Int) {
        val u = _ui.value
        val n = u.song?.lines?.getOrNull(u.current)?.words?.size ?: return
        if (u.refining && i in 0 until n) _ui.update { it.copy(refineWord = i) }
    }

    override fun restoreMarks() {
        val u = _ui.value
        val song = u.song ?: return
        val vid = u.videoId ?: return
        prefs.resetMarks(song.id, vid)
        val factory = if (vid == song.videoId) song.presetMarks else emptyList()
        _ui.update { it.copy(marks = factory, refining = false, copyLine = null, timed = it.timed - vid) }
    }

    override fun skipPass() {
        if (!_ui.value.refining || refinePass + 1 >= refineSeq.size) return
        startPass(refinePass + 1)
    }

    override fun copyToRepeats() {
        val u = _ui.value
        val song = u.song ?: return
        val line = u.copyLine ?: return
        val marks = it.koliada.app.data.copyToRepeats(u.marks, refineSeq, lastDonePass, song.lines[line].words.size)
        persist(marks)
        _ui.update { it.copy(marks = marks, copyLine = null) }
    }

    override fun setSpeed(v: Float) { controller?.setPlaybackSpeed(v); _ui.update { it.copy(speed = v) } }

    override fun exportMarks(): String {
        val u = _ui.value
        return "// ${u.song?.id} ${u.videoId}\n" + marksAsKotlin(u.marks)
    }

    override fun clearMarks() {
        val u = _ui.value; val song = u.song ?: return
        persist(emptyList()); _ui.update { it.copy(marks = emptyList()) }
    }

    private fun persist(marks: List<Mark>) {
        val u = _ui.value
        val song = u.song ?: return
        val vid = u.videoId ?: return
        prefs.saveMarks(song.id, vid, marks)
        _ui.update { it.copy(timed = if (marks.isEmpty()) it.timed - vid else it.timed + vid) }
    }

    override fun setMode(m: Mode) { prefs.mode = m; _ui.update { it.copy(mode = m) } }
    override fun setAccents(v: Boolean) { prefs.showAccents = v; _ui.update { it.copy(showAccents = v) } }
    override fun setZoom(v: Int) { prefs.zoom = v; _ui.update { it.copy(zoom = v) } }

    override fun setSnow(v: Boolean) { prefs.snow = v; _ui.update { it.copy(snow = v) } }
    override fun setDecor(v: Decor) { prefs.decor = v; _ui.update { it.copy(decor = v) } }
    override fun setScroll(v: Scroll) { prefs.scroll = v; _ui.update { it.copy(scroll = v) } }
    override fun setSongDecor(v: SongDecor) { prefs.songDecor = v; _ui.update { it.copy(songDecor = v) } }
    override fun setSongIcons(v: SongIcons) { prefs.songIcons = v; _ui.update { it.copy(songIcons = v) } }
    override fun setLights(v: Lights) { prefs.lights = v; _ui.update { it.copy(lights = v) } }
    override fun setStar(v: CarolStar) { prefs.star = v; _ui.update { it.copy(star = v) } }
    override fun setOpening(v: Opening) { prefs.opening = v; _ui.update { it.copy(opening = v) } }
    override fun setMotions(v: Motions) { prefs.motions = v; _ui.update { it.copy(motions = v) } }

    override fun setVoices(v: Voices) { prefs.voices = v; _ui.update { it.copy(voices = v) } }

    override fun setTownVolumes(v: TownVolumes) { prefs.townVolumes = v; _ui.update { it.copy(townVolumes = v) } }

    override fun setAutoNext(v: Boolean) { prefs.autoNext = v; if (!v) cancelNext(); _ui.update { it.copy(autoNext = v) } }

    override fun onCleared() { controller?.release() }
}
