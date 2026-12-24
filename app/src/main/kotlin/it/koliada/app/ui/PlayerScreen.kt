package it.koliada.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.R
import it.koliada.app.data.Decor
import it.koliada.app.data.Mode
import it.koliada.app.data.Song
import it.koliada.app.data.SongDecor
import it.koliada.app.data.Word
import it.koliada.app.data.stripAccents
import it.koliada.app.play.NEXT_AFTER_S
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.neighbour
import it.koliada.app.play.PlayerActions
import it.koliada.app.play.Status
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PlayerScreen(vm: PlayerActions, ui: PlayerUi, onBack: () -> Unit, opening: SongOpening? = null) {
    val song = ui.song ?: return
    val scale = listOf(0.85f, 1f, 1.2f)[ui.textSize]
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var wordSheet by remember { mutableStateOf<Word?>(null) }
    var editor by remember { mutableStateOf(false) }
    // Per-line face in single-language modes: tapping a line rotates it.
    val rotation = remember(song.id, ui.mode) { mutableStateMapOf<Int, Int>() }

    // Once there are times the song is written out as it is sung and follows the audio. While they are being
    // recorded or refined, or if there are none, each line is there once and the person moves through the list.
    val recording = ui.syncing || ui.refining
    val flowing = ui.marks.isNotEmpty() && !recording
    LaunchedEffect(ui.current, flowing) {
        if (flowing || ui.current !in song.lines.indices) return@LaunchedEffect
        listState.glideToLine(ui.current, song.lines.size)
    }

    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    val rich = ui.songDecor == SongDecor.RICH && ui.decor != Decor.NONE
    var textTop by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    // Opened just now: the ornament swings and the garland lights up.
    val arriving = remember { opening?.busy == true && ui.lively }
    val lit = remember { Animatable(if (arriving) 0f else 1f) }
    LaunchedEffect(Unit) { lit.animateTo(1f, tween(1600, easing = LinearEasing)) }
    val swing = rememberSwing(ui, arriving)
    val growing = { opening?.growing == true }
    Box(Modifier.fillMaxSize()) {
        if (ui.snow && opening == null) Snow(Modifier.fillMaxSize()) { textTop }
        Column(Modifier.fillMaxSize().padding(top = top)) {
            // As in the library: a ready image, so that a snow frame does not draw all of this again.
            Column(if (ui.snow) Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else Modifier) {
                Row(Modifier.entering(opening, 0).fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Ph(R.drawable.ph_caret_left, tint = K.gold, size = 20.dp); Text("Canti", color = K.gold) }
                    Spacer(Modifier.weight(1f))
                    if (ui.status == Status.READY && !ui.syncing && !ui.refining) TextButton({ editor = !editor }) { Ph(R.drawable.ph_timer, tint = if (editor) K.gold else K.mut, size = 20.dp); Spacer(Modifier.width(6.dp)); Text("Tempi", color = if (editor) K.gold else K.mut) }
                    if (ui.candidates.size > 1) TextButton(onClick = vm::otherVersion) { Ph(R.drawable.ph_swap, tint = K.gold, size = 20.dp); Spacer(Modifier.width(6.dp)); Text("Altra versione", color = K.gold) }
                }
                Box(Modifier.entering(opening, 1).part(opening?.screen, Part.BOX).fillMaxWidth()) {
                    if (rich) HangingOrnament(ui.decor, Modifier.align(Alignment.TopEnd).padding(end = 12.dp), swing)
                    Column(Modifier.padding(horizontal = 16.dp).padding(end = if (rich) ORNAMENT else 0.dp)) {
                        Text(song.title, Modifier.part(opening?.screen, Part.TITLE, growing), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = K.txt)
                        // Only when the title has landed above it.
                        Box(Modifier.graphicsLayer { alpha = if (growing()) ease((opening!!.progress - .74f) / .2f) else 1f }) { SongNote(song.note, song.noteUk) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.entering(opening, 2)) { AudioCard(vm, ui, opening) }
                val modes = listOf(Mode.ALL to "Tutto", Mode.CY to "Кирилиця", Mode.TR to "Pronuncia", Mode.IT to "Italiano")
                Segments(modes, ui.mode, vm::setMode, ui.calm, Modifier.entering(opening, 3).padding(horizontal = 16.dp, vertical = 4.dp), 12.sp)
            }
            BoxWithConstraints(Modifier.weight(1f).entering(opening, 4).fillMaxWidth().clipToBounds().onGloballyPositioned { textTop = it.positionInParent().y + with(density) { top.toPx() }; opening?.textTop = textTop }) {
                val garland = ui.decor != Decor.NONE && !recording
                // No landscape where it would take the place of the text.
                val ground = rich && !recording && maxHeight >= 300.dp
                if (ground) Ground(ui.decor)
                val times = !flowing && ui.marks.isNotEmpty()
                val sizes = rememberLineSizes(song, ui.mode, scale, ui.showAccents, maxWidth - if (flowing) 32.dp else if (times || ui.syncing) 96.dp else 48.dp)
                // In another script the text comes back out of nothing instead of jumping.
                val first = remember { ui.mode }
                val appear = remember(ui.mode) { Animatable(if (ui.calm && ui.mode != first) 0f else 1f) }
                LaunchedEffect(appear) { appear.animateTo(1f, tween(300)) }
                val edges = Modifier.graphicsLayer { alpha = appear.value }.then(if (recording) Modifier else Modifier.fadeEdges(garland, ground, if (flowing) .66f else 1f))
                if (flowing) SongFlow(vm, ui, song, sizes, { wordSheet = it }, edges)
                else LazyColumn(Modifier.fillMaxSize().then(edges), state = listState, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = if (garland) GARLAND else 4.dp, bottom = 4.dp)) {
                    itemsIndexed(song.lines) { i, line ->
                        val cur = i == ui.current
                        val onWord: ((Word) -> Unit)? = when {
                            ui.syncing -> null
                            ui.refining -> if (cur) { w -> vm.selectWord(line.words.indexOfFirst { it === w }) } else null
                            else -> { w -> wordSheet = w }
                        }
                        val onTap = {
                            if (ui.mode != Mode.ALL && !ui.syncing && cur) rotation[i] = ((rotation[i] ?: 0) + 1) % 3
                            vm.tapLine(i)
                        }
                        val marked = ui.marks.filter { it.line == i && it.word <= 0 }.map { fmt(it.t) }
                        // Background and brightness cross-fade: switching them in one frame read as a flash.
                        val bg by animateColorAsState(if (cur) K.card2 else K.card2.copy(alpha = 0f), tween(350), label = "lineBg")
                        val lineAlpha by animateFloatAsState(if (cur || ui.syncing) 1f else .62f, tween(350), label = "lineAlpha")
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
                                .background(bg)
                                .then(if (ui.syncing) Modifier.border(1.dp, if (marked.isNotEmpty()) K.gold else K.mut.copy(alpha = .4f), RoundedCornerShape(12.dp)) else Modifier)
                                .clickable(onClick = onTap)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .alpha(lineAlpha),
                        ) {
                            Column(Modifier.weight(1f)) {
                                LineFaces(line, ui.mode, rotation[i] ?: 0, sizes[i], ui.showAccents, onWord, onTap, if (ui.refining && cur) ui.refineWord else null)
                            }
                            if (marked.isNotEmpty()) Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                                marked.take(2).forEach { Text(it, color = K.gold, fontSize = 11.sp) }
                                if (marked.size > 2) Text("+${marked.size - 2}", color = K.mut, fontSize = 11.sp)
                            }
                        }
                    }
                    // Room below the last line, so that it too can reach the top.
                    item { Spacer(Modifier.fillParentMaxHeight(.75f)) }
                }
                if (garland) Garland(ui.decor) { lit.value }
            }
            if (ui.syncing || ui.refining || ui.marks.isEmpty() || editor) Box(Modifier.entering(opening, 5)) { SyncBar(vm, ui) { editor = false } }
            NextBar(vm, ui, song)
        }
    }

    wordSheet?.let { w -> WordSheet(w, ui.showAccents) { wordSheet = null } }
}

