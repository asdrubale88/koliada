package it.koliada.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * The town in the snow: what is in it, how it moves and what a touch does. How it looks is in CityArt.kt.
 * Lengths are in dp, times in seconds. Heights go down from 0, over the tallest spire, to [STREET], where the houses
 * stand, and [CITY_FOOT], the near edge of the snow.
 */

internal const val STREET = 86f
internal const val CITY_FOOT = 108f

/** Where things on the snow in front of the houses stand. */
internal const val FRONT = 101f

/** The famous buildings, most of them from Lviv; the wooden church is from the Carpathians. */
internal enum class Kind(val width: Float, val top: Float, val middle: Float) {
    HOUSE(0f, 0f, 0f), DOMINICANS(52f, 26f, 26f), TOWN_HALL(46f, 2f, 22f), CATHEDRAL(48f, 8f, 26f), TOWER(21f, 10f, 10f),
    OPERA(120f, 14f, 60f), SAINT_GEORGE(68f, 12f, 34f), WOODEN_CHURCH(70f, 8f, 35f),
}

internal enum class Roof { GABLE, STEPS, MANSARD }

/** A window, from the left edge of its building. It flickers while [flicker] lasts. */
internal class Window(val x: Float, val y: Float, var on: Boolean, val shade: Int) {
    var level = if (on) 1f else 0f
    var flicker = 0f
    fun turn(v: Boolean) { if (on != v) { on = v; flicker = if (v) .45f else 0f } }
}

internal class Building(val kind: Kind, val x: Float, val width: Float, val windows: List<Window>, val eave: Float = 0f, val roof: Roof = Roof.GABLE, val color: Int = 0, val chimney: Boolean = false) {
    val middle = x + if (kind == Kind.HOUSE) width / 2 else kind.middle
    val top = if (kind == Kind.HOUSE) eave - 10 else kind.top
    val chimneyX = middle + 5
    /** What is drawn once and then only copied: see CityArt.kt. */
    var look: BuildingLook? = null
    /** How much it is stretched, as it hops. */
    var hop = 0f
    var hopSpeed = 0f
    var snow = 1f
    operator fun contains(at: Float) = at >= x && at < x + width
}

internal enum class Prop(val width: Float) { MARKET(92f), RINK(88f), SNOWMAN(26f), VERTEP(36f), DIDUKH(26f), CHOIR(52f), SNOWBALLS(66f) }

internal class Placed(val prop: Prop, val x: Float)

internal class Tree(val x: Float, val size: Float) { var shake = 0f }

/** Who comes to the door of a house. */
internal enum class Guest { CHILD, GRANDMOTHER, GOAT, SHEAF }

internal class Visit(val house: Building, val guest: Guest) { var t = 0f }

internal enum class Bit { SMOKE, SNOW, NOTE, HEART, BIRD, TREAT, SPARK, ANGEL, STAR }

/** Something small that lives [life] seconds. */
internal class Speck(val kind: Bit, var x: Float, var y: Float, var vx: Float, var vy: Float, val life: Float, val size: Float = 1f, val color: Int = 0) { var left = life }

internal class Gift(var x: Float, var y: Float, val color: Int) { var t = 0f }
internal class Snowball(val x0: Float, val y0: Float, val target: Building) { var t = 0f }
internal class Skater(var angle: Float, val pace: Float, val color: Int) { var twirl = 0f }
internal class Stall(val dx: Float, val color: Int) { var hop = 0f; var hopSpeed = 0f }
internal class Tram(var x: Float, val way: Int) { var bell = 0f }

/** Saint Nicholas. On the screen, not in the town: he passes in front of the moon. */
internal class Sled(var x: Float, val way: Int) { var t = 0f; var untilGift = .9f; var called = false; val y get() = 34 + sin(t * 1.6f) * 6 }

internal class Carollers(var x: Float) {
    var way = 1
    var goal: Float? = null
    var singing = 0f
    var step = 0f
    /** The goat of the group is dancing. */
    var dance = 0f
    var speed = 0f; private set
    /** Where each of them looks, from -1, left, to 1: the star bearer, the other two and the goat. */
    val face = FloatArray(4) { 1f }
    fun turning(i: Int) = abs(way - face[i]) > .05f

    /** Goes on their [way] at [pace]. To turn back they slow down, and go round one after the other, the star first. */
    fun walk(dt: Float, pace: Float) {
        for (i in face.indices) face[i] += (way - face[i]).coerceIn(-TURNS[i] * dt, TURNS[i] * dt)
        val wanted = way * pace * if (face[1] * way > 0) 1f else .25f
        speed += (wanted - speed).coerceIn(-90 * dt, 90 * dt)
        x += speed * dt
        step += (abs(speed) * .42f + if (turning(3)) 6f else 0f) * dt
    }

    /** Goes to [to], slowing down before it. True once there. */
    fun walkTo(dt: Float, to: Float, pace: Float): Boolean {
        val d = to - x
        if (abs(d) > 2) way = if (d < 0) -1 else 1
        walk(dt, minOf(pace, sqrt(90 * abs(d))))
        return abs(to - x) < 2 && abs(speed) < 20
    }

    /** How far each of them has got into a house, from 0 to 1. */
    val inside = FloatArray(4)

    /** In at the door, one after the other. True when they are all in. */
    fun goIn(dt: Float): Boolean {
        for (i in inside.indices) if (i == 0 || inside[i - 1] > .45f) inside[i] = minOf(1f, inside[i] + dt * 1.7f)
        step += 12 * dt
        return inside.all { it == 1f }
    }

    /** And out again, the star first. */
    fun comeOut(dt: Float): Boolean {
        for (i in inside.indices) if (i == 0 || inside[i - 1] < .55f) inside[i] = maxOf(0f, inside[i] - dt * 1.7f)
        step += 12 * dt
        return inside.all { it == 0f }
    }

    private companion object { val TURNS = floatArrayOf(2.6f, 2.1f, 1.75f, 1.5f) }
}

