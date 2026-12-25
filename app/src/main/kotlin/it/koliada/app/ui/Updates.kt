package it.koliada.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.BuildConfig
import it.koliada.app.R
import it.koliada.app.play.PlayerUi
import it.koliada.app.update.Step
import it.koliada.app.update.UpdateActions
import it.koliada.app.update.UpdateUi
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

/** The icon of the app, as on the home screen of the phone. */
@Composable
internal fun AppIcon(size: Dp) {
    Box(Modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
        // The launcher shows the middle two thirds of the two layers.
        listOf(R.drawable.ic_bg, R.drawable.ic_fg).forEach { Image(painterResource(it), null, Modifier.requiredSize(size * 1.5f)) }
    }
}

/** What the update is doing, or what one can do about it. */
private fun status(u: UpdateUi): String = u.error ?: when (u.step) {
    Step.DOWNLOADING -> "La scarico… ${u.percent}%"
    Step.INSTALLING -> "La installo: Koliada si chiude un momento"
    Step.READY -> "Scaricata, pronta da installare"
    else -> u.release?.notes?.joinToString(" · ") { it.substringBefore(":") }?.ifBlank { null } ?: "C'è una nuova versione"
}

internal val UpdateUi.proposed get() = release != null && !hidden && step != Step.CHECKING

/** Pulling the library down looks for a new version, and always says how it went: here, or with the [UpdateCard]. */
@OptIn(ExperimentalMaterial3Api::class)
@Stable
internal class UpdatePull(val state: PullToRefreshState) {
    /** From the moment the finger lets go until the answer has been read. */
    var asked by mutableStateOf(false)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberUpdatePull(update: UpdateUi): UpdatePull {
    val state = rememberPullToRefreshState()
    val pull = remember(state) { UpdatePull(state) }
    LaunchedEffect(pull.asked, update.step, update.error, update.hidden) {
        if (!pull.asked || update.step == Step.CHECKING) return@LaunchedEffect
        if (!update.proposed) delay(ANSWER_MS)
        pull.asked = false
    }
    return pull
}

private const val ANSWER_MS = 4000L

/** For the library: pulls what the songs, already at the top, no longer scroll. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Modifier.pullToCheck(pull: UpdatePull, update: UpdateUi, actions: UpdateActions): Modifier {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pull) {
        snapshotFlow { !pull.asked && pull.state.distanceFraction >= 1f }.drop(1).collect { if (it) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
    }
    return pullToRefresh(
        isRefreshing = pull.asked && update.step == Step.CHECKING, state = pull.state, threshold = 56.dp,
        enabled = update.step != Step.DOWNLOADING && update.step != Step.INSTALLING,
    ) { pull.asked = true; actions.check() }
}

/** The strip that opens above the songs: what pulling does, and then the answer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PullStrip(pull: UpdatePull, update: UpdateUi, ui: PlayerUi) {
    val open = animateFloatAsState(if (pull.asked) 1f else 0f, if (ui.calm) tween(250) else snap(), label = "strip")
    val shown by remember(pull) { derivedStateOf { open.value > 0f || pull.state.distanceFraction > 0f } }
    if (!shown) return
    val far by remember(pull) { derivedStateOf { pull.state.distanceFraction >= 1f } }
    val answering by remember(pull) { derivedStateOf { pull.asked || open.value > 0f } }
    val checking = pull.asked && update.step == Step.CHECKING
    // Kept while the strip closes.
    val last = remember { arrayOf(R.drawable.ph_check_circle to "") }
    if (pull.asked && !checking && !update.proposed) {
        last[0] = update.error?.let { R.drawable.ph_warning_circle to it } ?: (R.drawable.ph_check_circle to "Hai già l'ultima versione, la ${BuildConfig.VERSION_NAME}")
    }
    val (icon, text) = when {
        checking || (answering && last[0].second.isEmpty()) -> null to "Cerco una nuova versione…"
        answering -> last[0]
        far -> null to "Lascia per controllare"
        else -> null to "Tira per cercare una nuova versione"
    }
    val height = 48.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    Box(
        // As high as it is open: read only while measuring.
        Modifier.fillMaxWidth().clipToBounds().layout { child, limits ->
            val full = height.roundToPx()
            val placed = child.measure(limits.copy(minHeight = full, maxHeight = full))
            val now = (full * maxOf(open.value, pull.state.distanceFraction.coerceIn(0f, 1.3f))).roundToInt()
            layout(placed.width, now) { placed.place(0, now - full) }
        },
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Ph(icon, tint = K.gold, size = 22.dp) else {
                val turning = if (checking && ui.calm) rememberInfiniteTransition(label = "flake").animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "flake") else null
                Ph(R.drawable.ph_snowflake, Modifier.graphicsLayer { rotationZ = turning?.value ?: (pull.state.distanceFraction * 180f) }, K.gold, 22.dp)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text, Modifier.weight(1f, fill = false).semantics { if (answering) liveRegion = LiveRegionMode.Polite },
                color = if (answering) K.txt else K.mut, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Above the songs, when there is a new version. */
@Composable
internal fun UpdateCard(update: UpdateUi, actions: UpdateActions, ui: PlayerUi, modifier: Modifier = Modifier, onOpen: () -> Unit = {}) {
    // Keep showing it while it goes away.
    var last by remember { mutableStateOf(update) }
    val shown = update.proposed
    if (shown) last = update
    AnimatedVisibility(
        shown, modifier,
        enter = if (ui.calm) expandVertically(tween(300)) + fadeIn(tween(300)) else EnterTransition.None,
        exit = if (ui.calm) shrinkVertically(tween(250)) + fadeOut(tween(200)) else ExitTransition.None,
    ) {
        val shape = RoundedCornerShape(14.dp)
        val done by animateFloatAsState(if (last.step == Step.DOWNLOADING) last.percent / 100f else 0f, if (ui.calm) tween(200) else snap(), label = "download")
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp).fillMaxWidth().clip(shape).background(K.card2).clickable(onClickLabel = "Mostra le novità", onClick = onOpen)
                .drawBehind { drawRect(K.gold, size = Size(size.width * done, 3.dp.toPx())) }
                .border(1.dp, K.gold.copy(alpha = .45f), shape).padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Koliada ${last.release?.version}", color = K.txt, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(status(last), color = if (last.error != null) K.gold else K.mut, fontSize = 12.sp, lineHeight = 16.sp, maxLines = if (last.error != null) 4 else 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            if (last.step == Step.AVAILABLE || last.step == Step.READY) GoldButton(last, ui, actions::update)
            if (last.step != Step.INSTALLING) {
                val press = rememberPress(ui)
                val label = if (last.step == Step.DOWNLOADING) "Annulla l'aggiornamento" else "Aggiorna più tardi"
                Box(
                    press.modifier.size(40.dp).clip(CircleShape).clickable(press.source, LocalIndication.current, role = Role.Button, onClick = actions::dismiss)
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) { Ph(R.drawable.ph_x, tint = K.mut, size = 18.dp) }
            }
        }
    }
}

