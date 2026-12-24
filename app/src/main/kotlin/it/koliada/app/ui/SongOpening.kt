package it.koliada.app.ui

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import it.koliada.app.data.Opening
import it.koliada.app.data.Song
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The pieces that the compact bar, a row of the list and the song screen have in common. */
internal enum class Part { BOX, COVER, TITLE, PLAY, LINE }

/** Where those pieces are on one of the three. The last known place is kept when a piece is gone. */
internal class Parts {
    private val at = arrayOfNulls<LayoutCoordinates>(Part.entries.size)
    private val last = arrayOfNulls<Rect>(Part.entries.size)

    fun put(part: Part, c: LayoutCoordinates) { at[part.ordinal] = c }

    fun rect(part: Part, base: LayoutCoordinates?): Rect? {
        val c = at[part.ordinal]
        if (c != null && c.isAttached && base != null && base.isAttached) last[part.ordinal] = Rect(base.localPositionOf(c, Offset.Zero), c.size.toSize())
        return last[part.ordinal]
    }
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * The way from the library to the song. A single number, [progress], goes from 0 (library) to 1 (song): a spring or the
 * finger moves it, and everything on the screen is drawn from it without recomposing.
 */
@Stable
internal class SongOpening(private val scope: CoroutineScope, open: Boolean) {
    var open by mutableStateOf(open); private set
    var progress by mutableFloatStateOf(if (open) 1f else 0f); private set
    /** Between the two: both screens are there. */
    var busy by mutableStateOf(false); private set
    var style by mutableStateOf(Opening.GROW)
    /** The person turned the animations off: the screens change at once. */
    var instant = false

    val mini = Parts()
    val screen = Parts()
    var source by mutableStateOf(mini); private set
    private var next: Parts? = null
    var library: LayoutCoordinates? = null
    var song: LayoutCoordinates? = null
    /** Height from which there is text to read in the song. */
    var textTop by mutableFloatStateOf(Float.POSITIVE_INFINITY)
    private var job: Job? = null

    val growing get() = busy && style == Opening.GROW

    /** The next opening starts from this row instead of the compact bar. */
    fun startFrom(row: Parts) { next = row }

    fun show() { if (!busy) source = next ?: mini; next = null; move(true) }
    fun hide() { if (!busy) source = mini; move(false) }

    fun reset() { job?.cancel(); open = false; progress = 0f; busy = false }

    private fun move(to: Boolean, velocity: Float = 0f) {
        open = to
        job?.cancel()
        val target = if (to) 1f else 0f
        if (instant) { progress = target; busy = false; return }
        val first = !busy
        busy = true
        val stiffness = when (style) { Opening.GROW -> 150f; Opening.SHEET -> 190f; Opening.GUST -> 70f }
        job = scope.launch {
            // The other screen is built in the first frames: move only afterwards, or the start would be skipped.
            if (first) repeat(2) { withFrameNanos {} }
            animate(progress, target, velocity, spring(1f, stiffness, .001f)) { v, _ -> progress = v.coerceIn(0f, 1f) }
            busy = false
        }
    }

