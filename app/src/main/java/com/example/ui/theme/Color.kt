package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.EventTheme

@Immutable
data class EventPalette(
    val bg: Color,
    val bg2: Color,
    val bgGlowTop: Color,
    val bgGlowRight: Color,
    val ink: Color,
    val logoInk: Color,
    val logoGlow: Color,
    val cityInk: Color,
    val dim: Color,
    val paper: Color,
    val paperInk: Color,
    val paperDim: Color,
    val paperAccent: Color,
    val paperStageLabel: Color,
    val paperBorder: Color,
    val paperSubtleDivider: Color,
    val lime: Color,
    val limeInk: Color,
    val limeGlow: Color,
    val leaf: Color,
    val moss: Color,
    val blockInk: Color,
    val blockBorder: Color,
    val line: Color,
    val gapBorder: Color,
    val gapStripe: Color,
    val tabTrack: Color,
    val iconButtonBg: Color,
    val statusBg: Color,
    val now: Color,
    val nowInk: Color,
    val nowGlow: Color,
    val scrim: Color,
)

fun EventTheme.toPalette(): EventPalette {
    val accent = Color(accentHex)
    val bg = Color(bgHex)
    val leaf = Color(leafHex)
    val now = Color(nowHex)
    return EventPalette(
        bg = bg,
        bg2 = Color(bg2Hex),
        bgGlowTop = Color(glowTopHex),
        bgGlowRight = Color(glowRightHex),
        ink = Color(0xFFF3F6FA),
        logoInk = Color(0xFFF8FAFC),
        logoGlow = accent.copy(alpha = 0.50f),
        cityInk = accent.copy(alpha = 0.85f),
        dim = Color(0xFFA7B1BF),
        paper = Color(0xFFF9FAF7),
        paperInk = Color(0xFF101317),
        paperDim = Color(0xFF3E4754),
        paperAccent = Color(paperAccentHex),
        paperStageLabel = leaf,
        paperBorder = Color(0x47101317),
        paperSubtleDivider = Color(0x26101317),
        lime = accent,
        limeInk = Color(accentInkHex),
        limeGlow = accent.copy(alpha = 0.50f),
        leaf = leaf,
        moss = Color(mossHex),
        blockInk = Color(0xFFF7FAFD),
        blockBorder = Color(0x26FFFFFF),
        line = accent.copy(alpha = 0.18f),
        gapBorder = accent.copy(alpha = 0.45f),
        gapStripe = accent.copy(alpha = 0.14f),
        tabTrack = Color(0x14FFFFFF),
        iconButtonBg = Color(0x0FFFFFFF),
        statusBg = bg.copy(alpha = 0.65f),
        now = now,
        nowInk = Color(nowInkHex),
        nowGlow = now.copy(alpha = 0.80f),
        scrim = Color(0xBD030508),
    )
}

val LocalEventPalette = staticCompositionLocalOf { EventTheme.FOREST_LIME.toPalette() }

object DystopiaPalette {
    val Bg = Color(0xFF07110A)
    val Bg2 = Color(0xFF10200F)
    val BgGlowTop = Color(0xFF2B4B1B)
    val BgGlowRight = Color(0x2978BE3C)
    val Ink = Color(0xFFF2F8E6)
    val LogoInk = Color(0xFFF4FBE4)
    val LogoGlow = Color(0x80AAF05A)
    val CityInk = Color(0xFFDFF2BD)
    val Dim = Color(0xFFA6BB95)

    val Paper = Color(0xFFFBFDF6)
    val PaperInk = Color(0xFF0D1A08)
    val PaperDim = Color(0xFF2D4A14)
    val PaperAccent = Color(0xFF3F7A14)
    val PaperStageLabel = Color(0xFF4A8A18)
    val PaperBorder = Color(0x470D1A08)
    val PaperSubtleDivider = Color(0x260D1A08)

    val Lime = Color(0xFFB6F04A)
    val LimeInk = Color(0xFF10200A)
    val LimeGlow = Color(0x80B6F04A)
    val Leaf = Color(0xFF5A9526)
    val Moss = Color(0xFF16261A)
    val BlockInk = Color(0xFFF7FFE9)
    val BlockBorder = Color(0x24FFFFFF)

    val Line = Color(0x2EE2F7BE)
    val GapBorder = Color(0x80E2F7BE)
    val GapStripe = Color(0x24E2F7BE)
    val TabTrack = Color(0x12FFFFFF)
    val IconButtonBg = Color(0x0DFFFFFF)
    val StatusBg = Color(0x9907110A)

    val Now = Color(0xFFFF5A3C)
    val NowInk = Color(0xFF2A0A03)
    val NowGlow = Color(0xCCFF5A3C)

    val Scrim = Color(0xBD030804)
}
