package it.koliada.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.positionChange
import it.koliada.app.data.Opening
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.R
import it.koliada.app.data.Decor
import it.koliada.app.data.Mode
import it.koliada.app.data.RowIdea
import it.koliada.app.data.Song
import it.koliada.app.data.Songs
import it.koliada.app.data.Voices
import it.koliada.app.data.stripAccents
import it.koliada.app.play.PlayerActions
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status
import it.koliada.app.play.neighbour

@Composable
internal fun LibraryScreen(
    vm: PlayerActions, ui: PlayerUi, onOpen: (Song) -> Unit, onResume: () -> Unit,
    /** Present when the app draws the snow and moves between the screens. */
    opening: SongOpening? = null,
    list: LazyListState = rememberLazyListState(),
    /** The rows come up one after the other. */
    arriving: Boolean = false,
    /** Taken at the foot of the screen by the bar floating there: the list goes on behind it. */
    bottom: Dp = 0.dp,
    city: City = remember { City() },
    row: Rynok = remember { Rynok(RowIdea.CAROLS) },
    /** What the app has to say, between the scripts and the songs. */
    notice: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val playing = ui.song?.takeIf { ui.status != Status.IDLE }
    // The library reaches the top of the screen, so that the snow falls behind the status bar too.
    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    val style = ui.decor.style
    val swing = rememberSwing(ui)
    val arrival = remember { Animatable(if (arriving && ui.calm) 0f else 1f) }
    LaunchedEffect(Unit) { arrival.animateTo(1f, tween(900, easing = LinearEasing)) }
    Box(Modifier.fillMaxSize()) {
        if (ui.snow && opening == null) Snow(Modifier.fillMaxSize())
        // With snow the screen is redrawn all the time. The content is kept as a ready image, redone only when it
        // changes, so that a snow frame does not have to draw every text and card again.
        val still = if (ui.snow) Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else Modifier
        Column(Modifier.fillMaxSize().then(modifier)) {
            val town = ui.decor == Decor.NOTTE
            // The library can be pulled down from here too, where there is nothing to scroll. Not from the compact player, which
            // has its own drags.
            val pulled = Modifier.scrollable(rememberScrollableState { 0f }, Orientation.Vertical)
            Box(Modifier.fillMaxWidth().then(pulled).cityTouch(city, town && ui.calm, CITY_FOOT.dp, moonTop = top)) {
                // What moves all the time stays out of the ready images.
                if (town) { CityView(city, ui, Modifier.matchParentSize(), top = top); CityBeat(city, ui) }
                HeaderArt(ui.decor, top, Modifier.matchParentSize(), swing)
                ui.decor.starPlace?.let { at ->
                    SpinningStar(ui.star, ui.calm, ui.lively, vm::setStar, at.radius, at.thread, swing, Modifier.align(Alignment.TopEnd).padding(top = top, end = at.end))
                }
                Column(
                    Modifier.padding(top = top).heightIn(min = style.minHeight).padding(horizontal = 16.dp, vertical = 12.dp)
                        .padding(top = style.titleTop, bottom = style.titleBottom, end = style.titleEnd).then(still),
                ) {
                    Text("Canti di Natale", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = K.txt)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Колядки · Різдво", fontSize = 13.sp, color = K.mut)
                        if (town && ui.calm) VoicesButton(vm, ui)
                    }
                }
            }
            val modes = listOf(Mode.CY to "Кирилиця", Mode.TR to "Pronuncia", Mode.IT to "Italiano")
            Column(Modifier.weight(1f)) {
                Column(pulled.then(still)) {
                    Segments(modes, ui.titleMode, vm::setTitleMode, ui.calm, Modifier.padding(horizontal = 16.dp).padding(top = if (town) 10.dp else 0.dp, bottom = 10.dp), 13.sp)
                    notice()
                }
                var mini by remember { mutableIntStateOf(0) }
                Box(Modifier.weight(1f)) {
                    if (town) RynokView(row, list, ui, Modifier.matchParentSize())
                    Box(Modifier.fillMaxSize().then(still)) {
                        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(start = SIDE.dp, end = SIDE.dp, bottom = bottom + with(LocalDensity.current) { mini.toDp() }), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(Songs.all, key = { _, s -> s.id }) { i, s ->
                                val rise = Modifier.graphicsLayer {
                                    val q = ease((arrival.value - i.coerceAtMost(7) * .08f) / .44f)
                                    alpha = q
                                    translationY = 36.dp.toPx() * (1 - q)
                                }
                                SongRow(s, ui, playing?.id == s.id, opening, rise, onPlay = { vm.playSong(s) }) { onOpen(s) }
                            }
                            if (town) item(ROW_KEY) { Spacer(Modifier.rowRoom(row, ui.calm)) }
                            else style.foot?.let { foot ->
                                item { Image(painterResource(foot), null, Modifier.fillMaxWidth().padding(top = 14.dp), alignment = Alignment.Center, contentScale = ContentScale.Inside) }
                            }
                            item { Spacer(Modifier.height(12.dp)) }
                        }
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = bottom).onSizeChanged { mini = it.height }) { MiniPlayer(vm, ui, playing, opening, onResume) }
                    }
                }
            }
        }
    }
}

