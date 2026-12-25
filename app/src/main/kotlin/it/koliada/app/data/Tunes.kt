package it.koliada.app.data

/** The beginning of a carol, for the bells of the houses. A pitch is a MIDI number: 60 is the C in the middle. */
class Tune(val pitches: List<Int>, val seconds: List<Float>) {
    val length = seconds.sum()
}

/**
 * The best known carols, from the scores published by parafia.org.ua: «Добрий вечір тобі» (Yarmak, with Stetsenko's), «Щедрик»
 * (Leontovych), «Нова радість стала» (Stetsenko), «Бог предвічний» (Liudkevych), «Небо і земля» (Nyzhankivskyi, Yarmak),
 * «Во Вифлеємі» (Yarmak). Always the voice that has the melody: the ones below it, alone, are not recognised.
 * Each note is its name and octave, then how many beats it lasts if not one. They are moved up where small bells sound well.
 */
object Tunes {
    fun of(songId: String): Tune? = all[songId]

    /** The songs that have one, from the best known. */
    val famous: List<Song> get() = all.keys.map { Songs.byId(it)!! }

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
        // Добрий вечір тобі, | пане господарю, радуйся! | Ой радуйся, земле, | Син Божий народився!
        "dobryj-vechir" to tune(.52f, "G4*.5 G4*.5 F4*.5 F4*.5 Bb4*.5 A4*.25 G4*.25 F4 | C5*.5 D5*.5 Eb5*.5 C5*.5 D5*.5 C5*.5 Bb4*.5 A4*.5 Bb4 C5 D5*2 | " +
            "C5*.5 D5*.5 Eb5*.5 Eb5*.5 D5*.5 C5*.5 Bb4*.5 A4*.5 | Bb4 C5*.5 Eb5*.5 D5 C5*.5 Bb4*.5 A4 G4*2"),
        // Щедрик, щедрик, щедрівочка, прилетіла ластівочка… and the high part that follows.
        "shchedryk" to tune(.36f, "Bb4 A4*.5 Bb4*.5 G4 | Bb4 A4*.5 Bb4*.5 G4 | Bb4 A4*.5 Bb4*.5 G4 | Bb4 A4*.5 Bb4*.5 G4 | " +
            "G5 G5*.5 G5*.5 F5*.5 Eb5*.5 | D5 D5*.5 D5*.5 C5*.5 Bb4*.5 | C5 C5*.5 C5*.5 D5*.5 C5*.5 | G4 G4*.5 G4*.5 G4 | " +
            "Bb4 A4*.5 Bb4*.5 G4 | Bb4 A4*.5 Bb4*.5 G4*2"),
        // Нова радість стала, | яка не бувала: | над вертепом звізда ясна | увесь світ осіяла.
        "nova-radist" to tune(.5f, "A4*.5 A4*.5 A4*.5 C5*.5 B4*.5 A4*.5 G#4 A4*2 | C5*.5 C5*.5 C5*.5 B4*.25 C5*.25 D5*.5 C5*.5 B4 C5*2 | " +
            "C5*.5 C5*.5 C5 B4*.5 D5*.5 C5*.25 B4*.25 A4*.25 G#4*.25 A4 G#4 | C5*.5 C5*.5 D5*.5 C5*.5 B4*.5 A4*.5 G#4 A4*2"),
        // Бог предвічний | народився, | прийшов днесь із небес, | щоб спасти люд свій весь, | і утішився.
        "boh-predvichnyj" to tune(.33f, "A4*2 G#4 F#4 E4*4 | C#5*2 C#5 D5 C#5*4 | A4 B4*.5 C#5*.5 D5*2 C#5 B4 C#5*2 | " +
            "C#5 C#5 B4*1.5 A4*.5 G#4 F#4 E4*2 | C#5 C#5 B4 B4 A4*3"),
        // Небо і земля, небо і земля | нині торжествують. | Христос родився, Бог воплотився… | …поклін отдають.
        "nebo-i-zemlia" to tune(.5f, "G4 G4*.5 F#4*.5 G4*.5 A4*.5 B4 B4*.5 A4*.5 B4*.5 C5*.5 | D5 E5*.5 D5*.5 C5*.5 B4*.5 D5*.75 C5*.25 B4*2 | " +
            "D5 D5*.5 C5*.5 B4*.5 C5*.5 D5*.75 D5*.25 D5*.5 C5*.5 B4*.5 C5*.5 | D5*.5 D5*.5 E5*.5 D5*.5 C5*.5 B4*.5 D5*.75 C5*.25 B4*2"),
        // Во Вифлеємі нині новина: | Пречиста Діва зродила сина. | В яслах сповитий поміж бидляти, | спочив на сіні Бог необнятий.
        "vo-vyfleiemi" to tune(.4f, "C5 D5*.5 D5*.5 C5*1.5 Bb4*.5 A4*.5 C5*.5 G4*.5 G4*.5 F4 C4 | C5 D5*.5 D5*.5 C5*1.5 Bb4*.5 A4*.5 C5*.5 G4*.5 G4*.5 F4*2 | " +
            "A4 A4*.5 C5*.5 Bb4*.5 A4*.5 G4*.5 A4*.5 Bb4 Bb4*.5 D5*.5 C5*.5 Bb4*.5 A4*.5 Bb4*.5 | C5*.5 Eb5*.5 D5*.5 D5*.5 C5*1.5 Bb4*.5 A4*.5 C5*.5 G4*.5 G4*.5 F4*2"),
    )
}