    fun grab() { if (!busy) source = mini; job?.cancel(); busy = true }
    fun pull(by: Float) { progress = (progress + by).coerceIn(0f, 1f) }
    /** [velocity] is in screens per second: a flick decides, otherwise how far the finger got. */
    fun release(velocity: Float) = move(if (abs(velocity) > .5f) velocity > 0 else progress > .4f, velocity.coerceIn(-6f, 6f))
}

/** Remembers where this piece is, and hides it while its copy is flying. */
internal fun Modifier.part(parts: Parts?, part: Part, hidden: () -> Boolean = { false }): Modifier =
    if (parts == null) this else onGloballyPositioned { parts.put(part, it) }.graphicsLayer { alpha = if (hidden()) 0f else 1f }

/** A section of the song screen, which arrives a moment after the one above it. */
internal fun Modifier.entering(o: SongOpening?, i: Int): Modifier =
    if (o == null || !o.busy || o.style == Opening.SHEET) this else graphicsLayer {
        val grow = o.style == Opening.GROW
        val q = ease((o.progress - (if (grow) .4f else .32f) - i * (if (grow) .04f else .07f)) / (if (grow) .4f else .38f))
        alpha = q
        translationY = (1 - q) * (if (grow) 26 else 20).dp.toPx()
    }

/** Pull the compact bar up to open the song, pull the title down to go back. */
internal fun Modifier.pullToOpen(o: SongOpening, barShown: () -> Boolean): Modifier = pointerInput(o) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (o.instant || o.busy) return@awaitEachGesture
        val up = !o.open && barShown() && o.mini.rect(Part.BOX, o.library)?.contains(down.position) == true
        val back = o.open && down.position.y < (o.screen.rect(Part.BOX, o.song)?.bottom ?: 0f)
        if (!up && !back) return@awaitEachGesture
        val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, over -> if (if (up) over < 0 else over > 0) change.consume() } ?: return@awaitEachGesture
        val span = (o.mini.rect(Part.BOX, o.library)?.top ?: 0f).coerceAtLeast(size.height * .5f)
        val speed = VelocityTracker()
        o.grab()
        speed.addPointerInputChange(start)
        val lifted = verticalDrag(start.id) { change ->
            speed.addPointerInputChange(change)
            o.pull(-change.positionChange().y / span)
            change.consume()
        }
        o.release(if (lifted) -speed.calculateVelocity().y / span else 0f)
    }
}

/**
 * The way ends between composing a frame and drawing it: the screen left behind is still there for that frame, and must not
 * be drawn whole again. [inSong] is what was composed.
 */
internal fun Modifier.libraryLayer(o: SongOpening, inSong: Boolean): Modifier = onPlaced { o.library = it }.graphicsLayer {
    if (!o.busy) { if (o.open && inSong) alpha = 0f; return@graphicsLayer }
    val p = o.progress
    when (o.style) {
        Opening.GROW -> alpha = 1 - ease((p - .15f) / .6f)
        Opening.SHEET -> { alpha = 1 - (p / .85f).coerceIn(0f, 1f); scaleX = 1 - .08f * p; scaleY = scaleX }
        Opening.GUST -> { alpha = 1 - ease(p / .5f); translationX = -22.dp.toPx() * p }
    }
}

private class Cut(private val box: Rect, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(RoundRect(box, CornerRadius(radius)))
}

/** The box that grows out of the bar or of the row, at this point of the way. */
private fun SongOpening.box(size: Size): Rect {
    val z = (progress / .88f).coerceAtMost(1f)
    val a = source.rect(Part.BOX, library) ?: Rect(0f, size.height * .8f, size.width, size.height * .9f)
    return Rect(mix(a.left, 0f, z), mix(a.top, 0f, z), mix(a.right, size.width, z), mix(a.bottom, size.height, z))
}

private fun SongOpening.sheetTop(height: Float) = mix(if (source === mini) mini.rect(Part.BOX, library)?.top ?: height else height, 0f, progress)

internal fun Modifier.songLayer(o: SongOpening): Modifier = onPlaced { o.song = it }.graphicsLayer {
    if (!o.busy && !o.open) alpha = 0f
    if (!o.busy || o.style == Opening.GUST) return@graphicsLayer
    clip = true
    if (o.style == Opening.GROW) shape = Cut(o.box(size), mix(16f, 28f, o.progress).dp.toPx())
    else {
        translationY = o.sheetTop(size.height)
        shape = Cut(Rect(0f, 0f, size.width, size.height + 40.dp.toPx()), mix(24f, 28f, o.progress).dp.toPx())
    }
}.drawBehind {
    // Opaque while the library is behind it; at the end it clears and the snow shows through.
    if (!o.busy || o.style == Opening.GUST) return@drawBehind
    val p = o.progress
    drawRect(lerp(K.card2, K.bg, ease(p / if (o.style == Opening.GROW) .8f else .35f)), alpha = 1 - ease((p - .86f) / .14f))
}.graphicsLayer {
    alpha = if (o.busy && o.style == Opening.SHEET && o.source === o.mini) ease((o.progress - .04f) / .3f) else 1f
}

