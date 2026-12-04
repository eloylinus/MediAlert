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

private val LightColorScheme = lightColorScheme(
    primary = TealDeep,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = OnTealContainer,
    secondary = CoralAlert,
    onSecondary = Color.White,
    secondaryContainer = CoralSoft,
    onSecondaryContainer = OnCoralSoft,
    tertiary = EmeraldActive,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = OnEmeraldSoft,
    background = AlabasterCanvas,
    onBackground = InkPrimary,
    surface = PureSurface,
    onSurface = InkPrimary,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = OutlineSubtle,
    outlineVariant = Color(0xFFDCE7EA),
    error = Color(0xFFC62828),
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkTealPrimary,
    onPrimary = DarkOnTealPrimary,
    primaryContainer = DarkTealContainer,
    onPrimaryContainer = Color(0xFFCFF5FB),
    secondary = DarkCoral,
    onSecondary = Color(0xFF4F1105),
    secondaryContainer = Color(0xFF5D2113),
    onSecondaryContainer = Color(0xFFFFDAD2),
    tertiary = Color(0xFF5CE0B1),
    onTertiary = Color(0xFF003826),
    tertiaryContainer = Color(0xFF0B513A),
    onTertiaryContainer = Color(0xFFC8FBE7),
    background = DarkCanvas,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = Color(0xFF345058),
    outlineVariant = Color(0xFF21373E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val MediAlertShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MediAlertTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MediAlertTypography,
        shapes = MediAlertShapes,
        content = content
    )
}
