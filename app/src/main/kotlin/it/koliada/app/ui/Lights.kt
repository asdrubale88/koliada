package it.koliada.app.ui

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import it.koliada.app.R
import it.koliada.app.data.Decor
import it.koliada.app.data.Lights
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** The sets of decorations whose garland has lights. The others have straw or cut paper. */
internal val Decor.hasLights get() = this == Decor.NOTTE || this == Decor.STELLA

/** From one knot of the cord to the next, in dp, and how low the cord hangs in between. */
private const val SWAG = 86f
private const val SAG = 13f
private const val CORD_Y = 4f

/** How fast a wave of light set off by a touch runs along the cord, in dp per second. */
private const val WAVE = 230f

/** One light of the garland. Positions are in dp: [x] on the cord, [dx] and [dy] away from it while it flies. */
internal class Bulb(val swag: Int, val along: Float, val x: Float, var color: Int, r: Random) {
    /** How bright it is: 1 is fully lit, and just after lighting up it can be a little more. */
    var level = 1f
    var pop = 0f
    var popSpeed = 0f
    var flying = false
    var flight = 0f
    var dx = 0f
    var dy = 0f
    var vx = 0f
    var vy = 0f
    val phase = r.nextFloat() * 2 * PI.toFloat()
}

/** A word being sung, or a finger, comes to the garland through here. */
@Stable
internal class LightsMotion(private val r: Random = Random(7)) {
    var bulbs = emptyList<Bulb>()
        private set
    private var sag = FloatArray(0)
    private var sagSpeed = FloatArray(0)
    private var width = 0f
    var left = 0f
        private set
    private class Wave(val x: Float) { var t = 0f; val met = mutableSetOf<Bulb>() }
    private val waves = mutableListOf<Wave>()
    private var time = 0f
    private var flash = 0f
    private var nextBulb = 0
    private var untilFlight = 2f
    /** Changes at every frame: whoever draws reads it. */
    var frames by mutableIntStateOf(0)
        private set

    fun layout(w: Float) {
        if (w == width || w <= 0) return
        width = w
        // An odd number of swags, so that no ornament ends up cut by the edges of a phone.
        val n = ceil(w / SWAG).toInt() or 1
        left = (w - n * SWAG) / 2
        sag = FloatArray(n)
        sagSpeed = FloatArray(n)
        waves.clear()
        nextBulb = 0
        bulbs = List(n * 3) { i -> val f = ALONG[i % 3]; Bulb(i / 3, f, left + SWAG * (i / 3 + f), (i / 3 + i % 3) % 3, r) }
    }

    private val seen get() = bulbs.filter { it.x > 2 && it.x < width - 2 }

    fun lowest(swag: Int) = CORD_Y + 2 * (SAG + sag[swag])
    fun y(b: Bulb) = CORD_Y + 4 * b.along * (1 - b.along) * (SAG + sag[b.swag])

    /** A word has begun: the next light comes on. With the [last] one of a line they all flash. */
    fun word(last: Boolean) {
        val all = seen
        if (all.isEmpty()) return
        val b = all[nextBulb++ % all.size]
        b.level = 1.4f
        b.popSpeed += 7
        sagSpeed[b.swag] += 35f
        if (last) flash = 1f
    }

    fun nearest(x: Float): Bulb? = seen.minByOrNull { abs(it.x - x) }

    /** A finger on [b]; [sliding] when it comes from another light. */
    fun touch(b: Bulb, kind: Lights, sliding: Boolean) {
        val k = if (sliding) .6f else 1f
        b.popSpeed += 9 * k
        sagSpeed[b.swag] += 70 * k
        when (kind) {
            Lights.WORDS -> b.level = 1.3f
            Lights.TRAIL -> if (!sliding || waves.isEmpty()) waves += Wave(b.x)
            Lights.FIREFLIES -> for (q in bulbs) {
                val near = exp(-abs(q.x - b.x) / if (sliding) 30 else 150)
                if (near > .1f) {
                    q.flying = true
                    q.flight = 1.2f + 1.4f * r.nextFloat()
                    q.vx += (if (q.x >= b.x) 1 else -1) * (60 + 130 * r.nextFloat()) * near
                    q.vy += (120 + 210 * r.nextFloat()) * near
                }
            }
        }
    }

