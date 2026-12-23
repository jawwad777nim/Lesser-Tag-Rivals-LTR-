package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LtrDarkColorScheme = darkColorScheme(
    primary = HyperCyan,
    onPrimary = AbyssNavy,
    primaryContainer = ElectricCobalt,
    onPrimaryContainer = IceBlue,
    secondary = ShieldSky,
    onSecondary = AbyssNavy,
    secondaryContainer = ElevatedBlue,
    onSecondaryContainer = OnDarkPrimary,
    tertiary = HitEmerald,
    onTertiary = AbyssNavy,
    background = AbyssNavy,
    onBackground = OnDarkPrimary,
    surface = MidnightPanel,
    onSurface = OnDarkPrimary,
    surfaceVariant = TacticalSlate,
    onSurfaceVariant = OnDarkSecondary,
    outline = BorderCobalt,
    outlineVariant = ElevatedBlue,
    error = AlertCoral,
    onError = AbyssNavy
)

val LtrShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun LtrTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LtrDarkColorScheme,
        typography = LtrTypography,
        shapes = LtrShapes,
        content = content
    )
}
