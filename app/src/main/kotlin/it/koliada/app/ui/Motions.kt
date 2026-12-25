package it.koliada.app.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The big play button of the song. */
internal val PLAY = 46.dp

/** Something that gives way under the finger and springs back. */
internal class Press(val source: MutableInteractionSource, private val scale: State<Float>) {
    val modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

@Composable
internal fun rememberPress(ui: PlayerUi, to: Float = .86f): Press {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed && ui.calm) to else 1f, if (pressed) tween(70) else spring(.4f, 600f), label = "press")
    return remember(source, scale) { Press(source, scale) }
}

/** Counts the times the song starts playing. The short silence after moving along the song is not a new start. */
@Composable
internal fun rememberStarts(playing: Boolean): Int {
    var count by remember { mutableIntStateOf(0) }
    var rested by remember { mutableStateOf(!playing) }
    LaunchedEffect(playing) {
        if (!playing) { delay(400); rested = true }
        else if (rested) { rested = false; count++ }
    }
    return count
}

/** A triangle whose two halves become the two bars of the pause. */
@Composable
private fun PlayGlyph(playing: Boolean, animate: Boolean, modifier: Modifier) {
    val t by animateFloatAsState(if (playing) 1f else 0f, if (animate) tween(260) else snap(), label = "glyph")
    val path = remember { Path() }
    Canvas(modifier) {
        val u = size.minDimension / 256
        fun half(play: FloatArray, pause: FloatArray) {
            for (i in 0 until 4) {
                val x = (play[2 * i] + (pause[2 * i] - play[2 * i]) * t) * u
                val y = (play[2 * i + 1] + (pause[2 * i + 1] - play[2 * i + 1]) * t) * u
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        path.rewind()
        half(PLAY_LEFT, PAUSE_LEFT)
        half(PLAY_RIGHT, PAUSE_RIGHT)
        drawPath(path, Color.Black)
        drawPath(path, Color.Black, style = Stroke(18 * u, join = StrokeJoin.Round))
    }
}

private val PLAY_LEFT = floatArrayOf(76f, 38f, 152f, 83f, 152f, 173f, 76f, 218f)
private val PLAY_RIGHT = floatArrayOf(152f, 83f, 228f, 128f, 228f, 128f, 152f, 173f)
private val PAUSE_LEFT = floatArrayOf(49f, 41f, 103f, 41f, 103f, 215f, 49f, 215f)
private val PAUSE_RIGHT = floatArrayOf(153f, 41f, 207f, 41f, 207f, 215f, 153f, 215f)

/** How the play button looks, for the current song or ([current] false) for one that is not on. */
@Composable
internal fun PlayFace(ui: PlayerUi, size: Dp, modifier: Modifier = Modifier, current: Boolean = true) {
    val loading = current && ui.status == Status.LOADING
    val shown by animateFloatAsState(if (loading) 0f else 1f, if (ui.calm) tween(180) else snap(), label = "shown")
    Box(modifier.size(size).clip(CircleShape).background(K.gold), contentAlignment = Alignment.Center) {
        if (loading) CircularProgressIndicator(Modifier.size(size / 2), color = Color.Black, strokeWidth = 2.dp)
        PlayGlyph(current && ui.isPlaying, ui.calm, Modifier.size(size * .54f).graphicsLayer { alpha = shown; scaleX = .3f + .7f * shown; scaleY = scaleX })
    }
}

@Composable
internal fun PlayButton(ui: PlayerUi, size: Dp, label: String, modifier: Modifier = Modifier, current: Boolean = true, onClick: () -> Unit) {
    val press = rememberPress(ui)
    val starts = rememberStarts(current && ui.isPlaying)
    val ring = remember { Animatable(1f) }
    LaunchedEffect(starts) {
        if (starts > 0 && ui.lively) { ring.snapTo(0f); ring.animateTo(1f, tween(700, easing = LinearOutSlowInEasing)) }
    }
    Box(modifier.drawBehind {
        val t = ring.value
        if (t < 1f) drawCircle(K.gold, this.size.minDimension / 2 * (1 + .8f * t), alpha = .9f * (1 - t), style = Stroke(3.dp.toPx()))
    }.then(press.modifier).clip(CircleShape).clickable(press.source, androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick).semantics { contentDescription = label }) {
        PlayFace(ui, size, current = current)
    }
}

/** Back or on, by some seconds or by a song: the icon jumps that way. */
@Composable
internal fun SkipButton(ui: PlayerUi, icon: Int, direction: Int, label: String, onClick: () -> Unit) {
    val scope = rememberCoroutineScope()
    val shift = remember { Animatable(0f) }
    val press = rememberPress(ui)
    Ph(icon, press.modifier.graphicsLayer { translationX = shift.value * density }.semantics { contentDescription = label }.clickable(press.source, androidx.compose.foundation.LocalIndication.current, role = Role.Button) {
        onClick()
        if (ui.calm) scope.launch { shift.animateTo(0f, keyframes { durationMillis = 260; 7f * direction at 90 }) }
    }, K.txt, 28.dp)
}

/** One choice out of a few. The blue slides from the old one to the new one. */
@Composable
internal fun <T> Segments(
    options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit, slide: Boolean,
    modifier: Modifier = Modifier, fontSize: TextUnit = 14.sp, enabled: Boolean = true, ground: Color = K.card,
) {
    val at by animateFloatAsState(options.indexOfFirst { it.first == chosen }.toFloat(), if (slide) spring(.72f, 420f) else snap(), label = "segment")
    Row(
        modifier.fillMaxWidth().padding(vertical = 4.dp).alpha(if (enabled) 1f else .4f).clip(CircleShape).background(ground)
            .drawBehind {
                val w = size.width / options.size
                for (i in 1 until options.size) drawLine(K.card2, Offset(i * w, 0f), Offset(i * w, size.height), 1.dp.toPx())
                drawRect(K.blue, Offset(at * w, 0f), Size(w, size.height))
            }
            .border(1.dp, K.card2, CircleShape).selectableGroup(),
    ) {
        options.forEach { (value, label) ->
            val on = value == chosen
            val color by animateColorAsState(if (on) K.txt else K.mut, if (slide) tween(200) else snap(), label = "label")
            Box(
                Modifier.weight(1f).selectable(on, enabled, Role.RadioButton) { onChoose(value) }.heightIn(min = 40.dp).padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, color = color, fontSize = fontSize, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false) }
        }
    }
}

/** Three bars dancing over the cover of the song that is playing. They draw at the pace of the snow, and stop with it. */
@Composable
internal fun PlayingBars(on: Boolean, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(if (on) 1f else 0f, tween(220), label = "bars")
    if (!on && shown == 0f) return
    var time by remember { mutableFloatStateOf(0f) }
    val saving by powerSaving()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(on, saving, owner) {
        if (!on || saving) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) { if (ValueAnimator.areAnimatorsEnabled()) snowTicks { time += it } }
    }
    Canvas(modifier.graphicsLayer { alpha = shown }) {
        drawRoundRect(Color.Black, cornerRadius = CornerRadius(10.dp.toPx()), alpha = .45f)
        val w = size.width * .13f
        val full = size.height * .48f
        for (i in 0 until 3) {
            val h = full * (.3f + .7f * (.5f + .5f * sin(time * (5.2f + 1.7f * i) + i * 2f)))
            drawRoundRect(Color.White, Offset(size.width / 2 + (i - 1) * w * 1.5f - w / 2, size.height * .74f - h), Size(w, h), CornerRadius(w / 3))
        }
    }
}

