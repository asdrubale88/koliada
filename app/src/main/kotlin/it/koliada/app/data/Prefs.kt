package it.koliada.app.data

import android.content.Context
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class Mode { ALL, CY, TR, IT }

/** Christmas decorations of the library and of the songs. */
enum class Decor { NONE, STELLA, PAGLIA, NOTTE, CARTA }

/** How the text follows the audio: always moving, or resting on each line. */
enum class Scroll { CONTINUOUS, BY_LINE }

/** How many decorations there are inside a song: all of them, or only the garland. */
enum class SongDecor { RICH, GARLAND }

/** The pictures of the songs in the library: small coloured scenes, or cross-stitch embroidery. */
enum class SongIcons { SCENE, RICAMO }

/** How the lights of the garland behave: one for each word sung, a trail running along them, or some flying away and back. */
enum class Lights { WORDS, TRAIL, FIREFLIES }

/** The carollers' stars that take turns, in the order they come up when the star is touched. */
enum class CarolStar {
    ZVIZDA, WHEELS, LANTERN, SIEVE, STRAW, PAPER;

    val next get() = entries[(ordinal + 1) % entries.size]
}

/** How a song opens from the compact bar: the bar grows, a sheet comes up, or a gust of snow. */
enum class Opening { GROW, SHEET, GUST }

/** The sizes of the song text, in percent. */
val ZOOMS = listOf(80, 90, 100, 115, 130, 150, 175, 200)

/** How much moves when buttons and pages change. NONE also turns [Opening] off. */
enum class Motions { LIVELY, CALM, NONE }

/** The voices of the town: now and then by themselves, only for what is touched, or never. */
enum class Voices { AUTO, TOUCH, OFF }

/** The sounds of the town that have a volume of their own. */
enum class TownPart { NOISE, VOICES, BELLS }

/** How loud each [TownPart] is, in percent of the slider. The noise begins lower, or it covers the rest. */
data class TownVolumes(val noise: Int = 70, val voices: Int = 100, val bells: Int = 100) {
    operator fun get(p: TownPart) = when (p) { TownPart.NOISE -> noise; TownPart.VOICES -> voices; TownPart.BELLS -> bells }

    fun with(p: TownPart, percent: Int): TownVolumes {
        val v = percent.coerceIn(0, 100)
        return when (p) { TownPart.NOISE -> copy(noise = v); TownPart.VOICES -> copy(voices = v); TownPart.BELLS -> copy(bells = v) }
    }

    /** What the sound is multiplied by. Squared, because that is closer to how the ear judges it: 70 is half the strength. */
    fun gain(p: TownPart) = (this[p] / 100f).let { it * it }
}

@Serializable
data class Mark(
    val t: Long,
    val line: Int,
    /** -1: only the start of the line is known. 0..n-1: this word of the line starts here (0 also starts the line). */
    val word: Int = -1,
)

/** The line that is being sung at [pos], or null before the first mark. */
fun lineAt(marks: List<Mark>, pos: Long): Int? = marks.lastOrNull { it.t <= pos }?.line

/** One pass over a line: its first mark and the marks up to the next line start (exclusive). */
private fun occurrence(marks: List<Mark>, i: Int): IntRange {
    var s = i
    while (s > 0 && marks[s].word > 0) s--
    var e = i + 1
    while (e < marks.size && marks[e].word > 0) e++
    return s until e
}

/**
 * Which word of the current line is being sung. If the person marked every word of this pass,
 * we know exactly. Otherwise we only know when the line starts, so the time up to the next line is
 * shared among the words by their length (a good guess for a slow carol); a line never lasts
 * longer than [maxMsPerChar] per letter, and [leadMs] moves the highlight earlier inside the line
 * (never into the previous one).
 */
fun activeWord(marks: List<Mark>, pos: Long, weights: List<Int>, maxMsPerChar: Long = 300, leadMs: Long = 0): Int? {
    val i = marks.indexOfLast { it.t <= pos }
    if (i < 0 || weights.isEmpty()) return null
    val occ = occurrence(marks, i)
    val group = marks.subList(occ.first, occ.last + 1)
    if (group.size == weights.size && group.indices.all { group[it].word == it }) return marks[i].word
    val start = marks[occ.first].t
    val total = weights.sumOf { it.coerceAtLeast(1) }.toLong()
    val natural = total * maxMsPerChar
    val dur = minOf(marks.getOrNull(occ.last + 1)?.let { it.t - start } ?: natural, natural).coerceAtLeast(1)
    val elapsed = pos - start + leadMs
    var acc = 0L
    weights.forEachIndexed { w, weight ->
        acc += dur * weight.coerceAtLeast(1) / total
        if (elapsed < acc) return w
    }
    return weights.lastIndex
}

