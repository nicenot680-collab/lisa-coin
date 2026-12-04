package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = CopperPrimaryDark,
    onPrimary = OnCopperDark,
    primaryContainer = CopperContainerDark,
    onPrimaryContainer = OnCopperContainerDark,
    secondary = VerdigrisSecondaryDark,
    onSecondary = OnVerdigrisDark,
    secondaryContainer = VerdigrisContainerDark,
    onSecondaryContainer = OnVerdigrisContainerDark,
    tertiary = BrassTertiaryDark,
    onTertiary = OnBrassDark,
    tertiaryContainer = BrassContainerDark,
    onTertiaryContainer = OnBrassContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = CopperPrimaryLight,
    onPrimary = OnCopperLight,
    primaryContainer = CopperContainerLight,
    onPrimaryContainer = OnCopperContainerLight,
    secondary = VerdigrisSecondaryLight,
    onSecondary = OnVerdigrisLight,
    secondaryContainer = VerdigrisContainerLight,
    onSecondaryContainer = OnVerdigrisContainerLight,
    tertiary = BrassTertiaryLight,
    onTertiary = OnBrassLight,
    tertiaryContainer = BrassContainerLight,
    onTertiaryContainer = OnBrassContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

@Composable
fun CoinScannerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
