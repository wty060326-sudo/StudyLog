package com.studylog.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.studylog.app.MainActivity
import com.studylog.app.StudyLogApplication
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.domain.StudyAnalyticsCalculator
import java.time.LocalDate

class StudyGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as? StudyLogApplication
        var todaySeconds = 0L
        var goalMinutes = 120
        var streakDays = 0
        var accentArgb = 0xFF3B5BDBL

        if (app != null) {
            val container = app.container
            val prefs = container.preferencesRepository.getPreferencesOnce()
            goalMinutes = prefs.dailyGoalMinutes
            todaySeconds = container.repository.getTotalSecondsForDateOnce(LocalDate.now())
            val allDaily = container.repository.getAllDailyDurationsOnce()
            streakDays = StudyAnalyticsCalculator.calculateStreak(
                dailyDurations = allDaily,
                dailyGoalMinutes = goalMinutes
            ).currentStreakDays
            accentArgb = if (prefs.theme.useCustomAccent) {
                prefs.theme.customAccentArgb
            } else {
                prefs.theme.preset.previewPrimaryArgb
            }
        }

        val goalSeconds = goalMinutes.coerceAtLeast(1) * 60L
        val progress = (todaySeconds.toFloat() / goalSeconds.toFloat()).coerceIn(0f, 1f)
        val percent = (progress * 100).toInt()

        provideContent {
            GlanceTheme {
                StudyWidgetContent(
                    todayLabel = DurationFormatter.formatHuman(todaySeconds),
                    goalLabel = DurationFormatter.formatHuman(goalSeconds),
                    progress = progress,
                    percent = percent,
                    streakDays = streakDays,
                    accentColor = Color(accentArgb)
                )
            }
        }
    }
}

@Composable
private fun StudyWidgetContent(
    todayLabel: String,
    goalLabel: String,
    progress: Float,
    percent: Int,
    streakDays: Int,
    accentColor: Color
) {
    val startAppAction = actionStartActivity<MainActivity>()

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(GlanceTheme.colors.surface)
            .clickable(startAppAction)
            .padding(14.dp)
    ) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = "学迹 · 今日专注",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(12.dp)
                        .background(ColorProvider(accentColor.copy(alpha = 0.16f)))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "连续 ${streakDays} 天",
                        style = TextStyle(
                            color = ColorProvider(accentColor),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.Bottom
            ) {
                Text(
                    text = todayLabel,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = "/ $goalLabel ($percent%)",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                )
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            LinearProgressIndicator(
                progress = progress,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .cornerRadius(4.dp),
                color = ColorProvider(accentColor),
                backgroundColor = GlanceTheme.colors.surfaceVariant
            )

            Spacer(modifier = GlanceModifier.height(10.dp))

            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(12.dp)
                    .background(ColorProvider(accentColor))
                    .clickable(startAppAction)
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "开始专注计时",
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}
