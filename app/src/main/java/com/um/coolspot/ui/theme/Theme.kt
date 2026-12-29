package com.um.coolspot.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.um.coolspot.data.HeatLevel

private fun lightScheme(
    primary: Color, primaryContainer: Color,
    secondary: Color, secondaryContainer: Color,
    tertiary: Color, tertiaryContainer: Color,
    background: Color, ink: Color, mutedInk: Color, outline: Color
): ColorScheme = lightColorScheme(
    primary = primary, onPrimary = Color.White,
    primaryContainer = primaryContainer, onPrimaryContainer = ink,
    secondary = secondary, onSecondary = Color.White,
    secondaryContainer = secondaryContainer, onSecondaryContainer = ink,
    tertiary = tertiary, onTertiary = Color.White,
    tertiaryContainer = tertiaryContainer, onTertiaryContainer = ink,
    background = background, onBackground = ink,
    surface = Color.White, onSurface = ink,
    surfaceVariant = primaryContainer, onSurfaceVariant = mutedInk,
    surfaceContainer = Color.White, outlineVariant = outline
)

private fun darkScheme(
    primary: Color, primaryContainer: Color,
    secondary: Color, secondaryContainer: Color,
    tertiary: Color, tertiaryContainer: Color,
    background: Color, surface: Color, ink: Color, mutedInk: Color, outline: Color
): ColorScheme = darkColorScheme(
    primary = primary, onPrimary = background,
    primaryContainer = primaryContainer, onPrimaryContainer = ink,
    secondary = secondary, onSecondary = background,
    secondaryContainer = secondaryContainer, onSecondaryContainer = ink,
    tertiary = tertiary, onTertiary = background,
    tertiaryContainer = tertiaryContainer, onTertiaryContainer = ink,
    background = background, onBackground = ink,
    surface = surface, onSurface = ink,
    surfaceVariant = primaryContainer, onSurfaceVariant = mutedInk,
    surfaceContainer = surface, outlineVariant = outline,
    errorContainer = Color(0xFF512222), onErrorContainer = Color(0xFFFFDAD6)
)

/** Selectable looks. The heat banner keeps its own colours so warnings always read the same. */
enum class AppPalette(val label: String, val light: ColorScheme, val dark: ColorScheme) {
    TROPIKA(
        "Tropical",
        lightScheme(
            Color(0xFF0B6470), Color(0xFFCFECEA), Color(0xFF16877C), Color(0xFFD3F0E7),
            Color(0xFFB0620C), Color(0xFFFCE6C8), Color(0xFFF0F6F5), Color(0xFF0C2A2E),
            Color(0xFF466468), Color(0xFFC6DAD8)
        ),
        darkScheme(
            Color(0xFF74D3D0), Color(0xFF163F45), Color(0xFF7CDBC4), Color(0xFF153F3A),
            Color(0xFFF3BE78), Color(0xFF4A3213), Color(0xFF091A1D), Color(0xFF102529),
            Color(0xFFDFF3F1), Color(0xFFA2BDBF), Color(0xFF284649)
        )
    ),
    LAUT(
        "Ocean",
        lightScheme(
            Color(0xFF1A4F9C), Color(0xFFD9E5F8), Color(0xFF2F7FC1), Color(0xFFD5E9F7),
            Color(0xFF8A5A00), Color(0xFFF8E7C2), Color(0xFFEFF3FA), Color(0xFF0F1F38),
            Color(0xFF4A5C78), Color(0xFFC8D4E6)
        ),
        darkScheme(
            Color(0xFF9CC2F5), Color(0xFF1B3560), Color(0xFF86C5EE), Color(0xFF173B55),
            Color(0xFFEFC471), Color(0xFF45340F), Color(0xFF0A1322), Color(0xFF121E33),
            Color(0xFFE2EAF6), Color(0xFFA5B5CC), Color(0xFF2A3A55)
        )
    ),
    HUTAN(
        "Forest",
        lightScheme(
            Color(0xFF22694A), Color(0xFFD5EBDD), Color(0xFF5B8A2B), Color(0xFFE3EFC9),
            Color(0xFF9A5B1E), Color(0xFFF5E2CB), Color(0xFFF0F5EF), Color(0xFF13261C),
            Color(0xFF4E6357), Color(0xFFC9D8CD)
        ),
        darkScheme(
            Color(0xFF7FD3A5), Color(0xFF173D2B), Color(0xFFB2D77D), Color(0xFF2E3F15),
            Color(0xFFE8B684), Color(0xFF44301A), Color(0xFF0C1711), Color(0xFF13231A),
            Color(0xFFE3F0E7), Color(0xFFA5B9AC), Color(0xFF2B4336)
        )
    ),
    SENJA(
        "Sunset",
        lightScheme(
            Color(0xFF8A2F5B), Color(0xFFF6DBE6), Color(0xFFC4501F), Color(0xFFFBE0D2),
            Color(0xFF5F4B9E), Color(0xFFE5DFF6), Color(0xFFFAF2EF), Color(0xFF2B151F),
            Color(0xFF6E5560), Color(0xFFE5D2D6)
        ),
        darkScheme(
            Color(0xFFF199BE), Color(0xFF4A1E33), Color(0xFFF7A77E), Color(0xFF4F2613),
            Color(0xFFBDB0EE), Color(0xFF322A52), Color(0xFF190E13), Color(0xFF26161D),
            Color(0xFFF6E7EC), Color(0xFFC6AEB7), Color(0xFF4A3039)
        )
    ),
    KOPI(
        "Coffee",
        lightScheme(
            Color(0xFF6B4226), Color(0xFFF0E0D0), Color(0xFFA0692E), Color(0xFFF5E5C8),
            Color(0xFF2F6B5E), Color(0xFFD6EBE4), Color(0xFFF7F2EC), Color(0xFF2A1C12),
            Color(0xFF6B5A4C), Color(0xFFE2D6C8)
        ),
        darkScheme(
            Color(0xFFE3BC94), Color(0xFF45301F), Color(0xFFE4BE7E), Color(0xFF473417),
            Color(0xFF8FD3BF), Color(0xFF1C3F36), Color(0xFF17110C), Color(0xFF241B14),
            Color(0xFFF3E9DF), Color(0xFFC0AF9F), Color(0xFF45372B)
        )
    )
}

/** Banner gradient for each heat level, from cool teal to deep red. White text stays readable on all of them. */
fun heatColors(level: HeatLevel?): List<Color> = when (level) {
    null, HeatLevel.NORMAL -> listOf(Color(0xFF0B5563), Color(0xFF16877C))
    HeatLevel.CAUTION -> listOf(Color(0xFF0B6470), Color(0xFFA9690B))
    HeatLevel.EXTREME_CAUTION -> listOf(Color(0xFFA9560B), Color(0xFFC2410C))
    HeatLevel.DANGER -> listOf(Color(0xFFC2410C), Color(0xFFB01C1C))
    HeatLevel.EXTREME_DANGER -> listOf(Color(0xFFA11616), Color(0xFF631010))
}

enum class ThemeMode(val label: String) { SYSTEM("Auto"), LIGHT("Light"), DARK("Dark") }

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(30.dp)
)

private val AppTypography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
    )
}

@Composable
fun CoolSpotTheme(palette: AppPalette, mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val controller = WindowCompat.getInsetsController((view.context as Activity).window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(
        colorScheme = if (dark) palette.dark else palette.light,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
