package com.studylog.app.ui.history

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.local.entity.StudySessionEntity
import com.studylog.app.data.local.entity.StudySessionWithSubject
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.domain.export.DailyPosterData
import com.studylog.app.domain.export.DailyPosterExporter
import com.studylog.app.ui.theme.LocalStudyThemeExtras
import com.studylog.app.ui.theme.StudyLogTheme
import com.studylog.app.ui.theme.ThemeConfig
import com.studylog.app.ui.theme.ThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun DailyPosterExportDialog(
    date: LocalDate,
    totalSeconds: Long,
    dailyGoalMinutes: Int,
    streakDays: Int,
    sessions: List<StudySessionWithSubject>,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = LocalStudyThemeExtras.current
    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
    val secondaryArgb = MaterialTheme.colorScheme.secondary.toArgb()

    var posterBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(date, totalSeconds, sessions, extras.isDark, primaryArgb) {
        val data = DailyPosterData(
            date = date,
            totalSeconds = totalSeconds,
            dailyGoalMinutes = dailyGoalMinutes,
            streakDays = streakDays,
            sessions = sessions,
            isDarkStyle = extras.isDark,
            primaryColorArgb = primaryArgb,
            secondaryColorArgb = secondaryArgb
        )
        val rendered = withContext(Dispatchers.Default) {
            DailyPosterExporter.renderPosterBitmap(context, data)
        }
        posterBitmap?.recycle()
        posterBitmap = rendered
    }

    DisposableEffect(Unit) {
        onDispose {
            posterBitmap?.recycle()
            posterBitmap = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 20.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "每日学习总结图",
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val bmp = posterBitmap
                if (bmp == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                    val ratio = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 480.dp)
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "每日学习总结海报",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(ratio)
                                .clip(RoundedCornerShape(18.dp))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val bmpNow = posterBitmap ?: return@OutlinedButton
                            scope.launch {
                                DailyPosterExporter.createShareIntent(context, bmpNow, date)
                                    .onSuccess { intent ->
                                        context.startActivity(
                                            android.content.Intent.createChooser(intent, "分享今日学习总结")
                                        )
                                    }
                                    .onFailure { err ->
                                        onNotify("分享失败：${err.message}")
                                    }
                            }
                        },
                        enabled = posterBitmap != null && !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("分享图片")
                    }

                    Button(
                        onClick = {
                            val bmpNow = posterBitmap ?: return@Button
                            isSaving = true
                            scope.launch {
                                DailyPosterExporter.saveBitmapToGallery(context, bmpNow, date)
                                    .onSuccess {
                                        onNotify("已保存到相册（Pictures/StudyLog）")
                                        onDismiss()
                                    }
                                    .onFailure { err ->
                                        onNotify("保存失败：${err.message}")
                                    }
                                isSaving = false
                            }
                        },
                        enabled = posterBitmap != null && !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSaving) "保存中…" else "保存到相册")
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 620, name = "Daily Export Poster Preview")
@Composable
fun DailyPosterPreview() {
    val context = LocalContext.current
    val today = LocalDate.of(2026, 12, 21)
    val sub1 = SubjectEntity(1, "专业核心", 0xFF7C4DFF, "banner_anime_night")
    val sub2 = SubjectEntity(2, "高等数学", 0xFF3B82F6, "banner_art_starry")
    val sub3 = SubjectEntity(3, "英语阅读", 0xFF10B981, "banner_art_monet")
    val sampleSessions = listOf(
        StudySessionWithSubject(
            StudySessionEntity(1, 1, 1797814800000L, 1797820200000L, 5400L, today.toEpochDay(), SessionMode.POMODORO, note = "完成操作系统内存管理笔记"),
            sub1
        ),
        StudySessionWithSubject(
            StudySessionEntity(2, 2, 1797832800000L, 1797836400000L, 3600L, today.toEpochDay(), SessionMode.STOPWATCH, note = "线代特征值刷题"),
            sub2
        ),
        StudySessionWithSubject(
            StudySessionEntity(3, 3, 1797843600000L, 1797846300000L, 2700L, today.toEpochDay(), SessionMode.MANUAL, note = "外刊精读两篇"),
            sub3
        )
    )
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.LAVENDER_STAR)) {
        val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
        val secondaryArgb = MaterialTheme.colorScheme.secondary.toArgb()
        val bmp = remember {
            DailyPosterExporter.renderPosterBitmap(
                context,
                DailyPosterData(
                    date = today,
                    totalSeconds = 11700L,
                    dailyGoalMinutes = 180,
                    streakDays = 14,
                    sessions = sampleSessions,
                    isDarkStyle = false,
                    primaryColorArgb = primaryArgb,
                    secondaryColorArgb = secondaryArgb
                )
            )
        }
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 640, name = "Daily Export Poster - Skewed 93-7 Preview")
@Composable
fun DailyPosterSkewedPreview() {
    val context = LocalContext.current
    val day = LocalDate.of(2026, 12, 23)
    val math = SubjectEntity(1, "数学", 0xFF0284C7, "banner_art_wave")
    val eng = SubjectEntity(2, "英语", 0xFFD9534F, "banner_art_fuji")
    val sampleSessions = listOf(
        StudySessionWithSubject(
            StudySessionEntity(1, 2, 1797984060000L, 1797985920000L, 1860L, day.toEpochDay(), SessionMode.STOPWATCH, note = "背单词"),
            eng
        ),
        StudySessionWithSubject(
            StudySessionEntity(2, 1, 1797987300000L, 1797991080000L, 3780L, day.toEpochDay(), SessionMode.STOPWATCH, note = "课后题"),
            math
        ),
        StudySessionWithSubject(
            StudySessionEntity(3, 1, 1797991380000L, 1797997320000L, 5940L, day.toEpochDay(), SessionMode.STOPWATCH, note = "1000题"),
            math
        ),
        StudySessionWithSubject(
            StudySessionEntity(4, 1, 1798013040000L, 1798028940000L, 15900L, day.toEpochDay(), SessionMode.STOPWATCH, note = "听课+做题"),
            math
        )
    )
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.LAVENDER_STAR)) {
        val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
        val secondaryArgb = MaterialTheme.colorScheme.secondary.toArgb()
        val bmp = remember {
            DailyPosterExporter.renderPosterBitmap(
                context,
                DailyPosterData(
                    date = day,
                    totalSeconds = 27480L,
                    dailyGoalMinutes = 360,
                    streakDays = 9,
                    sessions = sampleSessions,
                    isDarkStyle = false,
                    primaryColorArgb = primaryArgb,
                    secondaryColorArgb = secondaryArgb
                )
            )
        }
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
