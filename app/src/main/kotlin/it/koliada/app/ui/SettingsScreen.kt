package it.koliada.app.ui

import it.koliada.app.data.Motions
import it.koliada.app.data.Opening
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.data.Decor
import it.koliada.app.data.Lights
import it.koliada.app.data.Scroll
import it.koliada.app.data.SongDecor
import it.koliada.app.data.SongIcons
import it.koliada.app.play.NEXT_AFTER_S
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.PlayerActions
import it.koliada.app.update.NoUpdates
import it.koliada.app.update.UpdateActions
import it.koliada.app.update.UpdateUi

private val decorNames = listOf(
    Decor.NOTTE to "Leopoli di notte",
    Decor.STELLA to "Stella dei cantori",
    Decor.PAGLIA to "Paglia",
    Decor.CARTA to "Carta ritagliata",
    Decor.NONE to "Nessuna",
)

internal val lightNames = listOf(Lights.WORDS to "A parole", Lights.TRAIL to "Scia", Lights.FIREFLIES to "Lucciole")

@Composable
fun SettingsScreen(vm: PlayerActions, ui: PlayerUi, bottom: Dp = 0.dp, update: UpdateUi = UpdateUi(), updates: UpdateActions = NoUpdates) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = bottom)) {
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
        Text("Si cambia anche dentro il canto, dal menu in alto", color = K.mut, fontSize = 12.sp)
        ZoomStepper(ui.zoom, vm::setZoom, Modifier.padding(top = 6.dp).width(220.dp))
        Spacer(Modifier.height(24.dp))
        Text("Natale", color = K.gold, fontWeight = FontWeight.SemiBold)
        Row(
            Modifier.fillMaxWidth().toggleable(ui.snow, role = Role.Switch, onValueChange = vm::setSnow).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Neve", color = K.txt)
                Text("Nella home e dentro i canti. Si ferma da sola con il risparmio energetico", color = K.mut, fontSize = 12.sp)
            }
            Switch(ui.snow, onCheckedChange = null)
        }
        Text("Decorazioni", color = K.txt, modifier = Modifier.padding(top = 8.dp))
        Column(Modifier.selectableGroup()) {
            decorNames.forEach { (d, name) ->
                Row(
                    Modifier.fillMaxWidth().selectable(ui.decor == d, role = Role.RadioButton) { vm.setDecor(d) }.heightIn(min = 44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(ui.decor == d, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Text(name, color = K.txt, fontSize = 15.sp)
                }
            }
        }
        Choice(
            "Icone dei canti", "Scene: piccole illustrazioni a colori. Ricamo: a punto croce, come sulle camicie ricamate",
            listOf(SongIcons.SCENE to "Scene", SongIcons.RICAMO to "Ricamo"), ui.songIcons, vm::setSongIcons, ui.calm,
        )
        Spacer(Modifier.height(24.dp))
        Text("Dentro i canti", color = K.gold, fontWeight = FontWeight.SemiBold)
        Row(
            Modifier.fillMaxWidth().toggleable(ui.autoNext, role = Role.Switch, onValueChange = vm::setAutoNext).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Canto successivo da solo", color = K.txt)
                Text("Finito un canto, dopo $NEXT_AFTER_S secondi parte quello dopo. Si può sempre annullare", color = K.mut, fontSize = 12.sp)
            }
            Switch(ui.autoNext, onCheckedChange = null)
        }
        Choice(
            "Scorrimento del testo", "Continuo: scende sempre, piano. Riga per riga: si muove quando comincia la riga dopo",
            listOf(Scroll.CONTINUOUS to "Continuo", Scroll.BY_LINE to "Riga per riga"), ui.scroll, vm::setScroll, ui.calm,
        )
        Choice(
            "Addobbi nel canto", "Ricchi: anche l'ornamento vicino al titolo e il paesaggio in basso",
            listOf(SongDecor.RICH to "Ricchi", SongDecor.GARLAND to "Solo ghirlanda"), ui.songDecor, vm::setSongDecor, ui.calm, enabled = ui.decor != Decor.NONE,
        )
        Choice(
            "Lucine della ghirlanda", if (ui.decor.hasLights) "A parole: una per ogni parola cantata. Scia: la luce corre lungo il filo. Lucciole: volano via e tornano. Si cambiano anche dal menu del canto"
            else "Ci sono con le decorazioni «Leopoli di notte» e «Stella dei cantori»",
            lightNames, ui.lights, vm::setLights, ui.calm, enabled = ui.decor.hasLights,
        )
        Spacer(Modifier.height(24.dp))
        Text("Animazioni", color = K.gold, fontWeight = FontWeight.SemiBold)
        Choice(
            "Bottoni e passaggi", "Vivaci: anche l'anello dorato, le barrette sulla copertina, l'ornamento che oscilla e le lucine",
            listOf(Motions.LIVELY to "Vivaci", Motions.CALM to "Sobrie", Motions.NONE to "Nessuna"), ui.motions, vm::setMotions, ui.calm,
        )
        Choice(
            "Apertura del canto", "Barra: cresce fino a riempire lo schermo. Foglio: sale dal basso. Si può anche tirare su la barra con il dito, e giù il titolo per tornare",
            listOf(Opening.GROW to "Barra", Opening.SHEET to "Foglio", Opening.GUST to "Folata di neve"), ui.opening, vm::setOpening, ui.calm, enabled = ui.calm,
        )
        Spacer(Modifier.height(24.dp))
        Text("Come si legge", color = K.gold, fontWeight = FontWeight.SemiBold)
        Text(
            "c, c' → sempre dolce davanti a e, i e all'apostrofo, come in «ciao» · shc → sc di «sci» più c di «ciao»\n" +
                "sh → sc di «sci» · zh → j francese di «abat-jour» · kh → c dura, soffiata · h → aspirata, si sente\n" +
                "y → i un po' verso la e · ss → s dura di «sasso» · ts → z di «pizza» · z → s dolce di «rosa»\n" +
                "L'accento tonico è segnato con l'accento grave.",
            color = K.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(24.dp))
        Text("Audio", color = K.gold, fontWeight = FontWeight.SemiBold)
        Text(
            "Il video si trova su YouTube e si ascolta in sottofondo (solo audio, anche a schermo spento). " +
                "Se la versione trovata non è quella giusta, dentro il canto tocca le due frecce in alto («Altra versione»).",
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
        UpdateOptions(update, updates, ui)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Choice(title: String, hint: String, options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit, slide: Boolean, enabled: Boolean = true) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(title, color = K.txt)
        Text(hint, color = K.mut, fontSize = 12.sp)
        Segments(options, chosen, onChoose, slide, Modifier.padding(top = 4.dp), enabled = enabled)
    }
}
