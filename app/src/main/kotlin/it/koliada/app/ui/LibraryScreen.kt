package it.koliada.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.R
import it.koliada.app.data.Decor
import it.koliada.app.data.Mode
import it.koliada.app.data.Song
import it.koliada.app.data.Songs
import it.koliada.app.data.stripAccents
import it.koliada.app.play.PlayerActions
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status

@Composable
fun LibraryScreen(vm: PlayerActions, ui: PlayerUi, onOpen: (Song) -> Unit, onResume: () -> Unit) {
    val playing = ui.song?.takeIf { ui.status != Status.IDLE }
    // The library reaches the top of the screen, so that the snow falls behind the status bar too.
    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    val style = ui.decor.style
    Box(Modifier.fillMaxSize()) {
        if (ui.snow) Snow(Modifier.fillMaxSize())
        // With snow the screen is redrawn all the time. The content is kept as a ready image, redone only when it
        // changes, so that a snow frame does not have to draw every text and card again.
        val still = if (ui.snow) Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else Modifier
        Column(Modifier.fillMaxSize().then(still)) {
            Box(Modifier.fillMaxWidth()) {
                HeaderArt(ui.decor, top, Modifier.matchParentSize())
                Column(
                    Modifier.padding(top = top).heightIn(min = style.minHeight).padding(horizontal = 16.dp, vertical = 12.dp)
                        .padding(top = style.titleTop, bottom = style.titleBottom, end = style.titleEnd),
                ) {
                    Text("Canti di Natale", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = K.txt)
                    Text("Колядки · Різдво", fontSize = 13.sp, color = K.mut)
                }
            }
            val modes = listOf(Mode.CY to "Кирилиця", Mode.TR to "Pronuncia", Mode.IT to "Italiano")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 10.dp)) {
                modes.forEachIndexed { i, (m, label) ->
                    SegmentedButton(
                        selected = ui.titleMode == m, onClick = { vm.setTitleMode(m) },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                        icon = {},
                        colors = koliadaSegmentColors(),
                    ) { Text(label, fontSize = 13.sp, maxLines = 1) }
                }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(Songs.all, key = { it.id }) { s -> SongRow(s, ui, playing?.id == s.id, onPlay = { vm.playSong(s) }) { onOpen(s) } }
                style.foot?.let { foot ->
                    item { Image(painterResource(foot), null, Modifier.fillMaxWidth().padding(top = 14.dp), alignment = Alignment.Center, contentScale = ContentScale.Inside) }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
            MiniPlayer(vm, ui, playing, onResume)
        }
    }
}

private fun titleIn(s: Song, m: Mode, accents: Boolean) = when (m) {
    Mode.TR -> if (accents) s.titleTr else stripAccents(s.titleTr)
    Mode.IT -> s.titleIt
    else -> s.title
}

private fun clock(seconds: Long) = "%d:%02d".format(seconds / 60, seconds % 60)

@Composable
private fun Cover(s: Song, size: Int, decor: Decor) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(10.dp)).background(Brush.verticalGradient(0.5f to Color(0xFF2F6FC0), 0.5f to K.gold)),
        contentAlignment = Alignment.Center,
    ) { Ph(if (s.emoji == "tree") R.drawable.ph_tree_evergreen else decor.style.star, tint = Color.White, size = (size / 2).dp) }
}

