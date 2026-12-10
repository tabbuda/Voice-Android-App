package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FlutterDarkColorScheme = darkColorScheme(
  primary = FlutterBlueDark,
  onPrimary = Color.White,
  primaryContainer = FlutterBlueContainerDark,
  onPrimaryContainer = Color(0xFFDBEAFE),
  secondary = FlutterGreenDark,
  onSecondary = Color.White,
  secondaryContainer = FlutterGreenContainerDark,
  onSecondaryContainer = Color(0xFFA7F3D0),
  tertiary = FlutterRedDark,
  onTertiary = Color.White,
  tertiaryContainer = FlutterRedContainerDark,
  onTertiaryContainer = Color(0xFFFECACA),
  background = FlutterDarkBg,
  onBackground = FlutterDarkInk,
  surface = FlutterDarkSurface,
  onSurface = FlutterDarkInk,
  surfaceVariant = FlutterDarkSurfaceAlt,
  onSurfaceVariant = FlutterDarkMutedInk,
  surfaceContainerLowest = FlutterDarkBg,
  surfaceContainerLow = FlutterDarkSurface,
  surfaceContainer = FlutterDarkSurface,
  surfaceContainerHigh = FlutterDarkSurfaceAlt,
  surfaceContainerHighest = FlutterDarkOutline,
  outline = FlutterDarkOutline,
  outlineVariant = FlutterDarkOutline,
  error = FlutterRedDark,
  onError = Color.White,
  errorContainer = FlutterRedContainerDark,
  onErrorContainer = Color(0xFFFECACA),
)

private val FlutterLightColorScheme = lightColorScheme(
  primary = FlutterBlue,
  onPrimary = Color.White,
  primaryContainer = FlutterBlueContainer,
  onPrimaryContainer = FlutterBlueDarkText,
  secondary = FlutterGreen,
  onSecondary = Color.White,
  secondaryContainer = FlutterGreenContainer,
  onSecondaryContainer = FlutterGreenDarkText,
  tertiary = FlutterRed,
  onTertiary = Color.White,
  tertiaryContainer = FlutterRedContainer,
  onTertiaryContainer = FlutterRedDarkText,
  background = FlutterLightBg,
  onBackground = FlutterInk,
  surface = FlutterLightSurface,
  onSurface = FlutterInk,
  surfaceVariant = FlutterLightSurfaceAlt,
  onSurfaceVariant = FlutterMutedInk,
  surfaceContainerLowest = FlutterLightSurface,
  surfaceContainerLow = FlutterLightSurface,
  surfaceContainer = FlutterLightSurface,
  surfaceContainerHigh = FlutterLightSurfaceAlt,
  surfaceContainerHighest = FlutterLightOutline,
  outline = FlutterLightOutline,
  outlineVariant = FlutterLightOutline,
  error = FlutterRed,
  onError = Color.White,
  errorContainer = FlutterRedContainer,
  onErrorContainer = FlutterRedDarkText,
)

private val FlutterShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun BolScriptTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) FlutterDarkColorScheme else FlutterLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    shapes = FlutterShapes,
    content = content,
  )
}
