package it.koliada.app.ui

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * A drawing painted once, the first time it is seen, and afterwards only copied: shapes with soft edges are what costs the most
 * in a frame. It covers [width] by [height] from [left], [top], in dp of the drawing. With less [detail] it is smaller and softer.
 */
internal class Sprite(private val left: Float, private val top: Float, private val width: Float, private val height: Float, private val detail: Float = 1f, private val paint: DrawScope.() -> Unit) {
    private var image: Bitmap? = null
    private var madeFor = 0f

    private fun image(density: Float): Bitmap {
        image?.let { if (madeFor == density) return it }
        val k = minOf(density * detail, WIDEST / width)
        val made = ImageBitmap((width * k).toInt().coerceAtLeast(1), (height * k).toInt().coerceAtLeast(1))
        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(made), Size(made.width.toFloat(), made.height.toFloat())) {
            scale(made.width / width, made.height / height, Offset.Zero) { translate(-left, -top) { paint() } }
        }
        madeFor = density
        return made.asAndroidBitmap().also { it.prepareToDraw(); image = it }
    }

    /** [tint] gives its colour to a sprite painted in white. */
    fun DrawScope.copy(alpha: Float = 1f, tint: Color? = null) {
        if (alpha <= 0f) return
        // First: it may have to copy other sprites, with the same brush.
        val ready = image(density)
        brush.alpha = (alpha * 255).toInt().coerceAtMost(255)
        brush.colorFilter = tint?.let { if (it != tinted) { tinted = it; filter = PorterDuffColorFilter(it.toArgb(), PorterDuff.Mode.SRC_IN) }; filter }
        box.set(left, top, left + width, top + height)
        drawContext.canvas.nativeCanvas.drawBitmap(ready, null, box, brush)
    }

    private companion object {
        /** No wider than any phone can keep on its graphics chip. */
        const val WIDEST = 4000f
        val brush = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val box = RectF()
        var tinted: Color? = null
        var filter: PorterDuffColorFilter? = null
    }
}

internal fun DrawScope.copy(s: Sprite, alpha: Float = 1f, tint: Color? = null) = with(s) { copy(alpha, tint) }