@Composable
private fun AudioCard(vm: PlayerActions, ui: PlayerUi, opening: SongOpening?) {
    val ctx = LocalContext.current
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (ui.snow) K.card.copy(alpha = .72f) else K.card).padding(12.dp)) {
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
                    modifier = Modifier.part(opening?.screen, Part.LINE),
                    value = drag ?: if (ui.durMs > 0) ui.posMs.toFloat() / ui.durMs else 0f,
                    onValueChange = { drag = it },
                    onValueChangeFinished = { drag?.let { vm.seekTo((it * ui.durMs).toLong()) }; drag = null },
                    colors = SliderDefaults.colors(thumbColor = K.gold, activeTrackColor = K.gold, inactiveTrackColor = Color2),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${fmt(ui.posMs)} / ${fmt(ui.durMs)}", color = K.mut, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        SkipButton(ui, R.drawable.ph_rewind_fill, -1, "Indietro di 5 secondi") { vm.skip(-5000) }
                        PlayButton(ui, PLAY, if (ui.isPlaying) "Metti in pausa" else "Riprendi", Modifier.part(opening?.screen, Part.PLAY) { opening?.growing == true }, onClick = vm::togglePlay)
                        SkipButton(ui, R.drawable.ph_fast_forward_fill, 1, "Avanti di 5 secondi") { vm.skip(5000) }
                    }
                    Box(Modifier.width(60.dp), contentAlignment = Alignment.CenterEnd) {
                        SkipButton(ui, R.drawable.ph_skip_forward_fill, 1, "Canto successivo") { vm.move(1) }
                    }
                }
            }
        }
    }
}

