package it.koliada.app.update

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import it.koliada.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

enum class Step { NONE, CHECKING, CURRENT, AVAILABLE, DOWNLOADING, READY, INSTALLING }

data class UpdateUi(
    val step: Step = Step.NONE,
    /** The newer version, from [Step.AVAILABLE] on. */
    val release: Release? = null,
    val percent: Int = 0,
    /** What went wrong, for the person. */
    val error: String? = null,
    /** Whether the app looks for new versions by itself. */
    val auto: Boolean = true,
    /** The person put this version off: the library no longer proposes it, the options still do. */
    val hidden: Boolean = false,
)

/** What the screens can ask of the updates. */
interface UpdateActions {
    fun check() {}
    /** Downloads the new version and installs it. */
    fun update() {}
    /** Stops the download, or puts this version off. */
    fun dismiss() {}
    fun setAuto(v: Boolean) {}
    /** Whether the new version should show itself now, without being asked. True only once. */
    fun offer(): Boolean = false
}

object NoUpdates : UpdateActions

private const val OFFLINE = "Non riesco a controllare. Verifica la rete e riprova."
private const val NOT_DOWNLOADED = "Download non riuscito. Controlla la rete e riprova."
private const val NOT_INSTALLED = "Android non ha installato l'aggiornamento. Riprova."
private const val NO_SPACE = "Non c'è abbastanza spazio sul telefono per l'aggiornamento."

/**
 * Finds new versions among the public releases on GitHub, and installs them over this one.
 * The file must have the checksum GitHub gives, and Android itself refuses one with another signature.
 */
