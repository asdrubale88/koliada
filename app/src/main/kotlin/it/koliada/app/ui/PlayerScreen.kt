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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.R
import it.koliada.app.data.Decor
import it.koliada.app.data.Mode
import it.koliada.app.data.Song
import it.koliada.app.data.SongDecor
import it.koliada.app.data.Word
import it.koliada.app.data.ZOOMS
import it.koliada.app.data.stripAccents
import it.koliada.app.play.NEXT_AFTER_S
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.neighbour
import it.koliada.app.play.PlayerActions
import it.koliada.app.play.Status
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PlayerScreen(vm: PlayerActions, ui: PlayerUi, onBack: () -> Unit, opening: SongOpening? = null, city: City = remember { City() }) {
    val song = ui.song ?: return
    val scale = ui.zoom / 100f
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var wordSheet by remember { mutableStateOf<Word?>(null) }
    var editor by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(false) }
    var versions by remember { mutableStateOf(false) }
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
    // No landscape where it would take the place of the text.
    var roomy by remember { mutableStateOf(true) }
    val town = rich && roomy && !recording && ui.decor == Decor.NOTTE
    var textTop by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    // Opened just now: the ornament swings and the garland lights up.
    val arriving = remember { opening?.busy == true && ui.lively }
    val lit = remember { Animatable(if (arriving) 0f else 1f) }
    LaunchedEffect(Unit) { lit.animateTo(1f, tween(1600, easing = LinearEasing)) }
    val swing = rememberSwing(ui, arriving)
    val lights = remember { LightsMotion() }
    Box(Modifier.fillMaxSize()) {
        if (ui.snow && opening == null) Snow(Modifier.fillMaxSize()) { textTop }
        Column(Modifier.fillMaxSize().padding(top = top)) {
            // As in the library: a ready image, so that a snow frame does not draw all of this again.
            Column(if (ui.snow) Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else Modifier) {
                Column(Modifier.entering(opening, 0).part(opening?.screen, Part.BOX).fillMaxWidth()) {
                    TopRow(
                        vm, ui, song, onBack, note, { note = !note }, editor, { editor = !editor },
                        canTime = ui.status == Status.READY && !ui.syncing && !ui.refining, canSwap = ui.candidates.size > 1, onSwap = { versions = true },
                        title = Modifier.part(opening?.screen, Part.TITLE) { opening?.growing == true },
                    )
                    AnimatedVisibility(
                        note,
                        enter = if (ui.calm) expandVertically(tween(250)) + fadeIn(tween(250)) else EnterTransition.None,
                        exit = if (ui.calm) shrinkVertically(tween(200)) + fadeOut(tween(150)) else ExitTransition.None,
                    ) { SongNote(song, ui) { note = false } }
                }
            }
            BoxWithConstraints(Modifier.weight(1f).entering(opening, 1).fillMaxWidth().clipToBounds().cityTouch(city, town && ui.calm, GROUND, SONG_CITY).onGloballyPositioned { textTop = it.positionInParent().y + with(density) { top.toPx() }; opening?.textTop = textTop }) {
                val garland = ui.decor != Decor.NONE && !recording
                val ground = rich && !recording && maxHeight >= 300.dp
                SideEffect { roomy = ground || recording || !rich }
                if (ground) Ground(ui.decor)
                if (town && ground) { CityView(city, ui, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(GROUND + 10.dp), SONG_CITY); if (!flowing) CityBeat(city, ui) }
                val times = !flowing && ui.marks.isNotEmpty()
                val sizes = rememberLineSizes(song, ui.mode, scale, ui.showAccents, maxWidth - if (flowing) 32.dp else if (times || ui.syncing) 96.dp else 48.dp)
                // In another script the text comes back out of nothing instead of jumping.
                val first = remember { ui.mode }
                val appear = remember(ui.mode) { Animatable(if (ui.calm && ui.mode != first) 0f else 1f) }
                LaunchedEffect(appear) { appear.animateTo(1f, tween(300)) }
                val edges = Modifier.graphicsLayer { alpha = appear.value }.then(if (recording) Modifier else Modifier.fadeEdges(garland, ground, if (flowing) .66f else 1f))
                if (flowing) SongFlow(vm, ui, song, sizes, { wordSheet = it }, edges, foot = if (town && ground) GROUND else 0.dp) { last -> lights.word(last); city.beat(last) }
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
                if (garland) {
                    val free = if (rich) 80.dp else 0.dp
                    if (ui.decor.hasLights) LightGarland(ui.decor, ui.lights, lights, ui.lively, free = free) { lit.value } else Garland(ui.decor, free = free) { lit.value }
                }
                if (rich && !recording) {
                    // White on white it would be lost: over the paper lace it hangs lower.
                    val drop = if (ui.decor == Decor.CARTA) 32.dp else 0.dp
                    val small = Modifier.graphicsLayer { scaleX = .62f; scaleY = .62f; transformOrigin = TransformOrigin(1f, 0f) }
                    HangingOrnament(ui.decor, Modifier.align(Alignment.TopEnd).padding(top = drop, end = 10.dp).then(small), swing)
                    if (ui.decor.starPlace != null) SpinningStar(ui.star, ui.calm, ui.lively, vm::setStar, 25.dp, 28.dp, swing, Modifier.align(Alignment.TopEnd).padding(end = 10.dp))
                }
            }
            MissedBar(vm, ui, song) { versions = true }
            Column(
                Modifier.entering(opening, 3).fillMaxWidth().background(K.card, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    // Some phones report no room for the system bar: the buttons must not touch the edge of the screen.
                    .padding(top = 4.dp, bottom = 12.dp),
            ) {
                // A stand-in is not there to be timed: its notice is enough, unless "Tempi" is asked for.
                if (ui.syncing || ui.refining || (ui.marks.isEmpty() && ui.missed == null) || editor) SyncBar(vm, ui) { editor = false }
                NextBar(vm, ui, song)
                Player(vm, ui, opening)
            }
        }
    }

    if (versions) VersionsSheet(vm, ui, song) { versions = false }
    wordSheet?.let { w -> WordSheet(w, ui.showAccents) { wordSheet = null } }
}

