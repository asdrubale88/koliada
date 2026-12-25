package it.koliada.app.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.BuildConfig
import it.koliada.app.R
import it.koliada.app.play.PlayerUi
import it.koliada.app.update.Release
import it.koliada.app.update.Step
import it.koliada.app.update.UpdateActions
import it.koliada.app.update.UpdateUi
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

// The drawer of TagliaTreno's new versions, by the same author, in the night of Koliada's icon.

private val NIGHT = Brush.verticalGradient(listOf(Color(0xFF0F2547), Color(0xFF2A5CA3)))
/** The two blues of the stripes: the text on them is white. */
private val STRIPE = Color(0xFF24528F)
private val STRIPE_LIGHT = Color(0xFF2F6FC0)
private val STRIPE_WIDTH = 26.dp
private val CORNER = 32.dp
private const val SETTLE_MS = 800L
private const val FOLD_MS = 350

/** The new version is on its way: only the band at the top shows, and the songs below stay in use. */
internal val UpdateUi.working get() = step == Step.DOWNLOADING || step == Step.INSTALLING

/** Calls [onOffer] when a new version should show itself, once the library has been [free] for a moment. */
@Composable
internal fun OfferUpdate(update: UpdateUi, actions: UpdateActions, free: Boolean, onOffer: () -> Unit) {
    val offer by rememberUpdatedState(onOffer)
    val waiting = free && update.proposed
    LaunchedEffect(actions, update.release?.version, waiting) {
        if (!waiting) return@LaunchedEffect
        delay(SETTLE_MS) // not during the first frames of the page
        if (actions.offer()) offer()
    }
}

/** The new version, in a drawer that drops from the top: what it brings and, while it comes down, only a band that is its progress bar. */
@Composable
internal fun UpdateDrawer(open: Boolean, update: UpdateUi, actions: UpdateActions, ui: PlayerUi, onClose: () -> Unit) {
    val shown = open && update.release != null
    val veiled = shown && !update.working
    BackHandler(enabled = shown, onBack = onClose)
    val dim = animateFloatAsState(if (veiled) 1f else 0f, if (ui.calm) spring(stiffness = Spring.StiffnessMediumLow) else snap(), label = "dim")
    val dimmed by remember { derivedStateOf { dim.value > .01f } }
    if (veiled || dimmed) Box(
        Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = .6f * dim.value.coerceIn(0f, 1f))) }.then(if (!veiled) Modifier else Modifier
            .semantics { contentDescription = "Chiudi e torna ai canti"; traversalIndex = 1f }
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClose)),
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            shown,
            // Without a bounce: past its place it would leave a gap at the top of the screen.
            enter = if (ui.calm) slideInVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { -it } else EnterTransition.None,
            exit = if (ui.calm) slideOutVertically(tween(250)) { -it } else ExitTransition.None,
        ) {
            // Kept while it slides away.
            var last by remember { mutableStateOf(update) }
            if (shown) last = update
            last.release?.let { Drawer(last, it, actions, ui, onClose) }
        }
    }
}

