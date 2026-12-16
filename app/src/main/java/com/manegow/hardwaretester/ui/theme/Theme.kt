package com.manegow.hardwaretester.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val OrcBlue40 = Color(0xFF155DFC)
private val OrcBlue80 = Color(0xFF8AB4FF)
private val OrcOrange40 = Color(0xFFD95D00)
private val OrcOrange80 = Color(0xFFFF9E44)
private val SlateTint40 = Color(0xFF3E4C63)
private val SlateTint80 = Color(0xFFB4C3DC)

private val LightColorScheme = lightColorScheme(
    primary = OrcBlue40,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7FF),
    onPrimaryContainer = Color(0xFF061E52),
    secondary = OrcOrange40,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE3CE),
    onSecondaryContainer = Color(0xFF3B1500),
    tertiary = SlateTint40,
    onTertiary = Color.White,
    background = Color(0xFFF6F8FC),
    onBackground = Color(0xFF121822),
    surface = Color(0xFFF6F8FC),
    onSurface = Color(0xFF121822),
    surfaceVariant = Color(0xFFE3E8F2),
    onSurfaceVariant = Color(0xFF424C5E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F3F9),
    surfaceContainer = Color(0xFFE9EEF6),
    surfaceContainerHigh = Color(0xFFE2E8F2),
    surfaceContainerHighest = Color(0xFFDCE2EC),
    outline = Color(0xFF727C90),
    outlineVariant = Color(0xFFC2C9D6)
)

private val DarkColorScheme = darkColorScheme(
    primary = OrcBlue80,
    onPrimary = Color(0xFF062056),
    primaryContainer = Color(0xFF123B8C),
    onPrimaryContainer = Color(0xFFDCE7FF),
    secondary = OrcOrange80,
    onSecondary = Color(0xFF3A1600),
    secondaryContainer = Color(0xFF7A3200),
    onSecondaryContainer = Color(0xFFFFE3CE),
    tertiary = SlateTint80,
    onTertiary = Color(0xFF1C293D),
    background = Color(0xFF0B0F17),
    onBackground = Color(0xFFE6ECF5),
    surface = Color(0xFF0B0F17),
    onSurface = Color(0xFFE6ECF5),
    surfaceVariant = Color(0xFF1B2332),
    onSurfaceVariant = Color(0xFFA9B5C8),
    surfaceContainerLowest = Color(0xFF070A10),
    surfaceContainerLow = Color(0xFF111722),
    surfaceContainer = Color(0xFF161E2C),
    surfaceContainerHigh = Color(0xFF1E283A),
    surfaceContainerHighest = Color(0xFF273349),
    outline = Color(0xFF7C889E),
    outlineVariant = Color(0xFF323E52)
)

@Composable
fun HardwareTesterTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    },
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
        content = content
    )
}