@Composable
private fun PlayButton(loading: Boolean, playing: Boolean, size: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(K.gold).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) CircularProgressIndicator(Modifier.size((size / 2).dp), color = Color.Black, strokeWidth = 2.dp)
        else Ph(if (playing) R.drawable.ph_pause_fill else R.drawable.ph_play_fill, tint = Color.Black, size = (size / 2).dp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SongRow(s: Song, ui: PlayerUi, current: Boolean, onPlay: () -> Unit, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val edge by animateFloatAsState(if (current) 1f else 0f, tween(300), label = "edge")
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (ui.snow) K.card.copy(alpha = .72f) else K.card).border(1.dp, K.gold.copy(alpha = edge), shape).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(s, 54, ui.decor)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(titleIn(s, ui.titleMode, ui.showAccents), color = K.txt, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            // The other two scripts, each on its own line.
            listOf(Mode.CY, Mode.TR, Mode.IT).filter { it != ui.titleMode }.forEach { m ->
                Text(
                    titleIn(s, m, ui.showAccents), fontSize = 13.sp, lineHeight = 17.sp,
                    color = if (m == Mode.TR) K.gold.copy(alpha = .85f) else K.mut,
                    fontStyle = if (m == Mode.TR) FontStyle.Italic else FontStyle.Normal,
                )
            }
            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Level(s.level)
                s.seconds?.let {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Ph(R.drawable.ph_timer, tint = K.mut, size = 12.dp)
                        Spacer(Modifier.width(3.dp))
                        Text(clock(it.toLong()), color = K.mut, fontSize = 11.sp)
                    }
                }
                Text("${s.lines.size} righe", color = K.mut, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        val active = current && ui.isPlaying
        PlayButton(current && ui.status == Status.LOADING, active, 40, (if (active) "Pausa " else "Ascolta ") + s.title, onPlay)
    }
}

@Composable
private fun Level(level: Int) {
    val (name, back, front) = when (level) {
        1 -> Triple("Facile", Color(0xFF1F4A37), Color(0xFF8EE0B0))
        2 -> Triple("Media", Color(0xFF4A3F1C), K.gold)
        else -> Triple("Difficile", Color(0xFF4A2630), Color(0xFFFF9FAE))
    }
    Text(name, color = front, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.background(back, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 1.dp))
}

/** The compact player under the list: slides in with a song, slides out when closed (button or swipe down). */
@Composable
private fun MiniPlayer(vm: PlayerActions, ui: PlayerUi, song: Song?, onResume: () -> Unit) {
    // Keep showing the last song while the bar is sliding away.
    var last by remember { mutableStateOf(song) }
    if (song != null) last = song
    AnimatedVisibility(
        visible = song != null,
        enter = slideInVertically(tween(300)) { it } + fadeIn(tween(300)),
        exit = slideOutVertically(tween(250)) { it } + fadeOut(tween(250)),
    ) {
        val s = last ?: return@AnimatedVisibility
        var drag by remember(s.id) { mutableFloatStateOf(0f) }
        val progress by animateFloatAsState(if (ui.durMs > 0) (ui.posMs.toFloat() / ui.durMs).coerceIn(0f, 1f) else 0f, tween(200), label = "progress")
        Column(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp).fillMaxWidth()
                .graphicsLayer { translationY = drag }
                .clip(RoundedCornerShape(16.dp)).background(K.card2).clickable(onClick = onResume)
                .pointerInput(s.id) {
                    detectVerticalDragGestures(
                        onDragEnd = { if (drag > 40.dp.toPx()) vm.close() else drag = 0f },
                        onDragCancel = { drag = 0f },
                    ) { change, amount -> change.consume(); drag = (drag + amount).coerceAtLeast(0f) }
                },
        ) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(Color(0xFF2B4466))) {
                Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(K.gold))
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(s, 40, ui.decor)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(titleIn(s, ui.titleMode, ui.showAccents), color = K.txt, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when (ui.status) {
                            Status.ERROR -> "Audio non disponibile: tocca ▶ per riprovare"
                            Status.LOADING -> "Preparo l'audio…"
                            else -> "${clock(ui.posMs / 1000)} / ${clock(ui.durMs / 1000)}"
                        },
                        color = K.mut, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                PlayButton(ui.status == Status.LOADING, ui.isPlaying, 36, if (ui.isPlaying) "Metti in pausa" else "Riprendi") {
                    if (ui.status == Status.ERROR) vm.retry() else vm.togglePlay()
                }
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = vm::close).semantics { contentDescription = "Chiudi" }, contentAlignment = Alignment.Center) {
                    Ph(R.drawable.ph_x, tint = K.mut, size = 20.dp)
                }
            }
        }
    }
}
