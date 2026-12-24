package it.koliada.app.ui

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
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var playerOpen by rememberSaveable { mutableStateOf(false) }
        BackHandler(enabled = playerOpen) { playerOpen = false }

        Box(Modifier.fillMaxSize().background(K.bg).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
            // The library draws its decorations behind the status bar and keeps clear of it by itself.
            val belowStatusBar = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            if (playerOpen && ui.song != null) {
                Box(belowStatusBar) { PlayerScreen(vm, ui, onBack = { playerOpen = false }) }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        if (tab == 0) {
                            LibraryScreen(
                                vm, ui,
                                onOpen = { vm.open(it); playerOpen = true },
                                onResume = { playerOpen = true },
                            )
                        } else Box(belowStatusBar) { SettingsScreen(vm, ui) }
                    }
                    NavigationBar(containerColor = K.card) {
                        val colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = K.gold, selectedTextColor = K.gold,
                            unselectedIconColor = K.mut, unselectedTextColor = K.mut,
                            indicatorColor = K.card2,
                        )
                        NavigationBarItem(tab == 0, { tab = 0 }, icon = { Ph(R.drawable.ph_music_notes) }, label = { Text("Canti") }, colors = colors)
                        NavigationBarItem(tab == 1, { tab = 1 }, icon = { Ph(R.drawable.ph_gear) }, label = { Text("Opzioni") }, colors = colors)
                    }
                }
            }
        }
    }
}
