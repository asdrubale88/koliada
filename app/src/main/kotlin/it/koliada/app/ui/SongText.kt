package it.koliada.app.ui

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import it.koliada.app.R
import it.koliada.app.data.Decor
import it.koliada.app.data.Line
import it.koliada.app.data.Mode
import it.koliada.app.data.Scroll
import it.koliada.app.data.Song
import it.koliada.app.data.Word
import it.koliada.app.data.activeWord
import it.koliada.app.data.stripAccents
import it.koliada.app.play.PlayerActions
import it.koliada.app.play.PlayerUi
import kotlinx.coroutines.delay
import kotlin.math.abs

internal enum class Face { CY, TR, IT }

/**
 * Sizes of the three scripts of one line. With all three together, [pieces] are the words of each row: every Cyrillic
 * row has its pronunciation right below. Empty when the line is whole.
 */
internal data class LineSizes(val cy: TextUnit, val tr: TextUnit, val it: TextUnit, val pieces: List<IntRange> = emptyList()) {
    operator fun get(f: Face) = when (f) { Face.CY -> cy; Face.TR -> tr; Face.IT -> it }
}

private fun faceStyle(face: Face, size: TextUnit) = TextStyle(
    fontSize = size, letterSpacing = 0.sp, lineHeight = 1.3.em,
    fontWeight = if (face == Face.CY) FontWeight.SemiBold else FontWeight.Normal,
    fontStyle = if (face == Face.TR) FontStyle.Italic else FontStyle.Normal,
    // Words are never split; a big line that needs two rows is divided evenly.
    lineBreak = LineBreak.Heading,
)

internal fun Line.text(face: Face, accents: Boolean) = when (face) {
    Face.CY -> cy
    Face.TR -> if (accents) tr else stripAccents(tr)
    Face.IT -> it
}

/** Divides the words into the fewest rows not wider than [room], as even as possible. A word is never split. */
internal fun splitRows(words: List<Float>, space: Float, room: Float): List<IntRange> {
    val n = words.size
    fun wide(r: IntRange) = r.sumOf { words[it].toDouble() }.toFloat() + space * (r.last - r.first)
    // widest[i]: the widest row when the first i words are on the rows made so far; cuts tells where the last one starts.
    var widest = List(n + 1) { if (it == 0) 0f else Float.POSITIVE_INFINITY }
    val cuts = mutableListOf<List<Int>>()
    for (rows in 1..n) {
        val before = widest
        val from = List(n + 1) { end -> (0 until end).minByOrNull { maxOf(before[it], wide(it until end)) } ?: 0 }
        widest = List(n + 1) { end -> if (end == 0) Float.POSITIVE_INFINITY else maxOf(before[from[end]], wide(from[end] until end)) }
        cuts += from
        if (widest[n] <= room) break
    }
    var end = n
    return cuts.reversed().map { from -> (from[end] until end).also { end = from[end] } }.reversed()
}

/**
 * With all three scripts, Cyrillic and pronunciation stay one under the other, each on a single row: a line that is too
 * long for [width] gets smaller, both scripts together. When the person has enlarged the text ([scale] over 1) such a line
 * is divided instead, both scripts at the same words, so that it does grow. A script on its own is much bigger and may take two rows;
 * it shrinks only if a single word would not fit.
 */
@Composable
internal fun rememberLineSizes(song: Song, mode: Mode, scale: Float, accents: Boolean, width: Dp): List<LineSizes> {
    val measurer = rememberTextMeasurer(0)
    val density = LocalDensity.current
    return remember(song.id, mode, scale, accents, width, density) {
        with(density) {
            val room = width.toPx() * .99f
            fun wide(l: Line, f: Face, size: TextUnit, wholeLine: Boolean): Float {
                val r = measurer.measure(l.text(f, accents), faceStyle(f, size), softWrap = false, maxLines = 1)
                return if (wholeLine) r.multiParagraph.intrinsics.maxIntrinsicWidth else r.multiParagraph.intrinsics.minIntrinsicWidth
            }
            fun TextUnit.by(k: Float) = (toPx() * k).toSp()
            song.lines.map { l ->
                if (mode == Mode.ALL) {
                    val cy = (22 * scale).sp
                    val tr = (18.4f * scale).sp
                    val k = minOf(1f, room / wide(l, Face.CY, cy, true), room / wide(l, Face.TR, tr, true))
                    if (k == 1f || scale <= 1f) return@map LineSizes(cy.by(k), tr.by(k), (15 * scale).sp)
                    fun word(text: String, f: Face, size: TextUnit) = measurer.measure(text, faceStyle(f, size), softWrap = false, maxLines = 1).multiParagraph.intrinsics.maxIntrinsicWidth
                    val words = l.words.map { w -> maxOf(word(w.cy, Face.CY, cy), word(if (accents) w.tr else stripAccents(w.tr), Face.TR, tr)) }
                    val pieces = splitRows(words, maxOf(word("\u00A0", Face.CY, cy), word("\u00A0", Face.TR, tr)), room)
                    // Only a word too long for the screen still makes the line smaller.
                    val fit = minOf(1f, room / words.max())
                    LineSizes(cy.by(fit), tr.by(fit), (15 * scale).sp, pieces)
                } else {
                    fun big(f: Face, size: Float) = (size * scale).sp.let { it.by(minOf(1f, room / wide(l, f, it, false))) }
                    LineSizes(big(Face.CY, 30f), big(Face.TR, 28f), big(Face.IT, 26f))
                }
            }
        }
    }
}

