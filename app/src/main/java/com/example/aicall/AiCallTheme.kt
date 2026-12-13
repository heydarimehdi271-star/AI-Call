package com.example.aicall

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CheerfulColors = lightColorScheme(
    primary = Color(0xFF7654C8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE9DFFF),
    onPrimaryContainer = Color(0xFF32156F),
    secondary = Color(0xFFE85D91),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDCE9),
    onSecondaryContainer = Color(0xFF5B1735),
    tertiary = Color(0xFF249DB8),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD2F5FC),
    onTertiaryContainer = Color(0xFF073B49),
    background = Color(0xFFFFF7FC),
    onBackground = Color(0xFF241B2B),
    surface = Color(0xFFFFFBFE),
    onSurface = Color(0xFF241B2B),
    surfaceVariant = Color(0xFFF1EAF5),
    onSurfaceVariant = Color(0xFF51465A),
    error = Color(0xFFBA1A1A)
)

@Composable
fun AiCallTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CheerfulColors,
        content = content
    )
}
