package com.example.ui.theme

import android.app.Activity
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.local.ThemeMode

val LocalReduceMotion = compositionLocalOf { false }
val LocalBottomDockPadding = compositionLocalOf<Dp> { 0.dp }

private val FluxLightColorScheme = lightColorScheme(
    primary = FluxCrimson,
    onPrimary = Color.White,
    primaryContainer = FluxCrimsonContainer,
    onPrimaryContainer = FluxOnCrimsonContainer,
    secondary = FluxTeal,
    onSecondary = Color.White,
    secondaryContainer = FluxTealContainer,
    onSecondaryContainer = FluxOnTealContainer,
    tertiary = FluxEmerald,
    onTertiary = Color.White,
    background = FluxLightBackground,
    onBackground = FluxLightInkPrimary,
    surface = FluxLightSurface,
    onSurface = FluxLightInkPrimary,
    surfaceVariant = FluxLightSurfaceLow,
    onSurfaceVariant = FluxLightInkSecondary,
    surfaceContainerLowest = FluxLightSurface,
    surfaceContainerLow = FluxLightSurfaceLow,
    surfaceContainer = FluxLightSurfaceContainer,
    surfaceContainerHigh = FluxLightSurfaceHigh,
    outline = FluxLightOutline,
    outlineVariant = FluxLightOutline,
    error = FluxErrorLight,
    onError = Color.White
)

private val FluxDarkColorScheme = darkColorScheme(
    primary = FluxCoralRed,
    onPrimary = Color(0xFF2A0404),
    primaryContainer = FluxCoralRedContainer,
    onPrimaryContainer = FluxOnCoralRedContainer,
    secondary = FluxMintTeal,
    onSecondary = Color(0xFF042624),
    secondaryContainer = FluxMintTealContainer,
    onSecondaryContainer = FluxOnMintTealContainer,
    tertiary = FluxEmeraldDark,
    onTertiary = Color(0xFF062519),
    background = FluxDarkBackground,
    onBackground = FluxDarkInkPrimary,
    surface = FluxDarkSurface,
    onSurface = FluxDarkInkPrimary,
    surfaceVariant = FluxDarkSurfaceLow,
    onSurfaceVariant = FluxDarkInkSecondary,
    surfaceContainerLowest = FluxDarkBackground,
    surfaceContainerLow = FluxDarkSurfaceLow,
    surfaceContainer = FluxDarkSurfaceContainer,
    surfaceContainerHigh = FluxDarkSurfaceHigh,
    outline = FluxDarkOutline,
    outlineVariant = FluxDarkOutline,
    error = FluxErrorDark,
    onError = Color(0xFF2B0707)
)

private val FluxOledColorScheme = darkColorScheme(
    primary = FluxCoralRed,
    onPrimary = Color(0xFF2A0404),
    primaryContainer = FluxCoralRedContainer,
    onPrimaryContainer = FluxOnCoralRedContainer,
    secondary = FluxMintTeal,
    onSecondary = Color(0xFF042624),
    secondaryContainer = FluxMintTealContainer,
    onSecondaryContainer = FluxOnMintTealContainer,
    tertiary = FluxEmeraldDark,
    onTertiary = Color(0xFF062519),
    background = FluxOledBackground,
    onBackground = FluxDarkInkPrimary,
    surface = FluxOledSurface,
    onSurface = FluxDarkInkPrimary,
    surfaceVariant = FluxOledSurfaceLow,
    onSurfaceVariant = FluxDarkInkSecondary,
    surfaceContainerLowest = FluxOledBackground,
    surfaceContainerLow = FluxOledSurfaceLow,
    surfaceContainer = FluxOledSurfaceContainer,
    surfaceContainerHigh = FluxOledSurfaceHigh,
    outline = FluxOledOutline,
    outlineVariant = FluxOledOutline,
    error = FluxErrorDark,
    onError = Color(0xFF2B0707)
)

private val FocusDeckShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun FocusDeckTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.OLED -> true
    }
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val baseDynamic = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        if (themeMode == ThemeMode.OLED) {
            baseDynamic.copy(
                background = FluxOledBackground,
                surface = FluxOledSurface,
                surfaceContainerLowest = FluxOledBackground,
                surfaceContainerLow = FluxOledSurfaceLow,
                surfaceContainer = FluxOledSurfaceContainer,
                surfaceContainerHigh = FluxOledSurfaceHigh,
                outline = FluxOledOutline,
                outlineVariant = FluxOledOutline
            )
        } else {
            baseDynamic
        }
    } else {
        when (themeMode) {
            ThemeMode.SYSTEM -> if (systemDark) FluxDarkColorScheme else FluxLightColorScheme
            ThemeMode.LIGHT -> FluxLightColorScheme
            ThemeMode.DARK -> FluxDarkColorScheme
            ThemeMode.OLED -> FluxOledColorScheme
        }
    }

    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FocusDeckTypography,
            shapes = FocusDeckShapes,
            content = content
        )
    }
}