/** Silences the town, or gives it its voices back. */
@Composable
private fun VoicesButton(vm: PlayerActions, ui: PlayerUi) {
    val off = ui.voices == Voices.OFF
    var before by rememberSaveable { mutableStateOf(if (off) Voices.AUTO else ui.voices) }
    Box(
        Modifier.padding(start = 2.dp).size(44.dp, 32.dp).clip(CircleShape)
            .clickable(role = Role.Button) { if (off) vm.setVoices(before) else { before = ui.voices; vm.setVoices(Voices.OFF) } }
            .semantics { contentDescription = if (off) "Riaccendi le voci della città" else "Spegni le voci della città" },
        contentAlignment = Alignment.Center,
    ) { Ph(if (off) R.drawable.ph_speaker_slash else R.drawable.ph_speaker_high, tint = K.mut, size = 18.dp) }
}

internal fun titleIn(s: Song, m: Mode, accents: Boolean) = when (m) {
    Mode.TR -> if (accents) s.titleTr else stripAccents(s.titleTr)
    Mode.IT -> s.titleIt
    else -> s.title
}

private fun clock(seconds: Long) = "%d:%02d".format(seconds / 60, seconds % 60)

@Composable
private fun SongRow(s: Song, ui: PlayerUi, current: Boolean, opening: SongOpening?, modifier: Modifier, onPlay: () -> Unit, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val edge by animateFloatAsState(if (current) 1f else 0f, tween(300), label = "edge")
    val parts = remember { Parts() }
    val press = rememberPress(ui, .975f)
    Box(
        modifier.part(parts, Part.BOX) { opening?.growing == true && opening.source === parts }.then(press.modifier)
            .fillMaxWidth().clip(shape).background(if (ui.snow) K.card.copy(alpha = .72f) else K.card).border(1.dp, K.gold.copy(alpha = edge), shape)
            .clickable(press.source, LocalIndication.current) { opening?.startFrom(parts); onClick() },
    ) { RowContent(s, ui, current, parts, onPlay = onPlay) }
}

