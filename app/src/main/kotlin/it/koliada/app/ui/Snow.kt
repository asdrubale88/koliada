package it.koliada.app.ui

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Paint
import android.graphics.RectF
import android.os.PowerManager
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.random.Random

internal const val FLAKES = 36

/** How far a flake may leave the screen before it comes back on the other side, in dp. */
internal const val FLAKE_MARGIN = 24f

/** Sizes are in dp and speeds in dp per second. The farther the flake, the smaller, slower and fainter it is. */
internal enum class Depth(
    val sprite: Float,
    val size: ClosedFloatingPointRange<Float>,
    val speed: ClosedFloatingPointRange<Float>,
    val sway: ClosedFloatingPointRange<Float>,
    val alpha: ClosedFloatingPointRange<Float>,
) {
    FAR(8f, 3f..4.5f, 16f..24f, 5f..10f, .35f..(.55f)),
    MID(14f, 5.5f..8f, 28f..40f, 10f..18f, .55f..(.8f)),
    NEAR(22f, 14f..20f, 42f..58f, 16f..28f, .65f..(.9f)),
}

internal class Flake(val depth: Depth, r: Random) {
    private fun Random.pick(range: ClosedFloatingPointRange<Float>) = range.start + (range.endInclusive - range.start) * nextFloat()
    private val x0 = r.nextFloat()
    private val y0 = r.nextFloat()
    val size = r.pick(depth.size)
    private val speed = r.pick(depth.speed)
    private val sway = r.pick(depth.sway)
    val alpha = r.pick(depth.alpha)
    private val pace = .5f + r.nextFloat() * .6f
    private val phase = r.nextFloat() * 2 * PI.toFloat()
    private val spin = (r.nextFloat() - .5f) * 46f

    fun x(t: Float, width: Float) = x0 * width + sway * sin(pace * t + phase)
    fun y(t: Float, height: Float): Float {
        val path = height + 2 * FLAKE_MARGIN
        return (y0 * path + speed * t) % path - FLAKE_MARGIN
    }
    fun angle(t: Float) = if (depth == Depth.NEAR) spin * t else 0f
}

/** Out of six flakes one is near, two are in the middle and three are far. */
internal fun flakes(n: Int = FLAKES): List<Flake> {
    val r = Random(24)
    val mix = listOf(Depth.NEAR, Depth.FAR, Depth.MID, Depth.FAR, Depth.MID, Depth.FAR)
    return List(n) { Flake(mix[it % mix.size], r) }
}

/**
 * Calls [onTick] with the seconds gone by, about 30 times a second: enough for flakes over a still page. [smooth] is for
 * things that walk, turn and hop, where 30 are seen as jerks: every frame of a 60 or 90 Hz screen, every other one at 120.
 * It sleeps between frames instead of skipping them. Whoever calls it ticks on the same frames: the snow, the town, the star and
 * the lights must not take turns and make the screen draw twice as many.
 */
internal suspend fun snowTicks(smooth: Boolean = false, onTick: (Float) -> Unit) {
    var last = withInfiniteAnimationFrameNanos { it }
    while (true) {
        delay(if (smooth) 7 else 26)
        do {
            val ticked = withInfiniteAnimationFrameNanos { now ->
                val since = now - lastTick
                // Another one is already ticking: on the same frames as that one.
                if (since in 1 until if (smooth) 10_500_000 else 11_000_000) return@withInfiniteAnimationFrameNanos false
                lastTick = now
                onTick(((now - last) / 1e9f).coerceIn(0f, .1f))
                last = now
                true
            }
        } while (!ticked)
    }
}

/** The last frame on which anybody ticked. */
internal var lastTick = 0L
    private set

/**
 * Snow drawn on a layer of its own: a tick redraws only this layer, without recomposing anything.
 * [calmFrom] is the height, in pixels, from which there is text to read: there the flakes are fainter and the big ones almost vanish.
 * It stands still while the app is in the background, with power saving on or with system animations off.
 */
@Composable
fun Snow(modifier: Modifier = Modifier, flakes: Int = FLAKES, smooth: Boolean = false, calmFrom: () -> Float = { Float.POSITIVE_INFINITY }) {
    val density = LocalDensity.current
    val sprites = remember(density.density) { Depth.entries.map { sprite(it, density).asAndroidBitmap() } }
    val snow = remember { flakes(flakes) }
    var time by remember { mutableFloatStateOf(20f) }
    val saving by powerSaving()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, saving, smooth) {
        if (saving) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (ValueAnimator.areAnimatorsEnabled()) snowTicks(smooth) { time += it }
        }
    }
    // One paint and one rectangle for all the flakes: a frame allocates nothing and only copies the sprites.
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val box = remember { RectF() }
    Canvas(modifier.graphicsLayer { clip = true }) {
        val t = time
        val scale = this.density
        val w = size.width / scale
        val h = size.height / scale
        val calm = calmFrom()
        val canvas = drawContext.canvas.nativeCanvas
        for (i in snow.indices) {
            val f = snow[i]
            val x = f.x(t, w) * scale
            val y = f.y(t, h) * scale
            val half = f.size * scale / 2
            if (y < -half || y > size.height + half) continue
            val over = ((y - calm) / (90 * scale) + .33f).coerceIn(0f, 1f)
            paint.alpha = (f.alpha * 255 * (1 - over * if (f.depth == Depth.NEAR) .85f else .5f)).toInt()
            box.set(x - half, y - half, x + half, y + half)
            val image = sprites[f.depth.ordinal]
            if (f.depth == Depth.NEAR) {
                canvas.save()
                canvas.rotate(f.angle(t), x, y)
                canvas.drawBitmap(image, null, box, paint)
                canvas.restore()
            } else canvas.drawBitmap(image, null, box, paint)
        }
    }
}

@Composable
internal fun powerSaving() = LocalContext.current.let { context ->
    val power = remember(context) { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    produceState(power.isPowerSaveMode, power) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { value = power.isPowerSaveMode }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        value = power.isPowerSaveMode
        try { awaitCancellation() } finally { context.unregisterReceiver(receiver) }
    }
}

/** Each kind of flake is painted once; afterwards the frames only copy it. */
internal fun sprite(depth: Depth, density: Density): ImageBitmap {
    val px = ceil(depth.sprite * density.density).toInt()
    val image = ImageBitmap(px, px)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(px.toFloat(), px.toFloat())) {
        if (depth == Depth.NEAR) crystal()
        else drawCircle(Brush.radialGradient(0f to Color.White, (if (depth == Depth.FAR) .3f else .45f) to Color.White, 1f to Color.White.copy(alpha = 0f)))
    }
    return image
}

private fun DrawScope.crystal() {
    val r = size.width / 2
    val pen = 1.3.dp.toPx()
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(Color.White, Offset(r + x1 * r, r + y1 * r), Offset(r + x2 * r, r + y2 * r), pen, StrokeCap.Round)
    repeat(6) {
        rotate(it * 60f) {
            line(0f, 0f, 0f, -.9f)
            line(-.3f, -.82f, 0f, -.55f)
            line(.3f, -.82f, 0f, -.55f)
        }
    }
}
