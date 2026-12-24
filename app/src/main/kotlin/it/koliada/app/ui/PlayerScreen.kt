package it.koliada.app.ui

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.R
import it.koliada.app.data.activeWord
import it.koliada.app.data.Line
import it.koliada.app.data.Mode
import it.koliada.app.data.Word
import it.koliada.app.data.stripAccents
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.PlayerActions
import it.koliada.app.play.Status
import java.util.Locale

private enum class Face { CY, TR, IT }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(vm: PlayerActions, ui: PlayerUi, onBack: () -> Unit) {
    val song = ui.song ?: return
    val scale = listOf(0.85f, 1f, 1.2f)[ui.textSize]
    val listState = rememberLazyListState()
    var wordSheet by remember { mutableStateOf<Word?>(null) }
    var editor by remember { mutableStateOf(false) }
    // Per-line face in single-language modes: tapping a line rotates it.
    val rotation = remember(song.id, ui.mode) { mutableStateMapOf<Int, Int>() }

    LaunchedEffect(ui.current) {
        if (ui.current !in song.lines.indices) return@LaunchedEffect
        // A visible line glides to the top with an eased, constant-length motion; a far one (a refrain) uses the list's own jump.
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == ui.current }
        if (item != null) listState.animateScrollBy(item.offset.toFloat(), tween(500, easing = FastOutSlowInEasing))
        else listState.animateScrollToItem(ui.current)
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Ph(R.drawable.ph_caret_left, tint = K.gold, size = 20.dp); Text("Canti", color = K.gold) }
            Spacer(Modifier.weight(1f))
            if (ui.status == Status.READY && !ui.syncing && !ui.refining) TextButton({ editor = !editor }) { Ph(R.drawable.ph_timer, tint = if (editor) K.gold else K.mut, size = 20.dp); Spacer(Modifier.width(6.dp)); Text("Tempi", color = if (editor) K.gold else K.mut) }
            if (ui.candidates.size > 1) TextButton(onClick = vm::otherVersion) { Ph(R.drawable.ph_swap, tint = K.gold, size = 20.dp); Spacer(Modifier.width(6.dp)); Text("Altra versione", color = K.gold) }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(song.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = K.txt)
            SongNote(song.note, song.noteUk)
        }
        Spacer(Modifier.height(8.dp))
        AudioCard(vm, ui)
        val modes = listOf(Mode.ALL to "Tutto", Mode.CY to "Кирилиця", Mode.TR to "Pronuncia", Mode.IT to "Italiano")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            modes.forEachIndexed { i, (m, label) ->
                SegmentedButton(
                    selected = ui.mode == m, onClick = { vm.setMode(m) },
                    shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                    icon = {},
                    colors = koliadaSegmentColors(),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) { Text(label, fontSize = 12.sp, maxLines = 1, softWrap = false) }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
            itemsIndexed(song.lines) { i, line ->
                val cur = i == ui.current
                val onWord: ((Word) -> Unit)? = when {
                    ui.syncing -> null
                    ui.refining -> if (cur) { w -> vm.selectWord(line.words.indexOfFirst { it === w }) } else null
                    else -> { w -> wordSheet = w }
                }
                val active: Int? = if (cur && !ui.syncing && !ui.refining && ui.status == Status.READY && ui.marks.isNotEmpty())
                    activeWord(ui.marks, ui.posMs, line.words.map { w -> w.cy.count { it.isLetter() } }, leadMs = WORD_LEAD_MS) else null
                val shown: Int? = if (ui.refining && cur) ui.refineWord else active
                val times = ui.marks.filter { it.line == i && it.word <= 0 }.map { fmt(it.t) }
                val marked = times.isNotEmpty()
                // Background and brightness cross-fade: switching them in one frame read as a flash.
                val bg by animateColorAsState(if (cur) K.card2 else K.card2.copy(alpha = 0f), tween(350), label = "lineBg")
                val lineAlpha by animateFloatAsState(if (cur || ui.syncing) 1f else .55f, tween(350), label = "lineAlpha")
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .then(if (ui.syncing) Modifier.border(1.dp, if (marked) K.gold else K.mut.copy(alpha = .4f), RoundedCornerShape(12.dp)) else Modifier)
                        .clickable {
                            if (ui.mode != Mode.ALL && !ui.syncing && cur) rotation[i] = ((rotation[i] ?: 0) + 1) % 3
                            vm.tapLine(i)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .alpha(lineAlpha),
                ) {
                  Row {
                    Column(Modifier.weight(1f)) {
                    if (ui.mode == Mode.ALL) {
                        LineFace(line, Face.CY, scale, ui.showAccents, onWord, shown)
                        LineFace(line, Face.TR, scale, ui.showAccents, onWord, shown)
                        LineFace(line, Face.IT, scale, ui.showAccents, onWord)
                    } else {
                        val base = when (ui.mode) { Mode.CY -> 0; Mode.TR -> 1; else -> 2 }
                        LineFace(line, Face.entries[(base + (rotation[i] ?: 0)) % 3], scale, ui.showAccents, onWord, shown)
                    }
                    }
                    if (times.isNotEmpty()) Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                        times.take(2).forEach { Text(it, color = K.gold, fontSize = 11.sp) }
                        if (times.size > 2) Text("+${times.size - 2}", color = K.mut, fontSize = 11.sp)
                    }
                  }
                }
            }
            // Room below the last line, so that it too can reach the top.
            item { Spacer(Modifier.fillParentMaxHeight(.75f)) }
        }
        if (ui.syncing || ui.refining || ui.marks.isEmpty() || editor) SyncBar(vm, ui) { editor = false }
    }

    wordSheet?.let { w -> WordSheet(w, ui.showAccents) { wordSheet = null } }
}

