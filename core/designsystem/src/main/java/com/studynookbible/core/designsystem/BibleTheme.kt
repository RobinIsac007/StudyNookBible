package com.studynookbible.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

private val Forest = Color(0xFF01411C)
private val Ink = Color(0xFF111311)
private val LightGrey = Color(0xFFF0F1F0)
private val CardGrey = Color(0xFFF8F9F8)
private val MutedGrey = Color(0xFFE2E5E2)
private val MidGrey = Color(0xFF59615B)
private val OutlineGrey = Color(0xFFCDD2CE)

@OptIn(ExperimentalTextApi::class)
private val SoraDisplay = FontFamily(
    Font(R.font.sora_variable, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.sora_variable, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.sora_variable, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.sora_variable, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700)))
)

private val BibleTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = SoraDisplay),
        displayMedium = base.displayMedium.copy(fontFamily = SoraDisplay),
        displaySmall = base.displaySmall.copy(fontFamily = SoraDisplay),
        headlineLarge = base.headlineLarge.copy(fontFamily = SoraDisplay),
        headlineMedium = base.headlineMedium.copy(fontFamily = SoraDisplay),
        headlineSmall = base.headlineSmall.copy(fontFamily = SoraDisplay),
        titleLarge = base.titleLarge.copy(fontFamily = SoraDisplay)
    )
}

private val BibleColors = lightColorScheme(
    primary = Forest, onPrimary = LightGrey,
    primaryContainer = Color(0xFFDCE7DF), onPrimaryContainer = Forest,
    secondary = Ink, onSecondary = LightGrey,
    secondaryContainer = Forest, onSecondaryContainer = LightGrey,
    tertiary = Forest, onTertiary = LightGrey,
    tertiaryContainer = CardGrey, onTertiaryContainer = Ink,
    background = LightGrey, onBackground = Ink,
    surface = CardGrey, onSurface = Ink,
    surfaceVariant = MutedGrey, onSurfaceVariant = MidGrey,
    outline = Color(0xFF8B948D), outlineVariant = OutlineGrey,
    surfaceTint = Forest
)

@Composable
fun BibleTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = BibleColors, typography = BibleTypography, content = content)
}