    /** All lit and in their places, as when nothing moves. */
    fun still() {
        waves.clear()
        flash = 0f
        sag.fill(0f)
        sagSpeed.fill(0f)
        for (b in bulbs) { b.level = 1f; b.pop = 0f; b.popSpeed = 0f; b.flying = false; b.dx = 0f; b.dy = 0f; b.vx = 0f; b.vy = 0f }
        frames++
    }

    fun frame(dt: Float, kind: Lights) {
        time += dt
        for (i in sag.indices) { sagSpeed[i] += (-190 * sag[i] - 5 * sagSpeed[i]) * dt; sag[i] += sagSpeed[i] * dt }
        flash = (flash - dt * 1.3f).coerceAtLeast(0f)
        waves.forEach { it.t += dt }
        waves.removeAll { it.t * WAVE > width + 200 }
        if (kind == Lights.FIREFLIES) {
            untilFlight -= dt
            if (untilFlight < 0) {
                untilFlight = 1.6f + 1.6f * r.nextFloat()
                seen.randomOrNull(r)?.let { it.flying = true; it.flight = 4 + 3 * r.nextFloat(); it.vy += 50; sagSpeed[it.swag] += 28f }
            }
        }
        bulbs.forEachIndexed { i, b ->
            b.popSpeed += (-160 * b.pop - 9 * b.popSpeed) * dt
            b.pop += b.popSpeed * dt
            var to = .3f
            var pace = 9f
            when (kind) {
                Lights.WORDS -> {
                    to = maxOf(.3f + .1f * sin(time * 1.4f + i * .5f), flash * 1.2f)
                    pace = if (flash > 0) 20f else 1.3f
                }
                Lights.TRAIL -> {
                    for (start in TRAILS) {
                        val behind = ((time * .2f + start) % 1) * (width + 200) - 60 - b.x
                        to = maxOf(to, if (behind >= 0) exp(-behind / 42) else 1 + behind / 16)
                    }
                    for (w in waves) {
                        val behind = w.t * WAVE - abs(b.x - w.x)
                        if (behind <= 0) continue
                        if (w.met.add(b)) { b.color = (b.color + 1) % LIGHTS.size; b.popSpeed += 5 }
                        to = maxOf(to, 1.2f * exp(-behind / 50))
                    }
                    pace = 22f
                }
                Lights.FIREFLIES -> to = .62f + .38f * sin(time * 1.7f + b.phase) * sin(time * .63f + b.phase * 2)
            }
            b.level += (to - b.level) * (1 - exp(-dt * pace))
            if (b.flying) fly(b, dt, kind)
        }
        frames++
    }

    private fun fly(b: Bulb, dt: Float, kind: Lights) {
        b.flight = if (kind == Lights.FIREFLIES) b.flight - dt else 0f
        if (b.flight > 0) {
            // It wanders under the garland, about the middle of the screen.
            b.vx += (sin(time * 2.3f + b.phase) * 130 - (b.x + b.dx - width / 2) * .5f - b.vx * .8f) * dt
            b.vy += (cos(time * 1.9f + b.phase * 3) * 120 - (b.dy - 120) * .7f - b.vy * .8f) * dt
        } else {
            b.vx += (-26 * b.dx - 7 * b.vx) * dt
            b.vy += (-26 * b.dy - 7 * b.vy) * dt
            if (hypot(b.dx, b.dy) < .6f && hypot(b.vx, b.vy) < 8) {
                b.flying = false; b.dx = 0f; b.dy = 0f; b.vx = 0f; b.vy = 0f
                sagSpeed[b.swag] += 35f
            }
        }
        b.dx += b.vx * dt
        // Never above the garland, where the title is.
        b.dy = (b.dy + b.vy * dt).coerceAtLeast(-6f)
    }

