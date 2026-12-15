package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor

private val LightColors = lightColorScheme(
    primary = PetrolTeal,
    onPrimary = Color.White,
    primaryContainer = PetrolTealContainer,
    onPrimaryContainer = OnPetrolTealContainer,
    secondary = CopperAmber,
    onSecondary = Color.White,
    secondaryContainer = CopperAmberContainer,
    onSecondaryContainer = OnCopperAmberContainer,
    tertiary = SteelInfo,
    onTertiary = Color.White,
    tertiaryContainer = SteelContainer,
    onTertiaryContainer = Color(0xFF133356),
    background = MineralCanvas,
    onBackground = SlateInk,
    surface = PureSurface,
    onSurface = SlateInk,
    surfaceVariant = SurfaceLow,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = PureSurface,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceLow,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHigh,
    outline = SlateOutline,
    outlineVariant = SlateOutlineVariant,
    error = CrimsonUrgent,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = Color(0xFF5D1313)
)

private val DarkColors = darkColorScheme(
    primary = LuminousTeal,
    onPrimary = OnLuminousTeal,
    primaryContainer = LuminousTealContainer,
    onPrimaryContainer = OnLuminousTealContainer,
    secondary = WarmAmberDark,
    onSecondary = OnWarmAmberDark,
    secondaryContainer = WarmAmberDarkContainer,
    onSecondaryContainer = OnWarmAmberDarkContainer,
    tertiary = Color(0xFF8ABAF0),
    onTertiary = Color(0xFF0A2A4D),
    tertiaryContainer = Color(0xFF173D66),
    onTertiaryContainer = Color(0xFFD6E8FC),
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceLow,
    onSurfaceVariant = DarkMuted,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceLow,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFFF8F8F),
    onError = Color(0xFF551111),
    errorContainer = Color(0xFF5E2020),
    onErrorContainer = Color(0xFFFFD6D6)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DeviceLogTheme(
    language: AppLanguage = AppLanguage.AR,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = stringsFor(language)
    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalAppLanguage provides language,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
