package it.koliada.app.data

import java.text.Normalizer

/** One word with its three faces: Cyrillic, Italian-style pronunciation, and a short Italian gloss. */
data class Word(val cy: String, val tr: String, val gloss: String)

data class Line(val words: List<Word>, val it: String) {
    val cy: String get() = words.joinToString(" ") { w -> w.cy }
    val tr: String get() = words.joinToString(" ") { w -> w.tr }
}

data class Song(
    val id: String,
    val title: String,
    val titleTr: String,
    val titleIt: String,
    val category: String,
    val level: Int, // 1 easy .. 3 hard
    val emoji: String,
    val query: String, // YouTube search used to find a recording
    val note: String, // Italian
    val noteUk: String, // Ukrainian
    val lines: List<Line>,
    /** A recording we know well, played first; its line times below are used until the person records their own. */
    val videoId: String? = null,
    val presetMarks: List<Mark> = emptyList(),
    /** Length of the pinned video, shown in the library. */
    val seconds: Int? = null,
)

/** Removes the stress marks (à è ì ò ù ỳ) from a pronunciation string. */
fun stripAccents(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}"), "").let {
        Normalizer.normalize(it, Normalizer.Form.NFC)
    }

/**
 * Compact authoring format: words separated by spaces, each `cirillico=pronuncia=glossa`
 * (an underscore in the gloss stands for a space).
 */
fun line(spec: String, italian: String): Line = Line(
    spec.trim().split(Regex("\\s+")).map { token ->
        val p = token.split("=")
        Word(p[0], p[1], p.getOrElse(2) { "" }.replace('_', ' '))
    },
    italian,
)