class Updater internal constructor(
    private val app: Context,
    private val client: OkHttpClient,
    private val installed: String,
    private val scope: CoroutineScope,
) : UpdateActions {
    private val sp = app.getSharedPreferences("update", Context.MODE_PRIVATE)
    private val dir = File(app.filesDir, "update")
    private val _ui = MutableStateFlow(UpdateUi(auto = sp.getBoolean("auto", true)))
    val ui: StateFlow<UpdateUi> = _ui.asStateFlow()

    private var job: Job? = null
    /** The version that has already shown itself since the app started. */
    private var offered: String? = null
    /** What was there before the person asked to look. */
    private var before = _ui.value
    private var session = -1
    /** Android has been asked to show its confirmation. */
    private var confirming = false
    @Volatile private var call: Call? = null
    /** Android shows its confirmation only over an app that is on the screen. */
    private var visible = false

    init {
        // The version found last time is proposed at once, even offline.
        sp.getString("latest", null)?.let(::parseRelease)?.let(::propose)
    }

    private fun fileOf(r: Release) = File(dir, "koliada-${r.version}.apk")

    private fun propose(r: Release): Boolean {
        if (!isNewer(r.version, installed)) return false
        _ui.update { it.copy(step = if (fileOf(r).exists()) Step.READY else Step.AVAILABLE, release = r, error = null, hidden = sp.getString("hidden", null) == r.version) }
        return true
    }

    fun onResume() {
        visible = true
        // Back from Android's settings, where the person was sent by their own tap: goes on if they allowed it. The moment is
        // written down because Android may close an app when one of its permissions changes. Counts once.
        val asked = sp.getLong("asking", 0)
        if (asked != 0L) {
            sp.edit().remove("asking").apply()
            if (System.currentTimeMillis() - asked in 0..ASKING_MS && allowed()) { update(); return }
        }
        // Back from Android's confirmation without an answer. Never go on alone: the person may have said no. If it was a yes,
        // Android is about to replace the app.
        if (_ui.value.step == Step.INSTALLING && confirming) { confirming = false; _ui.update { it.copy(step = Step.READY) } }
        val age = System.currentTimeMillis() - sp.getLong("checked", 0)
        if (_ui.value.auto && age !in 0..EVERY_MS) look(asked = false)
    }

    fun onPause() { visible = false }

    override fun check() = look(asked = true)

    private fun look(asked: Boolean) {
        val step = _ui.value.step
        if (step == Step.DOWNLOADING || step == Step.INSTALLING || step == Step.CHECKING) return
        if (asked) {
            before = _ui.value
            _ui.update { it.copy(step = Step.CHECKING, error = null) }
        }
        // The app may be looking by itself right now: then its answer is for the person too.
        if (job?.isActive == true) return
        job = scope.launch {
            try {
                val body = withContext(Dispatchers.IO) { latest() }
                val wanted = _ui.value.step == Step.CHECKING
                sp.edit().putLong("checked", System.currentTimeMillis()).putString("latest", body).apply {
                    if (wanted) remove("hidden") // whoever asks wants to see it, also if they had put it off
                }.apply()
                val r = parseRelease(body)
                if (r == null || !propose(r)) _ui.update { it.copy(step = if (wanted) Step.CURRENT else Step.NONE, release = null, error = null) }
            } catch (e: IOException) {
                Log.w("Koliada", "update check: ${e.message}")
                if (_ui.value.step == Step.CHECKING) _ui.update { it.copy(step = if (before.release != null) before.step else Step.NONE, error = OFFLINE) }
            }
        }
    }

    private fun latest(): String {
        val request = Request.Builder().url(LATEST_URL).header("Accept", "application/vnd.github+json").header("User-Agent", "Koliada").build()
        return client.newCall(request).execute().use { if (it.isSuccessful) it.body.string() else throw IOException("HTTP ${it.code}") }
    }

    override fun update() {
        val r = _ui.value.release ?: return
        if (_ui.value.step != Step.AVAILABLE && _ui.value.step != Step.READY) return
        if (!allowed() && askPermission()) return
        val before = job
        _ui.update { it.copy(step = Step.DOWNLOADING, percent = 0, error = null) }
        job = scope.launch {
            before?.cancelAndJoin() // it must not clean up after itself in the middle of this download
            try {
                val file = withContext(Dispatchers.IO) { download(r) }
                if (visible) install(file) else _ui.update { it.copy(step = Step.READY, hidden = false) }
            } catch (e: IOException) {
                currentCoroutineContext().ensureActive() // stopped by the person: nothing went wrong
                Log.w("Koliada", "update: ${e.message}")
                val full = dir.usableSpace < r.bytes
                _ui.update { it.copy(step = if (fileOf(r).exists()) Step.READY else Step.AVAILABLE, error = if (full) NO_SPACE else NOT_DOWNLOADED) }
            }
        }
    }

    private fun allowed() = app.packageManager.canRequestPackageInstalls()

    /** Before downloading anything: Android's page where the person lets Koliada install its updates. */
    private fun askPermission(): Boolean = runCatching {
        app.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        sp.edit().putLong("asking", System.currentTimeMillis()).commit()
    }.getOrDefault(false) // a phone without that page: Android asks when installing

    /** The checked file: a complete one is only ever kept under its final name. */
    private suspend fun download(r: Release): File {
        val file = fileOf(r)
        if (file.exists() && sha256(file) == r.sha256) return file
        dir.deleteRecursively()
        dir.mkdirs()
        val part = File(dir, "part")
        try {
            fetch(r, part)
            if (!part.renameTo(file)) throw IOException("cannot keep the file")
        } finally {
            part.delete()
        }
        return file
    }

    private suspend fun fetch(r: Release, part: File) {
        val digest = MessageDigest.getInstance("SHA-256")
        val ask = client.newCall(Request.Builder().url(r.url).header("User-Agent", "Koliada").build())
        call = ask
        currentCoroutineContext().ensureActive()
        ask.execute().use { answer ->
            if (!answer.isSuccessful) throw IOException("HTTP ${answer.code}")
            val total = answer.body.contentLength().takeIf { it > 0 } ?: r.bytes
            val input = answer.body.byteStream()
            part.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    digest.update(buffer, 0, n)
                    done += n
                    val percent = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
                    if (percent != _ui.value.percent) _ui.update { if (it.step == Step.DOWNLOADING) it.copy(percent = percent) else it }
                }
            }
        }
        if (digest.digest().toHexString() != r.sha256) throw IOException("wrong checksum")
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        return digest.digest().toHexString()
    }

    private suspend fun install(file: File) {
        confirming = false
        session = -1 // what Android still says about an earlier attempt no longer counts
        _ui.update { it.copy(step = Step.INSTALLING) }
        try {
            session = withContext(Dispatchers.IO) { write(file) }
            // From here on this app may be closed at any moment: the new version reads this to say that it is there.
            sp.edit().putBoolean("installing", true).commit()
            app.packageManager.packageInstaller.openSession(session).use { it.commit(answer(session)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Koliada", "install: ${e.javaClass.simpleName}: ${e.message}")
            failed(NOT_INSTALLED)
        }
    }

    private fun write(file: File): Int {
        val installer = app.packageManager.packageInstaller
        installer.mySessions.forEach { old -> runCatching { installer.abandonSession(old.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            setSize(file.length())
            // Once Koliada has installed itself a first time, Android does not need to ask again: the person has just tapped.
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { s ->
            s.openWrite("koliada", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                s.fsync(out)
            }
        }
        return id
    }

    @SuppressLint("UnspecifiedImmutableFlag")
    private fun answer(id: Int) = PendingIntent.getBroadcast(
        app, id, Intent(app, UpdateReceiver::class.java).setAction(UpdateReceiver.ANSWER),
        PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0, // Android writes its answer in it
    ).intentSender

    /** What Android says about the installation of [id]. */
    internal fun onAnswer(id: Int, status: Int, confirm: Intent?) {
        if (id != session) return // one given up for a newer attempt
        Log.i("Koliada", "install: answer $status")
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                confirming = true
                if (confirm == null || !visible) failed(null)
                else runCatching { app.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { failed(NOT_INSTALLED) }
            }
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_FAILURE_ABORTED -> failed(null) // the person said no
            PackageInstaller.STATUS_FAILURE_STORAGE -> failed(NO_SPACE)
            else -> failed(NOT_INSTALLED)
        }
    }

    private fun failed(why: String?) {
        session = -1
        confirming = false
        sp.edit().remove("installing").apply()
        _ui.update { it.copy(step = Step.READY, error = why, hidden = false) }
    }

    override fun dismiss() {
        val u = _ui.value
        if (u.step == Step.DOWNLOADING) {
            job?.cancel()
            call?.cancel()
            _ui.update { it.copy(step = Step.AVAILABLE) }
        } else {
            // "hidden" goes away when the person looks again, "quiet" does not: then the card comes back, not the drawer.
            sp.edit().putString("hidden", u.release?.version).putString("quiet", u.release?.version).apply()
            _ui.update { it.copy(hidden = true) }
        }
    }

    override fun offer(): Boolean {
        val u = _ui.value
        val version = u.release?.version ?: return false
        if (u.step != Step.AVAILABLE && u.step != Step.READY) return false
        if (u.hidden || version == offered || version == sp.getString("quiet", null)) return false
        offered = version
        return true
    }

    override fun setAuto(v: Boolean) {
        sp.edit().putBoolean("auto", v).apply()
        _ui.update { it.copy(auto = v) }
        if (v) look(asked = false)
    }

    /** This is the new version, just installed. True if it was the app that installed it. */
    internal fun arrived(): Boolean {
        dir.deleteRecursively()
        val mine = sp.getBoolean("installing", false)
        sp.edit().remove("installing").remove("hidden").remove("quiet").apply()
        return mine
    }

    companion object {
        const val EVERY_MS = 6 * 60 * 60 * 1000L
        private const val ASKING_MS = 10 * 60 * 1000L

        @SuppressLint("StaticFieldLeak") // the application, not a screen
        private var one: Updater? = null

        fun get(context: Context): Updater = one ?: Updater(
            context.applicationContext,
            OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build(),
            BuildConfig.VERSION_NAME, MainScope(),
        ).also { one = it }
    }
}
