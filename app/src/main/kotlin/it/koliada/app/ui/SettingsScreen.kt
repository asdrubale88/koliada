package it.koliada.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.PlayerActions

@Composable
fun SettingsScreen(vm: PlayerActions, ui: PlayerUi) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Opzioni", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = K.txt)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Mostra gli accenti (à è ì)", color = K.txt)
                Text("Segnano la sillaba tonica nella pronuncia", color = K.mut, fontSize = 12.sp)
            }
            Switch(ui.showAccents, vm::setAccents)
        }
        Spacer(Modifier.height(8.dp))
        Text("Dimensione del testo", color = K.txt)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            listOf("Piccolo", "Medio", "Grande").forEachIndexed { i, label ->
                SegmentedButton(ui.textSize == i, { vm.setTextSize(i) }, SegmentedButtonDefaults.itemShape(i, 3), icon = {}, colors = koliadaSegmentColors()) { Text(label) }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Come si legge", color = K.gold, fontWeight = FontWeight.SemiBold)
        Text(
            "ч → c (davanti a e/i) o tch · ш → sh · щ → shch · ж → zh · х → kh · г → h aspirata\n" +
                "и → y (tra i ed e) · й → j · я → ia · ю → iu · є → ie · ь → '\n" +
                "L'accento tonico è segnato con l'accento grave.",
            color = K.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(24.dp))
        Text("Audio", color = K.gold, fontWeight = FontWeight.SemiBold)
        Text(
            "Il video si trova su YouTube e si ascolta in sottofondo (solo audio, anche a schermo spento). " +
                "Se la versione trovata non è quella giusta, nel player usa «Altra versione».",
            color = K.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Canzoni salvate sul telefono", color = K.txt)
                Text("%.1f MB · quelle già ascoltate partono anche senza rete".format(ui.cacheBytes / 1048576f), color = K.mut, fontSize = 12.sp)
            }
            TextButton(vm::clearCache, enabled = ui.cacheBytes > 0) { Text("Svuota") }
        }
        Spacer(Modifier.height(24.dp))
        Text("Koliada 0.5.0 · versione di prova", color = K.mut, fontSize = 12.sp)
    }
}