internal class Cat<H>(var house: H, var x: Float, var y: Float) {
    var way = 1
    var t = 0f
    var from: Pair<Float, Float>? = null
}

private const val TAU = 2 * PI.toFloat()

@Stable
internal class City(seed: Long = Random.nextLong()) {
    private var r = Random(seed)
    var width = 0f; private set
    var buildings = emptyList<Building>(); private set
    var props = emptyList<Placed>(); private set
    var firs = emptyList<Tree>(); private set
    /** The Christmas tree of the square. */
    var tree = Tree(0f, 1f); private set
    /** The points between which the strings of lights hang. */
    var cords = emptyList<Pair<Float, Float>>(); private set
    /** What is drawn between them. */
    var strings = emptyList<Path>()
    var hills = 0f; private set
    val specks = mutableListOf<Speck>()
    val gifts = mutableListOf<Gift>()
    val snowballs = mutableListOf<Snowball>()
    val visits = mutableListOf<Visit>()
    var skaters = emptyList<Skater>(); private set
    var stalls = emptyList<Stall>(); private set
    var carollers = Carollers(0f); private set
    lateinit var cat: Cat<Building>; private set
    var tram: Tram? = null; private set
    var sled: Sled? = null; private set
    var snowman = 3; private set
    var snowmanHop = 0f; private set
    var clock = 0f; private set
    private var clockSpeed = 0f
    var bell = 0f; private set
    var bellAngle = 0f; private set
    private var bellSpeed = 0f
    var domeLight = 0f; private set
    var swallow = 0f; private set
    var deer = 0f; private set
    /** The spider of the legend, that turned its web to gold on the tree of a poor family. */
    var spider = 0f; private set
    var treeLights = 0; private set
    var vertep = 0f; private set
    var sheaf = 0f; private set
    var shootingX = 0f; private set
    var shooting = 0f; private set
    // --- The scenes: see TownScenes.kt ---
    /**
     * The volumes are being chosen: the town goes on talking, with the scene that has both the noise and the choir, so that
     * there is always something to judge them by.
     */
    var tuning by mutableStateOf(false); private set
    var scene = Scene.entries.random(r); private set
    private val sceneBag = mutableListOf<Scene>()
    private var sceneAge = 0f
    private var untilScene = 0f
    /** Who is out to play now. */
    var games = emptySet<Game>(); private set
    /** How far out of the houses they have come, from 0 to 1. */
    val out = FloatArray(Game.entries.size)
    var ringAngle = 0f; private set
    private var ringPace = RING_PACE
    var ringFun = 0f; private set
    val throwers = listOf(Thrower(1), Thrower(-1))
    /** The snowball in the air, from 0 to 1, and who has thrown it. */
    var ball = -1f; private set
    var ballFrom = 0; private set
    private var untilBall = 1f
    val bubbles = mutableListOf<Bubble>()
    private var untilGreeting = 4f
    /** Nobody speaks over somebody else. */
    private var talking = 0f
    /** The choir, or the bells, asked for with a touch: for so many seconds they are heard well. */
    private var choirCloser = 0f
    private var bellsCloser = 0f
    /** Whether the scenes are heard by themselves, or only what is touched. */
    var talkative = true
    /** Says something, at so much from the left, -1, to the right, 1. */
    var onSay: (Say, Float) -> Unit = { _, _ -> }
    /** How loud the choir is right now, from 0 to 1, or below 0 when nothing is playing: then they sing for show. */
    var choirLoud: () -> Float = { -1f }
    private var sung = 0f
    /** How wide open the mouths of the choir are. */
    val mouths get() = sung

    /** Goes from 1 to 0 at each word of the song. */
    var beat = 0f; private set
    /** A song is on: the windows keep time instead of staying lit. */
    var dancing = false
    private var beats = 0
    var time = 0f; private set

    /** The left edge of what is seen. */
    var camera = 0f; private set
    private var cameraSpeed = 0f
    private var held = false
    var seen = 0f; private set

    private class Later(var t: Float, val run: () -> Unit)
    private val later = mutableListOf<Later>()
    private var untilSmoke = 0f
    private var untilWindow = 0f
    private var untilTram = 5f
    private var untilSled = 12f
    private var lastFrame = -1L
    private var left = 0f
    /** Whether the town still has to move after a touch, when it does not move by itself. */
    var awake by mutableStateOf(false); private set
    /** Changes when the people are to be drawn again: whoever draws them reads it. */
    var frames by mutableIntStateOf(0); private set
    /** The same, for the houses and the sky. */
    var backFrames by mutableIntStateOf(0); private set
    private var ticks = 0
    private var drawnAt = 0f

    /** Goes up with every new town. */
    var plan by mutableIntStateOf(0); private set

    init { build() }

    /** Another town, with everything in another place. */
    fun rebuild(seed: Long = Random.nextLong()) { r = Random(seed); build(); plan++; frames++; backFrames++ }

    private fun rnd(a: Float, b: Float) = a + (b - a) * r.nextFloat()
    private fun after(t: Float, run: () -> Unit) { later += Later(t, run) }

    // --- The plan of the town ---

