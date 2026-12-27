package it.koliada.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.BuildConfig
import it.koliada.app.R
import it.koliada.app.data.Decor
import it.koliada.app.data.Lights
import it.koliada.app.data.Motions
import it.koliada.app.data.Opening
import it.koliada.app.data.Scroll
import it.koliada.app.data.SongDecor
import it.koliada.app.data.SongIcons
import it.koliada.app.data.Voices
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

/** The pages of the options. */
enum class OptionsPage(val title: String, val hint: String, @param:DrawableRes val icon: Int) {
    TEXT("Testo e pronuncia", "accenti, dimensione, lettura", R.drawable.opt_text),
    LISTEN("Ascolto", "canto successivo, canzoni salvate", R.drawable.opt_listen),
    SNOW("Neve e decorazioni", "neve, città e le sue voci, icone", R.drawable.opt_snow),
    LIGHTS("Addobbi nel canto", "paesaggio, ghirlanda, lucine", R.drawable.opt_lights),
    MOTION("Animazioni", "bottoni, apertura del canto", R.drawable.opt_motion),
    UPDATES("Aggiornamenti", "Koliada ${BuildConfig.VERSION_NAME}", R.drawable.opt_update),
}

private val groups = listOf(
    "Canti" to listOf(OptionsPage.TEXT, OptionsPage.LISTEN),
    "Natale" to listOf(OptionsPage.SNOW, OptionsPage.LIGHTS, OptionsPage.MOTION),
    "App" to listOf(OptionsPage.UPDATES),
)

/** A short list of pages, as in TagliaTreno, or the [page] chosen from it; null goes back to the list. */
@Composable
fun SettingsScreen(
    vm: PlayerActions, ui: PlayerUi, page: OptionsPage?, onPage: (OptionsPage?) -> Unit,
    bottom: Dp = 0.dp, update: UpdateUi = UpdateUi(), updates: UpdateActions = NoUpdates,
) {
    // Outside the pages, so that coming back finds the list where it was.
    val listScroll = rememberScrollState()
    Pages(page?.let { it.ordinal + 1 } ?: 0, ui.calm, Modifier.fillMaxSize()) { at ->
        val shown = OptionsPage.entries.getOrNull(at - 1)
        Column(Modifier.fillMaxSize().verticalScroll(if (shown == null) listScroll else rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = bottom + 16.dp)) {
            if (shown == null) Index(update, onPage)
            else {
                PageTitle(shown.title) { onPage(null) }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (shown) {
                        OptionsPage.TEXT -> TextOptions(vm, ui)
                        OptionsPage.LISTEN -> ListenOptions(vm, ui)
                        OptionsPage.SNOW -> SnowOptions(vm, ui)
                        OptionsPage.LIGHTS -> LightsOptions(vm, ui)
                        OptionsPage.MOTION -> MotionOptions(vm, ui)
                        OptionsPage.UPDATES -> UpdateOptions(update, updates, ui)
                    }
                }
            }
        }
    }
}

@Composable
private fun Index(update: UpdateUi, onPage: (OptionsPage) -> Unit) {
    Text("Opzioni", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = K.txt, modifier = Modifier.padding(top = 16.dp).semantics { heading() })
    groups.forEach { (name, pages) ->
        Text(name, color = K.gold, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp).semantics { heading() })
        Column(Modifier.fillMaxWidth().clip(CARD).background(K.card)) {
            pages.forEachIndexed { i, page ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 74.dp), color = K.card2)
                val news = update.release?.takeIf { page == OptionsPage.UPDATES }
                PageRow(page, news?.let { "Nuova versione: ${it.version}" }) { onPage(page) }
            }
        }
    }
}

@Composable
private fun PageRow(page: OptionsPage, news: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 66.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(page.icon), null, Modifier.size(46.dp).clip(RoundedCornerShape(11.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(page.title, color = K.txt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(news ?: page.hint, color = if (news != null) K.gold else K.mut, fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = 0.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Ph(R.drawable.ph_caret_left, Modifier.rotate(180f), tint = K.mut, size = 16.dp)
    }
}

@Composable
private fun PageTitle(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.offset(x = (-10).dp).size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Torna alle opzioni" },
            contentAlignment = Alignment.Center,
        ) { Ph(R.drawable.ph_caret_left, size = 22.dp) }
        Text(title, color = K.txt, fontSize = 23.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).semantics { heading() })
    }
}

private val CARD = RoundedCornerShape(16.dp)

@Composable
internal fun OptionsCard(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(CARD).background(K.card).padding(horizontal = 16.dp, vertical = 12.dp), content = content)

@Composable
internal fun SwitchCard(title: String, hint: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CARD).background(K.card).toggleable(on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) { Label(title, hint) }
        Switch(on, onCheckedChange = null)
    }
}

