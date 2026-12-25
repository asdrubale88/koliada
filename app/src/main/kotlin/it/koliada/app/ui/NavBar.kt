package it.koliada.app.ui

import android.animation.ValueAnimator
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.R
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// The floating bar of TagliaTreno, by the same author: same sizes, springs and liquid pill, in the colours of Koliada.

private val BAR_HEIGHT = 62.dp
private val BAR_MARGIN = 12.dp

/** The pill is this much narrower than its tab, so neighbours never look joined. */
private val PILL_GAP = 8.dp
private val BOUNCE_GROW = 6.dp

/** What the bar takes at the foot of the screen, with the system's own bar: the last row of a page has to clear it. */
@Composable
internal fun navRoom() = BAR_HEIGHT + BAR_MARGIN * 2 + WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()

/**
 * The pill of the chosen page. One spring moves its centre, slightly under-damped: one small overshoot, then still. The pill
 * stretches with its speed and rounds back as it slows, so it looks liquid. The spring keeps its own clock and never advances
 * more than [MAX_STEP] a frame: when a heavy frame stalls the screen, the pill slows down instead of jumping ahead.
 */
@Stable
internal class NavPill(index: Int) {
    /** Centre of the pill in tabs (.5 is the middle of the first one). Read only while drawing. */
    var centre by mutableFloatStateOf(index + .5f); private set
    /** Tabs per second, for the stretch. Read only while drawing. */
    var velocity by mutableFloatStateOf(0f); private set
    /** 0 at rest, 1 with a finger on the bar, which swells a little and springs back. */
    val bounce = Animatable(0f)

    suspend fun press() { bounce.animateTo(1f, PRESS) }
    suspend fun release() { bounce.animateTo(0f, RELEASE) }

    fun jumpTo(index: Int) { centre = index + .5f; velocity = 0f }

    suspend fun moveTo(index: Int) {
        val goal = index + .5f
        var last = -1L
        while (abs(centre - goal) > .0005f || abs(velocity) > .005f) {
            val now = withFrameNanos { it }
            var dt = if (last < 0) FIRST_STEP else ((now - last) / 1e9f).coerceAtMost(MAX_STEP)
            last = now
            var x = centre
            var v = velocity
            while (dt > 0f) {
                val h = min(dt, SUB_STEP)
                v += (-STIFFNESS * (x - goal) - 2f * DAMPING * sqrt(STIFFNESS) * v) * h
                x += v * h
                dt -= h
            }
            centre = x
            velocity = v
        }
        jumpTo(index)
    }

    private companion object {
        const val STIFFNESS = 420f
        const val DAMPING = .8f
        const val FIRST_STEP = 1f / 120f
        const val MAX_STEP = 1f / 60f
        const val SUB_STEP = .002f
        val PRESS = spring<Float>(dampingRatio = .9f, stiffness = 900f)
        val RELEASE = spring<Float>(dampingRatio = .55f, stiffness = 500f)
    }
}

private fun DrawScope.drawPill(pill: NavPill, tabs: Int) {
    val slot = size.width / tabs
    val cy = size.height / 2
    val press = pill.bounce.value
    val stretch = min(abs(pill.velocity) / 14f, .5f)
    val way = if (pill.velocity < 0f) -1f else 1f
    val w = (slot - PILL_GAP.toPx()) * (1f + .6f * stretch) + 5.dp.toPx() * press
    val h = (size.height - 12.dp.toPx()) * (1f - .16f * stretch) + 2.dp.toPx() * press
    val at = Offset(pill.centre * slot + way * stretch * .12f * slot - w / 2, cy - h / 2)
    val corner = CornerRadius(h / 2)
    drawRoundRect(K.gold, at, Size(w, h), corner)
    val rim = Brush.verticalGradient(listOf(Color.White.copy(alpha = .55f), Color.White.copy(alpha = .06f)), at.y, at.y + h)
    drawRoundRect(rim, at, Size(w, h), corner, style = Stroke(1.dp.toPx()))
}

private class Tab(@param:DrawableRes val icon: Int, @param:DrawableRes val chosen: Int, val label: String)

private val TABS = listOf(
    Tab(R.drawable.ph_music_notes, R.drawable.ph_music_notes_fill, "Canti"),
    Tab(R.drawable.ph_gear, R.drawable.ph_gear_fill, "Opzioni"),
)

/** Floats over the foot of the pages, which fade out behind it. */
@Composable
internal fun BoxScope.NavBar(pill: NavPill, tab: Int, animate: Boolean, /** A dot on the options: there is something new in them. */ news: Boolean = false, onTab: (Int) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(BAR_HEIGHT / 2)
    val touches = remember { TABS.map { MutableInteractionSource() } }
    LaunchedEffect(tab) { if (animate && ValueAnimator.areAnimatorsEnabled()) pill.moveTo(tab) else pill.jumpTo(tab) }
    LaunchedEffect(pill, animate) {
        if (!animate) { pill.bounce.snapTo(0f); return@LaunchedEffect }
        touches.forEach { source ->
            launch {
                var ride: Job? = null
                source.interactions.collect { touch ->
                    if (touch is PressInteraction.Press) { ride?.cancel(); ride = launch { pill.press() } }
                    if (touch is PressInteraction.Release || touch is PressInteraction.Cancel) { ride?.cancel(); ride = launch { pill.release() } }
                }
            }
        }
    }
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(navRoom()).background(Brush.verticalGradient(0f to K.bg.copy(alpha = 0f), .6f to K.bg.copy(alpha = .92f))))
    Row(
        Modifier.align(Alignment.BottomCenter).padding(bottom = navRoom() - BAR_HEIGHT - BAR_MARGIN).padding(horizontal = 10.dp)
            .widthIn(max = 440.dp).fillMaxWidth().height(BAR_HEIGHT)
            // Swells under the finger: read only while drawing, so nothing is composed or measured again.
            .graphicsLayer {
                scaleX = 1f + pill.bounce.value * BOUNCE_GROW.toPx() / size.width.coerceAtLeast(1f)
                scaleY = 1f + pill.bounce.value * BOUNCE_GROW.toPx() * .5f / size.height.coerceAtLeast(1f)
            }
            .shadow(10.dp, shape).background(K.card2, shape).border(1.dp, Color.White.copy(alpha = .1f), shape)
            .padding(horizontal = 6.dp).drawBehind { drawPill(pill, TABS.size) }.selectableGroup(),
        horizontalArrangement = Arrangement.Center,
    ) {
        TABS.forEachIndexed { i, t ->
            val chosen = i == tab
            val tint by animateColorAsState(if (chosen) Color.Black else K.mut, if (animate) tween(140) else snap(), label = "tab")
            Box(
                Modifier.weight(1f).fillMaxHeight().selectable(chosen, touches[i], indication = null, role = Role.Tab) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onTab(i)
                },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.graphicsLayer { if (chosen) { scaleX = 1f - .08f * pill.bounce.value; scaleY = scaleX } },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box {
                        Ph(if (chosen) t.chosen else t.icon, tint = tint, size = 22.dp)
                        if (news && !chosen && i == TABS.lastIndex) Box(
                            Modifier.align(Alignment.TopEnd).offset(3.dp, (-2).dp).size(8.dp).background(K.gold, CircleShape)
                                .semantics { contentDescription = "Nuova versione" },
                        )
                    }
                    Text(t.label, color = tint, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}