    private fun build() {
        listOf(specks, gifts, snowballs, visits, later).forEach { it.clear() }
        tram = null; sled = null; untilTram = rnd(3f, 7f); untilSled = rnd(9f, 16f)
        snowman = 2 + r.nextInt(3); treeLights = r.nextInt(3)
        domeLight = 0f; swallow = 0f; deer = 0f; spider = 0f; vertep = 0f; sheaf = 0f; shooting = 0f; bell = 0f
        val built = mutableListOf<Building>()
        val woods = mutableListOf<Tree>()
        var x = 0f
        fun houses(n: Int) = repeat(n) { built += house(x); x += built.last().width }
        fun wood(n: Int) = repeat(n) { x += rnd(6f, 9f); woods += Tree(x, rnd(.75f, 1.05f)); x += rnd(4f, 6f) }
        val sights = Kind.entries.filter { it != Kind.HOUSE }.shuffled(r)
        // The square of the tree is about in the middle, where the town is seen first.
        val square = 3 + r.nextInt(2)
        houses(2 + r.nextInt(2))
        sights.forEachIndexed { i, kind ->
            if (i == square) { x += 15; tree = Tree(x, 1f); x += 15 }
            if (kind == Kind.WOODEN_CHURCH) wood(1 + r.nextInt(3))
            built += sight(kind, x)
            x += kind.width
            if (kind == Kind.WOODEN_CHURCH) wood(1 + r.nextInt(3))
            houses(1 + r.nextInt(3))
            if (r.nextInt(4) == 0) wood(1)
        }
        houses(1)
        width = x
        buildings = built
        bubbles.clear(); ball = -1f; talking = 0f; choirCloser = 0f; bellsCloser = 0f
        firs = woods
        hills = rnd(-200f, 200f)
        cords = buildList {
            for (b in built) if (b.kind != Kind.HOUSE) {
                val before = lastOrNull()
                // A long way to go: the string rests on the roof of a house.
                if (before != null && b.middle - before.first > 95) built.filter { it.kind == Kind.HOUSE && it.middle > before.first + 30 && it.middle < b.middle - 30 }.randomOrNull(r)?.let { add(it.middle to it.top - 1) }
                add(b.middle to b.top + 8)
            }
        }
        // Nothing tall in front of the tree, if it can be helped.
        var tries = 0
        do placeProps() while (++tries < 600 && props.any { abs(it.x - tree.x) < it.prop.width / 2 + if (tries < 500) RING_W + 4 else if (it.prop == Prop.RINK) 0f else 9f })
        strings = emptyList()
        stalls = listOf(Stall(-28f, 0), Stall(0f, 1), Stall(28f, 2)).shuffled(r).mapIndexed { i, s -> Stall(-28f + 28 * i, s.color) }
        skaters = List(3) { Skater(it * 2.1f + rnd(0f, .5f), rnd(.7f, 1.05f), it) }
        cat = built.filter { it.kind == Kind.HOUSE }.minBy { abs(it.middle - width / 2 - rnd(-90f, 90f)) }.let { Cat(it, it.middle, it.top) }
        carollers = Carollers(width / 2 - 230).apply { step = 0f }
        if (seen > 0) camera = start()
        cameraSpeed = 0f
        newScene()
        // At the opening they are already out.
        for (g in Game.entries) out[g.ordinal] = if (g in games) 1f else 0f
    }

    /** Another mood, never the same twice in a row: all of them have their turn before one comes back. */
    fun newScene() {
        if (tuning) scene = Scene.TALK else {
            if (sceneBag.isEmpty()) { sceneBag += Scene.entries.shuffled(r); if (sceneBag.first() == scene) sceneBag += sceneBag.removeAt(0) }
            scene = sceneBag.removeAt(0)
        }
        // One game that suits it, always, if possible where it is seen, and maybe others.
        val sure = scene.games.filter { seen == 0f || abs(place(it) - camera - seen / 2) < seen / 2 }.ifEmpty { scene.games }.random(r)
        games = Game.entries.filterTo(mutableSetOf()) { it == sure || it in scene.games && r.nextBoolean() }
        sceneAge = if (tuning) FADE_IN else 0f
        untilScene = rnd(34f, 42f)
        untilGreeting = rnd(3f, 5f)
    }

    fun tune(on: Boolean) {
        if (tuning == on) return
        tuning = on
        if (on) newScene()
    }

    /** A greeting from somebody who can be seen, to judge the volume of the voices. */
    fun sample() {
        talking = 0f
        bubbles.clear()
        buildings.filter { it.kind == Kind.HOUSE }.minByOrNull { abs(it.middle - camera - seen / 2) }?.let { light(it); greet(it.middle, it.top + 4) }
    }

    /** Whoever comes back to look finds the town talking, not in one of its rests. */
    fun wakeUp() { if (sceneAge > SCENE_HEARD - 5) newScene() }

    /** How much of the scene is heard now: it comes up, stays, and goes down. */
    private fun heard() = if (!talkative) 0f else (sceneAge / FADE_IN).coerceIn(0f, 1f) * ((SCENE_HEARD - sceneAge) / 5f).coerceIn(0f, 1f)

    /** Where on the screen something at [x] is heard, from -1, left, to 1. */
    private fun side(x: Float) = if (seen == 0f) 0f else ((x - camera - seen / 2) / (seen * .75f)).coerceIn(-.7f, .7f)

    private fun place(g: Game) = when (g) { Game.CHOIR -> choirX; Game.RING -> tree.x; Game.SNOWBALLS -> throwX }

    private fun place(b: Bed) = when (b) {
        Bed.SQUARE -> prop(Prop.MARKET)
        Bed.CHILDREN -> if (Game.RING in games) tree.x else prop(Prop.SNOWBALLS)
        Bed.CHOIR, Bed.FAR_CHOIR -> prop(Prop.CHOIR)
        Bed.BELLS -> buildings.first { it.kind == Kind.CATHEDRAL }.middle
        Bed.SLEIGH -> camera + (sled?.x ?: 0f)
        Bed.STEPS -> carollers.x
    }

    /** How loud each sound must be, and from which side: every thing sounds from its own place, softer when it is far. */
    fun hear(loud: FloatArray, sides: FloatArray) {
        for (b in Bed.entries) {
            val x = place(b)
            val far = abs(x - camera - seen / 2)
            var v = scene.loud(b) * heard() * (.35f + .65f * (1.25f - far / 380).coerceIn(0f, 1f))
            when (b) {
                Bed.SLEIGH -> v = if (sled?.let { talkative || it.called } == true) .5f * (1.2f - far / 280).coerceIn(0f, 1f) else 0f
                Bed.STEPS -> if (abs(carollers.speed) < 4) v = 0f
                Bed.CHOIR -> v = maxOf(v, .95f * (choirCloser / 1.5f).coerceIn(0f, 1f))
                Bed.FAR_CHOIR -> v *= 1 - (choirCloser / 1.5f).coerceIn(0f, 1f)
                Bed.BELLS -> v = maxOf(v, .6f * (bellsCloser / 2).coerceIn(0f, 1f))
                else -> Unit
            }
            if (talking > 0) v *= .6f
            loud[b.ordinal] = v
            sides[b.ordinal] = side(x)
        }
    }

