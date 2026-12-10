package com.talhaluxury.talhakhata.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F4C45),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5E8E3),
    onPrimaryContainer = Color(0xFF05211E),
    secondary = Color(0xFF8A6D12),
    secondaryContainer = Color(0xFFF1E7C6),
    onSecondaryContainer = Color(0xFF2B2200),
    background = Color(0xFFF7F5F0),
    onBackground = Color(0xFF1B1C1A),
    surface = Color(0xFFF7F5F0),
    onSurface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFFECE9E1),
    onSurfaceVariant = Color(0xFF5A5C57),
    surfaceContainerHighest = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF0EDE6),
    outline = Color(0xFF8B8D87),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD0C3),
    onPrimary = Color(0xFF003730),
    primaryContainer = Color(0xFF155049),
    onPrimaryContainer = Color(0xFFD5E8E3),
    secondary = Color(0xFFDCC36A),
    secondaryContainer = Color(0xFF564500),
    onSecondaryContainer = Color(0xFFF1E7C6),
    background = Color(0xFF111412),
    onBackground = Color(0xFFE3E3DE),
    surface = Color(0xFF111412),
    onSurface = Color(0xFFE3E3DE),
    surfaceVariant = Color(0xFF2A2F2C),
    onSurfaceVariant = Color(0xFFBFC3BD),
    surfaceContainerHighest = Color(0xFF1D2220),
    surfaceContainer = Color(0xFF181C1A),
)

/** Spacing tokens. Change the look here and in the colour schemes, not in individual screens. */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
}

@Composable
fun TalhaKhataTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