    private companion object {
        val ALONG = floatArrayOf(.2f, .5f, .8f)
        val TRAILS = floatArrayOf(0f, .5f)
    }
}

internal val LIGHTS = listOf(Color(0xFFF2C94C), Color(0xFFE4556A), Color(0xFF6FB1F0), Color(0xFF6FE0A0)).map { it to Glow(it) }

/**
 * The garland with lights along the upper edge of the text, leaving the last [free] of it without pendants. As [lit] goes from
 * 0 to 1 it comes down and its lights turn on one by one. Without [moves] they stay lit.
 */
@Composable
internal fun LightGarland(decor: Decor, kind: Lights, motion: LightsMotion, moves: Boolean, modifier: Modifier = Modifier, free: Dp = 0.dp, lit: () -> Float = { 1f }) {
    val saving by powerSaving()
    val on = moves && !saving && ValueAnimator.areAnimatorsEnabled()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(kind, on, owner) {
        if (!on) { motion.still(); return@LaunchedEffect }
        // Those that only light up and fade out do with fewer frames than those that fly.
        val flying = kind == Lights.FIREFLIES
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) { snowTicks(smooth = flying) { motion.frame(it, kind) } }
    }
    val live by rememberUpdatedState(kind)
    val touch = if (!on) Modifier else Modifier.pointerInput(motion) {
        awaitEachGesture {
            val down = awaitFirstDown()
            var last = motion.nearest(down.position.x / density) ?: return@awaitEachGesture
            motion.touch(last, live, false)
            drag(down.id) { change ->
                val b = motion.nearest(change.position.x / density)
                if (b != null && b !== last) { last = b; motion.touch(b, live, true) }
                change.consume()
            }
        }
    }
    val star = painterResource(R.drawable.deco_notte_star)
    val cord = remember { Path() }
    // Not clipped: the fireflies leave it.
    Canvas(modifier.graphicsLayer { if (!on) compositingStrategy = CompositingStrategy.Offscreen; translationY = -GARLAND.toPx() * (1 - ease(lit() / .25f)) }.fillMaxWidth().height(GARLAND).then(touch)) {
        val w = size.width / density
        motion.layout(w)
        motion.frames
        scale(density, Offset.Zero) {
            val bulbs = motion.bulbs
            val swags = bulbs.size / 3
            cord.rewind()
            cord.moveTo(motion.left, CORD_Y)
            for (i in 0 until swags) cord.quadraticTo(motion.left + SWAG * (i + .5f), motion.lowest(i), motion.left + SWAG * (i + 1), CORD_Y)
            drawPath(cord, if (decor == Decor.NOTTE) Color(0xFF3D5F8D) else Color(0xFF8A7A4A), style = Stroke(1.3f))
            if (decor == Decor.STELLA) for (i in 1 until swags) {
                val x = motion.left + SWAG * i
                if (x < w - free.value) translate(x - 15, CORD_Y + 2) { with(star) { draw(Size(30f, 37.5f)) } }
            }
            bulbs.forEachIndexed { i, b ->
                val arrived = ease((lit() - .2f - .55f * i / bulbs.size) / .25f)
                val level = b.level * arrived
                val (color, glow) = LIGHTS[b.color]
                val x = b.x + b.dx
                val y = motion.y(b) + b.dy
                val r = 3.4f * (1 + b.pop.coerceIn(-.5f, 1f) * .7f)
                halo(glow, x, y, r * 4.4f, level * .85f)
                drawCircle(color, r, Offset(x, y), .22f + .78f * level.coerceIn(0f, 1f))
                if (level > .75f) drawCircle(Color.White, r * .42f, Offset(x, y), ((level - .75f) * 2.4f).coerceAtMost(1f))
            }
        }
    }
}
