package it.koliada.app.data

import android.content.Context
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

enum class Mode { ALL, CY, TR, IT }

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("koliada", Context.MODE_PRIVATE)
    private val json = Json

    var mode: Mode
        get() = runCatching { Mode.valueOf(sp.getString("mode", "ALL")!!) }.getOrDefault(Mode.ALL)
        set(v) = sp.edit().putString("mode", v.name).apply()

    var showAccents: Boolean
        get() = sp.getBoolean("accents", true)
        set(v) = sp.edit().putBoolean("accents", v).apply()

    /** 0 = small, 1 = medium, 2 = large. */
    var textSize: Int
        get() = sp.getInt("textSize", 1)
        set(v) = sp.edit().putInt("textSize", v).apply()

    fun savedVideo(songId: String): String? = sp.getString("vid.$songId", null)
    fun saveVideo(songId: String, videoId: String) = sp.edit().putString("vid.$songId", videoId).apply()

    /** Start time (ms) of every line, recorded by the person while listening; -1 = not set. */
    fun marks(songId: String, videoId: String, lines: Int): List<Long> {
        val raw = sp.getString("marks.$songId.$videoId", null) ?: return List(lines) { -1L }
        val list = runCatching { json.decodeFromString(ListSerializer(Long.serializer()), raw) }.getOrNull()
        return if (list != null && list.size == lines) list else List(lines) { -1L }
    }

    fun saveMarks(songId: String, videoId: String, marks: List<Long>) =
        sp.edit().putString("marks.$songId.$videoId", json.encodeToString(ListSerializer(Long.serializer()), marks)).apply()
}
