package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class SemanticStockColors(
    val stockIn: Color,
    val stockInContainer: Color,
    val onStockInContainer: Color,
    val stockOut: Color,
    val stockOutContainer: Color,
    val onStockOutContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

val LocalStockColors = staticCompositionLocalOf {
    SemanticStockColors(
        stockIn = StockInGreen,
        stockInContainer = StockInContainerLight,
        onStockInContainer = OnStockInContainerLight,
        stockOut = StockOutRed,
        stockOutContainer = StockOutContainerLight,
        onStockOutContainer = OnStockOutContainerLight,
        warning = WarningAmber,
        warningContainer = WarningContainerLight,
        onWarningContainer = OnWarningContainerLight,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = Color(0xFF0A1D4D),
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = OnCobaltContainerDark,
    secondary = TealSecondaryDark,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = OnTealContainerDark,
    tertiary = SkyTertiaryDark,
    onTertiary = Color(0xFF082F49),
    tertiaryContainer = SkyContainerDark,
    onTertiaryContainer = OnSkyContainerDark,
    background = SlateBackgroundDark,
    onBackground = SlateInkDark,
    surface = SlateSurfaceDark,
    onSurface = SlateInkDark,
    surfaceVariant = SlateSurfaceVariantDark,
    onSurfaceVariant = SlateMutedDark,
    surfaceContainerLowest = Color(0xFF090E1A),
    surfaceContainerLow = SlateSurfaceLowDark,
    surfaceContainer = SlateSurfaceDark,
    surfaceContainerHigh = SlateSurfaceVariantDark,
    surfaceContainerHighest = Color(0xFF283548),
    outline = SlateOutlineDark,
    outlineVariant = SlateOutlineVariantDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = StockOutContainerDark,
    onErrorContainer = OnStockOutContainerDark,
)

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltContainerLight,
    onPrimaryContainer = OnCobaltContainerLight,
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = TealContainerLight,
    onSecondaryContainer = OnTealContainerLight,
    tertiary = SkyTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SkyContainerLight,
    onTertiaryContainer = OnSkyContainerLight,
    background = SlateBackgroundLight,
    onBackground = SlateInkLight,
    surface = SlateSurfaceLight,
    onSurface = SlateInkLight,
    surfaceVariant = SlateSurfaceVariantLight,
    onSurfaceVariant = SlateMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = SlateSurfaceLowLight,
    surfaceContainer = SlateSurfaceLight,
    surfaceContainerHigh = Color(0xFFEEF2F6),
    surfaceContainerHighest = SlateSurfaceVariantLight,
    outline = SlateOutlineLight,
    outlineVariant = SlateOutlineVariantLight,
    error = StockOutRed,
    onError = Color.White,
    errorContainer = StockOutContainerLight,
    onErrorContainer = OnStockOutContainerLight,
)

val InventoryShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun InventoryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val stockColors = if (darkTheme) {
        SemanticStockColors(
            stockIn = Color(0xFF22C55E),
            stockInContainer = StockInContainerDark,
            onStockInContainer = OnStockInContainerDark,
            stockOut = Color(0xFFEF4444),
            stockOutContainer = StockOutContainerDark,
            onStockOutContainer = OnStockOutContainerDark,
            warning = Color(0xFFF59E0B),
            warningContainer = WarningContainerDark,
            onWarningContainer = OnWarningContainerDark,
        )
    } else {
        SemanticStockColors(
            stockIn = StockInGreen,
            stockInContainer = StockInContainerLight,
            onStockInContainer = OnStockInContainerLight,
            stockOut = StockOutRed,
            stockOutContainer = StockOutContainerLight,
            onStockOutContainer = OnStockOutContainerLight,
            warning = WarningAmber,
            warningContainer = WarningContainerLight,
            onWarningContainer = OnWarningContainerLight,
        )
    }

    CompositionLocalProvider(LocalStockColors provides stockColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = InventoryTypography,
            shapes = InventoryShapes,
            content = content,
        )
    }
}
