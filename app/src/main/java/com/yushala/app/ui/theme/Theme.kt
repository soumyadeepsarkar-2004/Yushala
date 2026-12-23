package com.yushala.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Authentic iShala-inspired deep maroon / mahogany + warm burnt-amber + saffron gold palette
val StudioBg = Color(0xFF3A0605)          // Deep maroon main canvas
val StudioSurface = Color(0xFF4A0B0A)     // Header / rail / sub-header mahogany
val StudioCard = Color(0xFF56120F)        // Instrument control cards
val GlobalWarmBg = Color(0xFF6B2B08)      // Warm burnt-amber tint for Global/Session screen
val StudioBorder = Color(0xFFB57B1C)      // Thin warm gold section outlines
val SaffronGold = Color(0xFFF2A007)       // Active tabs, sliders, highlights, MANUAL button
val WarmAmber = Color(0xFFFFC145)         // Selected text, headings
val DeepTerracotta = Color(0xFFD92B2B)    // REC pill & Stop highlight
val EmeraldOk = Color(0xFF2ED573)         // Live mic / pitch signal green bar
val SoftCream = Color(0xFFF9F1E7)         // Crisp primary text
val MutedSand = Color(0xFFD6B99B)         // Secondary labels

private val YushalaColors = darkColorScheme(
    primary = SaffronGold,
    onPrimary = Color(0xFF240905),
    secondary = WarmAmber,
    onSecondary = Color(0xFF240905),
    tertiary = DeepTerracotta,
    background = StudioBg,
    onBackground = SoftCream,
    surface = StudioSurface,
    onSurface = SoftCream,
    surfaceVariant = StudioCard,
    onSurfaceVariant = MutedSand,
    outline = StudioBorder
)

@Composable
fun YushalaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = YushalaColors,
        content = content
    )
}
