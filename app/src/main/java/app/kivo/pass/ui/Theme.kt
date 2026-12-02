package app.kivo.pass.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object KC {
    val Ink = Color(0xFF05060A)
    val Surface = Color(0xFF12151C)
    val SurfaceHi = Color(0xFF1A1E27)
    val Bar = Color(0xFF11141B)
    val Line = Color(0xFF232832)
    val Segment = Color(0xFF343A44)
    val Blue = Color(0xFF1F6BFF)
    val Cyan = Color(0xFF00B8E6)
    val Mist = Color(0xFF8B92A1)
    val Danger = Color(0xFFFF5470)
    val Amber = Color(0xFFFFB020)
    val Ok = Color(0xFF2FD38B)
}

val KivoGradient = Brush.horizontalGradient(listOf(KC.Blue, KC.Cyan))

@Composable
fun KivoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = KC.Blue,
            onPrimary = Color.White,
            secondary = KC.Cyan,
            background = KC.Ink,
            onBackground = Color.White,
            surface = KC.Surface,
            onSurface = Color.White,
            surfaceVariant = KC.SurfaceHi,
            onSurfaceVariant = KC.Mist,
            outline = KC.Line,
            error = KC.Danger,
        ),
        content = content,
    )
}
