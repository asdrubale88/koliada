package it.koliada.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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

/** The icon of the app, as on the home screen of the phone. */
@Composable
private fun AppIcon(size: Dp) {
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

/** Above the songs, when there is a new version. */
@Composable
internal fun UpdateCard(update: UpdateUi, actions: UpdateActions, ui: PlayerUi, modifier: Modifier = Modifier) {
    // Keep showing it while it goes away.
    var last by remember { mutableStateOf(update) }
    val shown = update.release != null && !update.hidden && update.step != Step.CHECKING
    if (shown) last = update
    AnimatedVisibility(
        shown, modifier,
        enter = if (ui.calm) expandVertically(tween(300)) + fadeIn(tween(300)) else EnterTransition.None,
        exit = if (ui.calm) shrinkVertically(tween(250)) + fadeOut(tween(200)) else ExitTransition.None,
    ) {
        val shape = RoundedCornerShape(14.dp)
        val done by animateFloatAsState(if (last.step == Step.DOWNLOADING) last.percent / 100f else 0f, if (ui.calm) tween(200) else snap(), label = "download")
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp).fillMaxWidth().clip(shape).background(K.card2)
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
    Text("Aggiornamenti", color = K.gold, fontWeight = FontWeight.SemiBold)
    Row(
        Modifier.fillMaxWidth().toggleable(update.auto, role = Role.Switch, onValueChange = actions::setAuto).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Cerca da sola le nuove versioni", color = K.txt)
            Text("Quando apri l'app, sulla pagina di Koliada su GitHub. Si scarica solo se tocchi «Aggiorna»", color = K.mut, fontSize = 12.sp)
        }
        Switch(update.auto, onCheckedChange = null)
    }
    val release = update.release
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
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
