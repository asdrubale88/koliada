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

/**
 * Which word of the current line is being sung. We only know when each line starts, so the time
 * up to the next mark is shared among the words by their length (a good guess for a slow carol).
 * [leadMs] moves the highlight earlier inside the line (never into the previous one).
 * A line never lasts longer than [maxMsPerChar] per letter, so a long gap does not drag the last word.
 */
fun activeWord(marks: List<Mark>, pos: Long, weights: List<Int>, maxMsPerChar: Long = 300, leadMs: Long = 0): Int? {
    val i = marks.indexOfLast { it.t <= pos }
    if (i < 0 || weights.isEmpty()) return null
    val start = marks[i].t
    val total = weights.sumOf { it.coerceAtLeast(1) }.toLong()
    val natural = total * maxMsPerChar
    val dur = minOf(marks.getOrNull(i + 1)?.let { it.t - start } ?: natural, natural).coerceAtLeast(1)
    val elapsed = pos - start + leadMs // lead: highlight a little early, to make up for what we hear late
    var acc = 0L
    weights.forEachIndexed { w, weight ->
        acc += dur * weight.coerceAtLeast(1) / total
        if (elapsed < acc) return w
    }
    return weights.lastIndex
}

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
