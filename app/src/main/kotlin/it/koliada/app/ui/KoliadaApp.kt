package it.koliada.app.ui

import android.animation.ValueAnimator
import android.app.Application
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import it.koliada.app.data.Song
import it.koliada.app.play.PlayerActions
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.koliada.app.play.PlayerHost
import it.koliada.app.update.NoUpdates
import it.koliada.app.update.UpdateActions
import it.koliada.app.update.UpdateUi
import it.koliada.app.update.Updater

@Composable
fun KoliadaApp() {
    val app = LocalContext.current.applicationContext as Application
    val vm = remember { PlayerHost.get(app) }
    val updater = remember { Updater.get(app) }
    KoliadaTheme {
        val ui by vm.ui.collectAsStateWithLifecycle()
        val update by updater.ui.collectAsStateWithLifecycle()
        val sound = remember { TownSound(app) }
        KoliadaScreens(vm, ui, update, updater, sound, vm::open)
    }
}

/** The library with its options, the song, and the way from one to the other. */
@Composable
internal fun KoliadaScreens(vm: PlayerActions, ui: PlayerUi, update: UpdateUi = UpdateUi(), updates: UpdateActions = NoUpdates, sound: TownVoices = TownVoices.None, load: (Song) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var options by rememberSaveable { mutableStateOf<OptionsPage?>(null) }
    var wasOpen by rememberSaveable { mutableStateOf(false) }
    // The rows come up only when the app starts, not every time one comes back to the list.
    var arrived by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val opening = remember { SongOpening(scope, wasOpen) }
    val list = rememberLazyListState()
    val pill = remember { NavPill(tab) }
    // A town laid out in another way every time the app is opened.
    val city = remember { City() }
    val density = LocalDensity.current.density
    remember(city.plan) { scope.launch(Dispatchers.Default) { prepare(city, ui.star, density) } }
    // So do the houses at the end of the songs.
    val row = remember { Rynok() }
    TownScenes(city, ui, sound, row, list, home = tab == 0, inSong = ui.song != null && (opening.open || opening.busy))
    remember(row.houses) { scope.launch(Dispatchers.Default) { prepare(row, density) } }
    var away by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { away = true }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { if (away) { away = false; city.rebuild(); row.start() } }
    opening.style = ui.opening
    opening.instant = !ui.calm || !ValueAnimator.areAnimatorsEnabled()
    val song = ui.song
    LaunchedEffect(opening.open) {
        // Whoever leaves the song while the next one is about to start wants to choose.
        if (wasOpen && !opening.open) vm.cancelNext()
        wasOpen = opening.open
    }
    LaunchedEffect(Unit) { delay(1500); arrived = true }
    // After the system closed the app there is no song to go back to.
    LaunchedEffect(Unit) { if (ui.song == null) opening.reset() }
    BackHandler(enabled = tab == 1 && options != null) { options = null }
    // After the one of the options: with a song on top, back closes the song.
    BackHandler(enabled = opening.open) { opening.hide() }
    var drawer by rememberSaveable { mutableStateOf(false) }
    // From the card and the options too, the drawer shows how it goes.
    val updating = remember(updates) { object : UpdateActions by updates { override fun update() { updates.update(); drawer = true } } }

    val far = with(LocalDensity.current) { 2000.dp.toPx() }
    val barShown by rememberUpdatedState((!drawer || update.working) && tab == 0 && song != null && ui.status != Status.IDLE)
    val inSong = song != null && (opening.open || opening.busy)
    OfferUpdate(update, updates, free = tab == 0 && !inSong) { drawer = true }
    // Nothing left to show: it must not drop by itself for a later version.
    // The band of the download leaves the top to the song that opens.
    LaunchedEffect(inSong) { if (inSong) drawer = false }
    LaunchedEffect(update.release == null) { if (update.release == null) drawer = false }
    Box(
        Modifier.fillMaxSize().background(K.bg).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .pullToOpen(opening) { barShown },
    ) {
        // The library and the songs let the snow fall behind the status bar and keep clear of it by themselves.
        val belowStatusBar = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        // The same snow goes on falling while the screens change.
        val snow by animateFloatAsState(if (ui.snow && (inSong || tab == 0)) 1f else 0f, if (ui.calm) tween(250) else snap(), label = "snow")
        if (snow > 0f) Snow(Modifier.fillMaxSize().graphicsLayer { alpha = snow }, smooth = ui.lively && !inSong) {
            if (inSong) opening.textTop + (1 - opening.progress) * far else Float.POSITIVE_INFINITY
        }
        if (!inSong || opening.busy) Box(Modifier.fillMaxSize().libraryLayer(opening, inSong)) {
            val room = navRoom()
            Pages(tab, ui.calm, Modifier.fillMaxSize()) { page ->
                if (page == 0) { val pull = rememberUpdatePull(update); LibraryScreen(
                    vm, ui, onOpen = { load(it); opening.show() }, onResume = opening::show,
                    opening = opening, list = list, arriving = !arrived, bottom = room, city = city, row = row,
                    notice = { UpdateCard(if (drawer && update.working) update.copy(hidden = true) else update, updating, ui) { drawer = true }; PullStrip(pull, update, ui) }, modifier = Modifier.pullToCheck(pull, update, updates),
                ) } else Box(belowStatusBar) { SettingsScreen(vm, ui, options, { options = it }, room, update, updating) }
            }
            NavBar(pill, tab, ui.calm, news = update.release != null && update.hidden) { if (it == 1) options = null; if (it != tab && update.working) drawer = false; tab = it }
        }
        if (inSong) {
            Box(Modifier.fillMaxSize().songLayer(opening)) {
                // The next song may start with the screen open: nothing of the one before must stay.
                key(song.id) { PlayerScreen(vm, ui, opening::hide, opening, city) }
            }
            Flight(opening, ui, song)
        }
        UpdateDrawer(drawer, update, updates, ui) { drawer = false }
    }
}

/** Pages side by side: the new one pushes the old one a little and takes its place. */
@Composable
internal fun Pages(page: Int, animate: Boolean, modifier: Modifier, content: @Composable (Int) -> Unit) {
    val shift = with(LocalDensity.current) { 60.dp.roundToPx() }
    AnimatedContent(
        page, modifier.fillMaxWidth(), label = "page",
        transitionSpec = {
            val way = if (targetState > initialState) shift else -shift
            if (animate) (fadeIn(tween(260)) + slideInHorizontally(tween(260)) { way }) togetherWith (fadeOut(tween(200)) + slideOutHorizontally(tween(260)) { -way })
            else EnterTransition.None togetherWith ExitTransition.None
        },
    ) { content(it) }
}