/** Measured on the phone: the highlight came about 0.7 s after the word was sung. */
private const val WORD_LEAD_MS = 700L

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LineFace(line: Line, face: Face, scale: Float, accents: Boolean, onWord: ((Word) -> Unit)?, active: Int? = null) {
    when (face) {
        Face.IT -> Text(line.it, color = K.mut, fontSize = (15 * scale).sp)
        else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            line.words.forEachIndexed { wi, w ->
                val text = if (face == Face.CY) w.cy else if (accents) w.tr else stripAccents(w.tr)
                val mark by animateFloatAsState(if (active == wi) .28f else 0f, tween(160), label = "mark")
                val dim by animateFloatAsState(if (active != null && wi > active) .6f else 1f, tween(160), label = "dim")
                Text(
                    text,
                    color = if (face == Face.CY) K.txt else K.gold,
                    fontSize = (if (face == Face.CY) 20 * scale else 17 * scale).sp,
                    fontWeight = if (face == Face.CY) FontWeight.SemiBold else FontWeight.Normal,
                    fontStyle = if (face == Face.TR) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = TextDecoration.Underline.takeIf { false },
                    modifier = (if (onWord != null) Modifier.clickable { onWord(w) } else Modifier)
                        .background(K.gold.copy(alpha = mark), RoundedCornerShape(6.dp))
                        .alpha(dim),
                )
            }
        }
    }
}

@Composable
private fun AudioCard(vm: PlayerActions, ui: PlayerUi) {
    val ctx = LocalContext.current
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(K.card).padding(12.dp)) {
        when (ui.status) {
            Status.LOADING, Status.IDLE -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), color = K.gold, strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text(if (ui.candidates.isEmpty()) "Cerco il video su YouTube…" else "Preparo l'audio…", color = K.mut)
            }
            Status.ERROR -> Column {
                Text("Audio non disponibile", color = K.gold, fontWeight = FontWeight.SemiBold)
                Text(ui.error ?: "", color = K.mut, fontSize = 12.sp, maxLines = 5)
                Row {
                    TextButton(vm::retry) { Text("Riprova", color = K.gold) }
                    ui.videoId?.let { id ->
                        TextButton({ ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$id"))) }) { Text("Apri su YouTube", color = K.gold) }
                    }
                }
            }
            Status.READY -> {
                Text(ui.videoTitle, color = K.txt, fontSize = 13.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (ui.uploader.isNotBlank()) Text(ui.uploader, color = K.mut, fontSize = 11.sp, maxLines = 1)
                var drag by remember { mutableStateOf<Float?>(null) }
                Slider(
                    value = drag ?: if (ui.durMs > 0) ui.posMs.toFloat() / ui.durMs else 0f,
                    onValueChange = { drag = it },
                    onValueChangeFinished = { drag?.let { vm.seekTo((it * ui.durMs).toLong()) }; drag = null },
                    colors = SliderDefaults.colors(thumbColor = K.gold, activeTrackColor = K.gold, inactiveTrackColor = Color2),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${fmt(ui.posMs)} / ${fmt(ui.durMs)}", color = K.mut, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Ph(R.drawable.ph_rewind_fill, Modifier.clickable { vm.skip(-5000) }, K.txt, 28.dp)
                        Box(Modifier.size(46.dp).clip(CircleShape).background(K.gold).clickable(onClick = vm::togglePlay), contentAlignment = Alignment.Center) {
                            Ph(if (ui.isPlaying) R.drawable.ph_pause_fill else R.drawable.ph_play_fill, tint = androidx.compose.ui.graphics.Color.Black, size = 26.dp)
                        }
                        Ph(R.drawable.ph_fast_forward_fill, Modifier.clickable { vm.skip(5000) }, K.txt, 28.dp)
                    }
                    Spacer(Modifier.width(60.dp))
                }
            }
        }
    }
}

private val Color2 = androidx.compose.ui.graphics.Color(0xFF2B4466)

