package it.koliada.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.koliada.app.R
import it.koliada.app.data.TownPart
import it.koliada.app.data.Voices
import it.koliada.app.play.PlayerActions
import it.koliada.app.play.PlayerUi
import it.koliada.app.play.Status
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PARTS = listOf(
    Triple(TownPart.NOISE, "Rumori della città", "Folla, bambini, passi, slitta, campane"),
    Triple(TownPart.VOICES, "Cori e saluti", "Il coro, gli auguri, la filastrocca"),
    Triple(TownPart.BELLS, "Campanelle delle case", "Le melodie in fondo alla lista"),
)

private val SHAPE = RoundedCornerShape(24.dp)

/** Lighter than the card, or the rest of the slider could not be seen on it. */
private val TRACK = Color(0xFF2B4466)

/** Shows how loud the town is, and opens or closes its volumes. */
@Composable
internal fun VolumesButton(ui: PlayerUi, open: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(start = 2.dp).size(44.dp, 32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Volumi della città"; stateDescription = if (ui.voices == Voices.OFF) "Spenti" else if (open) "Aperti" else "Chiusi" },
        contentAlignment = Alignment.Center,
    ) { Ph(speaker(ui), tint = if (open) K.gold else K.mut, size = 18.dp) }
}

private fun speaker(ui: PlayerUi) = when {
    ui.voices == Voices.OFF -> R.drawable.ph_speaker_slash
    TownPart.entries.all { ui.townVolumes[it] == 0 } -> R.drawable.ph_speaker_none
    ui.townVolumes.noise < 50 -> R.drawable.ph_speaker_low
    else -> R.drawable.ph_speaker_high
}

/** The volumes of the town, under it: the town stays in sight and can be touched, while a tap on the songs closes the card. */
@Composable
internal fun TownVolumesCard(open: Boolean, vm: PlayerActions, ui: PlayerUi, city: City, row: Rynok, modifier: Modifier, bottom: Dp, onClose: () -> Unit) {
    // What the speaker gives back after having silenced the town.
    var before by rememberSaveable { mutableStateOf(Voices.AUTO) }
    val off = ui.voices == Voices.OFF
    SideEffect { if (!off) before = ui.voices }
    BackHandler(enabled = open, onBack = onClose)
    if (open) DisposableEffect(city) {
        // The bells of the houses leave their place to the town.
        row.hush()
        city.tune(true)
        onDispose { city.tune(false) }
    }
    Box(modifier) {
        if (open) Box(Modifier.matchParentSize().pointerInput(onClose) { stillTap(onClose) })
        AnimatedVisibility(
            open, Modifier.padding(horizontal = 12.dp).padding(top = 6.dp, bottom = bottom),
            enter = fadeIn(tween(200)) + scaleIn(tween(200), .88f, TransformOrigin(.35f, 0f)),
            exit = fadeOut(tween(150)) + scaleOut(tween(150), .88f, TransformOrigin(.35f, 0f)),
        ) {
            val song = ui.isPlaying || ui.status == Status.LOADING
            val bells = remember { Carillon() }
            val scope = rememberCoroutineScope()
            val volumes by rememberUpdatedState(ui.townVolumes)
            DisposableEffect(bells) { onDispose { bells.release() } }
            Column(
                Modifier.shadow(12.dp, SHAPE).clip(SHAPE).background(K.card).border(1.dp, K.card2, SHAPE)
                    // A touch between the sliders is not one on the songs.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 12.dp),
            ) {
                Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Volumi della città", Modifier.weight(1f), color = K.txt, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    CardButton(speaker(ui), if (off) "Riaccendi i suoni della città" else "Spegni tutti i suoni della città", gold = true) { vm.setVoices(if (off) before else Voices.OFF) }
                    CardButton(R.drawable.ph_x, "Chiudi i volumi", Modifier.offset(x = 12.dp), onClick = onClose)
                }
                for ((part, name, what) in PARTS) {
                    val volume = ui.townVolumes[part]
                    Row(Modifier.padding(horizontal = 18.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(name, Modifier.weight(1f), color = K.txt, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("$volume%", color = K.gold, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Text(what, Modifier.padding(horizontal = 18.dp), color = K.mut, fontSize = 13.sp)
                    val change = { to: Float ->
                        if (off) vm.setVoices(before)
                        val v = to.roundToInt()
                        if (v != volume) vm.setTownVolumes(ui.townVolumes.with(part, v))
                    }
                    // The noise is always there to be heard; the others are heard once the slider is left.
                    val finished = {
                        if (!song) scope.launch {
                            // The volume just chosen is in use from the next frame.
                            withFrameNanos { }
                            withFrameNanos { }
                            when (part) {
                                TownPart.NOISE -> Unit
                                TownPart.VOICES -> city.sample()
                                TownPart.BELLS -> CHIME.forEach { bells.ring(it, volumes.gain(part)) }
                            }
                        }
                        Unit
                    }
                    Box(Modifier.fillMaxWidth().clearOfBack().besideSlider(change, finished)) {
                        Slider(
                            volume.toFloat(), change,
                            Modifier.padding(horizontal = BESIDE).height(36.dp).alpha(if (off) .4f else 1f).semantics { contentDescription = name; stateDescription = "$volume%" },
                            valueRange = 0f..100f, onValueChangeFinished = finished,
                            colors = SliderDefaults.colors(thumbColor = K.gold, activeTrackColor = K.gold, inactiveTrackColor = TRACK),
                        )
                    }
                }
                if (song) Text("La città tace mentre suona un canto.", Modifier.padding(horizontal = 18.dp).padding(top = 4.dp), color = K.mut, fontSize = 13.sp)
            }
        }
    }
}

/**
 * At its ends the knob is next to where the finger goes back by swiping from the side of the screen, and that would close the
 * card: beside a slider, as far as the edge, the finger is for the slider.
 */
private fun Modifier.clearOfBack() = systemGestureExclusion { Rect(-SIDES, 0f, it.size.width + SIDES, it.size.height.toFloat()) }

/** More than what is beside a slider, in pixels: the system stops at the edge of the screen. */
private const val SIDES = 400f

/** From the side of the card to the slider. */
private val BESIDE = 26.dp

/** The slider ends at the middle of its knob: a finger that takes the other half, or lands beside it, moves it too. */
@Composable
private fun Modifier.besideSlider(change: (Float) -> Unit, finished: () -> Unit): Modifier {
    val onChange by rememberUpdatedState(change)
    val onFinished by rememberUpdatedState(finished)
    return pointerInput(Unit) {
        val side = BESIDE.toPx()
        // Half the knob of the slider.
        val end = side + 2.dp.toPx()
        fun to(x: Float) = onChange(((x - end) / (size.width - 2 * end)).coerceIn(0f, 1f) * 100)
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.position.x in side..size.width - side) return@awaitEachGesture
            val moved = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
            to(moved.position.x)
            horizontalDrag(moved.id) { it.consume(); to(it.position.x) }
            onFinished()
        }
    }
}

/** A tap of a finger that stays where it is: one that slides past the card is not asking to close it. */
private suspend fun PointerInputScope.stillTap(onTap: () -> Unit) = awaitEachGesture {
    val down = awaitFirstDown()
    down.consume()
    var still = true
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) still = false
        change.consume()
        if (!change.pressed) break
    }
    if (still) onTap()
}

/** A chord of the bells, as MIDI numbers. */
private val CHIME = listOf(72, 76, 79)

@Composable
private fun CardButton(icon: Int, name: String, modifier: Modifier = Modifier, gold: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) { Ph(icon, tint = if (gold) K.gold else K.mut, size = 22.dp) }
}