    /** False if somebody is already speaking. */
    private fun say(what: Say, x: Float): Boolean {
        if (talking > 0) return false
        talking = what.seconds - .4f
        onSay(what, side(x))
        return true
    }

    /** Not [aloud], there are only the words in the bubble. */
    private fun greet(x: Float, y: Float, aloud: Boolean = true) {
        val what = GREETINGS.random(r)
        if (aloud && !say(what, x)) return
        bubbles += Bubble(what.text!!, x, y, 2.8f)
        // «Христос народився!» wants its answer, from the other side.
        if (what == Say.BORN) after(what.seconds) {
            val from = (x + if (x < camera + seen / 2) 165 else -165).coerceIn(camera + 60, maxOf(camera + 60, camera + seen - 60))
            if (!aloud || say(Say.PRAISE, from)) bubbles += Bubble(Say.PRAISE.text!!, from, minOf(y + 10, 66f), 2.6f)
        }
    }

    /** The carollers have stopped at a door: they say their rhyme. */
    private fun rhyme() {
        val c = carollers
        if (!say(Say.RHYME, c.x)) return
        c.singing = maxOf(c.singing, RHYME_S)
        RHYME.forEachIndexed { i, (at, words) -> after(at + .01f) { bubbles += Bubble(words, c.x, 66f, (RHYME.getOrNull(i + 1)?.first ?: RHYME_S) - at + .1f) } }
    }

    private fun moveChildren(dt: Float, alone: Boolean) {
        for (g in Game.entries) out[g.ordinal] = (out[g.ordinal] + if (g in games) dt / 2.6f else -dt / 2.6f).coerceIn(0f, 1f)
        talking = maxOf(0f, talking - dt)
        choirCloser = maxOf(0f, choirCloser - dt)
        bellsCloser = maxOf(0f, bellsCloser - dt)
        for (i in bubbles.indices.reversed()) { val b = bubbles[i]; b.t += dt; if (b.t > b.life) bubbles.removeAt(i) }
        ringFun = maxOf(0f, ringFun - dt)
        ringPace += ((if (ringFun > 0) 2.6f else RING_PACE) - ringPace) * dt * 2.5f
        if (alone || ringFun > 0) ringAngle += ringPace * dt
        val loud = choirLoud()
        val open = when {
            dancing -> beat
            loud >= 0 -> loud
            alone && (sceneAge < SCENE_HEARD || choirCloser > 0) -> .3f + .3f * sin(time * 5.2f) + .15f * sin(time * 12.7f)
            else -> 0f
        }
        sung += (open - sung) * (1 - exp(-dt * 18))
        if (sung > .1f && out[Game.CHOIR.ordinal] == 1f && r.nextFloat() < dt * 2.4f) note(prop(Prop.CHOIR) + rnd(-18f, 18f), 70f)
        for (k in throwers) { k.arm = maxOf(0f, k.arm - dt); k.hit = maxOf(0f, k.hit - dt) }
        val x = prop(Prop.SNOWBALLS)
        if (ball >= 0) {
            ball += dt / .75f
            if (ball >= 1) { ball = -1f; val to = throwers[1 - ballFrom]; to.hit = .5f; puff(x - to.way * THROW, 88f, 7) }
        } else if (out[Game.SNOWBALLS.ordinal] == 1f && alone) {
            untilBall -= dt
            if (untilBall < 0) { untilBall = rnd(.5f, 1.8f); ballFrom = 1 - ballFrom; throwers[ballFrom].arm = .35f; ball = 0f }
        }
        if (!alone || seen == 0f) return
        // Behind the text of a song nothing changes: this is for whoever is looking at the town.
        if (!watched) return
        if (!tuning) { sceneAge += dt; untilScene -= dt }
        if (untilScene < 0) newScene()
        if (!scene.greetings || sceneAge > SCENE_HEARD - 6) return
        untilGreeting -= dt
        if (untilGreeting > 0) return
        untilGreeting = rnd(6.5f, 9f)
        buildings.filter { it.kind == Kind.HOUSE && it.middle > camera + 40 && it.middle < camera + seen - 40 }.randomOrNull(r)?.let { light(it); greet(it.middle, it.top + 4, aloud = talkative) }
    }

    /** Whether the town is on the screen with nothing in front of it, and no song is on. */
    var watched = true

    private fun house(x: Float): Building {
        val w = rnd(23f, 31f)
        val eave = rnd(57f, 68f)
        val columns = if (w > 28) 3 else 2
        val windows = buildList {
            var y = eave + 4
            while (y < 78) {
                for (c in 0 until columns) {
                    val wx = w * (c + 1) / (columns + 1) - 1.6f
                    // The door is in the middle of the ground floor.
                    if (r.nextFloat() < .85f && !(y > 71 && abs(wx + 1.6f - w / 2) < 4.5f)) add(Window(wx, y, r.nextFloat() < .55f, r.nextInt(4)))
                }
                y += 8.5f
            }
        }
        return Building(Kind.HOUSE, x, w, windows, eave, Roof.entries.random(r), r.nextInt(HOUSE_COLORS), r.nextFloat() < .7f)
    }

    private fun sight(kind: Kind, x: Float) = Building(kind, x, kind.width, SIGHT_WINDOWS.getValue(kind).map { (wx, wy) -> Window(wx.toFloat(), wy.toFloat(), r.nextFloat() < .55f, r.nextInt(4)) })

