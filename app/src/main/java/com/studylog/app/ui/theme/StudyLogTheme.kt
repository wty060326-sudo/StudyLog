package com.studylog.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.studylog.app.R

val FangSongFontFamily: FontFamily = FontFamily(
    Font(R.font.zhuque_fangsong, FontWeight.Normal)
)

data class StudyThemeExtras(
    val cardCornerRadius: Dp = 24.dp,
    val timerVisualStyle: TimerVisualStyle = TimerVisualStyle.RING,
    val isDark: Boolean = false,
    val wallpaperType: WallpaperType = WallpaperType.LAVENDER_DREAM,
    val customWallpaperPath: String = "",
    val wallpaperDimAlpha: Float = 0.22f,
    val wallpaperBlurDp: Float = 0f,
    val cardAlpha: Float = 0.82f,
    val heatmapLevels: List<Color> = listOf(
        Color(0xFFEAE6F5),
        Color(0xFFD4C5FF),
        Color(0xFFB397FF),
        Color(0xFF8F6BFF),
        Color(0xFF6B3DF5)
    )
) {
    val hasActiveWallpaper: Boolean
        get() = wallpaperType != WallpaperType.NONE
}

val LocalStudyThemeExtras = staticCompositionLocalOf { StudyThemeExtras() }

// 0. Lavender Star (Signature soft violet + rose starlight + warm gold)
private val LavenderLightScheme = lightColorScheme(
    primary = Color(0xFF6D4AFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFECE5FF),
    onPrimaryContainer = Color(0xFF28127A),
    secondary = Color(0xFFE05297),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE3F1),
    onSecondaryContainer = Color(0xFF63113A),
    tertiary = Color(0xFFE69B2E),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF9F6FF),
    onBackground = Color(0xFF1B152B),
    surface = Color(0xFFF9F6FF),
    onSurface = Color(0xFF1B152B),
    surfaceVariant = Color(0xFFECE5F8),
    onSurfaceVariant = Color(0xFF5D5373),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F0FD),
    surfaceContainer = Color(0xFFEEE8FA),
    surfaceContainerHigh = Color(0xFFE6DDF6),
    outlineVariant = Color(0xFFDDD2F0)
)

private val LavenderDarkScheme = darkColorScheme(
    primary = Color(0xFFC3B1FF),
    onPrimary = Color(0xFF271170),
    primaryContainer = Color(0xFF42289E),
    onPrimaryContainer = Color(0xFFECE5FF),
    secondary = Color(0xFFFFA3CE),
    onSecondary = Color(0xFF591034),
    secondaryContainer = Color(0xFF7D2450),
    onSecondaryContainer = Color(0xFFFFE3F1),
    tertiary = Color(0xFFFFCE7A),
    onTertiary = Color(0xFF432B00),
    background = Color(0xFF110D1D),
    onBackground = Color(0xFFF1EBFF),
    surface = Color(0xFF110D1D),
    onSurface = Color(0xFFF1EBFF),
    surfaceVariant = Color(0xFF261F3B),
    onSurfaceVariant = Color(0xFFBDB3D6),
    surfaceContainerLowest = Color(0xFF0C0915),
    surfaceContainerLow = Color(0xFF19142A),
    surfaceContainer = Color(0xFF201A36),
    surfaceContainerHigh = Color(0xFF2B2346),
    outlineVariant = Color(0xFF3A3059)
)

// 1. Material You Fallback (Royal Indigo & Emerald)
private val IndigoLightScheme = lightColorScheme(
    primary = Color(0xFF3B5BDB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE4FF),
    onPrimaryContainer = Color(0xFF0E216B),
    secondary = Color(0xFF0CA678),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFF5E7),
    onSecondaryContainer = Color(0xFF053D2C),
    tertiary = Color(0xFFF59F00),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF141824),
    surface = Color(0xFFF7F8FC),
    onSurface = Color(0xFF141824),
    surfaceVariant = Color(0xFFE6EAF5),
    onSurfaceVariant = Color(0xFF4A5368),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F4FA),
    surfaceContainer = Color(0xFFEBEEF7),
    surfaceContainerHigh = Color(0xFFE3E7F2),
    outlineVariant = Color(0xFFD4DAE8)
)

