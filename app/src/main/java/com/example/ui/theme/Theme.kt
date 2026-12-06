package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GharHisobLightScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = Color.White,
    primaryContainer = RoyalBlueContainer,
    onPrimaryContainer = OnRoyalBlueContainer,
    secondary = EmeraldGreen,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = OnEmeraldContainer,
    tertiary = AmberElectric,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    error = PendingRed,
    onError = Color.White,
    errorContainer = PendingRedContainer,
    onErrorContainer = OnPendingRedContainer,
    background = SlateCanvas,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = InkSecondary,
    outline = OutlineSoft,
    outlineVariant = OutlineLight,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SlateCanvas,
    surfaceContainer = SurfaceSubtle,
    surfaceContainerHigh = SurfaceContainerHigh
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GharHisobTheme(
    content: @Composable () -> Unit
) {
    // User explicitly requested a clean, modern Light Theme (#F8FAFC background, white cards, blue/emerald accents)
    MaterialTheme(
        colorScheme = GharHisobLightScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
