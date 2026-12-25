package it.koliada.app.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** A version of Koliada published on GitHub. */
data class Release(val version: String, val notes: List<String>, val url: String, val bytes: Long, val sha256: String)

internal const val LATEST_URL = "https://api.github.com/repos/asdrubale88/koliada/releases/latest"
private const val FILES = "https://github.com/asdrubale88/koliada/releases/download/"

private val json = Json { ignoreUnknownKeys = true }
private fun JsonObject.text(name: String): String? = get(name)?.jsonPrimitive?.contentOrNull

/** Reads GitHub's answer. Null when there is nothing to install in it: no APK, or one without a checksum. */
internal fun parseRelease(body: String): Release? = runCatching {
    val o = json.parseToJsonElement(body).jsonObject
    val version = o.text("tag_name")?.removePrefix("v")?.takeIf { numbers(it) != null } ?: return null
    val apk = o["assets"]?.jsonArray?.map(JsonElement::jsonObject)
        ?.firstOrNull { it.text("name")?.endsWith(".apk") == true && it.text("browser_download_url")?.startsWith(FILES) == true } ?: return null
    val sha = apk.text("digest")?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:") ?: return null
    Release(version, notesOf(o.text("body").orEmpty()), apk.text("browser_download_url")!!, apk["size"]?.jsonPrimitive?.longOrNull ?: 0, sha)
}.getOrNull()

/** The points of the release notes, without their Markdown. How to install by hand is not among them. */
internal fun notesOf(body: String): List<String> = body.lines().map { it.trim() }
    .filter { it.startsWith("- ") || it.startsWith("* ") }
    .map { it.drop(2).replace("**", "").replace("`", "").replace(Regex("\\[([^]]*)]\\([^)]*\\)"), "$1").trim() }

private fun numbers(version: String): List<Int>? = version.split('.').map { it.toIntOrNull() ?: return null }

/** Whether [version] comes after [installed], number by number: 0.13.10 comes after 0.13.9. */
internal fun isNewer(version: String, installed: String): Boolean {
    val a = numbers(version) ?: return false
    val b = numbers(installed) ?: return false
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}
