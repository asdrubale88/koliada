package it.koliada.app.data

import android.content.Context
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class Mode { ALL, CY, TR, IT }

@Serializable
data class Mark(val t: Long, val line: Int)

/** The line that is being sung at [pos], or null before the first mark. */
fun lineAt(marks: List<Mark>, pos: Long): Int? = marks.lastOrNull { it.t <= pos }?.line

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

    /** The person's own timing: "at this moment, this line starts" (lines can repeat, in any order). */
    fun marks(songId: String, videoId: String, preset: List<Mark> = emptyList()): List<Mark> {
        val raw = sp.getString("events.$songId.$videoId", null) ?: return preset
        return runCatching { json.decodeFromString(ListSerializer(Mark.serializer()), raw) }.getOrDefault(emptyList())
    }

    fun saveMarks(songId: String, videoId: String, marks: List<Mark>) =
        sp.edit().putString("events.$songId.$videoId", json.encodeToString(ListSerializer(Mark.serializer()), marks)).apply()
}
