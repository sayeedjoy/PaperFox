@file:OptIn(
    androidx.compose.ui.text.ExperimentalTextApi::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.debugly.paperfox.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import com.debugly.paperfox.R

/** User-selectable theme mode. Persisted in DataStore by SettingsRepository. */
enum class ThemeMode { System, Light, Dark }

// Google Sans Flex (SIL OFL 1.1). One variable file, several weight instances, ROND=100 for soft
// terminals. Bangla glyphs fall back to the system Noto Sans Bengali automatically.
private fun roundedFont(weight: Int) = Font(
    resId = R.font.google_sans_flex,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.width(100f),
        FontVariation.Setting("ROND", 100f)
    )
)

val AppFontFamily = FontFamily(
    roundedFont(400),
    roundedFont(500),
    roundedFont(600),
    roundedFont(700),
)

private fun TextStyle.rounded() = copy(fontFamily = AppFontFamily)

private val AppTypography: Typography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.rounded(),
        displayMedium = base.displayMedium.rounded(),
        displaySmall = base.displaySmall.rounded(),
        headlineLarge = base.headlineLarge.rounded(),
        headlineMedium = base.headlineMedium.rounded(),
        headlineSmall = base.headlineSmall.rounded(),
        titleLarge = base.titleLarge.rounded(),
        titleMedium = base.titleMedium.rounded(),
        titleSmall = base.titleSmall.rounded(),
        bodyLarge = base.bodyLarge.rounded(),
        bodyMedium = base.bodyMedium.rounded(),
        bodySmall = base.bodySmall.rounded(),
        labelLarge = base.labelLarge.rounded(),
        labelMedium = base.labelMedium.rounded(),
        labelSmall = base.labelSmall.rounded(),
    )
}

// Fallback for Android < 12 (no dynamic color): a warm "newsprint & fox" scheme.
private val FallbackLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF8B5000),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCBE),
    onPrimaryContainer = Color(0xFF6A3B00),
    inversePrimary = Color(0xFFFFB870),
    secondary = Color(0xFF725A42),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEDCBE),
    onSecondaryContainer = Color(0xFF594330),
    tertiary = Color(0xFF58633A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCE8B4),
    onTertiaryContainer = Color(0xFF414B24),
    background = Color(0xFFFFF8F4),
    onBackground = Color(0xFF201B16),
    surface = Color(0xFFFFF8F4),
    onSurface = Color(0xFF201B16),
    surfaceVariant = Color(0xFFF3DFD1),
    onSurfaceVariant = Color(0xFF51443A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF2EB),
    surfaceContainer = Color(0xFFF6ECE5),
    surfaceContainerHigh = Color(0xFFF1E6DF),
    surfaceContainerHighest = Color(0xFFEBE0D9),
    outline = Color(0xFF837468),
    outlineVariant = Color(0xFFD5C3B5),
    inverseSurface = Color(0xFF352F2B),
    inverseOnSurface = Color(0xFFF9EFE8),
)

private val FallbackDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFFFB870),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF6A3B00),
    onPrimaryContainer = Color(0xFFFFDCBE),
    inversePrimary = Color(0xFF8B5000),
    secondary = Color(0xFFE1C1A4),
    onSecondary = Color(0xFF402C18),
    secondaryContainer = Color(0xFF594330),
    onSecondaryContainer = Color(0xFFFEDCBE),
    tertiary = Color(0xFFC0CC9A),
    onTertiary = Color(0xFF2B3410),
    tertiaryContainer = Color(0xFF414B24),
    onTertiaryContainer = Color(0xFFDCE8B4),
    background = Color(0xFF18120D),
    onBackground = Color(0xFFECE0D9),
    surface = Color(0xFF18120D),
    onSurface = Color(0xFFECE0D9),
    surfaceVariant = Color(0xFF51443A),
    onSurfaceVariant = Color(0xFFD5C3B5),
    surfaceContainerLowest = Color(0xFF120D08),
    surfaceContainerLow = Color(0xFF201B16),
    surfaceContainer = Color(0xFF251F1A),
    surfaceContainerHigh = Color(0xFF302924),
    surfaceContainerHighest = Color(0xFF3B342E),
    outline = Color(0xFF9D8E81),
    outlineVariant = Color(0xFF51443A),
    inverseSurface = Color(0xFFECE0D9),
    inverseOnSurface = Color(0xFF352F2B),
)

