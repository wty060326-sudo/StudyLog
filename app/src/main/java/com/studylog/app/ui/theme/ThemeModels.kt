package com.studylog.app.ui.theme

enum class ThemePreset(
    val displayName: String,
    val description: String,
    val previewPrimaryArgb: Long,
    val previewSurfaceArgb: Long,
    val previewAccentArgb: Long
) {
    LAVENDER_STAR(
        displayName = "星紫幻梦",
        description = "温柔薰衣草紫与星光粉金点缀，轻盈梦幻",
        previewPrimaryArgb = 0xFF7C4DFF,
        previewSurfaceArgb = 0xFFFBF8FF,
        previewAccentArgb = 0xFFEC4899
    ),
    DEEP_FOCUS(
        displayName = "暗夜极光",
        description = "深空曜石底色配清透青光，夜学护眼沉浸",
        previewPrimaryArgb = 0xFF2DD4BF,
        previewSurfaceArgb = 0xFF0A0F1E,
        previewAccentArgb = 0xFF38BDF8
    ),
    WARM_PAPER(
        displayName = "暖纸手账",
        description = "温润奶油纸感与陶土红橄榄绿，松弛治愈",
        previewPrimaryArgb = 0xFFC2593E,
        previewSurfaceArgb = 0xFFFAF6F0,
        previewAccentArgb = 0xFF5E8063
    ),
    FOREST_CALM(
        displayName = "森林清氧",
        description = "松针绿与晨雾白层次，清新安静的专注感",
        previewPrimaryArgb = 0xFF2D6A4F,
        previewSurfaceArgb = 0xFFF3F8F5,
        previewAccentArgb = 0xFF52B788
    ),
    MATERIAL_YOU(
        displayName = "系统动态",
        description = "跟随 Android 12+ 系统壁纸自动取色",
        previewPrimaryArgb = 0xFF3B5BDB,
        previewSurfaceArgb = 0xFFF7F8FC,
        previewAccentArgb = 0xFF0CA678
    )
}

enum class WallpaperType(
    val displayName: String,
    val previewStartArgb: Long,
    val previewMidArgb: Long,
    val previewEndArgb: Long
) {
    NONE("纯色简约", 0xFFF4F6FA, 0xFFEBF0F7, 0xFFE3E8F2),
    LAVENDER_DREAM("星紫渐变", 0xFFF3E4FF, 0xFFE9D8FD, 0xFFFFE5F1),
    AURORA("极光夜幕", 0xFF0B1120, 0xFF132A46, 0xFF1B1942),
    SUNSET_PAPER("暖霞手账", 0xFFFFF4EC, 0xFFFDE7DC, 0xFFF3EAD8),
    BOTANICAL_MIST("森系微光", 0xFFE9F5EE, 0xFFD9F0E3, 0xFFEBF6F3),
    CUSTOM_IMAGE("相册壁纸", 0xFF7C4DFF, 0xFFEC4899, 0xFFF59E0B)
}

enum class AppearanceMode(val displayName: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色")
}

enum class TimerVisualStyle(val displayName: String, val subtitle: String) {
    RING("环形光晕", "优雅圆环与星光进度"),
    MINIMAL("极简数字", "超大等宽数字无干扰"),
    FLIP("翻页卡片", "复古时钟翻页质感")
}

enum class CardCornerStyle(val displayName: String, val cornerDp: Int) {
    ROUNDED("圆润", 24),
    STANDARD("标准", 16),
    SHARP("利落", 8)
}

data class ThemeConfig(
    val preset: ThemePreset = ThemePreset.LAVENDER_STAR,
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val useCustomAccent: Boolean = false,
    val customAccentArgb: Long = 0xFF7C4DFF,
    val timerVisualStyle: TimerVisualStyle = TimerVisualStyle.RING,
    val cardCornerStyle: CardCornerStyle = CardCornerStyle.ROUNDED,
    val wallpaperType: WallpaperType = WallpaperType.LAVENDER_DREAM,
    val customWallpaperPath: String = "",
    val wallpaperDimAlpha: Float = 0.22f,
    val wallpaperBlurDp: Float = 0f,
    val cardTransparency: Float = 0.82f
)

object CustomAccentSwatches {
    val colors: List<Long> = listOf(
        0xFF7C4DFF, // Starlight Violet
        0xFF3B5BDB, // Royal Indigo
        0xFF0EA5E9, // Sky Blue
        0xFF10B981, // Emerald
        0xFF2D6A4F, // Forest Pine
        0xFFF59E0B, // Warm Amber
        0xFFC2593E, // Terracotta
        0xFFE11D48, // Rose Crimson
        0xFFEC4899, // Pink Berry
        0xFF14B8A6, // Mint Teal
        0xFF6366F1, // Periwinkle
        0xFF64748B  // Cool Slate
    )
}
