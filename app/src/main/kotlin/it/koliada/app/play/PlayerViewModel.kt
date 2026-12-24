package it.koliada.app.play

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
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
import it.koliada.app.net.Candidate
import it.koliada.app.net.YouTube
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

enum class Status { IDLE, LOADING, READY, ERROR }

data class PlayerUi(
    val song: Song? = null,
    val status: Status = Status.IDLE,
    val error: String? = null,
    val candidates: List<Candidate> = emptyList(),
    val index: Int = 0,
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
    val textSize: Int = 1,
    val refining: Boolean = false,
    /** While refining: the word the person has to mark next. */
    val refineWord: Int = 0,
    /** While refining: a line whose word timing could be copied onto its other passes. */
    val copyLine: Int? = null,
    val speed: Float = 1f,
    val titleMode: Mode = Mode.CY,
) {
    val videoId: String? get() = candidates.getOrNull(index)?.videoId
}

/** What the screens can ask of the player; the ViewModel implements it, tests use a fake. */
const val BLOCKED_MESSAGE = "YouTube ha bloccato la richiesta (\"conferma che non sei un bot\"). Di solito passa in pochi minuti: riprova, oppure apri il video su YouTube."

interface PlayerActions {
    fun otherVersion()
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
    fun setTextSize(v: Int)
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
}

class PlayerViewModel(app: Application) : AndroidViewModel(app), PlayerActions {
    val prefs = Prefs(app)
    private val _ui = MutableStateFlow(
        PlayerUi(mode = prefs.mode, showAccents = prefs.showAccents, textSize = prefs.textSize, titleMode = prefs.titleMode),
    )
    val ui: StateFlow<PlayerUi> = _ui.asStateFlow()

    private var controller: MediaController? = null
    private var loadJob: Job? = null

    private var autoRetriedFor: String? = null

    init {
        viewModelScope.launch {
            val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
            controller = MediaController.Builder(app, token).buildAsync().await()
            controller?.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) autoRetriedFor = null
                    _ui.update { it.copy(isPlaying = isPlaying) }
                }
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    val id = _ui.value.song?.id
                    // A stale stream URL or a flaky response (HTTP error) usually works on the second try: do it once, quietly.
                    if (id != null && autoRetriedFor != id && error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
                        autoRetriedFor = id
                        retry()
                        return
                    }
                    _ui.update { it.copy(status = Status.ERROR, error = "Riproduzione non riuscita: ${error.errorCodeName}") }
                }
            })
            while (true) {
                controller?.let { c ->
                    _ui.update { u ->
                        val pos = c.currentPosition
                        u.copy(posMs = pos, durMs = c.duration.coerceAtLeast(0), isPlaying = c.isPlaying, current = followLine(u, pos))
                    }
                }
                delay(200)
            }
        }
    }

    /** With recorded line times the current line follows the audio; otherwise it stays where the person tapped. */
    private fun followLine(u: PlayerUi, pos: Long): Int {
        if (u.syncing || u.refining || u.marks.isEmpty() || u.status != Status.READY) return u.current
        return lineAt(u.marks, pos) ?: 0
    }

    fun open(song: Song) {
        if (_ui.value.song?.id == song.id && _ui.value.status != Status.ERROR) return
        _ui.update { it.copy(song = song, status = Status.LOADING, error = null, current = 0, candidates = emptyList(), index = 0, syncing = false, marks = emptyList(), posMs = 0, durMs = 0) }
        controller?.stop(); controller?.clearMediaItems()
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val found = if (song.videoId != null) runCatching { YouTube.search(song.query) }.getOrDefault(emptyList()) else YouTube.search(song.query)
                val saved = song.videoId ?: prefs.savedVideo(song.id)
                val list = if (saved != null) listOfNotNull(found.firstOrNull { it.videoId == saved } ?: Candidate(saved, "", "", 0)) + found.filter { it.videoId != saved } else found
                if (list.isEmpty()) throw IllegalStateException("Nessun video trovato")
                _ui.update { it.copy(candidates = list) }
                playIndex(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(status = Status.ERROR, error = if (YouTube.isBotCheck(e)) BLOCKED_MESSAGE else e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    private suspend fun playIndex(start: Int) {
        val song = _ui.value.song ?: return
        val list = _ui.value.candidates
        var i = start
        var lastErr: Exception? = null
        // Skip videos that cannot be resolved (region lock, age gate, ...) and try the next one.
        while (i < list.size) {
            _ui.update { it.copy(index = i, status = Status.LOADING, error = null) }
            try {
                val a = YouTube.audio(list[i].videoId)
                val c = controller ?: throw IllegalStateException("Player non pronto")
                ContextCompat.startForegroundService(getApplication(), Intent(getApplication(), PlaybackService::class.java))
                c.setMediaItem(
                    MediaItem.Builder().setUri(Uri.parse(a.url)).setMediaMetadata(
                        MediaMetadata.Builder().setTitle(song.title).setArtist(a.uploader.ifBlank { "Koliada" }).build(),
                    ).build(),
                )
                c.prepare(); c.play()
                val vid = list[i].videoId
                prefs.saveVideo(song.id, vid)
                _ui.update { it.copy(status = Status.READY, videoTitle = a.title, uploader = a.uploader, marks = prefs.marks(song.id, vid, if (vid == song.videoId) song.presetMarks else emptyList())) }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A bot check hits every video the same way: do not hammer YouTube with the rest of the list.
                if (YouTube.isBotCheck(e)) {
                    _ui.update { it.copy(status = Status.ERROR, error = BLOCKED_MESSAGE) }
                    return
                }
                android.util.Log.w("Koliada", "skip ${list[i].videoId}: ${e.javaClass.simpleName}: ${e.message}")
                lastErr = e; i++
            }
        }
        _ui.update { it.copy(status = Status.ERROR, error = lastErr?.message ?: "Nessun flusso audio disponibile") }
    }

    override fun otherVersion() {
        val u = _ui.value
        if (u.candidates.size < 2) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch { playIndex((u.index + 1) % u.candidates.size) }
    }

    override fun retry() { val s = _ui.value.song ?: return; _ui.update { it.copy(song = null) }; open(s) }

    override fun setTitleMode(m: Mode) { prefs.titleMode = m; _ui.update { it.copy(titleMode = m) } }

    override fun playSong(song: Song) {
        val u = _ui.value
        if (u.song?.id == song.id && u.status != Status.ERROR) togglePlay() else open(song)
    }

    override fun close() {
        loadJob?.cancel()
        controller?.let { it.stop(); it.clearMediaItems(); it.setPlaybackSpeed(1f) }
        _ui.update {
            it.copy(song = null, status = Status.IDLE, error = null, candidates = emptyList(), index = 0, isPlaying = false, posMs = 0, durMs = 0,
                current = 0, syncing = false, refining = false, copyLine = null, speed = 1f, marks = emptyList())
        }
    }

    override fun togglePlay() { controller?.let { if (it.isPlaying) it.pause() else it.play() } }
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
        _ui.update { it.copy(marks = factory, refining = false, copyLine = null) }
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
    }

    override fun setMode(m: Mode) { prefs.mode = m; _ui.update { it.copy(mode = m) } }
    override fun setAccents(v: Boolean) { prefs.showAccents = v; _ui.update { it.copy(showAccents = v) } }
    override fun setTextSize(v: Int) { prefs.textSize = v; _ui.update { it.copy(textSize = v) } }

    override fun onCleared() { controller?.release() }
}
