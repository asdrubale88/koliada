package it.koliada.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object K {
    val bg = Color(0xFF0D1B2E)
    val card = Color(0xFF16273F)
    val card2 = Color(0xFF1D3351)
    val blue = Color(0xFF4A90D9)
    val gold = Color(0xFFF2C94C)
    val txt = Color(0xFFEAF0F8)
    val mut = Color(0xFF8EA3BD)
}

/** Phosphor icon (MIT), see licenses/phosphor-icons.txt. */
@Composable
fun Ph(@DrawableRes id: Int, modifier: Modifier = Modifier, tint: Color = K.txt, size: Dp = 24.dp) {
    Icon(painterResource(id), contentDescription = null, tint = tint, modifier = modifier.size(size))
}

@Composable
fun koliadaSegmentColors() = androidx.compose.material3.SegmentedButtonDefaults.colors(
    activeContainerColor = K.blue, activeContentColor = K.txt, activeBorderColor = K.blue,
    inactiveContainerColor = K.card, inactiveContentColor = K.mut, inactiveBorderColor = K.card2,
)

@Composable
fun KoliadaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = K.gold, onPrimary = Color.Black,
            secondary = K.blue, background = K.bg, onBackground = K.txt,
            surface = K.card, onSurface = K.txt, surfaceVariant = K.card2, onSurfaceVariant = K.mut,
            surfaceContainer = K.card, surfaceContainerHigh = K.card, surfaceContainerHighest = K.card2,
        ),
        content = content,
    )
}
