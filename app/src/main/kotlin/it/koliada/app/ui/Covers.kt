package it.koliada.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.koliada.app.R
import it.koliada.app.data.Song
import it.koliada.app.data.SongIcons

/** The two pictures of each song: a subject taken from its text, as a small scene and in cross-stitch. */
private val pictures = mapOf(
    "dobryj-vechir" to (R.drawable.song_scene_dobryj_vechir to R.drawable.song_ricamo_dobryj_vechir),
    "nova-radist" to (R.drawable.song_scene_nova_radist to R.drawable.song_ricamo_nova_radist),
    "nichka-ta-iasna" to (R.drawable.song_scene_nichka_ta_iasna to R.drawable.song_ricamo_nichka_ta_iasna),
    "nebo-i-zemlia" to (R.drawable.song_scene_nebo_i_zemlia to R.drawable.song_ricamo_nebo_i_zemlia),
    "oj-khto-khto" to (R.drawable.song_scene_oj_khto_khto to R.drawable.song_ricamo_oj_khto_khto),
    "boh-sia-rozhdaie" to (R.drawable.song_scene_boh_sia_rozhdaie to R.drawable.song_ricamo_boh_sia_rozhdaie),
    "vo-vyfleiemi" to (R.drawable.song_scene_vo_vyfleiemi to R.drawable.song_ricamo_vo_vyfleiemi),
    "boh-predvichnyj" to (R.drawable.song_scene_boh_predvichnyj to R.drawable.song_ricamo_boh_predvichnyj),
    "sviat-boh" to (R.drawable.song_scene_sviat_boh to R.drawable.song_ricamo_sviat_boh),
    "shchedryk" to (R.drawable.song_scene_shchedryk to R.drawable.song_ricamo_shchedryk),
    "v-nediliu-rano" to (R.drawable.song_scene_v_nediliu_rano to R.drawable.song_ricamo_v_nediliu_rano),
)

/** Null for a song that has no picture yet. */
@DrawableRes
internal fun pictureOf(songId: String, icons: SongIcons): Int? =
    pictures[songId]?.let { (scene, ricamo) -> if (icons == SongIcons.SCENE) scene else ricamo }

@Composable
internal fun Cover(song: Song, size: Dp, icons: SongIcons, modifier: Modifier = Modifier) {
    Image(painterResource(pictureOf(song.id, icons) ?: R.drawable.ic_fg), null, modifier.size(size).clip(RoundedCornerShape(10.dp)))
}
