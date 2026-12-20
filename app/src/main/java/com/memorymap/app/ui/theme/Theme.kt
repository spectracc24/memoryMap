package com.memorymap.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFFC4553B), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBD1), onPrimaryContainer = Color(0xFF3A0B00),
    secondary = Color(0xFF3F6F6B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFC1ECE6), onSecondaryContainer = Color(0xFF00201E),
    tertiary = Color(0xFFB7791F), background = Color(0xFFFFF8F1), onBackground = Color(0xFF2B1D16),
    surface = Color(0xFFFFFBF7), onSurface = Color(0xFF2B1D16),
    surfaceVariant = Color(0xFFF3E6DA), onSurfaceVariant = Color(0xFF52443C),
    outline = Color(0xFF85736B)
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF08A6B), onPrimary = Color(0xFF561F0D),
    primaryContainer = Color(0xFF7A3520), onPrimaryContainer = Color(0xFFFFDBD1),
    secondary = Color(0xFF9DD0CA), onSecondary = Color(0xFF00201E),
    secondaryContainer = Color(0xFF254E4A), onSecondaryContainer = Color(0xFFC1ECE6),
    tertiary = Color(0xFFE8B25A), background = Color(0xFF1B1512), onBackground = Color(0xFFF0DFD6),
    surface = Color(0xFF241C18), onSurface = Color(0xFFF0DFD6),
    surfaceVariant = Color(0xFF3A2F29), onSurfaceVariant = Color(0xFFD7C2B8),
    outline = Color(0xFF9F8D84)
)

private val Type = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
)

@Composable
fun MemoryMapTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Type, content = content)
}
