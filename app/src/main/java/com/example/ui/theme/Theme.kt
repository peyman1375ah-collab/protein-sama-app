package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val SamaLuxuryColorScheme = lightColorScheme(
    primary = SamaBurgundy,
    onPrimary = SamaCreamLight,
    primaryContainer = SamaRedContainer,
    onPrimaryContainer = SamaBurgundyDeep,
    secondary = SamaGoldDark,
    onSecondary = SamaCreamLight,
    secondaryContainer = SamaGoldContainer,
    onSecondaryContainer = SamaInk,
    tertiary = SamaGold,
    onTertiary = SamaBurgundyDeep,
    background = SamaBackground,
    onBackground = SamaInk,
    surface = SamaCreamLight,
    onSurface = SamaInk,
    surfaceVariant = SamaSurfaceVariant,
    onSurfaceVariant = SamaMuted,
    outline = SamaGoldBorder,
    outlineVariant = SamaOutlineSoft,
    error = SamaRedAccent,
    onError = SamaCreamLight,
    errorContainer = SamaRedContainer,
    onErrorContainer = SamaBurgundyDeep
)

private val SamaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ProteinSamaTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = SamaLuxuryColorScheme,
            typography = SamaTypography,
            shapes = SamaShapes,
            content = content
        )
    }
}
