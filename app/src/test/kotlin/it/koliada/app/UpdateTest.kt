package it.koliada.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import it.koliada.app.update.LATEST_URL
import it.koliada.app.update.Step
import it.koliada.app.update.UpdateReceiver
import it.koliada.app.update.Updater
import it.koliada.app.update.isNewer
import it.koliada.app.update.notesOf
import it.koliada.app.update.parseRelease
import kotlinx.coroutines.MainScope
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** New versions, with GitHub's answers written here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdateTest {
    private val app = ApplicationProvider.getApplicationContext<Context>()
    private val apk = ByteArray(300_000) { (it * 7).toByte() }
    private var sha = MessageDigest.getInstance("SHA-256").digest(apk).toHexString()
    private var online = true
    private var hold = false
    private val asked = mutableListOf<String>()

    @Before fun allow() = shadowOf(app.packageManager).setCanRequestPackageInstalls(true)

    private fun answer(version: String = "0.14.0") = """{"tag_name":"v$version","prerelease":false,"unknown":1,
        "body":"- **Aggiornamenti:** da sola, con [GitHub](https://x.y).\n\nSi aggiorna sopra la versione precedente.",
        "assets":[{"name":"notes.txt","browser_download_url":"https://github.com/asdrubale88/koliada/releases/download/v$version/notes.txt","size":1,"digest":"sha256:0"},
        {"name":"koliada-$version.apk","browser_download_url":"https://github.com/asdrubale88/koliada/releases/download/v$version/koliada-$version.apk","size":${apk.size},"digest":"sha256:$sha"}]}"""

    private fun updater(installed: String = "0.13.2") = Updater(
        app,
        OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url.toString()
            synchronized(asked) { asked += url }
            while (hold && url != LATEST_URL) { if (chain.call().isCanceled()) throw IOException("Canceled"); Thread.sleep(5) }
            if (!online) throw IOException("offline")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(if (url == LATEST_URL) answer().toResponseBody() else apk.toResponseBody()).build()
        }.build(),
        installed, MainScope(),
    )

    private fun until(what: String, ok: () -> Boolean) {
        repeat(500) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            if (ok()) return
            Thread.sleep(10)
        }
        throw AssertionError("never: $what")
    }

    private fun installing() = app.getSharedPreferences("update", Context.MODE_PRIVATE).getBoolean("installing", false)

    @Test fun versionsAreComparedNumberByNumber() {
        assertTrue(isNewer("0.13.10", "0.13.9"))
        assertTrue(isNewer("1.0", "0.99.9"))
        assertFalse(isNewer("0.13.2", "0.13.2"))
        assertFalse(isNewer("0.13", "0.13.0"))
        assertFalse(isNewer("0.12.9", "0.13.0"))
        assertFalse(isNewer("0.14.0-beta1", "0.13.0"))
    }

    @Test fun readsGitHubsAnswer() {
        val r = parseRelease(answer())!!
        assertEquals("0.14.0", r.version)
        assertEquals(listOf("Aggiornamenti: da sola, con GitHub."), r.notes)
        assertTrue(r.url.endsWith("koliada-0.14.0.apk"))
        assertEquals(sha, r.sha256)
        assertNull(parseRelease("""{"message":"API rate limit exceeded"}"""))
        assertNull(parseRelease("not json"))
        assertNull(parseRelease(answer().replace("sha256:", "md5:")))
        assertNull(parseRelease(answer().replace("https://github.com/asdrubale88/", "https://github.com/someone/")))
        assertEquals(emptyList<String>(), notesOf("Solo testo"))
    }

    @Test fun looksByItselfNowAndThen() {
        val u = updater()
        u.onResume()
        until("proposed") { u.ui.value.step == Step.AVAILABLE }
        u.onPause(); u.onResume()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(1, asked.size)
        // The next start remembers it, even offline; whoever has it already is not bothered.
        online = false
        assertEquals("0.14.0", updater().ui.value.release?.version)
        assertNull(updater("0.14.0").ui.value.release)
    }

    @Test fun offIsOffAndAskingAlwaysAnswers() {
        val u = updater()
        u.setAuto(false)
        u.onResume()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(0, asked.size)
        online = false
        u.check()
        until("said") { u.ui.value.error != null }
        assertEquals(Step.NONE, u.ui.value.step)
        val last = updater("0.14.0")
        online = true
        last.check()
        until("up to date") { last.ui.value.step == Step.CURRENT }
    }

    @Test fun putOffStaysPutOff() {
        val u = updater()
        u.check()
        until("proposed") { u.ui.value.step == Step.AVAILABLE }
        u.dismiss()
        assertTrue(u.ui.value.hidden)
        assertTrue(updater().ui.value.hidden)
    }

    @Test fun aDamagedFileIsThrownAway() {
        sha = "0".repeat(64)
        val u = updater()
        u.onResume()
        until("proposed") { u.ui.value.step == Step.AVAILABLE }
        u.update()
        until("refused") { u.ui.value.error != null }
        assertEquals(Step.AVAILABLE, u.ui.value.step)
        assertEquals(emptyList<String>(), File(app.filesDir, "update").list()!!.toList())
        assertTrue(app.packageManager.packageInstaller.mySessions.isEmpty())
    }

    @Test fun oneTapDownloadsAndInstalls() {
        val u = updater()
        u.onResume()
        until("proposed") { u.ui.value.step == Step.AVAILABLE }
        u.update()
        until("handed to Android") { installing() }
        assertEquals(Step.INSTALLING, u.ui.value.step)
        val id = app.packageManager.packageInstaller.mySessions.single().sessionId
        // The person says no: the file stays, ready for another tap.
        u.onAnswer(id, PackageInstaller.STATUS_PENDING_USER_ACTION, Intent("confirm"))
        assertEquals("confirm", shadowOf(app as android.app.Application).nextStartedActivity.action)
        u.onAnswer(id, PackageInstaller.STATUS_FAILURE_ABORTED, null)
        assertEquals(Step.READY, u.ui.value.step)
        assertNull(u.ui.value.error)
        assertFalse(installing())
        assertEquals(Step.READY, updater().ui.value.step)
        val downloads = asked.count { it.endsWith(".apk") }
        u.update()
        until("again") { installing() }
        assertEquals(downloads, asked.count { it.endsWith(".apk") })
    }

    /** The drawer drops by itself once a start, and never again for a version closed with the cross. */
    @Test fun showsItselfOnce() {
        val u = updater()
        assertFalse(u.offer())
        u.check()
        until("proposed") { u.ui.value.step == Step.AVAILABLE }
        assertTrue(u.offer())
        assertFalse(u.offer())
        val next = updater()
        assertTrue(next.offer())
        next.dismiss()
        val after = updater()
        assertFalse(after.offer())
        // Looking again brings back the card, not the drawer.
        after.check()
        until("proposed again") { after.ui.value.step == Step.AVAILABLE }
        assertFalse(after.ui.value.hidden)
        assertFalse(after.offer())
    }

    /** Asking while the app is already looking by itself still gets an answer, and brings back a version put off. */
    @Test fun askingAlwaysGetsAnAnswer() {
        val u = updater("0.14.0")
        u.onResume()
        u.check()
        assertEquals(Step.CHECKING, u.ui.value.step)
        until("up to date") { u.ui.value.step == Step.CURRENT }
        assertEquals(1, asked.size)
        val old = updater()
        old.dismiss()
        assertTrue(old.ui.value.hidden)
        online = false
        old.check()
        until("offline") { old.ui.value.error != null }
        assertEquals(Step.AVAILABLE, old.ui.value.step)
        online = true
        old.check()
        until("proposed again") { old.ui.value.step == Step.AVAILABLE }
        assertFalse(old.ui.value.hidden)
        assertFalse(updater().ui.value.hidden)
    }

    /** The permission comes before the download, and giving it is enough: no second tap. */
    @Test fun asksForThePermissionFirst() {
        val packages = shadowOf(app.packageManager)
        fun settingsAsked() = shadowOf(app as android.app.Application).nextStartedActivity?.action == android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES
        val u = updater()
        u.onResume()
        until("proposed") { u.ui.value.step == Step.AVAILABLE }
        packages.setCanRequestPackageInstalls(false)
        u.update()
        assertTrue(settingsAsked())
        u.onPause(); u.onResume()
        // Not given: nothing happens, also if it is given later for another reason.
        packages.setCanRequestPackageInstalls(true)
        u.onPause(); u.onResume()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(Step.AVAILABLE, u.ui.value.step)
        assertEquals(0, asked.count { it.endsWith(".apk") })
        // Given: goes on, even if Android closed the app in the meantime.
        packages.setCanRequestPackageInstalls(false)
        u.update()
        assertTrue(settingsAsked())
        packages.setCanRequestPackageInstalls(true)
        updater().onResume()
        until("handed to Android") { installing() }
    }

    /** "Cancel" in Android's confirmation: coming back must not start the installation again. */
    @Test fun aNoStaysANo() {
        for (answered in listOf(true, false)) {
            val u = updater()
            u.onResume()
            until("proposed") { u.ui.value.step == Step.AVAILABLE || u.ui.value.step == Step.READY }
            u.update()
            until("handed to Android") { installing() }
            val id = app.packageManager.packageInstaller.mySessions.last().sessionId
            u.onAnswer(id, PackageInstaller.STATUS_PENDING_USER_ACTION, Intent("confirm"))
            u.onPause()
            if (answered) u.onAnswer(id, PackageInstaller.STATUS_FAILURE_ABORTED, null)
            u.onResume()
            if (!answered) u.onAnswer(id, PackageInstaller.STATUS_FAILURE_ABORTED, null)
            Thread.sleep(100)
            shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals(Step.READY, u.ui.value.step)
            assertFalse(installing())
        }
    }

    @Test fun aStoppedDownloadLeavesNothing() {
        val u = updater()
        u.onResume()
        until("proposed") { u.ui.value.step == Step.AVAILABLE }
        hold = true
        u.update()
        until("asked") { synchronized(asked) { asked.any { it.endsWith(".apk") } } }
        u.dismiss()
        hold = false
        Thread.sleep(50)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(Step.AVAILABLE, u.ui.value.step)
        assertNull(u.ui.value.error)
        assertFalse(File(app.filesDir, "update/part").exists())
        u.update()
        until("handed to Android") { installing() }
    }

    @Test fun leavingTheAppWaitsForATap() {
        val u = updater()
        u.onResume()
        until("proposed") { u.ui.value.step == Step.AVAILABLE }
        u.onPause()
        u.update()
        until("waiting") { u.ui.value.step == Step.READY }
        assertFalse(installing())
    }

    @Test fun theNewVersionSaysItIsThereOnce() {
        val sp = app.getSharedPreferences("update", Context.MODE_PRIVATE)
        shadowOf(app as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val manager = app.getSystemService(android.app.NotificationManager::class.java)
        val replaced = Intent(Intent.ACTION_MY_PACKAGE_REPLACED)
        UpdateReceiver().onReceive(app, replaced)
        assertEquals(0, shadowOf(manager).size()) // installed by hand
        sp.edit().putBoolean("installing", true).commit()
        UpdateReceiver().onReceive(app, replaced)
        assertEquals(1, shadowOf(manager).size())
        UpdateReceiver.clear(app)
        assertEquals(0, shadowOf(manager).size())
    }
}
