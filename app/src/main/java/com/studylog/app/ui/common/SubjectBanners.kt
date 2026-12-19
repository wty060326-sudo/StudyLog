package com.studylog.app.ui.common

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studylog.app.R
import com.studylog.app.data.local.entity.SubjectIconKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SubjectBannerPreset(
    val key: String,
    val title: String,
    val category: String,
    @DrawableRes val drawableRes: Int,
    val accentArgb: Long
)

object SubjectBanners {

    const val CUSTOM_PREFIX = "custom:"

    val presets: List<SubjectBannerPreset> = listOf(
        SubjectBannerPreset(
            key = "banner_anime_night",
            title = "星夜猫窗",
            category = "二次元",
            drawableRes = R.drawable.banner_anime_night,
            accentArgb = 0xFF7C4DFF
        ),
        SubjectBannerPreset(
            key = "banner_art_monet",
            title = "莫奈睡莲",
            category = "名画",
            drawableRes = R.drawable.banner_art_monet,
            accentArgb = 0xFF10B981
        ),
        SubjectBannerPreset(
            key = "banner_art_starry",
            title = "梵高星空",
            category = "名画",
            drawableRes = R.drawable.banner_art_starry,
            accentArgb = 0xFF3B82F6
        ),
        SubjectBannerPreset(
            key = "banner_art_sunrise",
            title = "日出印象",
            category = "名画",
            drawableRes = R.drawable.banner_art_sunrise,
            accentArgb = 0xFFF59E0B
        ),
        SubjectBannerPreset(
            key = "banner_art_wave",
            title = "神奈川冲浪",
            category = "浮世绘",
            drawableRes = R.drawable.banner_art_wave,
            accentArgb = 0xFF0284C7
        ),
        SubjectBannerPreset(
            key = "banner_art_fuji",
            title = "赤富士晨光",
            category = "浮世绘",
            drawableRes = R.drawable.banner_art_fuji,
            accentArgb = 0xFFD9534F
        ),
        SubjectBannerPreset(
            key = "banner_nature_mountain",
            title = "黄山云海",
            category = "山川",
            drawableRes = R.drawable.banner_nature_mountain,
            accentArgb = 0xFF2D6A4F
        ),
        SubjectBannerPreset(
            key = "banner_nature_lake",
            title = "雪山冰湖",
            category = "风景",
            drawableRes = R.drawable.banner_nature_lake,
            accentArgb = 0xFF06B6D4
        )
    )

    fun isCustomPath(key: String): Boolean = key.startsWith(CUSTOM_PREFIX) && key.length > CUSTOM_PREFIX.length

    fun customFilePath(key: String): String = key.removePrefix(CUSTOM_PREFIX)

    fun toCustomKey(filePath: String): String = "$CUSTOM_PREFIX$filePath"

    /**
     * Resolves a subject's iconKey to a built-in banner preset, seamlessly upgrading
     * legacy v1 icon keys ("book", "math", "code", etc.) with zero database migration needed.
     */
    fun resolvePreset(iconKey: String, subjectId: Long = 0L): SubjectBannerPreset {
        presets.find { it.key == iconKey }?.let { return it }
        return when (iconKey) {
            SubjectIconKeys.BOOK -> presets[0]
            SubjectIconKeys.LANGUAGE -> presets[1]
            SubjectIconKeys.MATH -> presets[2]
            SubjectIconKeys.CODE -> presets[7]
            SubjectIconKeys.WRITING -> presets[3]
            SubjectIconKeys.SCIENCE -> presets[4]
            SubjectIconKeys.EXAM -> presets[5]
            SubjectIconKeys.ART -> presets[1]
            SubjectIconKeys.MUSIC -> presets[0]
            else -> presets[(subjectId.toInt().coerceAtLeast(0)) % presets.size]
        }
    }

    fun accentForKey(iconKey: String, fallbackColorArgb: Long, subjectId: Long = 0L): Long {
        if (isCustomPath(iconKey)) return fallbackColorArgb
        return resolvePreset(iconKey, subjectId).accentArgb
    }
}

@Composable
fun SubjectBannerImage(
    bannerKey: String,
    subjectId: Long = 0L,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    if (SubjectBanners.isCustomPath(bannerKey)) {
        val filePath = SubjectBanners.customFilePath(bannerKey)
        val bitmap by produceState<ImageBitmap?>(initialValue = null, filePath) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(filePath)
                    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
                }.getOrNull()
            }
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
            return
        }
    }

    val preset = SubjectBanners.resolvePreset(bannerKey, subjectId)
    Image(
        painter = painterResource(id = preset.drawableRes),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

@Composable
fun SubjectBannerPicker(
    selectedKey: String,
    onSelectPreset: (SubjectBannerPreset) -> Unit,
    onPickCustomUri: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onPickCustomUri(uri)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("卡片背景画作", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(
                onClick = { galleryLauncher.launch("image/*") },
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (SubjectBanners.isCustomPath(selectedKey)) "更换自选图片" else "上传自选图片")
            }
        }

        if (SubjectBanners.isCustomPath(selectedKey)) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SubjectBannerImage(
                        bannerKey = selectedKey,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.28f))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "已选用自定义相册背景",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SubjectBanners.presets.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { preset ->
                        val isSelected = selectedKey == preset.key
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectPreset(preset) }
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    painter = painterResource(id = preset.drawableRes),
                                    contentDescription = preset.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                                            )
                                        )
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${preset.category}·${preset.title}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
