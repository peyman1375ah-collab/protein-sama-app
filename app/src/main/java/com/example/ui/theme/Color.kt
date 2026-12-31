package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =========================================================================
// Luxury Brand Identity: پخش پروتئین سما (Protein Sama)
// Deep Crimson Burgundy + Metallic Gold + Warm Cream (Reference Invoice)
// =========================================================================

// Primary Crimson Burgundy family
val SamaBurgundy = Color(0xFF830B14)
val SamaBurgundyDeep = Color(0xFF52040A)
val SamaBurgundyBright = Color(0xFFA91922)
val SamaRed = Color(0xFF8A0E17)
val SamaRedAccent = Color(0xFFC42029)
val SamaRedDark = Color(0xFF52040A)
val SamaRedLight = Color(0xFFB8323A)
val SamaRedContainer = Color(0xFFF6E2DC)
val SamaOnRedContainer = Color(0xFF52040A)

// Metallic Gold family
val SamaGold = Color(0xFFC5932E)
val SamaGoldLight = Color(0xFFF0D27A)
val SamaGoldBright = Color(0xFFFBE293)
val SamaGoldDark = Color(0xFF8B6214)
val SamaGoldBorder = Color(0xFFCFA243)
val SamaGoldContainer = Color(0xFFF7EBD0)

// Warm Cream paper & ivory surfaces (matches reference invoice)
val SamaCream = Color(0xFFFDF8EB)
val SamaCreamLight = Color(0xFFFFFCF3)
val SamaCreamAlt = Color(0xFFF6EBD2)
val SamaCreamDeep = Color(0xFFEEDEB8)
val SamaWhite = Color(0xFFFFFCF5)
val SamaBackground = Color(0xFFFBF4E4)
val SamaSurfaceVariant = Color(0xFFF4E7CA)
val SamaOutline = Color(0xFFCFA243)
val SamaOutlineSoft = Color(0xFFE3CCA0)

// Royal secondary / status colors (harmonized with gold & burgundy)
val SamaSuccessGreen = Color(0xFF1F6A3A)
val SamaSuccessContainer = Color(0xFFE8F2E4)

// Backward-compatible semantic aliases tuned to the luxury identity
val SamaLime = Color(0xFFD1A23D)        // Metallic gold accent
val SamaLimeBright = Color(0xFFFBE293)  // Luminous gold text on burgundy
val SamaLimeForest = Color(0xFF285F36)  // Refined deep emerald for settled/positive
val SamaLimeContainer = Color(0xFFECEFE1)
val SamaLimeSurface = Color(0xFFF8F0DD)
val SamaOnLimeContainer = Color(0xFF1D4527)

// Warm espresso inks & accents
val SamaInk = Color(0xFF2C1611)
val SamaMuted = Color(0xFF6E5348)
val SamaAmber = Color(0xFFB5690A)
val SamaAmberSoft = Color(0xFFFDF0CE)
val SamaStampBlue = Color(0xFF1727A8)

// Controlled Luxury Gradients
val SamaBurgundyGradient = Brush.linearGradient(
    colors = listOf(SamaBurgundyBright, SamaBurgundy, SamaBurgundyDeep)
)

val SamaGoldGradient = Brush.horizontalGradient(
    colors = listOf(SamaGoldDark, SamaGoldLight, SamaGoldBright, SamaGold, SamaGoldDark)
)

val SamaGoldRibbonGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFB48120), Color(0xFFF9E08B), Color(0xFFD4A43C), Color(0xFFF2D27A), Color(0xFFA8761A))
)
