package dev.gaurav.tasks

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

private val LocalPalette = staticCompositionLocalOf { Preferences().palette(false) }
val c: Palette
    @Composable get() = LocalPalette.current
val compact: Boolean
    @Composable
    get() =
        LocalDensity.current.fontScale > 1.22f ||
            LocalWindowInfo.current.containerSize.width <
                with(LocalDensity.current) { 360.dp.roundToPx() }

private val geist =
    FontFamily(
        Font(R.font.geist400),
        Font(R.font.geist500, FontWeight.Medium),
        Font(R.font.geist600, FontWeight.SemiBold),
        Font(R.font.geist700, FontWeight.Bold),
    )

private fun type(size: Int, weight: Int, line: Int) =
    TextStyle(
        fontFamily = geist,
        fontWeight = FontWeight(weight),
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing =
            when {
                size > 34 -> -1.5
                size > 22 -> -.7
                size > 15 -> -.3
                else -> 0.0
            }.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

private val typography =
    Typography(
        displayLarge = type(54, 700, 62),
        displayMedium = type(44, 700, 52),
        displaySmall = type(36, 700, 44),
        headlineLarge = type(32, 700, 40),
        headlineMedium = type(28, 700, 34),
        headlineSmall = type(23, 700, 30),
        titleLarge = type(21, 600, 28),
        titleMedium = type(17, 600, 23),
        titleSmall = type(15, 600, 22),
        bodyLarge = type(16, 400, 24),
        bodyMedium = type(15, 400, 22),
        bodySmall = type(13, 400, 19),
        labelLarge = type(15, 600, 21),
        labelMedium = type(13, 500, 19),
        labelSmall = type(12, 600, 16),
    )

@Composable
fun style(z: Int = 16, w: Int = 500, color: Color = c.ink, lh: Int = (z * 1.37).toInt()) =
    type(z, w, lh).copy(color = color)

internal fun Palette.scheme() =
    (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = selected,
        onPrimaryContainer = ink,
        secondary = action,
        onSecondary = onPrimary,
        secondaryContainer = soft,
        onSecondaryContainer = ink,
        tertiary = success,
        onTertiary = onPrimary,
        tertiaryContainer = lerp(panel, success, .1f),
        onTertiaryContainer = ink,
        background = base,
        onBackground = ink,
        surface = sheet,
        onSurface = ink,
        surfaceVariant = strong,
        onSurfaceVariant = muted,
        surfaceTint = primary,
        surfaceBright = if (dark) strong else panel,
        surfaceDim = if (dark) base else strong,
        surfaceContainerLowest = base,
        surfaceContainerLow = sheet,
        surfaceContainer = panel,
        surfaceContainerHigh = lerp(panel, strong, .6f),
        surfaceContainerHighest = strong,
        outline = muted,
        outlineVariant = line,
        inverseSurface = inverse,
        inverseOnSurface = base,
        inversePrimary = inverseAction,
        error = danger,
        onError = onDanger,
        errorContainer = lerp(panel, danger, .10f),
        onErrorContainer = danger,
    )

@Composable
fun TasksTheme(prefs: Preferences, day: LocalDate, content: @Composable () -> Unit) {
    val night = isSystemInDarkTheme()
    val palette =
        remember(prefs.world, prefs.theme, prefs.rotationStart, night, day) {
            prefs.palette(night, day)
        }
    val scheme = remember(palette) { palette.scheme() }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalDensity provides Density(density.density, density.fontScale * prefs.scale),
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography) {
            CompositionLocalProvider(
                LocalTextSelectionColors provides
                    TextSelectionColors(palette.action, palette.action.copy(alpha = .28f)),
                content = content,
            )
        }
    }
}