// --- Hand refinement: word marks, one pass of a line at a time ---

/** Start of every pass of a line (with or without word marks), in time order. */
fun lineStarts(marks: List<Mark>): List<Mark> = marks.filter { it.word <= 0 }

private fun windowOf(seq: List<Mark>, occ: Int): LongRange = seq[occ].t until (seq.getOrNull(occ + 1)?.t ?: Long.MAX_VALUE)

/**
 * Records [mark] (a word start). On a pass without word marks, the first word replaces the old line mark.
 * On a pass that already has word marks, only the mark of the same word is replaced, so one word can be
 * corrected without redoing the line. Returns the new marks and what was removed (to undo).
 */
fun applyWordMark(marks: List<Mark>, seq: List<Mark>, occ: Int, mark: Mark): Pair<List<Mark>, List<Mark>> {
    val inPass = marks.filter { it.t in windowOf(seq, occ) }
    val removed = when {
        inPass.any { it.word >= 0 } -> inPass.filter { it.word == mark.word }
        mark.word == 0 -> inPass
        else -> emptyList()
    }
    return (marks - removed.toSet() + mark).sortedBy { it.t } to removed
}

/** Whether this pass of a line already has word marks. */
fun hasWordMarks(marks: List<Mark>, seq: List<Mark>, occ: Int): Boolean =
    marks.any { it.t in windowOf(seq, occ) && it.word >= 0 }

/** The pass of [line] closest in time to [pos]. */
fun nearestPass(seq: List<Mark>, line: Int, pos: Long): Int =
    seq.withIndex().filter { it.value.line == line }.minByOrNull { kotlin.math.abs(it.value.t - pos) }?.index ?: -1

/**
 * Copies the word timing of pass [occ] onto the other passes of the same line that have no word marks
 * (the refrain comes back many times). Offsets from the start of the line are kept, squeezed if the
 * other pass is shorter.
 */
fun copyToRepeats(marks: List<Mark>, seq: List<Mark>, occ: Int, wordCount: Int): List<Mark> {
    val line = seq[occ].line
    val src = marks.filter { it.t in windowOf(seq, occ) && it.line == line && it.word >= 0 }.sortedBy { it.t }
    if (src.size != wordCount) return marks
    val offsets = src.map { it.t - src.first().t }
    var out = marks
    seq.forEachIndexed { j, st ->
        if (j == occ || st.line != line) return@forEachIndexed
        val w = windowOf(seq, j)
        if (out.any { it.t in w && it.word >= 0 }) return@forEachIndexed
        val room = (w.last.coerceAtMost(st.t + 600_000) - st.t).coerceAtLeast(1)
        val scale = minOf(1.0, room * 0.9 / (offsets.last() + 400))
        val added = offsets.mapIndexed { k, off -> Mark(st.t + (off * scale).toLong(), line, k) }
        out = (out.filter { it.t !in w } + added).sortedBy { it.t }
    }
    return out
}

