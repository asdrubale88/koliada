package it.koliada.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.R
import it.koliada.app.data.Song
import it.koliada.app.data.Songs

@Composable
fun LibraryScreen(nowPlaying: Song?, isPlaying: Boolean, onOpen: (Song) -> Unit, onResume: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Canti di Natale", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = K.txt)
            Text("Колядки · Різдво", fontSize = 13.sp, color = K.mut)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(Songs.all, key = { it.id }) { s -> SongRow(s) { onOpen(s) } }
            item {
                Text(
                    "Altri canti in arrivo: Нова радість стала, Бог предвічний, Ой хто, хто Миколая любить…",
                    color = K.mut, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
        if (nowPlaying != null) {
            Row(
                Modifier.fillMaxWidth().background(K.card2).clickable(onClick = onResume).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Ph(if (isPlaying) R.drawable.ph_play_fill else R.drawable.ph_pause_fill, tint = K.gold)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(nowPlaying.title, color = K.txt, fontWeight = FontWeight.SemiBold)
                    Text("Tocca per tornare al testo", color = K.mut, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun SongRow(s: Song, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(K.card).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)).background(Brush.verticalGradient(0.5f to Color(0xFF2F6FC0), 0.5f to K.gold)),
            contentAlignment = Alignment.Center,
        ) { Ph(if (s.emoji == "tree") R.drawable.ph_tree_evergreen else R.drawable.ph_star_fill, tint = Color.White, size = 28.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.title, color = K.txt, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("${s.titleTr} · ${s.titleIt}", color = K.mut, fontSize = 13.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { i -> Ph(if (i < s.level) R.drawable.ph_star_fill else R.drawable.ph_star, tint = K.gold, size = 14.dp) }
        }
    }
}
