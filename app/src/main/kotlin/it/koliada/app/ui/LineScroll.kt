package it.koliada.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.abs

private const val NEAR_MS = 500
private const val FAR_MS = 900
private const val MS_PER_LINE = 40

/** A line in view glides for half a second; a refrain many lines away takes a little longer, never more than [FAR_MS]. */
internal fun glideMillis(lines: Int): Int = (NEAR_MS + (lines - 1).coerceAtLeast(0) * MS_PER_LINE).coerceAtMost(FAR_MS)

/**
 * Pixels from the top of the list to line [target], negative when it is above. Exact while the line is laid out;
 * otherwise the lines in between count as the average of those in view. Items from [lineCount] on are not lines
 * (the tall spacer at the end) and would spoil the average.
 */
internal fun distanceToLine(target: Int, items: List<LazyListItemInfo>, lineCount: Int): Float {
    items.firstOrNull { it.index == target }?.let { return it.offset.toFloat() }
    val lines = items.filter { it.index < lineCount }
    if (lines.isEmpty()) return 0f
    val first = lines.first()
    val last = lines.last()
    val average = (last.offset + last.size - first.offset).toFloat() / lines.size
    return if (target < first.index) first.offset - (first.index - target) * average
    else last.offset + last.size + (target - last.index - 1) * average
}

/**
 * Brings line [target] to the top in one eased motion, however far it is. The list's own animateScrollToItem uses a
 * stiff spring that starts at full speed, which reads as a jerk on the way back to a refrain.
 * Each frame covers its share of the distance still to go, so a wrong estimate is absorbed on the way.
 */
internal suspend fun LazyListState.glideToLine(target: Int, lineCount: Int) {
    scroll {
        val away = abs(target - firstVisibleItemIndex)
        var done = 0f
        animate(0f, 1f, animationSpec = tween(glideMillis(away), easing = FastOutSlowInEasing)) { now, _ ->
            if (now > done) {
                scrollBy(distanceToLine(target, layoutInfo.visibleItemsInfo, lineCount) * (now - done) / (1f - done))
                done = now
            }
        }
    }
    // Only if the estimate was still off on the last frame (or animations are turned off on the phone).
    if (firstVisibleItemIndex != target || firstVisibleItemScrollOffset != 0) scrollToItem(target)
}
