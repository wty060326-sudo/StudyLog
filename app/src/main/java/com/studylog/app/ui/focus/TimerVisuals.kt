package com.studylog.app.ui.focus

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.service.TimerMode
import com.studylog.app.service.TimerPhase
import com.studylog.app.ui.common.GlassCard
import com.studylog.app.ui.common.SmoothProgressBar
import com.studylog.app.ui.theme.LocalStudyThemeExtras
import com.studylog.app.ui.theme.TimerVisualStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TimerVisualDisplay(
    displaySeconds: Long,
    progress: Float,
    mode: TimerMode,
    phase: TimerPhase,
    isRunning: Boolean,
    isPaused: Boolean,
    waitingForBreak: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    styleOverride: TimerVisualStyle? = null
) {
    val style = styleOverride ?: LocalStudyThemeExtras.current.timerVisualStyle
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "timerProgress"
    )

    val statusText = when {
        waitingForBreak -> "专注达成 · 准备休息"
        isPaused -> "已暂停"
        isRunning -> phase.label
        mode == TimerMode.POMODORO -> "番茄专注待命"
        else -> "正计时待命"
    }

    when (style) {
        TimerVisualStyle.RING -> RingTimerVisual(
            displaySeconds = displaySeconds,
            progress = animatedProgress,
            statusText = statusText,
            isRunning = isRunning,
            accentColor = accentColor,
            modifier = modifier
        )

        TimerVisualStyle.MINIMAL -> MinimalTimerVisual(
            displaySeconds = displaySeconds,
            progress = animatedProgress,
            statusText = statusText,
            isRunning = isRunning,
            accentColor = accentColor,
            modifier = modifier
        )

        TimerVisualStyle.FLIP -> FlipCardTimerVisual(
            displaySeconds = displaySeconds,
            progress = animatedProgress,
            statusText = statusText,
            isRunning = isRunning,
            accentColor = accentColor,
            modifier = modifier
        )
    }
}

@Composable
private fun RingTimerVisual(
    displaySeconds: Long,
    progress: Float,
    statusText: String,
    isRunning: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val extras = LocalStudyThemeExtras.current
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val innerFaceColor = if (extras.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.84f)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "ringPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringPulseAlpha"
    )

    Box(
        modifier = modifier.size(286.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(286.dp)) {
            val strokePx = 14.dp.toPx()
            val inset = strokePx / 2f + 16.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = arcSize.width / 2f

            // Soft radial glow behind the ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isRunning) pulseAlpha else 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius + 24.dp.toPx()
                ),
                radius = radius + 24.dp.toPx(),
                center = center
            )

            // Frosted inner circle face
            drawCircle(
                color = innerFaceColor,
                radius = radius - strokePx / 2f - 4.dp.toPx(),
                center = center
            )
            drawCircle(
                color = if (extras.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.9f),
                radius = radius - strokePx / 2f - 4.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Track ring
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Gradient progress arc
            val sweep = (progress * 360f).coerceIn(if (isRunning) 6f else 0f, 360f)
            if (sweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(accentColor, secondaryColor, accentColor)
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                val angleRad = (-90.0 + sweep) * PI / 180.0
                val dotX = center.x + (radius * cos(angleRad)).toFloat()
                val dotY = center.y + (radius * sin(angleRad)).toFloat()
                drawCircle(
                    color = accentColor.copy(alpha = 0.35f),
                    radius = 9.dp.toPx(),
                    center = Offset(dotX, dotY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.5.dp.toPx(),
                    center = Offset(dotX, dotY)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = RoundedCornerShape(50),
                color = accentColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = DurationFormatter.formatClock(displaySeconds),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (displaySeconds >= 3600L) 44.sp else 54.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MinimalTimerVisual(
    displaySeconds: Long,
    progress: Float,
    statusText: String,
    isRunning: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        accentBorderColor = accentColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = accentColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = DurationFormatter.formatClock(displaySeconds),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (displaySeconds >= 3600L) 54.sp else 68.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(24.dp))
            SmoothProgressBar(
                progress = progress.coerceIn(if (isRunning) 0.04f else 0f, 1f),
                height = 7.dp,
                startColor = accentColor,
                endColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.fillMaxWidth(0.78f)
            )
        }
    }
}

@Composable
private fun FlipCardTimerVisual(
    displaySeconds: Long,
    progress: Float,
    statusText: String,
    isRunning: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val (hh, mm, ss) = DurationFormatter.formatFullClock(displaySeconds)
    val showHours = displaySeconds >= 3600L

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = accentColor.copy(alpha = 0.15f)
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accentColor,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showHours) {
                FlipTile(digits = hh, label = "时", accentColor = accentColor)
                FlipColon()
            }
            FlipTile(digits = mm, label = "分", accentColor = accentColor)
            FlipColon()
            FlipTile(digits = ss, label = "秒", accentColor = accentColor)
        }
        Spacer(modifier = Modifier.height(20.dp))
        SmoothProgressBar(
            progress = progress.coerceIn(if (isRunning) 0.04f else 0f, 1f),
            height = 5.dp,
            startColor = accentColor,
            endColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.fillMaxWidth(0.68f)
        )
    }
}

@Composable
private fun FlipTile(digits: String, label: String, accentColor: Color) {
    val extras = LocalStudyThemeExtras.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = Modifier.size(width = 84.dp, height = 98.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = extras.cardAlpha),
            border = BorderStroke(
                1.dp,
                if (extras.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.9f)
            ),
            shadowElevation = 4.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = digits,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f))
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor.copy(alpha = 0.9f)
        )
    }
}

@Composable
private fun FlipColon() {
    Text(
        text = ":",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)
    )
}
