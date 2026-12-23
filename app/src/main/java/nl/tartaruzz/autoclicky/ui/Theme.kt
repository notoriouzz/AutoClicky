/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Cobalt = Color(0xFF3D5AFE)
val RecordRed = Color(0xFFFF5A4F)
val OnRecordRed = Color(0xFF2B0503)
val RelayAmber = Color(0xFFFFB02E)
private val Ink = Color(0xFF10131C)

/** The tertiary color is reserved for recording. */
private val Light = lightColorScheme(
    primary = Cobalt, onPrimary = Color.White,
    primaryContainer = Color(0xFFDFE4FF), onPrimaryContainer = Color(0xFF0B1C6B),
    secondary = Color(0xFF555D78), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFE4FF), onSecondaryContainer = Color(0xFF0B1C6B),
    tertiary = RecordRed, onTertiary = OnRecordRed,
    background = Color(0xFFF5F6FB), onBackground = Ink,
    surface = Color(0xFFF5F6FB), onSurface = Ink, onSurfaceVariant = Color(0xFF555D78),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFECEEF7), surfaceContainerHighest = Color(0xFFE2E5F1),
    surfaceVariant = Color(0xFFE2E5F1), outline = Color(0xFF7B839E), outlineVariant = Color(0xFFD3D7E6),
    error = Color(0xFFB3261E),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF9DAEFF), onPrimary = Color(0xFF0B1440),
    primaryContainer = Color(0xFF2B3C9E), onPrimaryContainer = Color(0xFFE0E5FF),
    secondary = Color(0xFFA3ABC2), onSecondary = Ink,
    secondaryContainer = Color(0xFF2B3C9E), onSecondaryContainer = Color(0xFFE0E5FF),
    tertiary = RecordRed, onTertiary = OnRecordRed,
    background = Ink, onBackground = Color(0xFFF2F4FA),
    surface = Ink, onSurface = Color(0xFFF2F4FA), onSurfaceVariant = Color(0xFFA3ABC2),
    surfaceContainerLowest = Color(0xFF0B0D14), surfaceContainerLow = Color(0xFF1B2030), surfaceContainer = Color(0xFF1B2030),
    surfaceContainerHigh = Color(0xFF262C3F), surfaceContainerHighest = Color(0xFF313850),
    surfaceVariant = Color(0xFF313850), outline = Color(0xFF7B839E), outlineVariant = Color(0xFF39415A),
    error = Color(0xFFFFB4AB),
)

private val Type = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    )
}

@Composable
fun AutoClickyTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = Type,
        shapes = Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp)),
        content = content,
    )
}