    /** Two or three of them are in the middle, where the town is seen first; the others wait for whoever takes a walk. */
    private fun placeProps() {
        val all = Prop.entries.shuffled(r)
        // The choir is always where it is seen at the opening.
        val near = mutableListOf(Prop.CHOIR)
        for (p in all - Prop.CHOIR) if (near.size < 3 && near.sumOf { it.width.toDouble() } + p.width < 240) near += p
        val out = mutableListOf<Placed>()
        val room = 330f - near.sumOf { it.width.toDouble() }.toFloat()
        var x = (width - 330) / 2
        near.shuffle(r)
        near.forEach { p ->
            x += rnd(0f, room / near.size)
            out += Placed(p, x + p.width / 2)
            x += p.width
        }
        val left = mutableListOf<Prop>()
        val right = mutableListOf<Prop>()
        (all - near.toSet()).forEachIndexed { i, p -> if ((i + if (hills > 0) 1 else 0) % 2 == 0) left += p else right += p }
        fun fill(list: List<Prop>, from: Float, to: Float) {
            if (list.isEmpty()) return
            val each = (to - from) / list.size
            list.forEachIndexed { i, p -> out += Placed(p, from + each * i + rnd(p.width / 2, each - p.width / 2)) }
        }
        fill(left, 12f, (width - 330) / 2 - 6)
        fill(right, (width + 330) / 2 + 6, width - 12)
        props = out.sortedBy { it.x }
    }

    val choirX get() = prop(Prop.CHOIR)
    val throwX get() = prop(Prop.SNOWBALLS)

    private fun prop(p: Prop) = props.first { it.prop == p }.x

    // --- What moves ---

    /** The middle of the town, or a little to a side for the tree to be seen. */
    private fun start() = ((width - seen) / 2).coerceIn(tree.x - seen + 30, tree.x - 30)

    /** The room there is for the town. The first time it is known, the middle of the town is shown. */
    fun show(w: Float) {
        val first = seen == 0f
        seen = w
        if (first) camera = start()
    }

    /** Moves on by [dt] at the frame [at]. While a screen gives way to another two views show the same town: only one of them moves it.
     * [behindText]: in a song the houses hop at every word, and half of the frames are enough for them there, unless somebody is playing with the town. */
    fun frame(dt: Float, alone: Boolean, at: Long, behindText: Boolean = false) {
        if (at == lastFrame) return
        lastFrame = at
        val touched = awake
        step(dt.coerceAtMost(.06f), alone)
        frames++
        // Lights that breathe do not need as many frames as what moves.
        ticks++
        val every = when {
            touched || camera != drawnAt -> 1
            buildings.any { abs(it.hopSpeed) > HOP_SEEN } || !behindText && sled != null -> if (behindText) 2 else 1
            else -> if (behindText) 4 else 3
        }
        if (ticks % every == 0) backFrames++
        drawnAt = camera
    }

    /** [alone]: it moves by itself; otherwise only what a touch has set off. */
    fun step(dt: Float, alone: Boolean = true) {
        time += dt
        left -= dt
        if (left <= 0 && talking <= 0 && choirCloser <= 0 && bellsCloser <= 0 && bubbles.isEmpty()) awake = false
        beat = (beat - dt * 3).coerceAtLeast(0f)
        // Anything here may add to the lists: it goes at the end of them.
        for (i in later.indices.reversed()) { val l = later[i]; l.t -= dt; if (l.t <= 0) { later.removeAt(i); l.run() } }
        moveCamera(dt)
        moveHouses(dt, alone)
        moveSpecks(dt)
        movePeople(dt, alone)
        moveChildren(dt, alone)
        moveSky(dt, alone)
    }

    private fun moveCamera(dt: Float) {
        if (held || seen == 0f) return
        camera += cameraSpeed * dt
        cameraSpeed *= exp(-dt * 3)
        val last = (width - seen).coerceAtLeast(0f)
        if (camera < 0) camera += -camera * minOf(1f, dt * 9)
        if (camera > last) camera += (last - camera) * minOf(1f, dt * 9)
    }

    private fun moveHouses(dt: Float, alone: Boolean) {
        for (b in buildings) {
            b.hopSpeed += (-210 * b.hop - 9 * b.hopSpeed) * dt
            b.hop += b.hopSpeed * dt
            b.snow = minOf(1f, b.snow + dt * .16f)
            for (w in b.windows) {
                w.flicker = maxOf(0f, w.flicker - dt)
                val lit = if (!w.on) 0f else if (w.flicker > 0 && sin(w.flicker * 55) > .1f) .25f else 1f
                w.level += (lit - w.level) * (1 - exp(-dt * if (w.flicker > 0) 40 else 9))
            }
        }
        for (s in stalls) { s.hopSpeed += (-190 * s.hop - 8 * s.hopSpeed) * dt; s.hop += s.hopSpeed * dt }
        clockSpeed -= clockSpeed * dt * 1.1f
        clock += (clockSpeed + .12f) * dt
        bell = maxOf(0f, bell - dt)
        bellSpeed += (-60 * bellAngle - 1.1f * bellSpeed) * dt
        bellAngle += bellSpeed * dt
        domeLight = maxOf(0f, domeLight - dt)
        swallow = maxOf(0f, swallow - dt)
        deer = maxOf(0f, deer - dt)
        spider = maxOf(0f, spider - dt)
        vertep = maxOf(0f, vertep - dt)
        sheaf = maxOf(0f, sheaf - dt)
        snowmanHop = maxOf(0f, snowmanHop - dt)
        tree.shake = maxOf(0f, tree.shake - dt)
        firs.forEach { it.shake = maxOf(0f, it.shake - dt) }
        if (!alone) return
        untilWindow -= dt
        if (untilWindow < 0) {
            untilWindow = rnd(.25f, .7f)
            val b = buildings.random(r)
            val lit = buildings.sumOf { h -> h.windows.count { it.on } }.toFloat() / buildings.sumOf { it.windows.size }
            // Now and then somebody goes to bed, or comes home.
            if (r.nextInt(8) == 0) { val on = b.windows.none { it.on }; b.windows.forEachIndexed { i, w -> after(i * .17f) { w.turn(on) } } }
            else b.windows.randomOrNull(r)?.let { it.turn(if (lit < .5f) true else if (lit > .75f) false else !it.on) }
        }
        untilSmoke -= dt
        if (untilSmoke < 0) {
            untilSmoke = .16f
            val b = buildings.random(r)
            if (b.chimney && near(b.middle) && b.windows.any { it.on }) smoke(b.chimneyX, b.top + 1)
            if (r.nextInt(3) == 0) smoke(prop(Prop.MARKET) + stalls.random(r).dx + 4, 78f, .8f)
        }
    }

