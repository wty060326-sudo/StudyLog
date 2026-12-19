package com.studylog.app.ui.common

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.studylog.app.ui.theme.LocalStudyThemeExtras
import com.studylog.app.ui.theme.WallpaperType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun WallpaperBackdrop(
    modifier: Modifier = Modifier
) {
    val extras = LocalStudyThemeExtras.current
    val baseBg = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        when (extras.wallpaperType) {
            WallpaperType.NONE -> {
                // Pure subtle ambient tint
                val primary = MaterialTheme.colorScheme.primary
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.06f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.1f),
                            radius = size.width * 0.7f
                        ),
                        radius = size.width * 0.7f,
                        center = Offset(size.width * 0.85f, size.height * 0.1f)
                    )
                }
            }

            WallpaperType.CUSTOM_IMAGE -> {
                val bitmap by produceState<ImageBitmap?>(initialValue = null, extras.customWallpaperPath) {
                    value = if (extras.customWallpaperPath.isNotBlank()) {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val file = File(extras.customWallpaperPath)
                                if (file.exists()) {
                                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                                } else {
                                    null
                                }
                            }.getOrNull()
                        }
                    } else {
                        null
                    }
                }

                if (bitmap != null) {
                    val imgMod = if (extras.wallpaperBlurDp > 0.5f) {
                        Modifier
                            .fillMaxSize()
                            .blur(extras.wallpaperBlurDp.dp)
                    } else {
                        Modifier.fillMaxSize()
                    }
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = imgMod
                    )
                    // Readability scrim over user photo
                    val scrimColor = if (extras.isDark) {
                        Color.Black.copy(alpha = extras.wallpaperDimAlpha.coerceIn(0.10f, 0.82f))
                    } else {
                        baseBg.copy(alpha = extras.wallpaperDimAlpha.coerceIn(0.08f, 0.78f))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(scrimColor)
                    )
                } else {
                    MeshGradientWallpaper(
                        type = WallpaperType.LAVENDER_DREAM,
                        isDark = extras.isDark
                    )
                }
            }

            else -> {
                MeshGradientWallpaper(
                    type = extras.wallpaperType,
                    isDark = extras.isDark
                )
            }
        }
    }
}

@Composable
private fun MeshGradientWallpaper(
    type: WallpaperType,
    isDark: Boolean
) {
    val (bgColors, orb1, orb2, orb3) = when (type) {
        WallpaperType.LAVENDER_DREAM -> if (!isDark) {
            QuadColors(
                listOf(Color(0xFFFBF7FF), Color(0xFFF3EBFF), Color(0xFFFFF4FA)),
                Color(0xFFD7B6FF).copy(alpha = 0.55f),
                Color(0xFFFFC1DF).copy(alpha = 0.45f),
                Color(0xFFFFE3A8).copy(alpha = 0.35f)
            )
        } else {
            QuadColors(
                listOf(Color(0xFF100B1E), Color(0xFF18112E), Color(0xFF130E24)),
                Color(0xFF7C4DFF).copy(alpha = 0.32f),
                Color(0xFFEC4899).copy(alpha = 0.22f),
                Color(0xFF38BDF8).copy(alpha = 0.16f)
            )
        }

        WallpaperType.AURORA -> if (!isDark) {
            QuadColors(
                listOf(Color(0xFFF0F9FF), Color(0xFFECFDF5), Color(0xFFF5F3FF)),
                Color(0xFF5EEAD4).copy(alpha = 0.35f),
                Color(0xFF7DD3FC).copy(alpha = 0.38f),
                Color(0xFFC4B5FD).copy(alpha = 0.30f)
            )
        } else {
            QuadColors(
                listOf(Color(0xFF060B17), Color(0xFF0B162C), Color(0xFF0A0F21)),
                Color(0xFF14B8A6).copy(alpha = 0.28f),
                Color(0xFF3B82F6).copy(alpha = 0.25f),
                Color(0xFF8B5CF6).copy(alpha = 0.20f)
            )
        }

        WallpaperType.SUNSET_PAPER -> if (!isDark) {
            QuadColors(
                listOf(Color(0xFFFFFAF4), Color(0xFFFBF2E8), Color(0xFFF6EFE7)),
                Color(0xFFFFC5A8).copy(alpha = 0.45f),
                Color(0xFFFDE0A8).copy(alpha = 0.40f),
                Color(0xFFC7DEC8).copy(alpha = 0.38f)
            )
        } else {
            QuadColors(
                listOf(Color(0xFF18120F), Color(0xFF211814), Color(0xFF16110E)),
                Color(0xFFC2593E).copy(alpha = 0.28f),
                Color(0xFFC58B2A).copy(alpha = 0.20f),
                Color(0xFF5E8063).copy(alpha = 0.20f)
            )
        }

        else -> if (!isDark) { // BOTANICAL_MIST
            QuadColors(
                listOf(Color(0xFFF3FAF6), Color(0xFFEAF6F0), Color(0xFFF4F9F8)),
                Color(0xFF86EFAC).copy(alpha = 0.34f),
                Color(0xFF99F6E4).copy(alpha = 0.32f),
                Color(0xFFFDE68A).copy(alpha = 0.24f)
            )
        } else {
            QuadColors(
                listOf(Color(0xFF0A140F), Color(0xFF0F1D17), Color(0xFF0B1311)),
                Color(0xFF2D6A4F).copy(alpha = 0.36f),
                Color(0xFF14B8A6).copy(alpha = 0.20f),
                Color(0xFF52B788).copy(alpha = 0.18f)
            )
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(bgColors))
    ) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(orb1, Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.10f),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.15f, size.height * 0.10f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(orb2, Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.34f),
                radius = size.width * 0.75f
            ),
            radius = size.width * 0.75f,
            center = Offset(size.width * 0.92f, size.height * 0.34f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(orb3, Color.Transparent),
                center = Offset(size.width * 0.35f, size.height * 0.86f),
                radius = size.width * 0.80f
            ),
            radius = size.width * 0.80f,
            center = Offset(size.width * 0.35f, size.height * 0.86f)
        )
    }
}

private data class QuadColors(
    val base: List<Color>,
    val orb1: Color,
    val orb2: Color,
    val orb3: Color
)