/** What flies over the two screens: copies of the shared pieces, or the gust of snow. */
@Composable
internal fun Flight(o: SongOpening, ui: PlayerUi, song: Song) {
    if (!o.busy) return
    val fromBar = o.source === o.mini
    Box(Modifier.fillMaxSize().clearAndSetSemantics {}) {
        if (o.style == Opening.GUST) { Gust { o.progress }; return@Box }
        // What only the bar or the row has fades away at once.
        val early by remember(o) { derivedStateOf { o.progress < .25f } }
        val from = o.source.rect(Part.BOX, o.library)
        if (early && from != null && (fromBar || o.style == Opening.GROW)) {
            val size = with(LocalDensity.current) { Modifier.size(from.width.toDp(), from.height.toDp()) }
            val grow = o.style == Opening.GROW
            Box(Modifier.graphicsLayer {
                translationX = if (grow) o.box(from.size).left else from.left
                translationY = if (grow) mix(from.top, 0f, (o.progress / .88f).coerceAtMost(1f)) else o.sheetTop(from.top)
                alpha = (1 - o.progress * if (grow) 5 else 4).coerceIn(0f, 1f)
            }.then(size)) {
                if (fromBar) MiniContent(song, ui, null, bare = grow) else RowContent(song, ui, current = true, null, bare = grow)
            }
        }
        if (o.style != Opening.GROW) return@Box
        fun way() = (o.progress / .8f).coerceAtMost(1f)

        if (fromBar && ui.status == Status.READY && ui.durMs > 0) Canvas(Modifier.fillMaxSize()) {
            val a = o.mini.rect(Part.LINE, o.library) ?: return@Canvas
            val b = o.screen.rect(Part.LINE, o.song) ?: return@Canvas
            val h = mix(a.height, 14.dp.toPx(), way())
            drawRoundRect(
                K.gold, Offset(mix(a.left, b.left, way()), mix(a.center.y, b.center.y, way()) - h / 2),
                Size(mix(a.width, b.width, way()) * (ui.posMs.toFloat() / ui.durMs).coerceIn(0f, 1f), h), CornerRadius(h / 2), alpha = 1 - ease((o.progress - .75f) / .2f),
            )
        }

        val coverSize = if (fromBar) 40.dp else 54.dp
        Cover(song, coverSize, ui.songIcons, Modifier.graphicsLayer {
            val a = o.source.rect(Part.COVER, o.library) ?: Rect.Zero
            translationX = mix(a.left, o.song.width() - 78.dp.toPx(), way())
            translationY = mix(a.top, 70.dp.toPx(), way())
            alpha = 1 - ease((o.progress - .05f) / .3f)
        })

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val small = titleIn(song, ui.titleMode, ui.showAccents)
            val room = maxWidth - TITLE_SIDES
            val base = LocalTextStyle.current
            val ruler = rememberTextMeasurer()
            val roomPx = with(LocalDensity.current) { room.roundToPx() }
            val arrived = remember(song.title, roomPx, base, ruler) { ruler.measure(song.title, base.merge(SONG_TITLE), constraints = Constraints(maxWidth = roomPx)) }
            val wraps = arrived.lineCount > 1
            val same = small == song.title
            val start = if (fromBar) 14f else 16f
            val left = base.merge(TextStyle(color = K.txt, fontSize = start.sp, fontWeight = if (fromBar) FontWeight.SemiBold else FontWeight.Bold))
            val leftBase = remember(small, left, ruler) { ruler.measure(small, left).firstBaseline }
            // Two copies of a title fly with their first lines on the same baseline, so that one can become the other.
            fun Modifier.flying(size: Float, baseline: Float, light: () -> Float) = graphicsLayer {
                val a = o.source.rect(Part.TITLE, o.library) ?: Rect.Zero
                val b = o.screen.rect(Part.TITLE, o.song) ?: a
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = mix(start, 17f, way()) / size; scaleY = scaleX
                translationX = mix(a.left, b.left, way())
                translationY = mix(a.top + leftBase, b.top + arrived.firstBaseline, way()) - baseline * scaleY
                alpha = light()
            }
            // Written otherwise in the bar or in the row, in another script or on fewer lines: a copy just as it is there leaves,
            // and becomes the title of the song only when nothing is left under its second line.
            if (!same || wraps) Text(
                small, style = left, maxLines = if (fromBar) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.flying(start, leftBase) { 1 - if (same) ease((o.progress - .3f) / .1f) else (o.progress * 2.2f).coerceIn(0f, 1f) }
                    .layout { text, limits ->
                        // On the way back the library is laid out after this: reading the progress looks again at every frame.
                        o.progress
                        val width = o.source.rect(Part.TITLE, o.library)?.width?.toInt() ?: limits.maxWidth
                        val placed = text.measure(Constraints(maxWidth = width))
                        layout(placed.width, placed.height) { placed.place(0, 0) }
                    },
            )
            SongTitle(song.title, Modifier.widthIn(max = room).flying(17f, arrived.firstBaseline) {
                if (!same) (o.progress * 2.2f - .6f).coerceIn(0f, 1f) else if (wraps) ease((o.progress - .25f) / .1f) else 1f
            })
        }

        val ready = ui.status == Status.READY
        PlayFace(ui, PLAY, Modifier.graphicsLayer {
            val a = o.source.rect(Part.PLAY, o.library) ?: Rect.Zero
            // While the audio is being prepared the song has no play button yet: this one just fades.
            val b = (if (ready) o.screen.rect(Part.PLAY, o.song) else null) ?: a
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = mix(a.width / size.width, b.width / size.width, way()); scaleY = scaleX
            translationX = mix(a.left, b.left, way()); translationY = mix(a.top, b.top, way())
            if (!ready) alpha = 1 - ease(o.progress / .4f)
        })
    }
}

