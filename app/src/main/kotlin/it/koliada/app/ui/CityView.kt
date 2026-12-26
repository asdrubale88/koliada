package it.koliada.app.ui

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import it.koliada.app.data.Decor
import it.koliada.app.data.Voices
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.hypot

/** How big the town is behind the text of a song, compared with the library. */
internal const val SONG_CITY = .84f

private fun hourNow() = LocalTime.now().let { it.hour + it.minute / 60f }

/**
 * The town at the foot of its box, with the sky over it if [top], the height of the status bar, is given. It moves by itself
 * when the animations are the lively ones; with the calm ones only after a touch. It stands still while the app is in the
 * background, with power saving on or with system animations off.
 */
@Composable
internal fun CityView(city: City, ui: PlayerUi, modifier: Modifier, size: Float = 1f, top: Dp? = null, hour: Float = remember(city.plan) { hourNow() }) {
    val saving by powerSaving()
    val animated = ui.calm && ValueAnimator.areAnimatorsEnabled()
    val alone = ui.lively && animated && !saving
    val owner = LocalLifecycleOwner.current
    val touched = city.awake
    LaunchedEffect(city, alone, animated, touched, owner) {
        if (!alone && !(animated && touched)) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snowTicks(smooth = true) { dt -> city.frame(dt, alone, lastTick, behindText = top == null) }
        }
    }
    val dancing = ui.isPlaying && alone && ui.marks.isNotEmpty()
    SideEffect { city.dancing = dancing }
    val colors = remember(hour, top != null) { if (top != null) SkyColors(hour) else null }
    Box(modifier.clipToBounds().semantics { contentDescription = "Leopoli sotto la neve" }) {
        // Two ready images, each redone only when something in it has moved: the snow of the screen asks for a frame all the time.
        Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = if (top == null) .8f else 1f }) {
            city.backFrames
            inTown(city, size) { w, h, foot ->
                if (colors != null) { city.sky(h - top!!.value / size); sky(city, colors, w, h, top.value / size) }
                translate(0f, foot) { town(city, colors) }
            }
        }
        Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = if (top == null) .9f else 1f }) {
            city.frames
            inTown(city, size) { _, _, foot -> translate(0f, foot) { townsfolk(city, ui.star) } }
        }
        // The snow of the screen falls behind the sky: here there is some more of it.
        if (top != null && ui.snow) Snow(Modifier.matchParentSize(), flakes = 16, smooth = alone)
    }
}

/** Draws in dp, with the town [size] times as big. [draw] gets the width, the height and where the town begins. */
private inline fun DrawScope.inTown(city: City, size: Float, draw: DrawScope.(Float, Float, Float) -> Unit) {
    val k = density * size
    val w = this.size.width / k
    val h = this.size.height / k
    city.show(w)
    scale(k, Offset.Zero) { draw(w, h, h - CITY_FOOT) }
}

/**
 * Fingers on the town, which is in the last [height] of this box: a touch wakes something up, and a sideways drag takes a walk.
 * What is on top of the town gets nothing of those, but keeps the up and down drags, to scroll.
 */
internal fun Modifier.cityTouch(city: City?, on: Boolean, height: Dp, size: Float = 1f, moonTop: Dp? = null): Modifier =
    if (city == null || !on) this else pointerInput(city, height, size, moonTop) {
        val k = density * size
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val townTop = this.size.height - CITY_FOOT * k
            val inTown = down.position.y >= this.size.height - height.toPx()
            val moon = moonTop != null && hypot(down.position.x - (this.size.width - MOON_X * k), down.position.y - moonTop.toPx() - MOON_Y * k) < 26 * k
            if (!inTown && !moon) return@awaitEachGesture
            val speed = VelocityTracker()
            var walking = false
            var moved = Offset.Zero
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: run { if (walking) city.release(0f); return@awaitEachGesture }
                speed.addPosition(change.uptimeMillis, change.position)
                moved += change.positionChange()
                if (!change.pressed) {
                    if (walking) city.release(speed.calculateVelocity().x / k)
                    else if (moon) city.tapMoon()
                    else city.tap(down.position.x / k, (down.position.y - townTop) / k)
                    change.consume()
                    break
                }
                if (!walking && moved.getDistance() > viewConfiguration.touchSlop) {
                    // Up and down it is not for the town.
                    if (moon || abs(moved.y) >= abs(moved.x)) return@awaitEachGesture
                    walking = true
                    city.hold()
                }
                if (walking) { city.pull(change.positionChange().x / k); change.consume() }
            }
        }
    }

/** Gives the town its voices, and a new scene every time one comes back to the songs. */
@Composable
internal fun TownScenes(city: City, ui: PlayerUi, sound: TownVoices, row: Rynok, list: LazyListState, home: Boolean, inSong: Boolean) {
    val saving by powerSaving()
    val owner = LocalLifecycleOwner.current
    val here = home && !inSong
    var left by remember { mutableStateOf(false) }
    LaunchedEffect(here) { if (!here) left = true else if (left) city.newScene() }
    // Down at the houses their bells play and the town is silent; back from them it is heard again at once.
    val bells = row.heard
    var rang by remember { mutableStateOf(false) }
    LaunchedEffect(bells) { if (bells) rang = true else if (rang) { rang = false; city.newScene() } }
    val top by remember(list) { derivedStateOf { !list.canScrollBackward } }
    LaunchedEffect(top) { if (top) city.wakeUp() }
    // It never speaks over a song, nor just before one.
    val tuning = city.tuning
    val free = here && (!bells || tuning) && ui.decor == Decor.NOTTE && ui.voices != Voices.OFF && ui.calm && ValueAnimator.areAnimatorsEnabled() && !ui.isPlaying && ui.status != Status.LOADING && ui.nextIn == null
    SideEffect {
        city.watched = !inSong
        // Where nothing moves by itself, nothing is heard by itself either.
        city.talkative = free && (tuning || ui.voices == Voices.AUTO && ui.lively && !saving)
    }
    val volumes by rememberUpdatedState(ui.townVolumes)
    DisposableEffect(city, sound) {
        city.onSay = { what, side -> sound.say(what, side, volumes.gain(what.part)) }
        city.choirLoud = { sound.choir }
        onDispose { city.onSay = { _, _ -> }; city.choirLoud = { -1f }; sound.allow(false); sound.rest() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { sound.rest() }
    LaunchedEffect(city, sound, free, owner) {
        if (!free) return@LaunchedEffect
        val loud = FloatArray(Bed.entries.size)
        val sides = FloatArray(Bed.entries.size)
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            sound.allow(true)
            try {
                while (true) {
                    city.hear(loud, sides)
                    for (b in Bed.entries) loud[b.ordinal] *= volumes.gain(b.part)
                    sound.set(loud, sides)
                    delay(50)
                }
            } finally { sound.allow(false) }
        }
    }
}

/** Beats time for the town, where there is no text that follows the song. */
@Composable
internal fun CityBeat(city: City, ui: PlayerUi) {
    val at = if (ui.isPlaying) ui.marks.indexOfLast { it.t <= ui.posMs + WORD_LEAD_MS } else -1
    LaunchedEffect(at) { if (at >= 0) city.beat(ui.marks.getOrNull(at + 1)?.let { it.word <= 0 } == true) }
}