@Composable
private fun Label(title: String, hint: String) {
    Text(title, color = K.txt)
    Text(hint, color = K.mut, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
private fun TextOptions(vm: PlayerActions, ui: PlayerUi) {
    SwitchCard("Mostra gli accenti (à è ì)", "Segnano la sillaba tonica nella pronuncia", ui.showAccents, vm::setAccents)
    OptionsCard {
        Label("Dimensione del testo", "Si cambia anche dentro il canto, dal menu in alto")
        ZoomStepper(ui.zoom, vm::setZoom, Modifier.padding(top = 8.dp).width(220.dp))
    }
    Choice(
        "Scorrimento del testo", "Continuo: scende sempre, piano. Riga per riga: si muove quando comincia la riga dopo",
        listOf(Scroll.CONTINUOUS to "Continuo", Scroll.BY_LINE to "Riga per riga"), ui.scroll, vm::setScroll, ui.calm,
    )
    OptionsCard {
        Text("Come si legge", color = K.gold, fontWeight = FontWeight.SemiBold)
        Text(
            "c, c' → sempre dolce davanti a e, i e all'apostrofo, come in «ciao»\n" +
                "shc → sc di «sci» più c di «ciao»\nsh → sc di «sci»\nzh → j francese di «abat-jour»\nkh → c dura, soffiata\n" +
                "h → aspirata, si sente\ny → i un po' verso la e\nss → s dura di «sasso»\nts → z di «pizza»\nz → s dolce di «rosa»\n" +
                "L'accento tonico è segnato con l'accento grave.",
            color = K.mut, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun ListenOptions(vm: PlayerActions, ui: PlayerUi) {
    SwitchCard("Canto successivo da solo", "Finito un canto, dopo $NEXT_AFTER_S secondi parte quello dopo. Si può sempre annullare", ui.autoNext, vm::setAutoNext)
    OptionsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label("Canzoni salvate sul telefono", "%.1f MB · quelle già ascoltate partono anche senza rete".format(ui.cacheBytes / 1048576f))
            }
            TextButton(vm::clearCache, enabled = ui.cacheBytes > 0) { Text("Svuota") }
        }
    }
    OptionsCard {
        Text("Da dove viene l'audio", color = K.txt)
        Text(
            "Il video si trova su YouTube e si ascolta in sottofondo (solo audio, anche a schermo spento). " +
                "Dentro il canto, le due frecce in alto aprono l'elenco delle versioni: in cima c'è quella sincronizzata col testo.",
            color = K.mut, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun SnowOptions(vm: PlayerActions, ui: PlayerUi) {
    SwitchCard("Neve", "Nella home e dentro i canti. Si ferma da sola con il risparmio energetico", ui.snow, vm::setSnow)
    OptionsCard {
        Text("Decorazioni", color = K.txt)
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
    }
    val town = ui.decor == Decor.NOTTE
    Choice(
        "Voci della città", if (town) "A tratti: canti, voci e campane, ogni volta diversi. Tacciono mentre suona un canto. I volumi si regolano dall'altoparlante sopra la città; «Spente» fa tacere anche le campanelle delle case"
        else "Ci sono con la decorazione «Leopoli di notte»",
        listOf(Voices.AUTO to "A tratti", Voices.TOUCH to "Solo al tocco", Voices.OFF to "Spente"), ui.voices, vm::setVoices, ui.calm, enabled = town,
    )
    Choice(
        "Icone dei canti", "Scene: piccole illustrazioni a colori. Ricamo: a punto croce, come sulle camicie ricamate",
        listOf(SongIcons.SCENE to "Scene", SongIcons.RICAMO to "Ricamo"), ui.songIcons, vm::setSongIcons, ui.calm,
    )
}

@Composable
private fun LightsOptions(vm: PlayerActions, ui: PlayerUi) {
    Choice(
        "Addobbi", if (ui.decor != Decor.NONE) "Ricchi: anche l'ornamento vicino al titolo e il paesaggio in basso"
        else "Ci sono quando in «Neve e decorazioni» è scelta una decorazione",
        listOf(SongDecor.RICH to "Ricchi", SongDecor.GARLAND to "Solo ghirlanda"), ui.songDecor, vm::setSongDecor, ui.calm, enabled = ui.decor != Decor.NONE,
    )
    Choice(
        "Lucine della ghirlanda", if (ui.decor.hasLights) "A parole: una per ogni parola cantata. Scia: la luce corre lungo il filo. Lucciole: volano via e tornano. Si cambiano anche dal menu del canto"
        else "Ci sono con le decorazioni «Leopoli di notte» e «Stella dei cantori»",
        lightNames, ui.lights, vm::setLights, ui.calm, enabled = ui.decor.hasLights,
    )
}

@Composable
private fun MotionOptions(vm: PlayerActions, ui: PlayerUi) {
    Choice(
        "Bottoni e passaggi", "Vivaci: anche l'anello dorato, le barrette sulla copertina, l'ornamento che oscilla e le lucine",
        listOf(Motions.LIVELY to "Vivaci", Motions.CALM to "Sobrie", Motions.NONE to "Nessuna"), ui.motions, vm::setMotions, ui.calm,
    )
    Choice(
        "Apertura del canto", "Barra: cresce fino a riempire lo schermo. Foglio: sale dal basso. Folata: arriva con una folata di neve. Si può anche tirare su la barra con il dito, e giù il titolo per tornare",
        listOf(Opening.GROW to "Barra", Opening.SHEET to "Foglio", Opening.GUST to "Folata"), ui.opening, vm::setOpening, ui.calm, enabled = ui.calm,
    )
}

@Composable
private fun <T> Choice(title: String, hint: String, options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit, slide: Boolean, enabled: Boolean = true) {
    OptionsCard {
        Label(title, hint)
        Segments(options, chosen, onChoose, slide, Modifier.padding(top = 6.dp), enabled = enabled, ground = K.bg)
    }
}