private fun LayoutCoordinates?.width() = this?.size?.width?.toFloat() ?: 0f

private class Blown(r: Random) {
    val x = r.nextFloat(); val y = r.nextFloat()
    val size = 4 + r.nextFloat() * r.nextFloat() * 22
    val speed = .8f + r.nextFloat() * .7f
    val alpha = .45f + r.nextFloat() * .55f
    val turn = r.nextFloat() * 6
}

/** Flakes blown across the screen. Each one's place depends only on the progress, so going back blows them back. */
@Composable
private fun Gust(progress: () -> Float) {
    val density = LocalDensity.current
    val sprites = remember(density.density) { listOf(Depth.MID, Depth.NEAR).map { sprite(it, density).asAndroidBitmap() } }
    val flakes = remember { val r = Random(7); List(90) { Blown(r) } }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val box = remember { RectF() }
    Canvas(Modifier.fillMaxSize()) {
        val p = progress()
        if (p <= 0f || p >= 1f) return@Canvas
        val canvas = drawContext.canvas.nativeCanvas
        for (i in flakes.indices) {
            val f = flakes[i]
            val u = p * 2.3f * f.speed - f.x * .95f
            if (u < 0 || u > 1.3f) continue
            val x = (1.15f - u * 1.25f) * size.width
            val y = (f.y * 1.2f - .15f + .1f * sin(u * 4 + f.turn) + u * .12f) * size.height
            val dot = i % 3 != 0
            val half = f.size * (if (dot) .7f else 1.1f) * density.density / 2
            paint.alpha = (f.alpha * 255).toInt()
            box.set(x - half, y - half, x + half, y + half)
            canvas.save()
            canvas.rotate((f.turn + u * 3) * 180 / PI.toFloat(), x, y)
            canvas.drawBitmap(sprites[if (dot) 0 else 1], null, box, paint)
            canvas.restore()
        }
    }
}
