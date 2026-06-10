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

import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
  darkColorScheme(
    primary = BentoPurple,
    secondary = BentoSoftLilac,
    tertiary = BentoGreenText,
    background = BentoDark,
    surface = Color(0xFF28252E),
    onPrimary = BentoDeepPurple,
    onSecondary = BentoSoftLilacDark,
    onTertiary = Color.White,
    onBackground = Color(0xFFE6E1E5),
    onSurface = Color(0xFFE6E1E5),
    primaryContainer = BentoMainPurple,
    onPrimaryContainer = BentoLightPurple,
    surfaceVariant = Color(0xFF322E3B),
    onSurfaceVariant = Color(0xFFCAC4D0),
    outline = BentoBorder
  )

private val LightColorScheme =
  lightColorScheme(
    primary = BentoMainPurple,
    secondary = BentoSoftLilac,
    tertiary = BentoGreenText,
    background = BentoBg,
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = BentoSoftLilacDark,
    onTertiary = Color.White,
    onBackground = BentoText,
    onSurface = BentoText,
    primaryContainer = BentoPurple,
    onPrimaryContainer = BentoDeepPurple,
    surfaceVariant = BentoQuietSurface,
    onSurfaceVariant = BentoSoftLilacDark,
    outline = BentoBorder
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Override dynamicColor to prioritize the custom Bento palette explicitly
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
