package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DystopiaDarkColorScheme = darkColorScheme(
    primary = DystopiaPalette.Lime,
    onPrimary = DystopiaPalette.LimeInk,
    secondary = DystopiaPalette.Leaf,
    onSecondary = DystopiaPalette.BlockInk,
    tertiary = DystopiaPalette.Now,
    onTertiary = DystopiaPalette.NowInk,
    background = DystopiaPalette.Bg,
    onBackground = DystopiaPalette.Ink,
    surface = DystopiaPalette.Bg2,
    onSurface = DystopiaPalette.Ink,
    surfaceVariant = DystopiaPalette.Moss,
    onSurfaceVariant = DystopiaPalette.Dim,
    outline = DystopiaPalette.Line,
)

@Composable
fun DystopiaTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DystopiaDarkColorScheme,
        typography = DystopiaTypography,
        content = content,
    )
}