/** The song is over: the next one starts by itself, unless the person stops it here or leaves the song. */
@Composable
private fun NextBar(vm: PlayerActions, ui: PlayerUi, song: Song) {
    val next = remember(song.id) { song.neighbour(1) }
    // What is still shown while the bar goes away.
    var seconds by remember { mutableIntStateOf(NEXT_AFTER_S) }
    ui.nextIn?.let { seconds = it }
    AnimatedVisibility(
        ui.nextIn != null,
        enter = if (ui.calm) expandVertically(tween(250)) + fadeIn(tween(250)) else EnterTransition.None,
        exit = if (ui.calm) shrinkVertically(tween(200)) + fadeOut(tween(200)) else ExitTransition.None,
    ) {
        val left = remember { Animatable(seconds.toFloat() / NEXT_AFTER_S) }
        LaunchedEffect(seconds) {
            if (seconds == NEXT_AFTER_S || !ui.calm) left.snapTo(seconds.toFloat() / NEXT_AFTER_S)
            if (ui.calm) left.animateTo((seconds - 1f) / NEXT_AFTER_S, tween(1000, easing = LinearEasing))
        }
        Row(
            Modifier.fillMaxWidth().background(K.card).padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp).drawBehind {
                val line = Stroke(3.dp.toPx())
                val inset = Offset(line.width / 2, line.width / 2)
                val ring = Size(size.width - line.width, size.height - line.width)
                drawArc(Color2, 0f, 360f, false, inset, ring, style = line)
                drawArc(K.gold, -90f, 360f * left.value, false, inset, ring, style = line)
            }, contentAlignment = Alignment.Center) { Text("$seconds", color = K.gold, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Tra poco", color = K.mut, fontSize = 12.sp)
                Text(titleIn(next, ui.titleMode, ui.showAccents), color = K.txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            TextButton(vm::cancelNext) { Text("Annulla", color = K.mut) }
            TextButton({ vm.move(1) }) { Text("Vai ora", color = K.gold) }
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