/** Marks as Kotlin source, ready to paste into `presetMarks`. */
fun marksAsKotlin(marks: List<Mark>): String = marks.joinToString(",\n") {
    if (it.word < 0) "Mark(${it.t}, ${it.line})" else "Mark(${it.t}, ${it.line}, ${it.word})"
}

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("koliada", Context.MODE_PRIVATE)
    private val json = Json

    init {
        // Up to 0.20.1 every video that played was kept as if chosen, also one that only stood in for the synced one.
        // They cannot be told apart: all step aside, once, except those the person has timed by hand.
        if (!sp.getBoolean("onlyChosenVideos", false)) {
            sp.edit().putBoolean("onlyChosenVideos", true).apply {
                for (song in Songs.all) savedVideo(song.id)?.let { if (!hasOwnMarks(song.id, it)) remove("vid.${song.id}") }
            }.apply()
        }
    }

    var mode: Mode
        get() = runCatching { Mode.valueOf(sp.getString("mode", "ALL")!!) }.getOrDefault(Mode.ALL)
        set(v) = sp.edit().putString("mode", v.name).apply()

    /** Which of the three scripts is the big title in the library. */
    var titleMode: Mode
        get() = runCatching { Mode.valueOf(sp.getString("titleMode", "CY")!!) }.getOrDefault(Mode.CY)
        set(v) = sp.edit().putString("titleMode", v.name).apply()

    var showAccents: Boolean
        get() = sp.getBoolean("accents", true)
        set(v) = sp.edit().putBoolean("accents", v).apply()

    /** Size of the song text in percent: one of [ZOOMS], or what one of the three sizes of before 0.13.0 stood for. */
    var zoom: Int
        get() = sp.getInt("zoom", when (sp.getInt("textSize", 1)) { 0 -> 85; 2 -> 120; else -> 100 })
        set(v) = sp.edit().putInt("zoom", v).apply()

    var snow: Boolean
        get() = sp.getBoolean("snow", true)
        set(v) = sp.edit().putBoolean("snow", v).apply()

    var decor: Decor
        get() = runCatching { Decor.valueOf(sp.getString("decor", "NOTTE")!!) }.getOrDefault(Decor.NOTTE)
        set(v) = sp.edit().putString("decor", v.name).apply()

    var scroll: Scroll
        get() = runCatching { Scroll.valueOf(sp.getString("scroll", "CONTINUOUS")!!) }.getOrDefault(Scroll.CONTINUOUS)
        set(v) = sp.edit().putString("scroll", v.name).apply()

    var songDecor: SongDecor
        get() = runCatching { SongDecor.valueOf(sp.getString("songDecor", "RICH")!!) }.getOrDefault(SongDecor.RICH)
        set(v) = sp.edit().putString("songDecor", v.name).apply()

    var songIcons: SongIcons
        get() = runCatching { SongIcons.valueOf(sp.getString("songIcons", "SCENE")!!) }.getOrDefault(SongIcons.SCENE)
        set(v) = sp.edit().putString("songIcons", v.name).apply()

    var lights: Lights
        get() = runCatching { Lights.valueOf(sp.getString("lights", "WORDS")!!) }.getOrDefault(Lights.WORDS)
        set(v) = sp.edit().putString("lights", v.name).apply()

    /** The star that was hanging last. */
    var star: CarolStar
        get() = runCatching { CarolStar.valueOf(sp.getString("star", "ZVIZDA")!!) }.getOrDefault(CarolStar.ZVIZDA)
        set(v) = sp.edit().putString("star", v.name).apply()

    var opening: Opening
        get() = runCatching { Opening.valueOf(sp.getString("opening", "GROW")!!) }.getOrDefault(Opening.GROW)
        set(v) = sp.edit().putString("opening", v.name).apply()

    var motions: Motions
        get() = runCatching { Motions.valueOf(sp.getString("motions", "LIVELY")!!) }.getOrDefault(Motions.LIVELY)
        set(v) = sp.edit().putString("motions", v.name).apply()

    /** When the town at the top is heard. */
    var voices: Voices
        get() = runCatching { Voices.valueOf(sp.getString("voices", "AUTO")!!) }.getOrDefault(Voices.AUTO)
        set(v) = sp.edit().putString("voices", v.name).apply()

    var townVolumes: TownVolumes
        get() = TownPart.entries.fold(TownVolumes()) { all, p -> all.with(p, sp.getInt("volume.${p.name}", all[p])) }
        set(v) = sp.edit().apply { for (p in TownPart.entries) putInt("volume.${p.name}", v[p]) }.apply()

    /** When a song is over, the next one starts after a few seconds. */
    var autoNext: Boolean
        get() = sp.getBoolean("autoNext", true)
        set(v) = sp.edit().putBoolean("autoNext", v).apply()

    /** The version the person chose from the list; null while they leave it to the app. */
    fun savedVideo(songId: String): String? = sp.getString("vid.$songId", null)
    fun saveVideo(songId: String, videoId: String?) = sp.edit().putString("vid.$songId", videoId).apply()

    /** The person's own timing: "at this moment, this line starts" (lines can repeat, in any order). */
    fun marks(songId: String, videoId: String, preset: List<Mark> = emptyList()): List<Mark> {
        val raw = sp.getString("events.$songId.$videoId", null) ?: return preset
        return runCatching { json.decodeFromString(ListSerializer(Mark.serializer()), raw) }.getOrDefault(emptyList())
    }

    /** Whether the person recorded their own times for this recording. */
    fun hasOwnMarks(songId: String, videoId: String): Boolean = sp.contains("events.$songId.$videoId")

    /** Back to the factory times (or none): forget what the person recorded. */
    fun resetMarks(songId: String, videoId: String) = sp.edit().remove("events.$songId.$videoId").apply()

    fun saveMarks(songId: String, videoId: String, marks: List<Mark>) =
        sp.edit().putString("events.$songId.$videoId", json.encodeToString(ListSerializer(Mark.serializer()), marks)).apply()
}
