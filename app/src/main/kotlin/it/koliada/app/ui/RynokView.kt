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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import it.koliada.app.data.TownPart
import it.koliada.app.data.Voices
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status
import kotlin.math.abs

/** The key, in the list, of the room that the houses take. */
internal const val ROW_KEY = "rynok"

/** On a tablet the houses do not get bigger than this. */
private const val BIGGEST = 1.42f

/** How big the houses are in [width] pixels, and how far from its left edge they begin. */
private fun fit(width: Float, density: Float): Pair<Float, Float> {
    val k = minOf(width / ROW_WIDTH, BIGGEST * density)
    return k to (width - ROW_WIDTH * k) / 2
}

/**
 * The houses at the end of the [list], drawn under it: the list is a ready image, and what moves all the time stays out of it.
 * In the list there is only their room, [rowRoom], which also feels the fingers.
 */
@Composable
internal fun RynokView(row: Rynok, list: LazyListState, ui: PlayerUi, modifier: Modifier) {
    val seen by remember(list) { derivedStateOf { list.layoutInfo.visibleItemsInfo.any { it.key == ROW_KEY } } }
    if (!seen) return
    val saving by powerSaving()
    val animated = ui.calm && ValueAnimator.areAnimatorsEnabled()
    val alone = ui.lively && animated && !saving
    val owner = LocalLifecycleOwner.current
    val touched = row.awake
    LaunchedEffect(row, alone, animated, touched, owner) {
        if (!alone && !(animated && touched)) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) { snowTicks(smooth = true) { dt -> row.frame(dt, alone, lastTick) } }
    }
    // Over a song they would play out of tune. The speaker at the top silences them with the town.
    val loud by rememberUpdatedState(if (ui.isPlaying || ui.status == Status.LOADING || ui.voices == Voices.OFF) 0f else ui.townVolumes.gain(TownPart.BELLS))
    DisposableEffect(row) {
        val bells = Carillon()
        row.onNote = { bells.ring(it, loud) }
        onDispose { row.onNote = {}; row.hush(); bells.release() }
    }
    Box(modifier.clipToBounds()) {
        Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) { row.backFrames; inRow(list) { row(row) } }
        Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) { row.frames; inRow(list) { rowFolk(row, ui.star) } }
    }
}

/** Where the list has their room at this very frame. */
private inline fun DrawScope.inRow(list: LazyListState, draw: DrawScope.() -> Unit) {
    val info = list.layoutInfo
    val room = info.visibleItemsInfo.find { it.key == ROW_KEY } ?: return
    val side = info.beforeContentPadding
    val margin = SIDE * density
    val (k, x) = fit(size.width - 2 * margin, density)
    translate(margin + x, (room.offset + side).toFloat()) { scale(k, Offset.Zero) { translate(0f, -ROW_TOP) { draw() } } }
}

/** The margin of the list on each side, in dp. */
internal const val SIDE = 16

/** The room for the houses in the list. Up and down the finger scrolls, as anywhere else in it. */
internal fun Modifier.rowRoom(row: Rynok, animated: Boolean): Modifier = layout { measurable, limits ->
    val (k, _) = fit(limits.maxWidth.toFloat(), density)
    val room = measurable.measure(Constraints.fixed(limits.maxWidth, ((ROW_FOOT - ROW_TOP) * k).toInt()))
    layout(room.width, room.height) { room.place(0, 0) }
}.semantics { contentDescription = "Case di piazza Rynok sotto la neve" }.then(if (!animated) Modifier else Modifier.pointerInput(row) {
    val (k, x) = fit(size.width.toFloat(), density)
    fun Offset.inX() = (this.x - x) / k
    fun Offset.inY() = y / k + ROW_TOP
    awaitEachGesture {
        val down = awaitFirstDown()
        var at = down.position
        var moved = Offset.Zero
        var pressed = false
        // Whoever only scrolls must not set off anything: it waits to see if the finger stays.
        val still = withTimeoutOrNull(HOLD_MS) {
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                if (change.isConsumed) return@withTimeoutOrNull false
                moved += change.positionChange()
                at = change.position
                if (!change.pressed) { row.press(at.inX(), at.inY()); row.release(); change.consume(); return@withTimeoutOrNull false }
                if (moved.getDistance() > viewConfiguration.touchSlop) {
                    if (abs(moved.y) >= abs(moved.x)) return@withTimeoutOrNull false
                    change.consume()
                    return@withTimeoutOrNull true
                }
            }
            @Suppress("UNREACHABLE_CODE") false
        } ?: true
        if (!still) return@awaitEachGesture
        try {
            row.press(down.position.inX(), down.position.inY())
            pressed = true
            var across = abs(moved.x) > viewConfiguration.touchSlop
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) { change.consume(); break }
                moved += change.positionChange()
                // Up and down it is for the list, unless they have already begun to play.
                if (!across && abs(moved.y) > viewConfiguration.touchSlop && abs(moved.y) >= abs(moved.x)) break
                across = across || abs(moved.x) > viewConfiguration.touchSlop
                row.slide(change.position.inX(), change.position.inY())
                if (across) change.consume()
            }
        } finally { if (pressed) row.release() }
    }
})

private const val HOLD_MS = 90L
