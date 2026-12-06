package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val UnlimitDarkColorScheme = darkColorScheme(
    primary = ElectricCrimson,
    onPrimary = WarmWhite,
    primaryContainer = UserCrimsonBubble,
    onPrimaryContainer = WarmWhite,
    secondary = EmberCoral,
    onSecondary = ObsidianBackground,
    secondaryContainer = CrimsonSurfaceVariant,
    onSecondaryContainer = WarmWhite,
    tertiary = DeepRuby,
    onTertiary = WarmWhite,
    background = ObsidianBackground,
    onBackground = WarmWhite,
    surface = SmokyGlassSurface,
    onSurface = WarmWhite,
    surfaceVariant = CrimsonSurfaceVariant,
    onSurfaceVariant = MutedSilver,
    outline = CrimsonBorder,
    error = ErrorAmberRed,
    onError = ObsidianBackground
)

private val UnlimitShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun UnlimitAITheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = UnlimitDarkColorScheme,
        typography = UnlimitTypography,
        shapes = UnlimitShapes,
        content = content
    )
}