/** The scripts of a line. In single-script modes [turn] shows another one instead. */
@Composable
internal fun LineFaces(line: Line, mode: Mode, turn: Int, sizes: LineSizes, accents: Boolean, onWord: ((Word) -> Unit)?, onTap: () -> Unit, active: Int?) {
    if (mode == Mode.ALL) {
        sizes.pieces.ifEmpty { listOf(line.words.indices) }.forEachIndexed { i, piece ->
            if (i > 0) Spacer(Modifier.height(5.dp))
            val part = if (sizes.pieces.isEmpty()) line else line.copy(words = line.words.slice(piece))
            val here = active?.minus(piece.first)
            LineFace(part, Face.CY, sizes, true, accents, onWord, onTap, here)
            LineFace(part, Face.TR, sizes, true, accents, onWord, onTap, here)
        }
        LineFace(line, Face.IT, sizes, true, accents, null, onTap, null)
    } else {
        val base = when (mode) { Mode.CY -> 0; Mode.TR -> 1; else -> 2 }
        LineFace(line, Face.entries[(base + turn) % 3], sizes, false, accents, onWord, onTap, active)
    }
}

/** The rectangle of a word inside the drawn text. */
private fun TextLayoutResult.box(word: IntRange): Rect? {
    if (word.isEmpty() || word.last >= layoutInput.text.length) return null
    val a = getBoundingBox(word.first)
    val b = getBoundingBox(word.last)
    return Rect(minOf(a.left, b.left), a.top, maxOf(a.right, b.right), a.bottom)
}

