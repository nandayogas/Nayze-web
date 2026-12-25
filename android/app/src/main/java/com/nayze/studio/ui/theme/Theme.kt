package com.nayze.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

// Warna dari design-tokens.json
val NzBackground = Color(0xFF080713)
val NzSurface = Color(0xFF121026)
val NzSurfaceElevated = Color(0xFF1B1735)
val NzPurple = Color(0xFF762BFF)
val NzViolet = Color(0xFFA45BFF)
val NzMagenta = Color(0xFFF02BCB)
val NzCyan = Color(0xFF48D9FF)
val NzTextPrimary = Color(0xFFF7F4FF)
val NzTextSecondary = Color(0xFFB8B0D0)
val NzSuccess = Color(0xFF35D68A)
val NzError = Color(0xFFFF5277)
val NzWarning = Color(0xFFFFC857)

private val NayzeDarkScheme = darkColorScheme(
    primary = NzPurple,
    onPrimary = NzTextPrimary,
    secondary = NzViolet,
    onSecondary = NzTextPrimary,
    tertiary = NzMagenta,
    background = NzBackground,
    onBackground = NzTextPrimary,
    surface = NzSurface,
    onSurface = NzTextPrimary,
    surfaceVariant = NzSurfaceElevated,
    onSurfaceVariant = NzTextSecondary,
    error = NzError,
    onError = NzTextPrimary,
    outline = NzSurfaceElevated,
)

private val NayzeShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun NayzeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NayzeDarkScheme,
        shapes = NayzeShapes,
        content = content,
    )
}
