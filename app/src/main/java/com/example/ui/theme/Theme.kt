package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.example.model.EventTheme

@Composable
fun DystopiaTheme(
    eventTheme: EventTheme = EventTheme.FOREST_LIME,
    content: @Composable () -> Unit,
) {
    val palette = eventTheme.toPalette()
    val colorScheme = darkColorScheme(
        primary = palette.lime,
        onPrimary = palette.limeInk,
        secondary = palette.leaf,
        onSecondary = palette.blockInk,
        tertiary = palette.now,
        onTertiary = palette.nowInk,
        background = palette.bg,
        onBackground = palette.ink,
        surface = palette.bg2,
        onSurface = palette.ink,
        surfaceVariant = palette.moss,
        onSurfaceVariant = palette.dim,
        outline = palette.line,
    )
    CompositionLocalProvider(LocalEventPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DystopiaTypography,
            content = content,
        )
    }
}
