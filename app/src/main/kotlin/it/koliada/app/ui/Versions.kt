package it.koliada.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.R
import it.koliada.app.data.Song
import it.koliada.app.net.Candidate
import it.koliada.app.play.PlayerActions
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status
import kotlinx.coroutines.launch

/** All the versions of the song, the synced one always on top. A tap chooses and closes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VersionsSheet(vm: PlayerActions, ui: PlayerUi, song: Song, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val (synced, others) = ui.candidates.partition { it.videoId == song.videoId }
    val row: @Composable (Candidate, String?) -> Unit = { v, tag ->
        VersionRow(v, song, tag, v.videoId == ui.videoId, v.videoId in ui.onPhone) {
            vm.pickVersion(v.videoId)
            scope.launch { state.hide() }.invokeOnCompletion { onDismiss() }
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = K.card) {
        Text("Versioni del canto", Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp).semantics { heading() }, color = K.txt, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        // Some of the song stays in sight above.
        LazyColumn(Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp * .64f).dp), contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 24.dp)) {
            items(synced, { it.videoId }) { row(it, "Sincronizzata col testo") }
            if (others.isNotEmpty()) item {
                Text("Altre versioni. Il testo non le segue: si scorre col dito.", Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 4.dp), color = K.mut, fontSize = 13.sp)
            }
            items(others, { it.videoId }) { row(it, if (it.videoId in ui.timed) "Con i tuoi tempi" else null) }
        }
    }
}

@Composable
private fun VersionRow(v: Candidate, song: Song, tag: String?, on: Boolean, onPhone: Boolean, onPick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (on) K.gold.copy(alpha = .14f) else if (tag != null) Color.White.copy(alpha = .05f) else Color.Transparent)
            .selectable(on, role = Role.RadioButton, onClick = onPick)
            .heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(on, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = K.gold, unselectedColor = K.mut))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            if (tag != null) Row(Modifier.padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Ph(R.drawable.ph_music_notes, tint = K.gold, size = 15.dp)
                Text(tag, Modifier.padding(start = 5.dp), color = K.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(v.title.ifBlank { song.title }, color = K.txt, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val about = listOfNotNull(
                v.uploader.ifBlank { null }, if (v.seconds > 0) "%d:%02d".format(v.seconds / 60, v.seconds % 60) else null, if (onPhone) "sul telefono" else null,
            )
            if (about.isNotEmpty()) Text(about.joinToString(" · "), color = K.mut, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Another version plays in place of the one that did not start: the person must know, and can try again. */
@Composable
internal fun MissedBar(vm: PlayerActions, ui: PlayerUi, song: Song, onList: () -> Unit) {
    val missed = ui.missed.takeIf { ui.status == Status.READY }
    // What is still shown while the bar goes away.
    var synced by remember { mutableStateOf(true) }
    if (missed != null) synced = missed == song.videoId
    AnimatedVisibility(
        missed != null,
        enter = if (ui.calm) expandVertically(tween(250)) + fadeIn(tween(250)) else EnterTransition.None,
        exit = if (ui.calm) shrinkVertically(tween(200)) + fadeOut(tween(200)) else ExitTransition.None,
    ) {
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp).background(K.card2, shape).border(1.dp, K.gold.copy(alpha = .4f), shape)
                .padding(start = 14.dp, bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Row {
                Ph(R.drawable.ph_warning_circle, Modifier.padding(top = 12.dp), K.gold, 22.dp)
                Column(Modifier.weight(1f).padding(start = 10.dp, top = 12.dp)) {
                    Text("Questa è un'altra versione", color = K.txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(if (synced) "Quella sincronizzata col testo oggi non parte." else "Quella che hai scelto oggi non parte.", color = K.txt, fontSize = 14.sp, lineHeight = 19.sp)
                }
                TopButton(R.drawable.ph_x, "Chiudi l'avviso", K.mut, onClick = vm::dismissMissed)
            }
            Row(Modifier.padding(top = 10.dp, end = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onList, Modifier.weight(1f).heightIn(min = 48.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = .08f), contentColor = K.txt), contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Scegli dall'elenco") }
                Button(vm::retryMissed, Modifier.weight(1f).heightIn(min = 48.dp), colors = ButtonDefaults.buttonColors(containerColor = K.gold, contentColor = Color.Black)) { Text("Riprova", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
