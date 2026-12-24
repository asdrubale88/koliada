package it.koliada.app.ui

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import it.koliada.app.data.Song
import it.koliada.app.play.PlayerActions
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import it.koliada.app.R
import it.koliada.app.play.PlayerViewModel

@Composable
fun KoliadaApp(vm: PlayerViewModel = viewModel()) {
    KoliadaTheme {
        val ui by vm.ui.collectAsStateWithLifecycle()
        KoliadaScreens(vm, ui, vm::open)
    }
}

/** The library with its options, the song, and the way from one to the other. */
@Composable
internal fun KoliadaScreens(vm: PlayerActions, ui: PlayerUi, load: (Song) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var wasOpen by rememberSaveable { mutableStateOf(false) }
    // The rows come up only when the app starts, not every time one comes back to the list.
    var arrived by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val opening = remember { SongOpening(scope, wasOpen) }
    val list = rememberLazyListState()
    opening.style = ui.opening
    opening.instant = !ui.calm || !ValueAnimator.areAnimatorsEnabled()
    val song = ui.song
    LaunchedEffect(opening.open) { wasOpen = opening.open }
    LaunchedEffect(Unit) { delay(1500); arrived = true }
    // After the system closed the app there is no song to go back to.
    LaunchedEffect(Unit) { if (ui.song == null) opening.reset() }
    BackHandler(enabled = opening.open) { opening.hide() }

    val far = with(LocalDensity.current) { 2000.dp.toPx() }
    val barShown by rememberUpdatedState(tab == 0 && song != null && ui.status != Status.IDLE)
    val inSong = song != null && (opening.open || opening.busy)
    Box(
        Modifier.fillMaxSize().background(K.bg).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .pullToOpen(opening) { barShown },
    ) {
        // The library and the songs let the snow fall behind the status bar and keep clear of it by themselves.
        val belowStatusBar = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        // The same snow goes on falling while the screens change.
        val snow by animateFloatAsState(if (ui.snow && (inSong || tab == 0)) 1f else 0f, if (ui.calm) tween(250) else snap(), label = "snow")
        if (snow > 0f) Snow(Modifier.fillMaxSize().graphicsLayer { alpha = snow }) {
            if (inSong) opening.textTop + (1 - opening.progress) * far else Float.POSITIVE_INFINITY
        }
        if (!inSong || opening.busy) Column(Modifier.fillMaxSize().libraryLayer(opening)) {
            Pages(tab, ui.calm, Modifier.weight(1f)) { page ->
                if (page == 0) LibraryScreen(
                    vm, ui, onOpen = { load(it); opening.show() }, onResume = opening::show,
                    opening = opening, list = list, arriving = !arrived,
                ) else Box(belowStatusBar) { SettingsScreen(vm, ui) }
            }
            NavigationBar(containerColor = K.card) {
                val colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = K.gold, selectedTextColor = K.gold,
                    unselectedIconColor = K.mut, unselectedTextColor = K.mut,
                    indicatorColor = K.card2,
                )
                NavigationBarItem(tab == 0, { tab = 0 }, icon = { Hopping(tab == 0, ui.calm) { Ph(R.drawable.ph_music_notes) } }, label = { Text("Canti") }, colors = colors)
                NavigationBarItem(tab == 1, { tab = 1 }, icon = { Hopping(tab == 1, ui.calm) { Ph(R.drawable.ph_gear) } }, label = { Text("Opzioni") }, colors = colors)
            }
        }
        if (inSong) {
            Box(Modifier.fillMaxSize().songLayer(opening)) { PlayerScreen(vm, ui, opening::hide, opening) }
            Flight(opening, ui, song)
        }
    }
}

/** The two pages side by side: the new one pushes the old one a little and takes its place. */
@Composable
private fun Pages(page: Int, animate: Boolean, modifier: Modifier, content: @Composable (Int) -> Unit) {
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

/** The icon of the page just chosen makes a little jump. */
@Composable
private fun Hopping(chosen: Boolean, animate: Boolean, icon: @Composable () -> Unit) {
    val y = remember { Animatable(0f) }
    var before by remember { mutableStateOf(chosen) }
    LaunchedEffect(chosen) {
        if (chosen && !before && animate) y.animateTo(0f, keyframes { durationMillis = 350; -5f at 130 })
        before = chosen
    }
    Box(Modifier.graphicsLayer { translationY = y.value * density }) { icon() }
}
