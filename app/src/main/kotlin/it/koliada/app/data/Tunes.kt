package it.koliada.app.data

/** The beginning of a carol, for the bells of the houses. A pitch is a MIDI number: 60 is the C in the middle. */
class Tune(val pitches: List<Int>, val seconds: List<Float>) {
    val length = seconds.sum()
}

/**
 * Written down from the recordings of the songs, where the voice leads: the first lines of each and, where needed, its last notes
 * to close. Each note is its name and octave, then how many beats it lasts if not one. They are moved up where small bells sound well.
 */
object Tunes {
    fun of(songId: String): Tune? = all[songId]

    private const val LOWEST = 67

    private fun tune(beat: Float, notes: String): Tune {
        val read = notes.split(' ').filter { it.isNotBlank() && it != "|" }.map { n ->
            val (name, beats) = Regex("([A-G][#b]?\\d)(?:\\*([\\d.]+))?").matchEntire(n)!!.destructured
            val step = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11).getValue(name[0])
            val pitch = 12 * (name.last().digitToInt() + 1) + step + when (name[1]) { '#' -> 1; 'b' -> -1; else -> 0 }
            pitch to (beats.toFloatOrNull() ?: 1f)
        }
        val up = LOWEST - read.minOf { it.first }
        return Tune(read.map { it.first + up }, read.map { it.second * beat })
    }

    private val all = mapOf(
        // Добрий вечір тобі, | пане господарю… | …народився!
        "dobryj-vechir" to tune(.27f, "D4 D4 D4 C4 F4*1.5 E4*.5 D4 C4 | E4 E4 F4 G4*2 F4 E4 D4*2 | E4 F4 E4 C#4*1.5 D4*4"),
        // Нова радість стала, | яка не бувала… | на весь світ засіяла.
        "nova-radist" to tune(.26f, "D4 D4 D4 F4 E4 D4 C#4*2 D4*2 | F4 F4 F4 A4 G4 F4 E4*2 F4*2 | F4 A4 G4 F4 G4 E4 C#4*2 D4*4"),
        // Нічка та ясная зорями світила | у Вифлеємі. | Пречиста Діва Сина народила | в яслах на сіні.
        "nichka-ta-iasna" to tune(.21f, "E4 E4 F#4 G4 F#4 E4 E4 E4 F#4 G4 E4 D4 | G4 G4 G4 A4 D5*.5 C5*.5 B4*4 | B4 B4 B4 C5*1.5 B4*1.5 A4 A4 C5*.5 B4*1.5 A4 | G4 G4 G4 F#4*2 E4*4"),
        // Небо і земля, небо і земля | нині торжествують. | Ангели й люди, ангели й люди | весело святкують.
        "nebo-i-zemlia" to tune(.28f, "D4 D4 C#4*.5 D4*.5 E4 F#4 F#4 E4*.5 F#4*.5 G4 | A4*1.5 B4*.5 A4*.5 G4*.5 F#4 A4 F#4*2 | D4 D4 C#4*.5 D4*.5 E4 F#4 F#4 E4*.5 F#4*.5 G4 | A4*1.5 B4*.5 A4*.5 G4*.5 F#4*.5 A4*.5 F#4*.5 E4*.5 D4*2"),
        // Ой хто, хто Миколая любить… | тому святий Миколай | на всякий час помагай.
        "oj-khto-khto" to tune(.42f, "F4 G4 A4*2 G4*.5 A4*.5 G4*.5 F4*.5 E4 F4 | G4*.5 A4*.5 G4*.5 F4*.5 E4*.5 F4*.5 G4 | G4*.5 A4*.5 G4*.5 E4*.5 E4*.5 F4*.5 G4 | A4 G4*.5 F4*.5 E4 F4*2"),
        // Бог ся рождає, хто ж його може знати? | …ангели чудяться, | рожденого бояться…
        "boh-sia-rozhdaie" to tune(.44f, "Bb4 Bb4*.5 C5*.5 Ab4 Ab4 | Ab4*.5 G4*.5 Bb4*.5 G4*.5 F4 F4 | G4*.5 G4*.5 G4*.5 G4*.5 Ab4 Ab4*.5 G4*.5 | F4*.5 F4*.5 F4*.5 F4*.5 G4 F4*.5 Eb4*2"),
        // Во Вифлеємі нині новина: | …в яслах сповитий, поміж бидляти | спочив на сіні Бог необнятий.
        "vo-vyfleiemi" to tune(.21f, "G4*2 A4 A4 G4*3 F4 E4 G4 D4*2 C4*4 | E4*3 G4 F4 E4 D4 E4 F4 A4 A4 G4 F4 E4*3 | G4*2 A4 A4 G4*3 F4 E4 G4 D4*2 C4*4"),
        // Бог предвічний народився, | прийшов днесь із небес, | щоб спасти люд свій весь, | і утішився.
        "boh-predvichnyj" to tune(.16f, "G4*2 D4*4 E4 D4 | D4*3 G4 D4*2 E4*2 | D4*3 G4 E4 D4*2 B3*2 D4*6 | G4*4 A4*2 B4 A4 G4 D4*2 C4*2 B3*2 | A3 C4 B3 C4 D4*3 G3*6"),
        // Що за радість для нас всіх настала, | яка досі в світі не бувала?
        "sviat-boh" to tune(.26f, "F#4*2 Eb4*2 Ab4*1.5 F#4*1.5 Eb4 F#4 F#4 E4 Eb4*2 C#4*2 | F#4*2 Eb4*1.5 Ab4*1.5 F#4*1.5 Eb4 F#4*.5 F#4 E4 Eb4*2 C#4*3"),
        // Щедрик, щедрик, щедрівочка, прилетіла ластівочка… | …господарю…
        "shchedryk" to tune(.2f, "F4*2 E4 F4 D4*2 F4*2 E4 F4 D4*2 | D5*2 D5 D5 C5 Bb4 A4*2 A4 A4 G4 F4 | G4*2 G4 G4 A4 G4 D4*2 D4 D4 D4*2 | F4*2 E4 F4 D4*4"),
    )
}