@Composable
private fun GoldButton(update: UpdateUi, ui: PlayerUi, onClick: () -> Unit) {
    val press = rememberPress(ui, .94f)
    Box(
        press.modifier.heightIn(min = 40.dp).clip(CircleShape).background(K.gold)
            .clickable(press.source, LocalIndication.current, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(if (update.step == Step.READY) "Installa" else "Aggiorna", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
}

/** In the options: which version this is, what is new in the next one, and whether to look for it. */
@Composable
internal fun UpdateOptions(update: UpdateUi, actions: UpdateActions, ui: PlayerUi) {
    val release = update.release
    OptionsCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (release != null) "Koliada ${release.version}" else "Koliada ${BuildConfig.VERSION_NAME}", color = K.txt, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        update.error != null -> update.error
                        update.step == Step.CHECKING -> "Controllo…"
                        update.step == Step.DOWNLOADING || update.step == Step.INSTALLING || update.step == Step.READY -> status(update)
                        release != null -> "Nuova versione" + (if (release.bytes > 0) " · %.0f MB".format(release.bytes / 1048576f) else "") + " · ora hai la ${BuildConfig.VERSION_NAME}"
                        update.step == Step.CURRENT -> "È l'ultima versione"
                        else -> "È una versione di prova"
                    },
                    color = if (update.error != null) K.gold else K.mut, fontSize = 12.sp, lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            when (update.step) {
                Step.AVAILABLE, Step.READY -> GoldButton(update, ui, actions::update)
                Step.DOWNLOADING -> TextButton(actions::dismiss) { Text("Annulla") }
                Step.INSTALLING -> {}
                else -> TextButton(actions::check, enabled = update.step != Step.CHECKING) { Text("Controlla") }
            }
        }
        if (release != null && update.step != Step.CHECKING) release.notes.forEach {
            Row(Modifier.padding(top = 6.dp)) {
                Text("·", color = K.gold, fontSize = 13.sp, modifier = Modifier.width(12.dp))
                Text(it, color = K.mut, fontSize = 13.sp)
            }
        }
    }
    SwitchCard("Cerca da sola le nuove versioni", "Quando apri l'app, sulla pagina di Koliada su GitHub. Si scarica solo se tocchi «Aggiorna»", update.auto, actions::setAuto)
}
