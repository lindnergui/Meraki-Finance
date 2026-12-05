package com.meraki.financas.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MerakiColorScheme = darkColorScheme(
    primary = MerakiAcidLime,
    onPrimary = MerakiOnAcidLime,
    primaryContainer = MerakiOliveDark,
    onPrimaryContainer = MerakiTextPrimary,
    secondary = MerakiOliveGreen,
    onSecondary = MerakiOnAcidLime,
    secondaryContainer = MerakiSurfaceElevated,
    onSecondaryContainer = MerakiTextPrimary,
    background = MerakiBackground,
    onBackground = MerakiTextPrimary,
    surface = MerakiSurface,
    onSurface = MerakiTextPrimary,
    surfaceVariant = MerakiSurfaceElevated,
    onSurfaceVariant = MerakiTextSecondary,
    outline = MerakiBorder,
    outlineVariant = MerakiBorder,
    error = MerakiAlertCritical,
    onError = MerakiBackground
)

private val MerakiShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MerakiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MerakiColorScheme,
        typography = MerakiTypography,
        shapes = MerakiShapes,
        content = content
    )
}