    private fun near(x: Float) = x > camera - 60 && x < camera + seen + 60

    private fun moveSpecks(dt: Float) {
        for (i in specks.indices.reversed()) {
            val p = specks[i]
            p.left -= dt
            if (p.left <= 0) { specks.removeAt(i); continue }
            when (p.kind) {
                Bit.SNOW -> { p.vy += 70 * dt; if (p.y > FRONT) { p.vy = 0f; p.vx = 0f } }
                Bit.BIRD -> p.vy += (-8 - p.vy) * dt
                Bit.NOTE, Bit.HEART -> p.vx += sin(p.left * 7) * 30 * dt
                Bit.TREAT -> p.vy += 54 * dt
                else -> Unit
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
        for (i in visits.indices.reversed()) { val v = visits[i]; v.t += dt; if (v.t > VISIT_S) visits.removeAt(i) }
        for (i in snowballs.indices.reversed()) {
            val p = snowballs[i]
            p.t += dt / .6f
            if (p.t < 1) continue
            snowballs.removeAt(i)
            p.target.hopSpeed += 3
            shed(p.target)
            p.target.windows.forEach { it.turn(true) }
        }
        for (i in gifts.indices.reversed()) {
            val g = gifts[i]
            g.t += dt
            g.y += 22 * dt
            g.x += sin(g.t * 2.4f) * 7 * dt
            val b = buildings.find { g.x in it }
            if (g.y < (b?.top?.minus(2) ?: STREET)) continue
            gifts.removeAt(i)
            b?.let { it.hopSpeed += 2.4f; it.windows.forEachIndexed { j, w -> after(j * .09f) { w.turn(true) } } }
            repeat(4) { heart(g.x, g.y, .7f) }
        }
    }

    private fun movePeople(dt: Float, alone: Boolean) {
        for (s in skaters) { s.twirl = maxOf(0f, s.twirl - dt); s.angle += s.pace * dt * if (s.twirl > 0) .25f else 1f }
        cat.t += dt
        val from = cat.from
        if (from != null) {
            val k = (cat.t / .75f).coerceAtMost(1f)
            cat.x = from.first + (cat.house.middle - from.first) * k
            cat.y = from.second + (cat.house.top - from.second) * k - 21 * 4 * k * (1 - k)
            if (k >= 1) { cat.from = null; cat.t = 0f; cat.house.hopSpeed += 1.5f; shed(cat.house) }
        } else {
            cat.x = cat.house.middle
            cat.y = cat.house.top
            if (cat.t > 7 && alone) leap()
        }
        val t = tram
        if (t == null) { if (alone) { untilTram -= dt; if (untilTram < 0) { val way = if (r.nextBoolean()) 1 else -1; tram = Tram(if (way > 0) camera - 60 else camera + seen + 60, way) } } }
        else {
            t.x += t.way * 34 * dt * if (t.bell > 0) .25f else 1f
            t.bell = maxOf(0f, t.bell - dt)
            if (t.x < camera - 90 || t.x > camera + seen + 90) { tram = null; untilTram = rnd(8f, 14f) }
        }
        val c = carollers
        c.dance = maxOf(0f, c.dance - dt)
        if (c.singing > 0) {
            c.singing -= dt
            if (r.nextFloat() < dt * 4) note(c.x + rnd(-22f, 22f), 74f)
            buildings.find { c.x in it }?.windows?.forEach { it.turn(true) }
            if (c.singing <= 0) c.goal = null
            c.walk(dt, 0f)
        } else {
            val goal = c.goal
            if (goal == null) c.walk(dt, if (alone) 13f else 0f)
            else if (c.walkTo(dt, goal, 46f)) { c.singing = 3.6f; buildings.find { c.x in it }?.let { it.hopSpeed += 2 }; if (watched) rhyme() }
            // They stay about where the person is looking.
            if (c.goal == null) { if (c.x > minOf(width - 24, camera + seen + 45)) c.way = -1; if (c.x < maxOf(24f, camera - 45)) c.way = 1 }
            if (abs(c.speed) > 1) buildings.find { c.x + c.way * 10 in it }?.windows?.forEach { if (!it.on && r.nextFloat() < dt * 5) it.turn(true) }
        }
    }

    private fun moveSky(dt: Float, alone: Boolean) {
        shooting = maxOf(0f, shooting - dt)
        val s = sled
        if (s == null) { if (alone) { untilSled -= dt; if (untilSled < 0) callSled() }; return }
        s.t += dt
        s.x += s.way * 88 * dt
        s.untilGift -= dt
        if (s.untilGift < 0) { s.untilGift = .75f; gifts += Gift(s.x + camera, giftsFrom, r.nextInt(3)) }
        if (s.x < -80 || s.x > seen + 80) { sled = null; untilSled = rnd(25f, 40f) }
    }

    /** Where the sled is, seen from the town: it depends on how much sky there is. Without sky there is no sled. */
    private var giftsFrom = -44f

    fun sky(height: Float) { giftsFrom = 42 - height }

    // --- Small things ---

    private fun smoke(x: Float, y: Float, size: Float = 1f) { specks += Speck(Bit.SMOKE, x, y, rnd(1f, 4f), rnd(-9f, -6f), 3f, size) }
    private fun note(x: Float, y: Float) { specks += Speck(Bit.NOTE, x, y, rnd(-7f, 7f), rnd(-20f, -13f), 1.8f, rnd(.8f, 1.2f), r.nextInt(3)) }
    private fun heart(x: Float, y: Float, size: Float = 1f) { specks += Speck(Bit.HEART, x, y, rnd(-10f, 10f), rnd(-19f, -11f), 1.7f, size * rnd(.8f, 1.2f), r.nextInt(3)) }
    private fun puff(x: Float, y: Float, n: Int = 6) = repeat(n) { specks += Speck(Bit.SNOW, x + rnd(-7f, 7f), y, rnd(-18f, 18f), rnd(-30f, -8f), .8f, 1.4f) }
    private fun gold(x: Float, y: Float, n: Int) = repeat(n) { val a = rnd(0f, TAU); specks += Speck(Bit.SPARK, x, y, cos(a) * rnd(8f, 26f), sin(a) * rnd(8f, 26f) - 6, rnd(.8f, 1.6f), rnd(1.6f, 3f), r.nextInt(2)) }
    private fun bird(x: Float, y: Float, color: Int) { specks += Speck(Bit.BIRD, x + rnd(-4f, 4f), y + rnd(0f, 6f), rnd(14f, 46f) * if (r.nextInt(3) > 0) -1 else 1, rnd(-15f, -5f), 3.6f, rnd(0f, TAU), color) }

    /** The snow slides off its roof. */
    private fun shed(b: Building) {
        if (b.snow < .7f) return
        b.snow = 0f
        repeat(12) { specks += Speck(Bit.SNOW, b.x + rnd(1f, b.width - 1), b.top + rnd(0f, 8f), rnd(-9f, 9f), rnd(-22f, 2f), 1.3f, rnd(1f, 2.2f)) }
    }

    private fun leap() {
        val h = buildings.filter { it.kind == Kind.HOUSE && it !== cat.house && abs(it.middle - cat.house.middle) < 130 }.randomOrNull(r) ?: return
        cat.from = cat.x to cat.y
        cat.way = if (h.middle > cat.x) 1 else -1
        cat.house = h
        cat.t = 0f
    }

    private fun callSled() { if (sled == null) { val way = if (r.nextBoolean()) 1 else -1; sled = Sled(if (way > 0) -55f else seen + 55, way) } }

    /** A word of the song has begun: every other house hops, all the more with the [last] one of a line. */
    fun beat(last: Boolean) {
        // Nothing would let it out.
        if (!dancing) return
        beat = 1f
        beats++
        buildings.forEachIndexed { i, b -> if ((i + beats) % 2 == 0) b.hopSpeed += if (last) 3.4f else 2f }
        if (last && carollers.singing <= 0) note(carollers.x, 72f)
        if (last) stalls.forEach { it.hopSpeed += 2f }
    }

    // --- Fingers ---

    private fun wake(seconds: Float) { left = seconds; awake = true }

    fun hold() { held = true; cameraSpeed = 0f }
    fun pull(dx: Float) { camera -= dx; frames++; backFrames++ }
    fun release(speed: Float) { held = false; cameraSpeed = -speed.coerceIn(-1400f, 1400f); wake(4f) }

    /** A touch on the moon, or on the sky around it. */
    fun tapMoon() { wake(7f); callSled(); sled?.called = true }

    /** A touch at [x] of what is seen and at height [y]. False if there is nothing there. */
    fun tap(x: Float, y: Float): Boolean {
        val at = x + camera
        wake(5f)
        val done = tapFront(at, y) || tapBuildings(at, y)
        if (!done && y in STREET..CITY_FOOT) { carollers.goal = at.coerceIn(24f, width - 24); carollers.singing = 0f; return true }
        if (!done && y < STREET) { shooting = SHOOTING_S; shootingX = at - 60 }
        return done
    }

    private fun tapFront(at: Float, y: Float): Boolean {
        val c = carollers
        if (abs(at - c.x) < 26 && y > 76) {
            // The goat of the carollers dances, falls and gets up again, as in the old play.
            c.singing = maxOf(c.singing, 3.6f)
            c.dance = 3.2f
            if (watched) rhyme()
            repeat(3) { after(it * .5f) { heart(c.x - 19 * c.way, 80f) } }
            return true
        }
        for (p in props) if (abs(at - p.x) < p.prop.width / 2 && y > if (p.prop == Prop.RINK) 88 else 72) { play(p, at); return true }
        tram?.let { if (abs(at - it.x) < 28 && y > 66) { it.bell = 1.4f; repeat(2) { i -> after(i * .3f) { note(at, 68f) } }; return true } }
        if (cat.from == null && hypot(at - cat.x, y - cat.y + 6) < 13) { repeat(2) { heart(cat.x, cat.y - 12) }; after(.45f) { leap() }; return true }
        if (out[Game.RING.ordinal] == 1f && abs(at - tree.x) < RING_W + 5 && y > STREET - 6) { ringFun = 4f; say(Say.LAUGHTER, tree.x); repeat(2) { heart(tree.x + rnd(-20f, 20f), 80f) }; return true }
        if (abs(at - tree.x) < 12 && y in 44f..STREET + 2) { treeLights = (treeLights + 1) % 3; tree.shake = 1f; spider = SPIDER_S; gold(tree.x, 62f, 12); return true }
        firs.find { abs(at - it.x) < 9 && y > 86 - 44 * it.size }?.let { f ->
            f.shake = .7f
            puff(f.x, 62f, 9)
            repeat(2) { bird(f.x, 58f, 1) }
            return true
        }
        return false
    }

    private fun play(p: Placed, at: Float) {
        when (p.prop) {
            Prop.SNOWMAN -> {
                snowmanHop = .5f
                puff(p.x, 97f)
                if (snowman < 4) snowman++
                else buildings.filter { it.kind == Kind.HOUSE && abs(it.middle - p.x) in 20f..150f }.randomOrNull(r)?.let { snowballs += Snowball(p.x + 6, 86f, it) }
            }
            Prop.RINK -> { skaters.forEach { it.twirl = 1.5f }; say(Say.LAUGHTER, p.x); heart(p.x, 82f); after(.5f) { heart(p.x + 8, 84f) } }
            Prop.MARKET -> {
                val s = stalls.minBy { abs(p.x + it.dx - at) }
                s.hopSpeed += 4
                repeat(4) { i -> after(i * .09f) { specks += Speck(Bit.TREAT, p.x + s.dx + rnd(-6f, 6f), 80f, rnd(-12f, 12f), rnd(-46f, -34f), 1.5f, rnd(-1f, 1f), (s.color + i) % 4) } }
            }
            Prop.VERTEP -> { vertep = VERTEP_S; repeat(3) { after(.6f + it * .5f) { note(p.x + rnd(-8f, 8f), 72f) } } }
            // If they are at home, a touch calls them out.
            Prop.CHOIR -> { games = games + Game.CHOIR; choirCloser = 14f; repeat(3) { after(it * .4f) { note(p.x + rnd(-18f, 18f), 70f) } } }
            Prop.SNOWBALLS -> { games = games + Game.SNOWBALLS; untilBall = 0f; say(Say.LAUGHTER, p.x); puff(p.x, 96f) }
            Prop.DIDUKH -> { sheaf = 1.6f; gold(p.x, 84f, 14); repeat(3) { bird(p.x, 80f, 2) } }
        }
    }

    private fun tapBuildings(at: Float, y: Float): Boolean {
        val b = buildings.find { at in it }?.takeIf { y >= it.top - 3 && y < STREET + 2 } ?: return false
        b.hopSpeed += 3.4f
        when (b.kind) {
            Kind.HOUSE -> { open(b); if (watched) greet(b.middle, b.top + 4) }
            Kind.TOWN_HALL -> {
                clockSpeed = 26f
                bell = 1.6f
                buildings.forEach { h -> if (near(h.middle)) h.windows.forEach { w -> after(abs(h.x + w.x - b.middle) * .007f) { w.turn(true) } } }
            }
            Kind.DOMINICANS -> { domeLight = DOME_S; light(b); specks += Speck(Bit.ANGEL, b.middle, 26f, 0f, -11f, 3.4f) }
            Kind.CATHEDRAL -> { bellSpeed += 9; bellsCloser = 7f; light(b); repeat(5) { after(it * .26f) { note(b.middle, 22f) } } }
            Kind.TOWER -> { b.windows.forEach { it.turn(!it.on) }; repeat(7) { bird(b.middle, 18f, 0) } }
            // «Щедрик» is about a swallow that flies into the house.
            Kind.OPERA -> { swallow = SWALLOW_S; light(b); repeat(8) { after(it * .3f) { note(b.middle + rnd(-22f, 22f), 38f) } } }
            Kind.SAINT_GEORGE -> { light(b); bellsCloser = 7f; specks += Speck(Bit.STAR, b.middle, 14f, 0f, -9f, 3.4f); gold(b.middle, 8f, 10) }
            Kind.WOODEN_CHURCH -> { deer = DEER_S; bellsCloser = 7f; light(b); shed(b) }
        }
        return true
    }

    private fun light(b: Building) = b.windows.forEachIndexed { i, w -> after(i * .06f) { w.turn(true) } }

    /** Somebody comes to the door, and the snow slides off the roof or the chimney smokes little hearts. */
    private fun open(b: Building) {
        light(b)
        if (visits.none { it.house === b }) visits += Visit(b, Guest.entries.random(r))
        if (r.nextBoolean()) shed(b)
        else repeat(4) { after(it * .3f) { heart(if (b.chimney) b.chimneyX else b.middle, b.top - 2) } }
    }

    internal companion object {
        const val HOUSE_COLORS = 7
        const val RING_PACE = .8f
        /** Half the width of the ring of children around the tree, and how far from the middle those with the snowballs stand. */
        const val RING_W = 25f
        const val THROW = 25f
        /** Seconds for a scene to be heard in full. */
        private const val FADE_IN = 2.2f
        private val GREETINGS = listOf(Say.BORN, Say.BORN, Say.CHRISTMAS, Say.FEAST, Say.EVENING, Say.KUTIA)
        /** Slower than this, a house moves by less than half a pixel in a frame. */
        const val HOP_SEEN = .2f
        const val VISIT_S = 3.2f
        const val SPIDER_S = 3.6f
        const val VERTEP_S = 4.5f
        const val DOME_S = 2.6f
        const val SWALLOW_S = 4f
        const val DEER_S = 4f
        const val SHOOTING_S = 1.1f

        /** The windows of the famous buildings, from their left edge. */
        val SIGHT_WINDOWS: Map<Kind, List<Pair<Int, Int>>> = mapOf(
            Kind.DOMINICANS to listOf(14 to 60, 20 to 60, 28 to 60, 35 to 60, 17 to 71, 32 to 71),
            Kind.TOWN_HALL to listOf(17 to 40, 24 to 40, 17 to 51, 24 to 51, 6 to 66, 20 to 66, 35 to 66, 6 to 75, 35 to 75),
            Kind.CATHEDRAL to listOf(24 to 34, 8 to 63, 22 to 62, 29 to 62, 40 to 63, 15 to 73, 33 to 73),
            Kind.TOWER to listOf(8 to 42, 8 to 54, 8 to 66),
            Kind.OPERA to listOf(7 to 60, 7 to 72, 18 to 60, 18 to 72, 40 to 62, 49 to 62, 58 to 62, 67 to 62, 76 to 62, 40 to 74, 49 to 74, 67 to 74, 76 to 74, 99 to 60, 99 to 72, 110 to 60, 110 to 72),
            Kind.SAINT_GEORGE to listOf(11 to 46, 11 to 66, 19 to 66, 30 to 38, 37 to 38, 29 to 56, 37 to 56, 29 to 70, 37 to 70, 54 to 46, 47 to 66, 55 to 66),
            Kind.WOODEN_CHURCH to listOf(11 to 60, 11 to 72, 28 to 50, 39 to 50, 28 to 68, 39 to 68, 56 to 60, 56 to 72),
        )
    }
}
