package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class CategoryColorPair(
    val content: Color,
    val container: Color,
)

@Immutable
data class LedgerExtendedColors(
    val mbahKasmini: CategoryColorPair,
    val rohman: CategoryColorPair,
    val dalamAtm: CategoryColorPair,
    val luarAtm: CategoryColorPair,
    val luarAtmBorder: Color,
    val income: Color,
    val expense: Color,
    val bannerBackground: Color,
    val bannerText: Color,
    val bannerDot: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroBadgeBg: Color,
    val heroBadgeText: Color,
    val cardBorder: Color,
)

private val LightExtendedColors = LedgerExtendedColors(
    mbahKasmini = CategoryColorPair(MbahKasminiFgLight, MbahKasminiBgLight),
    rohman = CategoryColorPair(RohmanFgLight, RohmanBgLight),
    dalamAtm = CategoryColorPair(DalamAtmFgLight, DalamAtmBgLight),
    luarAtm = CategoryColorPair(LuarAtmFgLight, LuarAtmBgLight),
    luarAtmBorder = LuarAtmBorderLight,
    income = IncomeLight,
    expense = ExpenseLight,
    bannerBackground = EmeraldDeep,
    bannerText = LedgerGoldBright,
    bannerDot = LedgerGold,
    heroStart = EmeraldDeep,
    heroEnd = EmeraldPrimary,
    heroBadgeBg = Color(0x33F6C65B),
    heroBadgeText = LedgerGoldBright,
    cardBorder = WarmBorderLight,
)

private val DarkExtendedColors = LedgerExtendedColors(
    mbahKasmini = CategoryColorPair(MbahKasminiFgDark, MbahKasminiBgDark),
    rohman = CategoryColorPair(RohmanFgDark, RohmanBgDark),
    dalamAtm = CategoryColorPair(DalamAtmFgDark, DalamAtmBgDark),
    luarAtm = CategoryColorPair(LuarAtmFgDark, LuarAtmBgDark),
    luarAtmBorder = LuarAtmBorderDark,
    income = IncomeDark,
    expense = ExpenseDark,
    bannerBackground = Color(0xFF073424),
    bannerText = LedgerGoldBright,
    bannerDot = LedgerGold,
    heroStart = Color(0xFF0A4730),
    heroEnd = Color(0xFF146648),
    heroBadgeBg = Color(0x33F6C65B),
    heroBadgeText = LedgerGoldBright,
    cardBorder = WarmBorderDark,
)

val LocalLedgerColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldDeep,
    secondary = LedgerGold,
    onSecondary = Color(0xFF2B1C00),
    secondaryContainer = LedgerGoldContainerLight,
    onSecondaryContainer = Color(0xFF5D3A00),
    tertiary = DalamAtmFgLight,
    onTertiary = Color.White,
    tertiaryContainer = DalamAtmBgLight,
    onTertiaryContainer = Color(0xFF07324A),
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = IvorySurface,
    onSurface = InkPrimary,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = WarmBorderLight,
    outlineVariant = Color(0xFFECE7DD),
    error = ErrorLight,
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF022618),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = Color(0xFF9DF2CA),
    secondary = LedgerGoldBright,
    onSecondary = Color(0xFF332200),
    secondaryContainer = LedgerGoldContainerDark,
    onSecondaryContainer = Color(0xFFFDE2A3),
    tertiary = DalamAtmFgDark,
    onTertiary = Color(0xFF052A3D),
    tertiaryContainer = DalamAtmBgDark,
    onTertiaryContainer = Color(0xFFC5EBFF),
    background = ForestDarkBackground,
    onBackground = DarkInkPrimary,
    surface = ForestDarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = ForestDarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = WarmBorderDark,
    outlineVariant = Color(0xFF203229),
    error = ErrorDark,
    onError = Color(0xFF690005),
)

val LedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TabunganRohmanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalLedgerColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = LedgerShapes,
            content = content,
        )
    }
}
