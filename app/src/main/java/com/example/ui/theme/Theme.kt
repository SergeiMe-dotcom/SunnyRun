package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SunnyPastoralColorScheme = lightColorScheme(
    primary = SunnyAmber,
    onPrimary = EspressoInk,
    primaryContainer = SunnyGoldLight,
    onPrimaryContainer = EspressoInk,
    secondary = MeadowGreen,
    onSecondary = Color.White,
    secondaryContainer = MeadowGreenSoft,
    onSecondaryContainer = MeadowGreen,
    tertiary = SkyCerulean,
    onTertiary = Color.White,
    tertiaryContainer = SkyTintSoft,
    onTertiaryContainer = SkyCerulean,
    error = TerracottaRed,
    onError = Color.White,
    errorContainer = TerracottaSoft,
    onErrorContainer = TerracottaRed,
    background = WarmIvory,
    onBackground = EspressoInk,
    surface = WarmIvory,
    onSurface = EspressoInk,
    surfaceVariant = SoftParchment,
    onSurfaceVariant = MutedTimber,
    outline = WarmBorder
)

@Composable
fun SunnyRunTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SunnyPastoralColorScheme,
        typography = Typography,
        content = content
    )
}
