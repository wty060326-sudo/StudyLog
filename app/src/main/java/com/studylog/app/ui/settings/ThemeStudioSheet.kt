package com.studylog.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studylog.app.ui.common.PillTabBar
import com.studylog.app.ui.common.SmoothProgressBar
import com.studylog.app.ui.theme.AppearanceMode
import com.studylog.app.ui.theme.CardCornerStyle
import com.studylog.app.ui.theme.ColorGenerator
import com.studylog.app.ui.theme.CustomAccentSwatches
import com.studylog.app.ui.theme.LocalStudyThemeExtras
import com.studylog.app.ui.theme.ThemeConfig
import com.studylog.app.ui.theme.ThemePreset
import com.studylog.app.ui.theme.TimerVisualStyle
import com.studylog.app.ui.theme.WallpaperType
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioSheet(
    config: ThemeConfig,
    onSelectPreset: (ThemePreset) -> Unit,
    onSelectAppearanceMode: (AppearanceMode) -> Unit,
    onToggleCustomAccent: (Boolean) -> Unit,
    onSelectCustomAccent: (Long) -> Unit,
    onSelectTimerStyle: (TimerVisualStyle) -> Unit,
    onSelectCardCorner: (CardCornerStyle) -> Unit,
    onSelectWallpaperType: (WallpaperType) -> Unit,
    onUploadCustomWallpaper: (Uri) -> Unit,
    onClearCustomWallpaper: () -> Unit,
    onSetWallpaperDim: (Float) -> Unit,
    onSetWallpaperBlur: (Float) -> Unit,
    onSetCardTransparency: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialHsl = remember(config.customAccentArgb) { ColorGenerator.argbToHsl(config.customAccentArgb) }
    var hue by remember(config.customAccentArgb) { mutableFloatStateOf(initialHsl.hue) }
    var saturation by remember(config.customAccentArgb) { mutableFloatStateOf(initialHsl.saturation.coerceIn(0.25f, 0.9f)) }
    var hexInput by remember(config.customAccentArgb) {
        mutableStateOf(ColorGenerator.formatHexColor(config.customAccentArgb))
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onUploadCustomWallpaper(uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "壁纸与主题工坊",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "上传你的专属相册壁纸、调节磨砂通透感，或自由组合配色与表盘",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Live Mini Preview Card
            ThemeLivePreviewCard(config = config)

            Spacer(modifier = Modifier.height(20.dp))

            // === 1. Wallpaper Studio ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Wallpaper,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("背景壁纸", style = MaterialTheme.typography.titleMedium)
                }
                Button(
                    onClick = { photoPickerLauncher.launch("image/*") },
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (config.customWallpaperPath.isNotBlank()) "更换相册壁纸" else "上传相册壁纸")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Built-in wallpaper gallery strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WallpaperType.entries.forEach { wp ->
                    val isCustom = wp == WallpaperType.CUSTOM_IMAGE
                    val selected = config.wallpaperType == wp
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .width(84.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (isCustom && config.customWallpaperPath.isBlank()) {
                                    photoPickerLauncher.launch("image/*")
                                } else {
                                    onSelectWallpaperType(wp)
                                }
                            }
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(wp.previewStartArgb),
                                                Color(wp.previewMidArgb),
                                                Color(wp.previewEndArgb)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                } else if (isCustom) {
                                    Icon(
                                        Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Text(
                                text = wp.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Custom Wallpaper Controls (Dim / Blur / Card Transparency / Remove)
            if (config.wallpaperType != WallpaperType.NONE) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("卡片通透度（磨砂玻璃感）", style = MaterialTheme.typography.labelMedium)
                            Text("${(config.cardTransparency * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = config.cardTransparency,
                            onValueChange = onSetCardTransparency,
                            valueRange = 0.55f..1.0f
                        )

                        if (config.wallpaperType == WallpaperType.CUSTOM_IMAGE && config.customWallpaperPath.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("壁纸遮罩强度（保证文字清晰）", style = MaterialTheme.typography.labelMedium)
                                Text("${(config.wallpaperDimAlpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = config.wallpaperDimAlpha,
                                onValueChange = onSetWallpaperDim,
                                valueRange = 0.08f..0.75f
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("背景柔化模糊", style = MaterialTheme.typography.labelMedium)
                                Text("${config.wallpaperBlurDp.roundToInt()} dp", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = config.wallpaperBlurDp,
                                onValueChange = onSetWallpaperBlur,
                                valueRange = 0f..22f
                            )

                            OutlinedButton(
                                onClick = onClearCustomWallpaper,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("移除自定义壁纸")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // === 2. Built-in Theme Presets ===
            Text("内置配色风格", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))

            val presets = ThemePreset.entries
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                presets.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { preset ->
                            val selected = !config.useCustomAccent && config.preset == preset
                            ThemePresetTile(
                                preset = preset,
                                selected = selected,
                                onClick = { onSelectPreset(preset) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // === 3. Appearance Mode ===
            Text("明暗外观", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            PillTabBar(
                items = AppearanceMode.entries,
                selected = config.appearanceMode,
                labelProvider = { it.displayName },
                onSelect = onSelectAppearanceMode,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(18.dp))

            // === 4. Custom Accent Color Picker ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("自定义主色调", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "根据所选色彩自动生成浅/深色全套配色",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.useCustomAccent,
                    onCheckedChange = onToggleCustomAccent
                )
            }

            if (config.useCustomAccent) {
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CustomAccentSwatches.colors.forEach { argb ->
                        val active = config.customAccentArgb == argb
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .clickable { onSelectCustomAccent(argb) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (active) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("色相调节", style = MaterialTheme.typography.labelMedium)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                            )
                        )
                )
                Slider(
                    value = hue,
                    onValueChange = { newHue ->
                        hue = newHue
                        val argb = ColorGenerator.hslToArgb(hue, saturation, 0.48f)
                        hexInput = ColorGenerator.formatHexColor(argb)
                        onSelectCustomAccent(argb)
                    },
                    valueRange = 0f..359f
                )

                Text("饱和度", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = saturation,
                    onValueChange = { newSat ->
                        saturation = newSat
                        val argb = ColorGenerator.hslToArgb(hue, saturation, 0.48f)
                        hexInput = ColorGenerator.formatHexColor(argb)
                        onSelectCustomAccent(argb)
                    },
                    valueRange = 0.25f..0.92f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(config.customAccentArgb))
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { hexInput = it.take(9) },
                        label = { Text("HEX 色值") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { ColorGenerator.parseHexColor(hexInput)?.let(onSelectCustomAccent) },
                        enabled = ColorGenerator.parseHexColor(hexInput) != null
                    ) { Text("应用") }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // === 5. Timer Display Style ===
            Text("计时器表盘样式", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimerVisualStyle.entries.forEach { style ->
                    FilterChip(
                        selected = config.timerVisualStyle == style,
                        onClick = { onSelectTimerStyle(style) },
                        label = { Text(style.displayName) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // === 6. Card Corner Style ===
            Text("卡片圆角风格", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            PillTabBar(
                items = CardCornerStyle.entries,
                selected = config.cardCornerStyle,
                labelProvider = { it.displayName },
                onSelect = onSelectCardCorner,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ThemeLivePreviewCard(config: ThemeConfig) {
    val extras = LocalStudyThemeExtras.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(extras.cardCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (config.useCustomAccent) "自定义主色预览" else "${config.preset.displayName} · 实时预览",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "壁纸：${config.wallpaperType.displayName} · 表盘：${config.timerVisualStyle.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "25:00",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            SmoothProgressBar(progress = 0.72f, height = 7.dp)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                extras.heatmapLevels.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(color)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemePresetTile(
    preset: ThemePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(15.dp).clip(CircleShape).background(Color(preset.previewSurfaceArgb)))
                    Box(modifier = Modifier.size(15.dp).clip(CircleShape).background(Color(preset.previewPrimaryArgb)))
                    Box(modifier = Modifier.size(15.dp).clip(CircleShape).background(Color(preset.previewAccentArgb)))
                }
                if (selected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(preset.displayName, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = preset.description,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}