@Composable
private fun Player(vm: PlayerActions, ui: PlayerUi, opening: SongOpening?) {
    val ctx = LocalContext.current
    // As tall while the audio is being prepared: the text does not move when it is ready.
    Column(Modifier.fillMaxWidth().heightIn(min = 90.dp).padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.Center) {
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
                var drag by remember { mutableStateOf<Float?>(null) }
                Slider(
                    modifier = Modifier.part(opening?.screen, Part.LINE).height(32.dp),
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
                Text(titleIn(next, ui.titleMode, ui.showAccents), color = K.txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            TextButton(vm::cancelNext) { Text("Annulla", color = K.mut) }
            TextButton({ vm.move(1) }) { Text("Vai ora", color = K.gold) }
        }
    }
}

private val Color2 = Color(0xFF2B4466)

@Composable
private fun SyncBar(vm: PlayerActions, ui: PlayerUi, onClose: () -> Unit) {
    if (ui.status != Status.READY) return
    val ctx = LocalContext.current
    val any = ui.marks.isNotEmpty()
    val gold = ButtonDefaults.buttonColors(containerColor = K.gold, contentColor = Color.Black)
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

/** Everything the song needs besides the player, in one row. Buttons that cannot be used keep their place, so the title never moves. */
@Composable
private fun TopRow(
    vm: PlayerActions, ui: PlayerUi, song: Song, onBack: () -> Unit, note: Boolean, onNote: () -> Unit,
    editor: Boolean, onEditor: () -> Unit, canTime: Boolean, canSwap: Boolean, onSwap: () -> Unit, title: Modifier,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TopButton(R.drawable.ph_caret_left, "Torna ai canti", onClick = onBack)
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).clickable(onClickLabel = if (note) "Chiudi la descrizione" else "Apri la descrizione", role = Role.Button, onClick = onNote),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SongTitle(song.title, title.weight(1f, fill = false))
            Ph(if (note) R.drawable.ph_caret_up else R.drawable.ph_caret_down, Modifier.padding(start = 3.dp), K.mut, 16.dp)
        }
        TopButton(R.drawable.ph_timer, "Tempi", if (editor) K.gold else K.mut, canTime, onEditor)
        TopButton(R.drawable.ph_swap, "Versioni del canto", enabled = canSwap, onClick = onSwap)
        Box {
            var open by remember { mutableStateOf(false) }
            TopButton(R.drawable.ph_list, "Viste, dimensione del testo e lucine") { open = true }
            DropdownMenu(open, { open = false }, shape = RoundedCornerShape(20.dp), containerColor = K.card2) {
                Text("Cosa mostrare", Modifier.padding(horizontal = 20.dp, vertical = 6.dp), color = K.mut, fontSize = 13.sp)
                listOf(Mode.ALL to "Tutto", Mode.CY to "Кирилиця", Mode.TR to "Pronuncia", Mode.IT to "Italiano").forEach { (mode, label) ->
                    MenuChoice(label, mode == ui.mode) { vm.setMode(mode); open = false }
                }
                HorizontalDivider(Modifier.padding(top = 8.dp, bottom = 4.dp), color = Color.White.copy(alpha = .12f))
                // The menu stays open: the text changes size behind it while the person looks for the right one.
                Text("Dimensione del testo", Modifier.padding(horizontal = 20.dp, vertical = 6.dp), color = K.mut, fontSize = 13.sp)
                ZoomStepper(ui.zoom, vm::setZoom, Modifier.padding(horizontal = 8.dp).fillMaxWidth().widthIn(min = 200.dp))
                if (ui.decor.hasLights) {
                    HorizontalDivider(Modifier.padding(top = 8.dp, bottom = 4.dp), color = Color.White.copy(alpha = .12f))
                    Text("Lucine", Modifier.padding(horizontal = 20.dp, vertical = 6.dp), color = K.mut, fontSize = 13.sp)
                    lightNames.forEach { (lights, label) -> MenuChoice(label, lights == ui.lights) { vm.setLights(lights); open = false } }
                }
            }
        }
    }
}

