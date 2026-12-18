package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LionoraDarkColorScheme = darkColorScheme(
    primary = RoyalGold,
    onPrimary = RoyalNavyDeep,
    primaryContainer = RoyalGoldDark,
    onPrimaryContainer = Ivory,
    secondary = RoyalBlue,
    onSecondary = Ivory,
    secondaryContainer = RoyalNavyCard,
    onSecondaryContainer = SilverBright,
    tertiary = RoyalRed,
    onTertiary = Ivory,
    tertiaryContainer = RoyalRedBright,
    onTertiaryContainer = Ivory,
    background = RoyalNavy,
    onBackground = Ivory,
    surface = RoyalNavySurface,
    onSurface = Ivory,
    surfaceVariant = RoyalNavyCard,
    onSurfaceVariant = Silver,
    outline = RoyalNavyBorder,
    outlineVariant = RoyalGoldDark,
    error = RoyalRedBright,
    onError = Ivory
)

val LionoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LionoraTheme(
    isArabic: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LionoraDarkColorScheme,
        typography = lionoraTypography(isArabic = isArabic),
        shapes = LionoraShapes,
        content = content
    )
}