/** What is inside a row of the list. A [bare] one leaves out what flies to the song on its own. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RowContent(s: Song, ui: PlayerUi, current: Boolean, parts: Parts?, bare: Boolean = false, onPlay: () -> Unit = {}) {
    val shared = if (bare) Modifier.alpha(0f) else Modifier
    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(shared.part(parts, Part.COVER)) {
            Cover(s, 54.dp, ui.songIcons)
            PlayingBars(current && ui.isPlaying && ui.lively, Modifier.matchParentSize())
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Changing(ui.titleMode, ui.calm) { mode ->
                Column {
                    Text(titleIn(s, mode, ui.showAccents), shared.part(parts, Part.TITLE), color = K.txt, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    // The other two scripts, each on its own line.
                    listOf(Mode.CY, Mode.TR, Mode.IT).filter { it != mode }.forEach { m ->
                        Text(
                            titleIn(s, m, ui.showAccents), fontSize = 13.sp, lineHeight = 17.sp,
                            color = if (m == Mode.TR) K.gold.copy(alpha = .85f) else K.mut,
                            fontStyle = if (m == Mode.TR) FontStyle.Italic else FontStyle.Normal,
                        )
                    }
                }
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
        PlayButton(ui, 40.dp, (if (current && ui.isPlaying) "Pausa " else "Ascolta ") + s.title, shared.part(parts, Part.PLAY), current, onPlay)
    }
}

/** The old text fades out and the new one rises in its place. */
@Composable
private fun <T> Changing(value: T, animate: Boolean, content: @Composable (T) -> Unit) {
    AnimatedContent(
        value, label = "script",
        transitionSpec = {
            if (animate) (fadeIn(tween(200, 90)) + slideInVertically(tween(200, 90)) { 12 }) togetherWith fadeOut(tween(110))
            else EnterTransition.None togetherWith ExitTransition.None
        },
    ) { content(it) }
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

/** The compact player under the list: slides in with a song, slides out when closed (button or swipe down). Pulled up, it opens the song. */
@Composable
private fun MiniPlayer(vm: PlayerActions, ui: PlayerUi, song: Song?, opening: SongOpening?, onResume: () -> Unit) {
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
        val back by animateFloatAsState(drag, if (drag == 0f) spring() else snap(), label = "drag")
        val press = rememberPress(ui, .975f)
        Box(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp).fillMaxWidth()
                .part(opening?.mini, Part.BOX) { opening != null && opening.busy && opening.style != Opening.GUST && opening.source === opening.mini }
                // Before the shift: the finger is measured from where the bar rests.
                .pointerInput(s.id) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Only downwards: upwards the bar opens the song.
                        val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, over -> if (over > 0) change.consume() } ?: return@awaitEachGesture
                        val lifted = verticalDrag(start.id) { change -> drag = (drag + change.positionChange().y).coerceAtLeast(0f); change.consume() }
                        if (lifted && drag > 40.dp.toPx()) vm.close() else drag = 0f
                    }
                }
                .graphicsLayer { translationY = back }.then(press.modifier)
                .clip(RoundedCornerShape(16.dp)).background(K.card2).clickable(press.source, LocalIndication.current, onClick = onResume),
        ) {
            MiniContent(s, ui, opening?.mini, onClose = vm::close) { if (ui.status == Status.ERROR) vm.retry() else vm.togglePlay() }
        }
    }
}

/** What is inside the compact bar. A [bare] one leaves out what flies to the song on its own. */
@Composable
internal fun MiniContent(s: Song, ui: PlayerUi, parts: Parts?, bare: Boolean = false, onClose: () -> Unit = {}, onPlay: () -> Unit = {}) {
    val shared = if (bare) Modifier.alpha(0f) else Modifier
    val progress by animateFloatAsState(if (ui.durMs > 0) (ui.posMs.toFloat() / ui.durMs).coerceIn(0f, 1f) else 0f, tween(200), label = "progress")
    Column {
        Box(shared.part(parts, Part.LINE).fillMaxWidth().height(3.dp).background(Color(0xFF2B4466))) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(K.gold))
        }
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(shared.part(parts, Part.COVER)) {
                Cover(s, 40.dp, ui.songIcons)
                PlayingBars(ui.isPlaying && ui.lively, Modifier.matchParentSize())
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(titleIn(s, ui.titleMode, ui.showAccents), shared.part(parts, Part.TITLE), color = K.txt, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (ui.nextIn != null) "Tra ${ui.nextIn} s: ${titleIn(s.neighbour(1), ui.titleMode, ui.showAccents)}" else when (ui.status) {
                        Status.ERROR -> "Audio non disponibile: tocca ▶ per riprovare"
                        Status.LOADING -> "Preparo l'audio…"
                        else -> "${clock(ui.posMs / 1000)} / ${clock(ui.durMs / 1000)}"
                    },
                    color = K.mut, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            PlayButton(ui, 36.dp, if (ui.isPlaying) "Metti in pausa" else "Riprendi", shared.part(parts, Part.PLAY), onClick = onPlay)
            Spacer(Modifier.width(6.dp))
            val press = rememberPress(ui)
            Box(press.modifier.size(36.dp).clip(CircleShape).clickable(press.source, LocalIndication.current, onClick = onClose).semantics { contentDescription = "Chiudi" }, contentAlignment = Alignment.Center) {
                Ph(R.drawable.ph_x, tint = K.mut, size = 20.dp)
            }
        }
    }
}