private val IndigoDarkScheme = darkColorScheme(
    primary = Color(0xFF93AEFF),
    onPrimary = Color(0xFF0E2061),
    primaryContainer = Color(0xFF233C9B),
    onPrimaryContainer = Color(0xFFDDE4FF),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF04382F),
    secondaryContainer = Color(0xFF0F574A),
    onSecondaryContainer = Color(0xFFCFF5E7),
    tertiary = Color(0xFFFFCA58),
    onTertiary = Color(0xFF3E2900),
    background = Color(0xFF0D111A),
    onBackground = Color(0xFFE7ECF6),
    surface = Color(0xFF0D111A),
    onSurface = Color(0xFFE7ECF6),
    surfaceVariant = Color(0xFF1D2436),
    onSurfaceVariant = Color(0xFFAAB4CA),
    surfaceContainerLowest = Color(0xFF090C12),
    surfaceContainerLow = Color(0xFF131926),
    surfaceContainer = Color(0xFF182030),
    surfaceContainerHigh = Color(0xFF212B40),
    outlineVariant = Color(0xFF2C364D)
)

// 2. Deep Focus (Obsidian Slate & Luminous Mint)
private val DeepFocusDarkScheme = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF422006),
    background = Color(0xFF080D1A),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF080D1A),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF060A13),
    surfaceContainerLow = Color(0xFF10192E),
    surfaceContainer = Color(0xFF16223A),
    surfaceContainerHigh = Color(0xFF1E2D4A),
    outlineVariant = Color(0xFF293954)
)

private val DeepFocusLightScheme = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF0284C7),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF082F49),
    background = Color(0xFFF1F5F9),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFF1F5F9),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFE9EFF6),
    surfaceContainerHigh = Color(0xFFDFE7F0),
    outlineVariant = Color(0xFFCBD5E1)
)

// 3. Warm Paper Journal (Cream Ivory & Terracotta)
private val WarmPaperLightScheme = lightColorScheme(
    primary = Color(0xFFC2593E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDFD6),
    onPrimaryContainer = Color(0xFF541C0E),
    secondary = Color(0xFF5E8063),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDBEBD9),
    onSecondaryContainer = Color(0xFF1A361F),
    tertiary = Color(0xFFC58B2A),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFAF5EE),
    onBackground = Color(0xFF2A211B),
    surface = Color(0xFFFAF5EE),
    onSurface = Color(0xFF2A211B),
    surfaceVariant = Color(0xFFEEE5D9),
    onSurfaceVariant = Color(0xFF6B5C50),
    surfaceContainerLowest = Color(0xFFFFFDF9),
    surfaceContainerLow = Color(0xFFF5EFE6),
    surfaceContainer = Color(0xFFEFE7DB),
    surfaceContainerHigh = Color(0xFFE7DDD0),
    outlineVariant = Color(0xFFDDD0C0)
)

private val WarmPaperDarkScheme = darkColorScheme(
    primary = Color(0xFFF0967D),
    onPrimary = Color(0xFF4A180B),
    primaryContainer = Color(0xFF772D1A),
    onPrimaryContainer = Color(0xFFFFDFD6),
    secondary = Color(0xFF9AC2A0),
    onSecondary = Color(0xFF16321B),
    secondaryContainer = Color(0xFF2C4D32),
    onSecondaryContainer = Color(0xFFDBEBD9),
    tertiary = Color(0xFFEBC071),
    onTertiary = Color(0xFF3E2A04),
    background = Color(0xFF191411),
    onBackground = Color(0xFFF0E6DC),
    surface = Color(0xFF191411),
    onSurface = Color(0xFFF0E6DC),
    surfaceVariant = Color(0xFF2D241E),
    onSurfaceVariant = Color(0xFFC4B5A7),
    surfaceContainerLowest = Color(0xFF120E0C),
    surfaceContainerLow = Color(0xFF211B17),
    surfaceContainer = Color(0xFF28201C),
    surfaceContainerHigh = Color(0xFF332924),
    outlineVariant = Color(0xFF44372F)
)

