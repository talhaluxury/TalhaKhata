package com.talhaluxury.talhakhata.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Navy = Color(0xFF0B2545)
val NavyDeep = Color(0xFF061A33)
val Emerald = Color(0xFF0B6B3A)
val GreenDeep = Color(0xFF064B29)

/** Colours of the icon tiles and cards on the dashboard. */
val TileGreen = Color(0xFF16A34A)
val TileBlue = Color(0xFF2563EB)
val TilePurple = Color(0xFF7C3AED)
val TileOrange = Color(0xFFEA580C)
val TileTeal = Color(0xFF0891B2)
val TileNavy = Color(0xFF1E3A8A)
val EmeraldBright = Color(0xFF34D399)

private val LightColors = lightColorScheme(
    primary = Emerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F2E3),
    onPrimaryContainer = Color(0xFF04382A),
    secondary = Navy,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE6F3),
    onSecondaryContainer = Navy,
    background = Color(0xFFF8F7F3),
    onBackground = Navy,
    surface = Color(0xFFF8F7F3),
    onSurface = Navy,
    surfaceVariant = Color(0xFFEDEBE4),
    onSurfaceVariant = Color(0xFF5B6678),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF1F0EB),
    outline = Color(0xFFB9BEC8),
    outlineVariant = Color(0xFFE3E2DC),
)

private val DarkColors = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF0C4A38),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFFAFC6EA),
    onSecondary = NavyDeep,
    secondaryContainer = Color(0xFF1D3557),
    onSecondaryContainer = Color(0xFFDDE6F3),
    background = Color(0xFF07131F),
    onBackground = Color(0xFFE8EDF5),
    surface = Color(0xFF07131F),
    onSurface = Color(0xFFE8EDF5),
    surfaceVariant = Color(0xFF1A2A3B),
    onSurfaceVariant = Color(0xFFA7B4C6),
    surfaceContainerLowest = Color(0xFF0B1825),
    surfaceContainerLow = Color(0xFF0E1E2E),
    surfaceContainer = Color(0xFF102233),
    surfaceContainerHigh = Color(0xFF142A3E),
    surfaceContainerHighest = Color(0xFF183048),
    outline = Color(0xFF5B6B80),
    outlineVariant = Color(0xFF213449),
)

/** Colours that carry meaning, used for icons and charts. */
data class AccentColors(
    val sales: Color,
    val purchases: Color,
    val expenses: Color,
    val moneyIn: Color,
    val moneyOut: Color,
)

private val LightAccents = AccentColors(Emerald, Color(0xFF2563EB), Color(0xFFD97706), Emerald, Color(0xFFC2410C))
private val DarkAccents =
    AccentColors(EmeraldBright, Color(0xFF60A5FA), Color(0xFFFBBF24), EmeraldBright, Color(0xFFFB923C))

val LocalAccents = staticCompositionLocalOf { LightAccents }

/** Spacing tokens. Change the look here and in the colour schemes, not in individual screens. */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
}

private val base = Typography()

private val AppTypography = Typography(
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TalhaKhataTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAccents provides if (darkTheme) DarkAccents else LightAccents) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