@Composable
private fun Drawer(update: UpdateUi, release: Release, actions: UpdateActions, ui: PlayerUi, onClose: () -> Unit) {
    val working = update.working
    val done = animateFloatAsState(if (update.step == Step.INSTALLING) 1f else update.percent / 100f, if (ui.calm) tween(200) else snap(), label = "download")
    val sky = animateFloatAsState(if (working) 0f else 1f, if (ui.calm) tween(FOLD_MS) else snap(), label = "sky")
    val close by rememberUpdatedState(onClose)
    var drag by remember { mutableFloatStateOf(0f) }
    val lifted = animateFloatAsState(drag, if (drag == 0f && ui.calm) spring() else snap(), label = "lifted")
    Column(
        Modifier.graphicsLayer { translationY = lifted.value }.widthIn(max = 600.dp).fillMaxWidth()
            // Room below, so that a long list of news never pushes the buttons off the screen.
            .navigationBarsPadding()
            .clip(RoundedCornerShape(bottomStart = CORNER, bottomEnd = CORNER)).background(K.card)
            .then(if (working) Modifier.stripes { done.value } else Modifier)
            // Touches stay here instead of reaching what is behind. A pull upwards closes.
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { if (drag < -48.dp.toPx()) close() else drag = 0f }, onDragCancel = { drag = 0f },
                ) { _, by -> drag = (drag + by).coerceAtMost(0f) }
            }
            .semantics { isTraversalGroup = true; traversalIndex = 0f }
            .padding(bottom = 10.dp),
    ) {
        Head(update, release, { sky.value }, ui, onCancel = actions::dismiss) {
            // During a download it only puts the drawer away; otherwise this version no longer shows itself.
            if (!working) actions.dismiss()
            onClose()
        }
        // The download takes only the band at the top: the rest folds up into it.
        AnimatedVisibility(
            !working, Modifier.weight(1f, fill = false),
            enter = if (ui.calm) expandVertically(tween(FOLD_MS), Alignment.Top) + fadeIn(tween(FOLD_MS)) else EnterTransition.None,
            exit = if (ui.calm) shrinkVertically(tween(FOLD_MS), Alignment.Top) + fadeOut(tween(FOLD_MS / 2)) else ExitTransition.None,
        ) {
            Column(Modifier.padding(bottom = 12.dp)) {
                val scroll = rememberScrollState()
                // Long notes scroll here; the buttons stay in view.
                Column(Modifier.weight(1f, fill = false).verticalScroll(scroll, enabled = scroll.maxValue > 0).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    release.notes.ifEmpty { listOf("C'è una nuova versione di Koliada") }.forEach { Note(it) }
                }
                val said = update.error ?: if (update.step == Step.READY) "Già scaricata, pronta da installare" else null
                if (said != null) Text(said, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), color = K.gold, fontSize = 13.sp)
                Buttons {
                    DrawerButton("Più tardi", K.card2, K.txt, ui, Modifier.weight(1f)) { if (!working) onClose() }
                    DrawerButton(if (update.step == Step.READY) "Installa" else "Aggiorna", K.gold, Color.Black, ui, Modifier.weight(1.6f)) { if (!working) actions.update() }
                }
            }
        }
        Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 4.dp).background(Color.White.copy(alpha = .3f), CircleShape))
    }
}

/** The icon and the version, on the sky of the icon. During the download the percentage takes the place of the version, on the stripes. */
@Composable
private fun Head(update: UpdateUi, release: Release, sky: () -> Float, ui: PlayerUi, onCancel: () -> Unit, onClose: () -> Unit) {
    val working = update.working
    val installing = update.step == Step.INSTALLING
    // With huge letters the button goes below, or the percentage would have no room.
    val narrow = LocalDensity.current.fontScale > 1.3f
    val cancel = @Composable { modifier: Modifier -> DrawerButton("Annulla", Color.Black.copy(alpha = .42f), Color.White, ui, modifier, onCancel) }
    Column(Modifier.fillMaxWidth().drawBehind { drawRect(NIGHT, alpha = sky()) }.statusBarsPadding().padding(top = 12.dp, bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.border(2.dp, K.gold, CircleShape).padding(2.dp)) { AppIcon(64.dp) }
            Spacer(Modifier.width(14.dp))
            Column(
                Modifier.weight(1f).then(
                    if (working) Modifier.semantics(mergeDescendants = true) { progressBarRangeInfo = ProgressBarRangeInfo(if (installing) 1f else update.percent / 100f, 0f..1f) }
                    else Modifier,
                ),
            ) {
                val label = when { installing -> "INSTALLO LA ${release.version}"; working -> "SCARICO LA ${release.version}"; else -> "NUOVA VERSIONE" }
                val mega = release.bytes / 1048576f
                val below = when {
                    installing -> "Koliada si chiude un momento"
                    working -> if (mega > 0) "%.0f di %.0f MB".format(mega * update.percent / 100, mega) else ""
                    else -> (if (mega > 0) "%.0f MB · ".format(mega) else "") + "ora hai la ${BuildConfig.VERSION_NAME}"
                }
                Text(label, color = K.gold, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (installing) "100%" else if (working) "${update.percent}%" else release.version,
                    color = Color.White, fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(below, color = Color.White.copy(alpha = .85f), fontSize = 12.sp, lineHeight = 16.sp)
            }
            if (working && !installing && !narrow) cancel(Modifier.height(48.dp))
            val press = rememberPress(ui)
            Box(
                press.modifier.size(48.dp).clip(CircleShape).clickable(press.source, LocalIndication.current, role = Role.Button, onClick = onClose)
                    .semantics { contentDescription = if (working) "Nascondi l'avanzamento" else "Non mostrare più questa versione" },
                contentAlignment = Alignment.Center,
                // Up, where the band goes: a cross would look like stopping the download.
            ) { Ph(if (working) R.drawable.ph_caret_up else R.drawable.ph_x, tint = Color.White, size = 22.dp) }
        }
        if (working && !installing && narrow) Buttons { cancel(Modifier.weight(1f)) }
    }
}

