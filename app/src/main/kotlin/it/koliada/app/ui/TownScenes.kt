package it.koliada.app.ui

import androidx.annotation.RawRes
import it.koliada.app.R
import it.koliada.app.data.TownPart

/*
 * The voices of the town and the children who come out to play. They take turns: a new scene when the app is opened, when
 * one comes back to the songs, and now and then while one stays there. Who sounds how loud is decided here; TownSound.kt plays it.
 */

internal const val RHYME_S = 7.2f

/** The sounds that go on by themselves. */
internal enum class Bed(@param:RawRes val sound: Int) {
    SQUARE(R.raw.town_square), CHILDREN(R.raw.town_children), CHOIR(R.raw.town_choir), FAR_CHOIR(R.raw.town_choir_far),
    BELLS(R.raw.town_bells), SLEIGH(R.raw.town_sleigh), STEPS(R.raw.town_steps);

    /** Whose volume it follows. These bells are those of the cathedral: [TownPart.BELLS] are the small ones of the houses. */
    val part get() = if (this == CHOIR || this == FAR_CHOIR) TownPart.VOICES else TownPart.NOISE
}

/** What is said, once, with how long it lasts. [text] is in Ukrainian and Italian; laughter has none. */
internal enum class Say(@param:RawRes val sound: Int, val seconds: Float, val text: Pair<String, String>? = null) {
    BORN(R.raw.say_born, 2.4f, "Христос народився!" to "Cristo è nato!"),
    PRAISE(R.raw.say_praise, 2f, "Славімо Його!" to "Lodiamolo!"),
    CHRISTMAS(R.raw.say_christmas, 2.4f, "З Різдвом Христовим!" to "Buon Natale!"),
    FEAST(R.raw.say_feast, 2f, "Веселих свят!" to "Buone feste!"),
    EVENING(R.raw.say_evening, 2f, "Добрий вечір!" to "Buonasera!"),
    KUTIA(R.raw.say_kutia, 2.2f, "Смачної куті!" to "Buona kutià!"),
    RHYME(R.raw.say_rhyme, RHYME_S),
    LAUGHTER(R.raw.say_laughter, 5f);

    val part get() = if (this == LAUGHTER) TownPart.NOISE else TownPart.VOICES
}

/** The rhyme of the children who go from door to door, with the second at which each line begins. */
internal val RHYME = listOf(
    0f to ("Коляд, коляд, колядниця," to "Koliàd, koliàd, canto di Natale,"),
    1.8f to ("добра з медом паляниця." to "buono è il pane col miele."),
    3.69f to ("А без меду не така," to "Senza miele non è uguale,"),
    5.28f to ("дайте, дядьку, п'ятака!" to "zio, ci dia una monetina!"),
)

/** The children who come out of the houses, or go back in. */
internal enum class Game { CHOIR, RING, SNOWBALLS }

/** A mood of the town: how loud each sound is, and which games go with it. */
internal enum class Scene(val games: List<Game>, val greetings: Boolean, vararg val mix: Pair<Bed, Float>) {
    TALK(Game.entries, true, Bed.SQUARE to .45f, Bed.CHILDREN to .45f, Bed.FAR_CHOIR to .6f, Bed.STEPS to .25f),
    MARKET(listOf(Game.RING, Game.SNOWBALLS), true, Bed.SQUARE to .85f, Bed.CHILDREN to .75f, Bed.STEPS to .2f),
    CAROL(listOf(Game.CHOIR), true, Bed.CHOIR to .8f, Bed.SQUARE to .15f, Bed.STEPS to .2f),
    QUIET(listOf(Game.CHOIR), false, Bed.BELLS to .5f, Bed.FAR_CHOIR to .45f, Bed.STEPS to .55f);

    fun loud(b: Bed) = mix.firstOrNull { it.first == b }?.second ?: 0f
}

/** Words over somebody's head. */
internal class Bubble(val text: Pair<String, String>, val x: Float, val y: Float, val life: Float) { var t = 0f }

/** One of the two who throw snowballs. */
internal class Thrower(val way: Int) { var arm = 0f; var hit = 0f }

/** How long a scene is heard, with its two fades, in seconds. The town then rests until the next one. */
internal const val SCENE_HEARD = 27f