@Composable
private fun MenuChoice(label: String, chosen: Boolean, onChoose: () -> Unit) {
    Box(
        Modifier.padding(horizontal = 8.dp).fillMaxWidth().widthIn(min = 200.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
            .background(if (chosen) K.gold else Color.Transparent)
            .selectable(chosen, role = Role.RadioButton, onClick = onChoose).padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(label, color = if (chosen) Color.Black else K.txt, fontSize = 16.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal) }
}

/** A small and a big A, and between them the size of the song text: a tap on it goes back to 100%. */
@Composable
internal fun ZoomStepper(zoom: Int, onZoom: (Int) -> Unit, modifier: Modifier = Modifier) {
    val less = ZOOMS.lastOrNull { it < zoom }
    val more = ZOOMS.firstOrNull { it > zoom }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        ZoomButton("Testo più piccolo", 14.sp, less, onZoom)
        Box(
            Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp))
                .clickable(zoom != 100, onClickLabel = "Torna al 100%", role = Role.Button) { onZoom(100) }
                .semantics { liveRegion = LiveRegionMode.Polite },
            contentAlignment = Alignment.Center,
        ) { Text("$zoom%", color = K.gold, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        ZoomButton("Testo più grande", 24.sp, more, onZoom)
    }
}

@Composable
private fun ZoomButton(label: String, size: TextUnit, to: Int?, onZoom: (Int) -> Unit) {
    Box(
        Modifier.size(56.dp, 48.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = .08f))
            .clickable(to != null, role = Role.Button) { to?.let(onZoom) }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text("A", Modifier.clearAndSetSemantics {}, color = K.txt.copy(alpha = if (to == null) .35f else 1f), fontSize = size, fontWeight = FontWeight.SemiBold) }
}

private val TOP_BUTTON = 40.dp

/** What the row takes from the width of the title: its margins, four buttons and the arrow. */
internal val TITLE_SIDES = 8.dp + TOP_BUTTON * 4 + 19.dp

/** One line for most songs; the longest titles take two, in the same height. */
@Composable
internal fun SongTitle(text: String, modifier: Modifier) =
    Text(text, modifier, maxLines = 2, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.merge(SONG_TITLE))

internal val SONG_TITLE = TextStyle(color = K.txt, fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)

@Composable
internal fun TopButton(icon: Int, label: String, tint: Color = K.gold, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(TOP_BUTTON, 48.dp).clip(CircleShape).clickable(enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Ph(icon, tint = if (enabled) tint else tint.copy(alpha = .35f), size = 22.dp) }
}

/** The story of the song in both languages, and which video is playing. */
@Composable
private fun SongNote(song: Song, ui: PlayerUi, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Chiudi la descrizione", onClick = onClose).padding(horizontal = 16.dp, vertical = 4.dp)) {
        listOf("Italiano" to song.note, "Українською" to song.noteUk).forEach { (language, text) ->
            Text(language, fontSize = 11.sp, color = K.gold, fontWeight = FontWeight.SemiBold)
            Text(text, Modifier.padding(bottom = 8.dp), fontSize = 13.sp, color = K.txt)
        }
        if (ui.status == Status.READY) {
            Text("Video", fontSize = 11.sp, color = K.gold, fontWeight = FontWeight.SemiBold)
            Text(listOf(ui.videoTitle, ui.uploader).filter { it.isNotBlank() }.joinToString(" · "), Modifier.padding(bottom = 4.dp), fontSize = 13.sp, color = K.mut)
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
                colors = ButtonDefaults.buttonColors(containerColor = K.gold, contentColor = Color.Black),
            ) { Ph(R.drawable.ph_speaker_high, tint = Color.Black, size = 20.dp); Spacer(Modifier.width(8.dp)); Text("Ascolta la parola") }
        }
    }
}