@Composable
private fun Buttons(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(start = 16.dp, end = 16.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun DrawerButton(text: String, back: Color, ink: Color, ui: PlayerUi, modifier: Modifier, onClick: () -> Unit) {
    val press = rememberPress(ui, .96f)
    Box(
        modifier.then(press.modifier).fillMaxHeight().heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(back)
            .clickable(press.source, LocalIndication.current, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
}

/** Diagonal stripes over the left [fraction] of the drawer, read while drawing. */
private fun Modifier.stripes(fraction: () -> Float): Modifier = drawWithCache {
    val period = STRIPE_WIDTH.toPx() * 2
    val angle = Math.toRadians(115.0) // across and a little down
    val brush = Brush.linearGradient(
        0f to STRIPE, .5f to STRIPE, .5f to STRIPE_LIGHT, 1f to STRIPE_LIGHT,
        start = Offset.Zero, end = Offset((sin(angle) * period).toFloat(), (-cos(angle) * period).toFloat()), tileMode = TileMode.Repeated,
    )
    onDrawBehind { clipRect(right = size.width * fraction().coerceIn(0f, 1f)) { drawRect(brush) } }
}

/** One piece of news, with a picture guessed from its words. What comes before the colon is its title. */
@Composable
private fun Note(note: String) {
    val title = note.substringBefore(": ", "")
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(K.card2, CircleShape), contentAlignment = Alignment.Center) { Ph(noteIcon(note), tint = K.gold, size = 20.dp) }
        Spacer(Modifier.width(12.dp))
        Text(
            buildAnnotatedString {
                if (title.isNotEmpty()) withStyle(SpanStyle(color = K.txt, fontWeight = FontWeight.Bold)) { append(title); append("\n") }
                append(if (title.isEmpty()) note else note.substringAfter(": ").replaceFirstChar(Char::uppercase))
            },
            color = if (title.isEmpty()) K.txt else K.mut, fontSize = 13.sp, lineHeight = 18.sp,
        )
    }
}

@DrawableRes
internal fun noteIcon(note: String): Int {
    // The title says it best; the rest only if the title says nothing.
    for (text in listOf(note.substringBefore(": ").lowercase(), note.lowercase())) {
        fun has(vararg words: String) = words.any { it in text }
        when {
            has("aggiorna", "version") -> return R.drawable.ph_arrow_counter_clockwise
            has("sent", "voce", "voci", "volume", "suon", "campan") -> return R.drawable.ph_speaker_high
            has("music", "cant", "coro", "testo") -> return R.drawable.ph_music_notes
            has("opzion", "scelt") -> return R.drawable.ph_gear
            has("neve", "città", "case", "casa", "inverno") -> return R.drawable.ph_snowflake
        }
    }
    return R.drawable.ph_star
}
