package com.studynookbible.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class ColorStyle { Light, Sepia, Dark }

/** Spacing scale (4-pt grid). Use these instead of ad-hoc dp values. */
object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

private val Forest = Color(0xFF01411C)
private val Ink = Color(0xFF111311)
private val Paper = Color(0xFFF6F4EF)

private val LightColors = lightColorScheme(
    primary = Forest, onPrimary = Paper,
    primaryContainer = Color(0xFFDCE7DF), onPrimaryContainer = Forest,
    secondary = Ink, onSecondary = Paper,
    secondaryContainer = Color(0xFFE3EBE4), onSecondaryContainer = Forest,
    tertiary = Forest, onTertiary = Paper,
    tertiaryContainer = Color(0xFFFFFDF9), onTertiaryContainer = Ink,
    background = Paper, onBackground = Ink,
    surface = Color(0xFFFFFDF9), onSurface = Ink,
    surfaceVariant = Color(0xFFECE9E2), onSurfaceVariant = Color(0xFF59615B),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFBF9F4),
    surfaceContainer = Color(0xFFF3F1EB), surfaceContainerHigh = Color(0xFFEEEBE4),
    surfaceContainerHighest = Color(0xFFE8E5DD),
    outline = Color(0xFF8B948D), outlineVariant = Color(0xFFD9D5CC),
    surfaceTint = Forest,
)

private val SepiaInk = Color(0xFF3B2F24)
private val SepiaPaper = Color(0xFFF7EFDD)
private val SepiaGreen = Color(0xFF2F5233)

private val SepiaColors = lightColorScheme(
    primary = SepiaGreen, onPrimary = SepiaPaper,
    primaryContainer = Color(0xFFDDE3CC), onPrimaryContainer = Color(0xFF1F3A24),
    secondary = SepiaInk, onSecondary = SepiaPaper,
    secondaryContainer = Color(0xFFE4E3CC), onSecondaryContainer = Color(0xFF1F3A24),
    tertiary = SepiaGreen, onTertiary = SepiaPaper,
    tertiaryContainer = Color(0xFFFAF4E6), onTertiaryContainer = SepiaInk,
    background = Color(0xFFF4ECD8), onBackground = SepiaInk,
    surface = Color(0xFFFAF4E6), onSurface = SepiaInk,
    surfaceVariant = Color(0xFFE9DFC7), onSurfaceVariant = Color(0xFF6B5A47),
    surfaceContainerLowest = Color(0xFFFFFAEE), surfaceContainerLow = Color(0xFFF8F1E0),
    surfaceContainer = Color(0xFFF1E8D4), surfaceContainerHigh = Color(0xFFECE2CC),
    surfaceContainerHighest = Color(0xFFE6DBC3),
    outline = Color(0xFF9A8B74), outlineVariant = Color(0xFFD8CCB2),
    surfaceTint = SepiaGreen,
)

private val NightText = Color(0xFFE3E6E1)
private val NightGreen = Color(0xFF8FCB9B)
private val NightOnGreen = Color(0xFF00391A)

private val DarkColors = darkColorScheme(
    primary = NightGreen, onPrimary = NightOnGreen,
    primaryContainer = Color(0xFF1F4D2C), onPrimaryContainer = Color(0xFFCFEBD4),
    secondary = NightText, onSecondary = Color(0xFF151815),
    secondaryContainer = Color(0xFF2C5A39), onSecondaryContainer = Color(0xFFDDEFE0),
    tertiary = NightGreen, onTertiary = NightOnGreen,
    tertiaryContainer = Color(0xFF252925), onTertiaryContainer = NightText,
    background = Color(0xFF111311), onBackground = NightText,
    surface = Color(0xFF191C19), onSurface = NightText,
    surfaceVariant = Color(0xFF2A2F2A), onSurfaceVariant = Color(0xFFB9C0BA),
    surfaceContainerLowest = Color(0xFF0C0E0C), surfaceContainerLow = Color(0xFF171A17),
    surfaceContainer = Color(0xFF1C1F1C), surfaceContainerHigh = Color(0xFF262A26),
    surfaceContainerHighest = Color(0xFF313531),
    outline = Color(0xFF838B85), outlineVariant = Color(0xFF3C423D),
    surfaceTint = NightGreen,
)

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

private val BibleShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private fun ColorStyle.colorScheme(): ColorScheme = when (this) {
    ColorStyle.Light -> LightColors
    ColorStyle.Sepia -> SepiaColors
    ColorStyle.Dark -> DarkColors
}

@Composable
fun BibleTheme(style: ColorStyle = ColorStyle.Light, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = style.colorScheme(), typography = BibleTypography, shapes = BibleShapes, content = content)
}
