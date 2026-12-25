package it.koliada.app.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import it.koliada.app.data.CarolStar
import kotlin.math.abs
import kotlin.math.exp

/** Speeds are in radians per second. */
private const val IDLE = .75f
private const val PUSH = 24f
private const val FASTEST = 34f

/** Time the wheel takes to blur, before it slows down as another star. */
private const val CHANGE_S = .16f

/** The wheel of a carollers' star: it turns slowly by itself, and a touch sends it off and turns it into the next star. */
@Stable
internal class StarMotion(star: CarolStar) {
    var star by mutableStateOf(star)
        private set
    var degrees by mutableFloatStateOf(0f)
        private set
    var speed by mutableFloatStateOf(0f)
        private set
    var time by mutableFloatStateOf(0f)
        private set
    /** Goes up at every touch. */
    var pushes by mutableIntStateOf(0)
        private set
    private var next: CarolStar? = null
    private var change = 0f
    private var way = 1
    private var untilNudge = 7f

    /** Still going because of a touch. */
    val busy get() = next != null || abs(speed) > IDLE * 1.1f

    /** The star was changed on the other screen. */
    fun show(s: CarolStar) { if (next == null) star = s }

    /** [side] is 1 for clockwise. Touched again before it has changed, it skips to the one after. */
    fun push(side: Int) {
        next = (next ?: star).next
        change = CHANGE_S
        way = side
        speed = (speed + PUSH * side).coerceIn(-FASTEST, FASTEST)
        untilNudge = 8f
        pushes++
    }

    /** Moves on by [dt] seconds. With [idle] it never stops, and every now and then it is turned the other way. Returns the new star when it changes. */
    fun frame(dt: Float, idle: Boolean): CarolStar? {
        time += dt
        if (idle) {
            untilNudge -= dt
            if (untilNudge < 0) { untilNudge = 7f; way = -way; speed += 7f * way }
        }
        speed += ((if (idle) IDLE * way else 0f) - speed) * (1 - exp(-dt * 1.15f))
        degrees = (degrees + speed * dt * 57.29578f) % (360f * 10)
        if (next == null) return null
        change -= dt
        if (change > 0) return null
        return next!!.also { star = it; next = null }
    }

    fun rest() { speed = 0f }
}

/**
 * The carollers' star on its thread, touchable. [radius] is that of the tips; the thread is [thread] long, down to the centre.
 * It must not be inside a layer kept as a ready image, which would be drawn again at every turn.
 */
@Composable
internal fun SpinningStar(star: CarolStar, moves: Boolean, idles: Boolean, onStar: (CarolStar) -> Unit, radius: Dp, thread: Dp, swing: Swing?, modifier: Modifier = Modifier) {
    val motion = remember { StarMotion(star) }
    val change by rememberUpdatedState(onStar)
    val current by rememberUpdatedState(star)
    SideEffect { motion.show(star) }
    val saving by powerSaving()
    val animated = moves && ValueAnimator.areAnimatorsEnabled()
    val idle = idles && animated && !saving
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(motion.pushes, animated, idle, owner) {
        if (!animated) { motion.rest(); return@LaunchedEffect }
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = 0L
            // Fast, it needs every frame; then that of the town is enough.
            while (motion.busy) withFrameNanos { now ->
                if (last != 0L) motion.frame(((now - last) / 1e9f).coerceAtMost(.05f), idle)?.let(change)
                last = now
            }
            if (idle) snowTicks(smooth = true) { motion.frame(it, true)?.let(change) } else motion.rest()
        }
    }
    fun touch(side: Int) { if (animated) motion.push(side) else change(current.next) }
    val ribbon = remember { Path() }
    val side = radius * 2 + 4.dp
    Canvas(
        modifier.size(side, thread + radius * (RIBBON_END / STAR_RADIUS)).hung(swing)
            .semantics { contentDescription = "Stella dei cantori"; onClick("Cambia stella") { touch(1); true } }
            .pointerInput(animated) { awaitEachGesture { val at = awaitFirstDown(requireUnconsumed = false).position; touch(if (at.x >= size.width / 2f) 1 else -1) } },
    ) {
        val centre = Offset(size.width / 2, thread.toPx())
        drawLine(Color(0xFF8A7A4A), Offset(centre.x, 0f), centre, .8.dp.toPx())
        translate(centre.x, centre.y) { scale(radius.toPx() / STAR_RADIUS, Offset.Zero) { carolStar(motion.star, motion.degrees, motion.speed, motion.time, ribbon) } }
    }
}