/** [active] is the word being sung: negative when it comes before this part of the line, past the end when it comes after. */
@Composable
private fun LineFace(line: Line, face: Face, sizes: LineSizes, together: Boolean, accents: Boolean, onWord: ((Word) -> Unit)?, onTap: () -> Unit, active: Int?) {
    val style = faceStyle(face, sizes[face])
    if (face == Face.IT) {
        Text(line.it, color = if (together) Color(0xFFA3B5CC) else K.txt, style = style)
        return
    }
    val words = remember(line, face, accents) { line.words.map { w -> if (face == Face.CY) w.cy else if (accents) w.tr else stripAccents(w.tr) } }
    val ranges = remember(words) { var at = 0; words.map { w -> (at until at + w.length).also { at += w.length + 1 } } }
    val color = if (face == Face.CY) K.txt else K.gold
    val text = remember(words, active, color) {
        buildAnnotatedString {
            append(words.joinToString(" "))
            if (active != null && active < ranges.lastIndex) addStyle(SpanStyle(color = color.copy(alpha = .6f)), ranges[(active + 1).coerceAtLeast(0)].first, length)
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // The mark fades from one word to the next.
    var lit by remember { mutableStateOf<Int?>(null) }
    var before by remember { mutableStateOf<Int?>(null) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(active) {
        if (active != lit) {
            before = lit
            lit = active
            fade.snapTo(0f)
        }
        fade.animateTo(1f, tween(160))
    }
    val tap by rememberUpdatedState(onTap)
    val word by rememberUpdatedState(onWord)
    Text(
        text, color = color, style = style, softWrap = !together, maxLines = if (together) 1 else Int.MAX_VALUE,
        onTextLayout = { layout = it },
        modifier = Modifier
            .then(if (onWord == null) Modifier else Modifier
                .semantics { customActions = line.words.map { w -> CustomAccessibilityAction(w.cy) { word?.invoke(w); true } } }
                .pointerInput(line, words) {
                    detectTapGestures { at ->
                        val hit = ranges.indexOfFirst { layout?.box(it)?.contains(at) == true }
                        if (hit >= 0) word?.invoke(line.words[hit]) else tap()
                    }
                })
            .drawBehind {
                fun mark(i: Int?, alpha: Float) {
                    val b = i?.let(ranges::getOrNull)?.let { layout?.box(it) } ?: return
                    val pad = 2.dp.toPx()
                    drawRoundRect(K.gold.copy(alpha = .28f * alpha), Offset(b.left - pad, b.top), b.size.copy(width = b.width + 2 * pad), CornerRadius(6.dp.toPx()))
                }
                mark(before, 1 - fade.value)
                mark(lit, fade.value)
            },
    )
}

/** Fades the text at the two edges: under the garland, and before the landscape at the bottom. */
internal fun Modifier.fadeEdges(garland: Boolean, ground: Boolean, solidTo: Float): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val h = size.height.coerceAtLeast(1f)
        val from = if (garland) 26.dp.toPx() / h else 0f
        val full = from + (if (garland) 44 else 34).dp.toPx() / h
        val gone = if (ground) 1 - 58.dp.toPx() / h else 1f
        val solid = minOf(solidTo, gone - 40.dp.toPx() / h)
        // On a very low screen there is no room for the fades.
        if (full < solid) drawRect(
            Brush.verticalGradient(from to Color.Transparent, full to Color.Black, solid to Color.Black, gone to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }

/** Where the line being sung is read, as a share of the height of the text. */
private const val READING_LINE = .36f

/** Measured on the phone: the highlight came about 0.7 s after the word was sung. */
internal const val WORD_LEAD_MS = 700L

/** The song that follows the audio, written out as it is sung and moving only downwards. */
@Composable
internal fun SongFlow(vm: PlayerActions, ui: PlayerUi, song: Song, sizes: List<LineSizes>, onWord: (Word) -> Unit, modifier: Modifier = Modifier,
    /** Taken by the landscape at the foot: the buttons stay above it. */
    foot: Dp = 0.dp,
    /** Called as each word begins to be sung; true with the last one of its line. */
    onSung: (Boolean) -> Unit = {},
) {
    val rows = remember(song.id, ui.marks) { passes(ui.marks, song.lines.size) }
    // With animations turned off on the phone the text moves only when the line changes.
    val byLine = ui.scroll == Scroll.BY_LINE || !ValueAnimator.areAnimatorsEnabled()
    val motion = remember(rows, byLine) { SongMotion(rows.mapNotNull { it.t }, byLine) }
    val turns = remember(rows, ui.mode) { mutableStateMapOf<Int, Int>() }
    val live by rememberUpdatedState(ui)

    LaunchedEffect(motion, ui.isPlaying) {
        motion.position(live.posMs, live.isPlaying)
        if (!live.isPlaying) return@LaunchedEffect
        var last = withInfiniteAnimationFrameNanos { it }
        while (true) withInfiniteAnimationFrameNanos { now ->
            motion.position(live.posMs, true)
            motion.frame(((now - last) / 1e6).coerceAtMost(100.0), true, live.speed)
            last = now
        }
    }
    var taps by remember { mutableIntStateOf(0) }
    // Paused: move only when the person goes to another point, then rest.
    LaunchedEffect(motion, if (ui.isPlaying) null else ui.posMs, taps) {
        if (live.isPlaying) return@LaunchedEffect
        motion.position(live.posMs, false)
        motion.rest()
    }

    val weights = remember(song.id) { song.lines.map { l -> l.words.map { w -> w.cy.count { it.isLetter() } } } }
    val active by remember(motion, rows, ui.marks) {
        derivedStateOf { rows.getOrNull(motion.pass)?.let { activeWord(ui.marks, motion.now, weights[it.line], leadMs = WORD_LEAD_MS) } }
    }
    val sung by rememberUpdatedState(onSung)
    LaunchedEffect(motion, rows) {
        snapshotFlow { motion.pass to active }.collect { (pass, word) ->
            if (word != null && live.isPlaying) sung(word == weights[rows[pass].line].lastIndex)
        }
    }
    var height by remember { mutableIntStateOf(0) }
    // Where the first line waits for the singing to start: just under the garland, clear of the fade.
    val first = if (ui.decor != Decor.NONE) 60.dp else 24.dp
    val drag = rememberScrollableState { motion.drag(it) }
    // The rows must not depend on the whole [ui]: it changes with the position, five times a second, and drawing
    // every row again each time makes the text stutter.
    val mode = ui.mode
    val accents = ui.showAccents
    val picture = ui.decor.style.foot
    // Where the song was before a tap on a line moved it, so that a tap by mistake can be undone.
    var before by remember(motion) { mutableStateOf<Long?>(null) }
    LaunchedEffect(before) { if (before != null) { delay(UNDO_MS); before = null } }
    LaunchedEffect(motion.held) { if (motion.held) before = null }
    Box(modifier.fillMaxSize().clipToBounds().scrollable(drag, Orientation.Vertical)) {
        Layout(
            modifier = Modifier.graphicsLayer { translationY = height * READING_LINE - motion.y },
            content = {
                rows.forEachIndexed { i, p ->
                    val current = i == motion.pass
                    SungLine(
                        song.lines[p.line], mode, turns[i] ?: 0, sizes[p.line], accents,
                        light = if (current) 1f else if (p.t != null && i < motion.pass) .32f else .62f,
                        active = if (current) active else null, onWord = onWord,
                    ) {
                        if (mode != Mode.ALL && i == motion.pass) turns[i] = ((turns[i] ?: 0) + 1) % 3
                        // A line without a time leads nowhere: the text stays where the person put it.
                        if (p.t != null) {
                            before = motion.now.takeIf { abs(it - p.t) > 1000 }
                            motion.follow()
                            taps++
                            vm.seekTo(p.t)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.TopCenter) {
                    picture?.let { Image(painterResource(it), null) }
                }
            },
        ) { items, box ->
            val placed = items.map { it.measure(Constraints(maxWidth = box.maxWidth)) }
            var y = 0
            val tops = placed.map { p -> y.toFloat().also { y += p.height } }
            height = box.maxHeight
            // The last item is the picture that closes the song: the text ends just before it.
            motion.layout(tops.dropLast(1), tops.last(), (box.maxHeight * READING_LINE - first.toPx()).coerceAtLeast(0f))
            layout(box.maxWidth, box.maxHeight) { placed.forEachIndexed { i, p -> p.place(0, tops[i].toInt()) } }
        }
    }
    Box(Modifier.fillMaxSize().padding(bottom = foot + 14.dp), contentAlignment = Alignment.BottomCenter) {
        Pill(motion.held, R.drawable.ph_music_notes, "Riprendi lo scorrimento") { motion.follow(); taps++ }
        var last by remember { mutableLongStateOf(0) }
        before?.let { last = it }
        Pill(before != null && !motion.held, R.drawable.ph_arrow_counter_clockwise, "Torna a %d:%02d".format(last / 60_000, last / 1000 % 60)) {
            vm.seekTo(last)
            before = null
        }
    }
}

/** How long a jump made by tapping a line can be undone. */
private const val UNDO_MS = 8000L

/** A button over the text, there only while it is needed. */
@Composable
private fun Pill(visible: Boolean, icon: Int, label: String, onClick: () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(200)) + slideInVertically(tween(250)) { it / 2 }, exit = fadeOut(tween(150))) {
        Row(
            Modifier.heightIn(min = 48.dp).clip(CircleShape).background(K.gold).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Ph(icon, tint = Color.Black, size = 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(label, color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SungLine(line: Line, mode: Mode, turn: Int, sizes: LineSizes, accents: Boolean, light: Float, active: Int?, onWord: (Word) -> Unit, onTap: () -> Unit) {
    val alpha by animateFloatAsState(light, tween(450), label = "light")
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer { this.alpha = alpha; compositingStrategy = CompositingStrategy.ModulateAlpha }
            .clickable(interactionSource = null, indication = null, onClick = onTap)
            .padding(horizontal = 16.dp, vertical = if (mode == Mode.ALL) 11.dp else 15.dp),
    ) { LineFaces(line, mode, turn, sizes, accents, onWord, onTap, active) }
}

/** Frames until the text has reached its place. */
private suspend fun SongMotion.rest() {
    var last = 0L
    while (!settled) withFrameNanos { now ->
        if (last != 0L) frame((now - last) / 1e6, false, 1f)
        last = now
    }
}
