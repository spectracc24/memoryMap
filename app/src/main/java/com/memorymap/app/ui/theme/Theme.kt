package com.memorymap.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Memory Map brand palette — Branding Guideline, page 1.
private val TerracottaPin = Color(0xFFC85A32)
private val SlateHarbor = Color(0xFF24475A)
private val GoldenHour = Color(0xFFE09F3E)
private val WarmLinen = Color(0xFFFAF7F2)
private val PaperWhite = Color(0xFFFFFFFF)
private val InkCharcoal = Color(0xFF1E242B)
private val MutedStone = Color(0xFF5F6872)
private val SoftParchment = Color(0xFFE6E0D6)

private val Light = lightColorScheme(
    primary = TerracottaPin, onPrimary = PaperWhite,
    primaryContainer = Color(0xFFF3D9CE), onPrimaryContainer = Color(0xFF472013),
    secondary = SlateHarbor, onSecondary = PaperWhite,
    secondaryContainer = Color(0xFFDCE7EB), onSecondaryContainer = Color(0xFF17313E),
    tertiary = GoldenHour, onTertiary = Color(0xFF30200C),
    tertiaryContainer = Color(0xFFF7E6C9), onTertiaryContainer = Color(0xFF3A2912),
    background = WarmLinen, onBackground = InkCharcoal,
    surface = PaperWhite, onSurface = InkCharcoal,
    surfaceVariant = Color(0xFFF2EEE8), onSurfaceVariant = MutedStone,
    outline = MutedStone, outlineVariant = SoftParchment,
    error = Color(0xFFB83A3A), onError = PaperWhite,
    errorContainer = Color(0xFFF8DEDC), onErrorContainer = Color(0xFF410E0B)
)

private val Dark = darkColorScheme(
    primary = Color(0xFFE17A55), onPrimary = Color(0xFF351208),
    primaryContainer = Color(0xFF71351F), onPrimaryContainer = Color(0xFFFFDBCC),
    secondary = Color(0xFF9BB9C7), onSecondary = Color(0xFF17313E),
    secondaryContainer = Color(0xFF304B59), onSecondaryContainer = Color(0xFFD5E8F0),
    tertiary = Color(0xFFE8B65E), onTertiary = Color(0xFF352307),
    tertiaryContainer = Color(0xFF5A421D), onTertiaryContainer = Color(0xFFF8E2B8),
    background = Color(0xFF1E242B), onBackground = Color(0xFFEAE7E1),
    surface = Color(0xFF252D35), onSurface = Color(0xFFEAE7E1),
    surfaceVariant = Color(0xFF343D46), onSurfaceVariant = Color(0xFFC2C8CC),
    outline = Color(0xFF929BA1), outlineVariant = Color(0xFF48515A),
    error = Color(0xFFE58B85), onError = Color(0xFF561D1A),
    errorContainer = Color(0xFF7D2926), onErrorContainer = Color(0xFFFFDAD6)
)

// The guideline recommends an editorial display face (Fraunces/Playfair Display)
// paired with a highly legible UI sans (Plus Jakarta Sans/Inter). These Android
// system families provide a reliable fallback without adding unlicensed assets.
private val Type = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp),
    displayMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp)
)

private val BrandShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun MemoryMapTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = Type,
        shapes = BrandShapes,
        content = content
    )
}
