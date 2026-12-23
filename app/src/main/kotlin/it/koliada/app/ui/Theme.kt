package it.koliada.app.ui

import androidx.compose.material3.MaterialTheme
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