@Composable
fun PaperFoxTheme(
    themeMode: ThemeMode = ThemeMode.System,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val darkTheme = when (themeMode) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.System -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> FallbackDark
        else -> FallbackLight
    }

    // enableEdgeToEdge() makes the bars transparent; only flip icon contrast when the in-app
    // theme differs from the system theme.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme.animated(),
        typography = AppTypography,
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}

/**
 * Theme changes dissolve over 350ms instead of snapping. Animating the scheme (rather than
 * cross-fading the whole tree) keeps navigation and screen state intact.
 */
@Composable
private fun ColorScheme.animated(): ColorScheme {
    val spec = tween<Color>(350)
    @Composable
    fun Color.anim() = animateColorAsState(this, spec, label = "scheme").value
    return copy(
        primary = primary.anim(), onPrimary = onPrimary.anim(),
        primaryContainer = primaryContainer.anim(), onPrimaryContainer = onPrimaryContainer.anim(),
        inversePrimary = inversePrimary.anim(),
        secondary = secondary.anim(), onSecondary = onSecondary.anim(),
        secondaryContainer = secondaryContainer.anim(), onSecondaryContainer = onSecondaryContainer.anim(),
        tertiary = tertiary.anim(), onTertiary = onTertiary.anim(),
        tertiaryContainer = tertiaryContainer.anim(), onTertiaryContainer = onTertiaryContainer.anim(),
        background = background.anim(), onBackground = onBackground.anim(),
        surface = surface.anim(), onSurface = onSurface.anim(),
        surfaceVariant = surfaceVariant.anim(), onSurfaceVariant = onSurfaceVariant.anim(),
        surfaceTint = surfaceTint.anim(),
        inverseSurface = inverseSurface.anim(), inverseOnSurface = inverseOnSurface.anim(),
        error = error.anim(), onError = onError.anim(),
        errorContainer = errorContainer.anim(), onErrorContainer = onErrorContainer.anim(),
        outline = outline.anim(), outlineVariant = outlineVariant.anim(),
        surfaceContainerLowest = surfaceContainerLowest.anim(), surfaceContainerLow = surfaceContainerLow.anim(),
        surfaceContainer = surfaceContainer.anim(), surfaceContainerHigh = surfaceContainerHigh.anim(),
        surfaceContainerHighest = surfaceContainerHighest.anim(),
        surfaceBright = surfaceBright.anim(), surfaceDim = surfaceDim.anim(),
    )
}

/** Fixed pastel badge pairs (container to icon tint), same in light and dark. */
object BadgeColors {
    val Amber = Color(0xFFFCBD00) to Color(0xFF6D3A01)
    val Apricot = Color(0xFFFFB683) to Color(0xFF753403)
    val Sky = Color(0xFF40C4FF) to Color(0xFF003B5C)
    val Coral = Color(0xFFFFB4AB) to Color(0xFF690005)
    val Mint = Color(0xFF80DA88) to Color(0xFF00522C)
    val Lavender = Color(0xFFD9BAFD) to Color(0xFF5629A4)
    val Cyan = Color(0xFF67D4FF) to Color(0xFF004E5D)
    val Periwinkle = Color(0xFFA1C9FF) to Color(0xFF0641A0)
    val Rose = Color(0xFFFFB3AE) to Color(0xFF8A1A16)
    val Silver = Color(0xFFC7C7C7) to Color(0xFF2C2C2C)

    /** Pastels for user/publisher content; icon or monogram tint is black at 70%. */
    val ContentPastels = listOf(
        Color(0xFFFFB3B6), Color(0xFFFFB869), Color(0xFFE8C349), Color(0xFFA0D57B),
        Color(0xFF97CBFF), Color(0xFFB6C6ED), Color(0xFFCABEFF), Color(0xFFF7ADFD),
    )
    val ContentTint = Color.Black.copy(alpha = 0.7f)

    /** Stable pastel for a publisher id so the same source always has the same color. */
    fun forKey(key: String): Color =
        ContentPastels[(key.hashCode() and Int.MAX_VALUE) % ContentPastels.size]
}