// 4. Forest Calm (Deep Pine & Sage Mist)
private val ForestCalmLightScheme = lightColorScheme(
    primary = Color(0xFF2D6A4F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8F3DC),
    onPrimaryContainer = Color(0xFF081C15),
    secondary = Color(0xFF52B788),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3F7EA),
    onSecondaryContainer = Color(0xFF133A27),
    tertiary = Color(0xFFB5835A),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF2F8F4),
    onBackground = Color(0xFF13221A),
    surface = Color(0xFFF2F8F4),
    onSurface = Color(0xFF13221A),
    surfaceVariant = Color(0xFFE0ECE5),
    onSurfaceVariant = Color(0xFF445D4F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFECF4EF),
    surfaceContainer = Color(0xFFE4EFE8),
    surfaceContainerHigh = Color(0xFFD9E8DF),
    outlineVariant = Color(0xFFC4D9CC)
)

private val ForestCalmDarkScheme = darkColorScheme(
    primary = Color(0xFF74C69D),
    onPrimary = Color(0xFF082418),
    primaryContainer = Color(0xFF1B4332),
    onPrimaryContainer = Color(0xFFD8F3DC),
    secondary = Color(0xFF95D5B2),
    onSecondary = Color(0xFF0A2B1D),
    secondaryContainer = Color(0xFF24523D),
    onSecondaryContainer = Color(0xFFE3F7EA),
    tertiary = Color(0xFFE2B38A),
    onTertiary = Color(0xFF3A210D),
    background = Color(0xFF0D1511),
    onBackground = Color(0xFFE4F0E8),
    surface = Color(0xFF0D1511),
    onSurface = Color(0xFFE4F0E8),
    surfaceVariant = Color(0xFF1C2B23),
    onSurfaceVariant = Color(0xFFA3BCAF),
    surfaceContainerLowest = Color(0xFF090F0C),
    surfaceContainerLow = Color(0xFF131E18),
    surfaceContainer = Color(0xFF18261F),
    surfaceContainerHigh = Color(0xFF21332A),
    outlineVariant = Color(0xFF2D4337)
)

private val StudyTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 54.sp,
        lineHeight = 60.sp,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun StudyLogTheme(
    config: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (config.appearanceMode) {
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
        AppearanceMode.SYSTEM -> {
            if (config.preset == ThemePreset.DEEP_FOCUS && !config.useCustomAccent) true else systemDark
        }
    }

    val context = LocalContext.current
    val colorScheme: ColorScheme = when {
        config.useCustomAccent -> ColorGenerator.generateColorScheme(config.customAccentArgb, isDark)
        config.preset == ThemePreset.LAVENDER_STAR -> if (isDark) LavenderDarkScheme else LavenderLightScheme
        config.preset == ThemePreset.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (isDark) IndigoDarkScheme else IndigoLightScheme
            }
        }
        config.preset == ThemePreset.DEEP_FOCUS -> if (isDark) DeepFocusDarkScheme else DeepFocusLightScheme
        config.preset == ThemePreset.WARM_PAPER -> if (isDark) WarmPaperDarkScheme else WarmPaperLightScheme
        config.preset == ThemePreset.FOREST_CALM -> if (isDark) ForestCalmDarkScheme else ForestCalmLightScheme
        else -> if (isDark) LavenderDarkScheme else LavenderLightScheme
    }

    val cornerDp = config.cardCornerStyle.cornerDp.dp
    val shapes = Shapes(
        small = RoundedCornerShape((config.cardCornerStyle.cornerDp * 0.55f).dp),
        medium = RoundedCornerShape(cornerDp),
        large = RoundedCornerShape((config.cardCornerStyle.cornerDp * 1.2f).dp)
    )

    val heatmapLevels = listOf(
        colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.72f),
        colorScheme.primary.copy(alpha = 0.25f),
        colorScheme.primary.copy(alpha = 0.50f),
        colorScheme.primary.copy(alpha = 0.76f),
        colorScheme.primary
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalStudyThemeExtras provides StudyThemeExtras(
            cardCornerRadius = cornerDp,
            timerVisualStyle = config.timerVisualStyle,
            isDark = isDark,
            wallpaperType = config.wallpaperType,
            customWallpaperPath = config.customWallpaperPath,
            wallpaperDimAlpha = config.wallpaperDimAlpha,
            wallpaperBlurDp = config.wallpaperBlurDp,
            cardAlpha = if (config.wallpaperType == WallpaperType.NONE) 1f else config.cardTransparency,
            heatmapLevels = heatmapLevels
        )
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StudyTypography,
            shapes = shapes
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                content = content
            )
        }
    }
}