@Composable
private fun SyncBar(vm: PlayerActions, ui: PlayerUi, onClose: () -> Unit) {
    if (ui.status != Status.READY) return
    val ctx = LocalContext.current
    val any = ui.marks.isNotEmpty()
    val gold = ButtonDefaults.buttonColors(containerColor = K.gold, contentColor = androidx.compose.ui.graphics.Color.Black)
    Column(Modifier.fillMaxWidth().background(K.card).padding(horizontal = 12.dp, vertical = 6.dp)) {
        if (ui.syncing) Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { vm.tapLine(ui.current) }, modifier = Modifier.weight(1f).height(52.dp), colors = gold) {
                Text("Segna: riga ${ui.current + 1}", fontWeight = FontWeight.Bold)
            }
            if (any) TextButton(vm::undoMark) { Text("Annulla", color = K.mut) }
            TextButton({ vm.toggleSync(); onClose() }) { Text("Fatto", color = K.gold) }
        } else if (ui.refining) {
            val word = ui.song?.lines?.getOrNull(ui.current)?.words?.getOrNull(ui.refineWord)
            Button(onClick = vm::tapWord, modifier = Modifier.fillMaxWidth().height(56.dp), colors = gold) {
                Text("Segna: ${word?.cy ?: ""}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(vm::undoMark) { Text("Annulla", color = K.mut, fontSize = 13.sp) }
                TextButton(vm::skipPass) { Text("Salta riga", color = K.mut, fontSize = 13.sp) }
                TextButton({ vm.setSpeed(if (ui.speed < 1f) 1f else 0.75f) }) { Text(if (ui.speed < 1f) "0,75×" else "1×", color = K.gold, fontSize = 13.sp) }
                if (ui.copyLine != null) TextButton(vm::copyToRepeats) { Text("Copia sulle ripetizioni", color = K.gold, fontSize = 13.sp) }
                TextButton({ vm.toggleRefine(); onClose() }) { Text("Fatto", color = K.gold, fontSize = 13.sp) }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (any) "Segue l'audio · ${ui.marks.size} segni" else "Il testo non è ancora sincronizzato", color = K.mut, fontSize = 12.sp, modifier = Modifier.weight(1f))
                if (any) TextButton(onClose) { Text("Chiudi", color = K.mut, fontSize = 13.sp) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (any) {
                    TextButton({
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, vm.exportMarks())
                        ctx.startActivity(Intent.createChooser(send, "Esporta i tempi"))
                    }) { Text("Esporta", color = K.mut, fontSize = 13.sp) }
                    TextButton(vm::restoreMarks) { Text(if (ui.song?.presetMarks?.isNotEmpty() == true) "Ripristina" else "Azzera", color = K.mut, fontSize = 13.sp) }
                    TextButton(vm::toggleRefine) { Text("Affina", color = K.gold, fontSize = 13.sp) }
                }
                TextButton(vm::toggleSync) { Ph(R.drawable.ph_timer, tint = K.gold, size = 18.dp); Spacer(Modifier.width(6.dp)); Text(if (any) "Rifai" else "Sincronizza", color = K.gold, fontSize = 13.sp) }
            }
        }
    }
}

@Composable
private fun SongNote(it: String, uk: String) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { open = !open }.animateContentSize().padding(vertical = 4.dp)) {
        if (!open) {
            Text(it, fontSize = 12.sp, color = K.mut, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        } else {
            Text("Italiano", fontSize = 11.sp, color = K.gold, fontWeight = FontWeight.SemiBold)
            Text(it, fontSize = 13.sp, color = K.txt)
            Spacer(Modifier.height(8.dp))
            Text("Українською", fontSize = 11.sp, color = K.gold, fontWeight = FontWeight.SemiBold)
            Text(uk, fontSize = 13.sp, color = K.txt)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Ph(if (open) R.drawable.ph_caret_up else R.drawable.ph_caret_down, tint = K.mut, size = 18.dp)
        }
    }
}

private fun fmt(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WordSheet(w: Word, accents: Boolean, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(ctx) { status -> if (status == TextToSpeech.SUCCESS) tts = engine }
        onDispose { engine.shutdown() }
    }
    val clean = w.cy.trim('«', '»', ',', '.', '!', '?', ':', ';')
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = K.card) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text(clean, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = K.txt)
            Text(if (accents) w.tr else stripAccents(w.tr), fontSize = 22.sp, color = K.gold, fontStyle = FontStyle.Italic)
            Spacer(Modifier.height(12.dp))
            if (w.gloss.isNotBlank()) Text("Italiano: ${w.gloss}", color = K.txt, fontSize = 16.sp)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val e = tts
                    val ok = e != null && e.setLanguage(Locale("uk", "UA")).let { it >= TextToSpeech.LANG_AVAILABLE }
                    if (ok) e!!.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "w") else
                        Toast.makeText(ctx, "Voce ucraina non installata (Impostazioni → Sintesi vocale)", Toast.LENGTH_LONG).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = K.gold, contentColor = androidx.compose.ui.graphics.Color.Black),
            ) { Ph(R.drawable.ph_speaker_high, tint = androidx.compose.ui.graphics.Color.Black, size = 20.dp); Spacer(Modifier.width(8.dp)); Text("Ascolta la parola") }
        }
    }
}