/** How the ornaments of a screen swing: all together with [angle], and each one by itself when it is [touchable]. */
@Stable
internal class Swing(val angle: Animatable<Float, AnimationVector1D>, val touchable: Boolean)

/** The ornaments on their threads: they swing when a song starts, and on arrival if [arriving]. */
@Composable
internal fun rememberSwing(ui: PlayerUi, arriving: Boolean = false): Swing {
    val angle = remember { Animatable(0f) }
    val starts = rememberStarts(ui.isPlaying)
    LaunchedEffect(starts) {
        if (!ui.lively || (starts == 0 && !arriving)) return@LaunchedEffect
        angle.animateTo(0f, keyframes { durationMillis = 2200; 11f at 260; -8f at 700; 5f at 1150; -3f at 1540; 1.2f at 1900 })
    }
    return remember(angle, ui.calm) { Swing(angle, ui.calm) }
}

/** A thread about 20 cm long: a swing takes a little less than a second, and dies out in four or five. */
private val PENDULUM = spring<Float>(dampingRatio = .13f, stiffness = 45f, visibilityThreshold = .05f)

/**
 * The push, in degrees per second, of a finger landing at ([x], [y]), from 0 to 1 across the ornament, on something hung at [pivot].
 * It goes away from the finger, and further when touched low, where the thread gives more leverage.
 */
internal fun flick(x: Float, y: Float, pivot: Float) = (if (x >= pivot) 1 else -1) * (110 + 70 * y.coerceIn(0f, 1f))

/**
 * Something hung by a thread at [pivot] (0 to 1, from the left). A touch flicks it, and each new one adds to the swing it already
 * has, as on a real one.
 */
@Composable
internal fun Modifier.hung(swing: Swing?, pivot: Float = .5f): Modifier {
    if (swing == null) return this
    val own = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    return graphicsLayer { rotationZ = swing.angle.value + own.value; transformOrigin = TransformOrigin(pivot, 0f) }
        .then(if (!swing.touchable) Modifier else Modifier.pointerInput(pivot) {
            awaitEachGesture {
                val at = awaitFirstDown(requireUnconsumed = false).position
                val push = own.velocity + flick(at.x / size.width, at.y / size.height, pivot)
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                scope.launch { own.animateTo(0f, PENDULUM, push.coerceIn(-280f, 280f)) }
            }
        })
}
