package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val VitalGuardDarkColorScheme = darkColorScheme(
  primary = Color(0xFF7CC0F8),
  onPrimary = Color(0xFF002D50),
  primaryContainer = Color(0xFF0F4C81),
  onPrimaryContainer = Color(0xFFD6E8F8),
  secondary = Color(0xFF5EEAD4),
  onSecondary = Color(0xFF003731),
  secondaryContainer = Color(0xFF0D5C54),
  onSecondaryContainer = Color(0xFFCCFBF1),
  tertiary = Color(0xFF94A3B8),
  background = DarkBackground,
  onBackground = Color(0xFFE2E8F0),
  surface = DarkSurface,
  onSurface = Color(0xFFF1F5F9),
  surfaceVariant = DarkSurfaceVariant,
  onSurfaceVariant = Color(0xFFCBD5E1),
  outline = DarkOutline,
  error = RiskHighFgDark,
  errorContainer = RiskHighBgDark
)

private val VitalGuardLightColorScheme = lightColorScheme(
  primary = ClinicalNavy,
  onPrimary = Color.White,
  primaryContainer = ClinicalNavyContainer,
  onPrimaryContainer = Color(0xFF082D4E),
  secondary = ClinicalTeal,
  onSecondary = Color.White,
  secondaryContainer = ClinicalTealContainer,
  onSecondaryContainer = Color(0xFF064E3B),
  tertiary = ClinicalSlate,
  background = LightBackground,
  onBackground = Color(0xFF0F172A),
  surface = LightSurface,
  onSurface = Color(0xFF0F172A),
  surfaceVariant = LightSurfaceVariant,
  onSurfaceVariant = Color(0xFF334155),
  outline = LightOutline,
  error = RiskHighFg,
  errorContainer = RiskHighBg
)

@Composable
fun VitalGuardTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit
) {
  val colorScheme = if (darkTheme) VitalGuardDarkColorScheme else VitalGuardLightColorScheme
  CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = VitalGuardTypography,
      content = content
    )
  }
}
