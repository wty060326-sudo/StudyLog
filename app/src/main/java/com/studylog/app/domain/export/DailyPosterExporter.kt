package com.studylog.app.domain.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.studylog.app.R
import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.local.entity.StudySessionWithSubject
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.domain.StudyQuotes
import com.studylog.app.ui.common.SubjectBanners
import com.studylog.app.ui.stats.resolveCalloutYPositions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

data class DailyPosterData(
    val date: LocalDate,
    val totalSeconds: Long,
    val dailyGoalMinutes: Int,
    val streakDays: Int,
    val sessions: List<StudySessionWithSubject>,
    val isDarkStyle: Boolean = false,
    val primaryColorArgb: Int = 0xFF6D4AFF.toInt(),
    val secondaryColorArgb: Int = 0xFFE05297.toInt()
)

/**
 * Renders a crisp 1080px-wide editorial poster Bitmap summarizing a day's completed study sessions,
 * and handles saving to Android MediaStore Gallery or sharing via FileProvider.
 */
object DailyPosterExporter {

    private const val WIDTH = 1080
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日 · EEEE", Locale.CHINESE)
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    fun renderPosterBitmap(context: Context, data: DailyPosterData): Bitmap {
        val zone = ZoneId.systemDefault()
        val sortedSessions = data.sessions.sortedBy { it.session.startTimeMillis }

        // Subject summary aggregation for stacked color bar
        val subjectTotals = sortedSessions
            .groupBy { it.subject }
            .map { (sub, list) ->
                Triple(
                    sub.name,
                    SubjectBanners.accentForKey(sub.iconKey, sub.colorArgb, sub.id).toInt(),
                    list.sumOf { it.session.durationSeconds }
                )
            }
            .sortedByDescending { it.third }

        // Pick a deterministic tasteful quote for this date
        val quote = StudyQuotes.all[(data.date.toEpochDay().toInt().let { if (it < 0) -it else it }) % StudyQuotes.all.size]
        val fangSongTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.zhuque_fangsong)
        }.getOrNull() ?: Typeface.SERIF

        // Palette based on theme dark/light mode
        val bgTop = if (data.isDarkStyle) 0xFF0A0F1E.toInt() else 0xFFFBF7FF.toInt()
        val bgBottom = if (data.isDarkStyle) 0xFF14112B.toInt() else 0xFFFFF3FA.toInt()
        val cardBg = if (data.isDarkStyle) 0xE6171C2F.toInt() else 0xF5FFFFFF.toInt()
        val innerRowBg = if (data.isDarkStyle) 0xFF202740.toInt() else 0xFFF6F4FC.toInt()
        val titleColor = if (data.isDarkStyle) 0xFFF1F5F9.toInt() else 0xFF1A162B.toInt()
        val bodyColor = if (data.isDarkStyle) 0xFFCBD5E1.toInt() else 0xFF4B4563.toInt()
        val mutedColor = if (data.isDarkStyle) 0xFF94A3B8.toInt() else 0xFF7A7394.toInt()
        val dividerColor = if (data.isDarkStyle) 0x26FFFFFF else 0x1A1A162B

        // Pre-measure quote lines & compute exact symmetrical poster height
        val cardMargin = 56f
        val cardOuterVerticalMargin = 68f
        val cardInnerPaddingX = 54f
        val cardInnerPaddingY = 64f
        val contentWidth = WIDTH - cardMargin * 2f - cardInnerPaddingX * 2f

        val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyColor
            textSize = if (quote.translation != null) 28f else 34f
            textAlign = Paint.Align.CENTER
            typeface = fangSongTypeface
        }
        val quoteTransPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyColor
            textSize = 29f
            textAlign = Paint.Align.CENTER
            typeface = fangSongTypeface
        }
        val authorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 24f
            textAlign = Paint.Align.CENTER
            typeface = fangSongTypeface
        }

        val wrappedMainLines = wrapText(quote.text, quotePaint, contentWidth - 40f)
        val wrappedTransLines = if (!quote.translation.isNullOrBlank()) {
            wrapText(quote.translation, quoteTransPaint, contentWidth - 40f)
        } else {
            emptyList()
        }

        val perSessionHeight = 132f
        val maxPieSideCount = ((subjectTotals.size + 1) / 2).coerceAtLeast(2)
        val pieChartHeight = max(300f, maxPieSideCount * 92f + 64f)
        val breakdownHeight = if (subjectTotals.isNotEmpty() && data.totalSeconds > 0L) pieChartHeight + 70f else 0f
        val sessionsBlockHeight = if (sortedSessions.isEmpty()) 176f else sortedSessions.size * perSessionHeight + 18f
        val mainQuoteHeight = wrappedMainLines.size * (if (quote.translation != null) 40f else 48f)
        val transQuoteHeight = if (wrappedTransLines.isNotEmpty()) 6f + wrappedTransLines.size * 42f else 0f
        val quoteBlockHeight = 56f + mainQuoteHeight + transQuoteHeight + 22f

        val contentEndY = cardOuterVerticalMargin + cardInnerPaddingY +
            88f + 236f + 62f +
            breakdownHeight +
            32f + sessionsBlockHeight +
            quoteBlockHeight
        val totalHeight = (contentEndY + cardInnerPaddingY + cardOuterVerticalMargin).roundToInt()

        val bitmap = Bitmap.createBitmap(WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Atmospheric Gradient Background + Ambient Orbs
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, WIDTH.toFloat(), totalHeight.toFloat(), bgTop, bgBottom, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), totalHeight.toFloat(), bgPaint)

        val orb1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val c = adjustAlpha(data.primaryColorArgb, if (data.isDarkStyle) 0.28f else 0.22f)
            shader = RadialGradient(160f, 180f, 520f, c, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(160f, 180f, 520f, orb1Paint)

        val orb2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val c = adjustAlpha(data.secondaryColorArgb, if (data.isDarkStyle) 0.22f else 0.18f)
            shader = RadialGradient(WIDTH - 120f, totalHeight * 0.62f, 520f, c, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(WIDTH - 120f, totalHeight * 0.62f, 520f, orb2Paint)

        // 2. Main Editorial Card Container
        val cardRect = RectF(
            cardMargin,
            cardOuterVerticalMargin,
            WIDTH - cardMargin,
            totalHeight - cardOuterVerticalMargin
        )
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardBg
            setShadowLayer(32f, 0f, 14f, if (data.isDarkStyle) 0x55000000 else 0x1A3B2A7A)
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)

        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = if (data.isDarkStyle) 0x26FFFFFF else 0xCCFFFFFF.toInt()
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardBorderPaint)

        val contentLeft = cardRect.left + cardInnerPaddingX
        val contentRight = cardRect.right - cardInnerPaddingX
        var y = cardRect.top + cardInnerPaddingY

        // 3. Clean Date Title + Right-Aligned Streak Pill (no redundant app brand badge)
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(data.date.format(dateFmt), contentLeft, y + 39f, datePaint)

        if (data.streakDays > 0) {
            val streakPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = adjustAlpha(data.primaryColorArgb, 0.14f)
            }
            val streakTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = data.primaryColorArgb
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val streakLabel = "连续打卡 ${data.streakDays} 天"
            val streakW = streakTextPaint.measureText(streakLabel)
            val sLeft = contentRight - streakW - 44f
            canvas.drawRoundRect(RectF(sLeft, y, contentRight, y + 50f), 25f, 25f, streakPillPaint)
            canvas.drawText(streakLabel, sLeft + 22f, y + 34f, streakTextPaint)
        }

        y += 88f

        // 4. Hero Summary Box (Total Duration + Goal Ring)
        val heroRect = RectF(contentLeft, y, contentRight, y + 236f)
        val heroBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                heroRect.left, heroRect.top, heroRect.right, heroRect.bottom,
                adjustAlpha(data.primaryColorArgb, if (data.isDarkStyle) 0.24f else 0.12f),
                adjustAlpha(data.secondaryColorArgb, if (data.isDarkStyle) 0.16f else 0.08f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(heroRect, 34f, 34f, heroBgPaint)

        val goalSeconds = data.dailyGoalMinutes.coerceAtLeast(1) * 60L
        val progress = (data.totalSeconds.toFloat() / goalSeconds.toFloat()).coerceIn(0f, 1f)
        val pct = ((data.totalSeconds.toFloat() / goalSeconds.toFloat()) * 100f).roundToInt()

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 28f
        }
        val bigNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 68f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subInfoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyColor
            textSize = 28f
        }

        canvas.drawText("当日累计专注", heroRect.left + 38f, heroRect.top + 60f, labelPaint)
        canvas.drawText(DurationFormatter.formatHuman(data.totalSeconds), heroRect.left + 38f, heroRect.top + 142f, bigNumPaint)
        val statusMsg = "共完成 ${sortedSessions.size} 次专注 · 目标 ${DurationFormatter.formatHuman(goalSeconds)}"
        canvas.drawText(statusMsg, heroRect.left + 38f, heroRect.top + 196f, subInfoPaint)

        // Goal Progress Ring on Right side of Hero Box
        val ringRadius = 70f
        val ringCx = heroRect.right - 116f
        val ringCy = heroRect.centerY()
        val ringOval = RectF(ringCx - ringRadius, ringCy - ringRadius, ringCx + ringRadius, ringCy + ringRadius)

        val ringTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 18f
            color = if (data.isDarkStyle) 0x33FFFFFF else 0x221A162B
        }
        canvas.drawArc(ringOval, -90f, 360f, false, ringTrackPaint)

        if (progress > 0.005f) {
            val ringArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 18f
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(
                    ringOval.left, ringOval.top, ringOval.right, ringOval.bottom,
                    data.primaryColorArgb, data.secondaryColorArgb, Shader.TileMode.CLAMP
                )
            }
            canvas.drawArc(ringOval, -90f, progress * 360f, false, ringArcPaint)
        }

        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 36f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("$pct%", ringCx, ringCy + 13f, pctPaint)

        y = heroRect.bottom + 62f

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // 5. Subject Proportion Direct-Labeled Pie/Donut Chart (if sessions exist)
        if (subjectTotals.isNotEmpty() && data.totalSeconds > 0L) {
            canvas.drawText("科目时间分布", contentLeft, y, sectionPaint)
            val chartTop = y + 18f
            drawSubjectPieChart(
                canvas = canvas,
                subjectTotals = subjectTotals,
                totalSeconds = data.totalSeconds,
                contentLeft = contentLeft,
                contentRight = contentRight,
                chartTop = chartTop,
                chartHeight = pieChartHeight,
                isDarkStyle = data.isDarkStyle,
                titleColor = titleColor,
                mutedColor = mutedColor
            )
            y = chartTop + pieChartHeight + 52f
        }

        // 6. Completed Study Content Timeline
        canvas.drawText("当日完成明细", contentLeft, y, sectionPaint)
        y += 32f

        if (sortedSessions.isEmpty()) {
            val emptyRect = RectF(contentLeft, y, contentRight, y + 140f)
            val emptyBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = innerRowBg }
            canvas.drawRoundRect(emptyRect, 26f, 26f, emptyBg)
            val emptyText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                textSize = 30f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("这一天暂无学习记录", emptyRect.centerX(), emptyRect.centerY() + 10f, emptyText)
            y = emptyRect.bottom + 36f
        } else {
            val rowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = innerRowBg }
            val subNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = titleColor
                textSize = 32f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                textSize = 25f
            }
            val durPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = data.primaryColorArgb
                textSize = 32f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            sortedSessions.forEach { item ->
                val rowRect = RectF(contentLeft, y, contentRight, y + 114f)
                canvas.drawRoundRect(rowRect, 26f, 26f, rowBgPaint)

                val accent = SubjectBanners.accentForKey(item.subject.iconKey, item.subject.colorArgb, item.subject.id).toInt()
                val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
                canvas.drawRoundRect(
                    RectF(rowRect.left + 20f, rowRect.top + 24f, rowRect.left + 30f, rowRect.bottom - 24f),
                    5f, 5f, stripPaint
                )

                val startStr = Instant.ofEpochMilli(item.session.startTimeMillis).atZone(zone).format(timeFmt)
                val endStr = Instant.ofEpochMilli(item.session.endTimeMillis).atZone(zone).format(timeFmt)
                val modeStr = when (item.session.mode) {
                    SessionMode.STOPWATCH -> "正计时"
                    SessionMode.POMODORO -> "番茄钟"
                    SessionMode.MANUAL -> "补录"
                }

                canvas.drawText(item.subject.name, rowRect.left + 52f, rowRect.top + 52f, subNamePaint)

                val detailLine = buildString {
                    append("$startStr - $endStr · $modeStr")
                    if (item.session.note.isNotBlank()) {
                        append(" · ")
                        append(item.session.note.take(22))
                        if (item.session.note.length > 22) append("…")
                    }
                }
                canvas.drawText(detailLine, rowRect.left + 52f, rowRect.top + 90f, metaPaint)

                canvas.drawText(
                    DurationFormatter.formatHuman(item.session.durationSeconds),
                    rowRect.right - 28f,
                    rowRect.centerY() + 11f,
                    durPaint
                )

                y += perSessionHeight
            }
            y += 18f
        }

        // 7. Divider + Poetic FangSong Footer
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 2f
        }
        canvas.drawLine(contentLeft, y, contentRight, y, linePaint)
        y += 56f

        val centerX = WIDTH / 2f
        wrappedMainLines.forEach { line ->
            canvas.drawText(line, centerX, y, quotePaint)
            y += if (quote.translation != null) 40f else 48f
        }

        if (wrappedTransLines.isNotEmpty()) {
            y += 6f
            wrappedTransLines.forEach { line ->
                canvas.drawText(line, centerX, y, quoteTransPaint)
                y += 42f
            }
        }

        y += 10f
        canvas.drawText("—— ${quote.author}", centerX, y, authorPaint)

        return bitmap
    }

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        date: LocalDate
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "StudyLog_${date.format(DateTimeFormatter.BASIC_ISO_DATE)}_${System.currentTimeMillis() % 10000}.png"
            val resolver = context.contentResolver

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/StudyLog")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("无法创建相册图片文件")

            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    error("图片压缩保存失败")
                }
            } ?: error("无法写入相册输出流")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            }
            uri
        }
    }

    suspend fun createShareIntent(
        context: Context,
        bitmap: Bitmap,
        date: LocalDate
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "posters").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val outFile = File(dir, "StudyLog_${date.format(DateTimeFormatter.BASIC_ISO_DATE)}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private data class PosterPieSlice(
        val name: String,
        val colorInt: Int,
        val seconds: Long,
        val midAngleDeg: Float
    )

    private data class PosterPieCallout(
        val slice: PosterPieSlice,
        val anchorX: Float,
        val anchorY: Float,
        val elbowX: Float,
        val rawY: Float
    )

    private fun drawSubjectPieChart(
        canvas: Canvas,
        subjectTotals: List<Triple<String, Int, Long>>,
        totalSeconds: Long,
        contentLeft: Float,
        contentRight: Float,
        chartTop: Float,
        chartHeight: Float,
        isDarkStyle: Boolean,
        titleColor: Int,
        mutedColor: Int
    ) {
        val cx = (contentLeft + contentRight) / 2f
        val cy = chartTop + chartHeight / 2f
        val outerRadius = 114f
        val strokeW = 38f
        val ringRadius = outerRadius - strokeW / 2f
        val oval = RectF(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius)

        // Subtle outer halo + frosted inner disk
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDarkStyle) 0x16FFFFFF else 0x0C3B2A7A
        }
        canvas.drawCircle(cx, cy, outerRadius + 10f, haloPaint)

        val innerRadius = outerRadius - strokeW - 4f
        val centerFacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDarkStyle) 0xFF1D2338.toInt() else 0xFFF9F7FE.toInt()
        }
        canvas.drawCircle(cx, cy, innerRadius, centerFacePaint)

        val innerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = if (isDarkStyle) 0x26FFFFFF else 0x141A162B
        }
        canvas.drawCircle(cx, cy, innerRadius, innerRimPaint)

        // 1. Draw donut slices
        val gapDeg = if (subjectTotals.size > 1) 3.0f else 0f
        var cursorAngle = -90f
        val slices = mutableListOf<PosterPieSlice>()

        subjectTotals.forEach { (name, colorInt, secs) ->
            val ratio = (secs.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
            val rawSweep = ratio * 360f
            val drawSweep = if (subjectTotals.size == 1) 360f else (rawSweep - gapDeg).coerceAtLeast(2.4f)
            val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.BUTT
                color = colorInt
            }
            canvas.drawArc(oval, cursorAngle + gapDeg / 2f, drawSweep, false, slicePaint)
            slices += PosterPieSlice(
                name = name,
                colorInt = colorInt,
                seconds = secs,
                midAngleDeg = cursorAngle + rawSweep / 2f
            )
            cursorAngle += rawSweep
        }

        // 2. Center summary ("专注科目 / N 项")
        val centerTopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        val centerValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 34f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("专注科目", cx, cy - 8f, centerTopPaint)
        canvas.drawText("${subjectTotals.size} 项", cx, cy + 32f, centerValPaint)

        // 3. Direct-labeled callouts with anti-collision vertical relaxation
        val anchorRadius = outerRadius + 10f
        val elbowRadius = outerRadius + 28f
        val pendingLeft = mutableListOf<PosterPieCallout>()
        val pendingRight = mutableListOf<PosterPieCallout>()

        slices.forEach { slice ->
            val rad = slice.midAngleDeg * PI / 180.0
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val callout = PosterPieCallout(
                slice = slice,
                anchorX = cx + anchorRadius * cosA,
                anchorY = cy + anchorRadius * sinA,
                elbowX = cx + elbowRadius * cosA,
                rawY = cy + elbowRadius * sinA
            )
            if (cosA >= 0f) pendingRight += callout else pendingLeft += callout
        }

        val rightTextStartX = cx + outerRadius + 54f
        val leftTextEndX = cx - outerRadius - 54f
        val maxRightWidth = (contentRight - rightTextStartX).coerceAtLeast(100f)
        val maxLeftWidth = (leftTextEndX - contentLeft).coerceAtLeast(100f)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val durPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun drawSide(list: List<PosterPieCallout>, isRight: Boolean) {
            if (list.isEmpty()) return
            val sorted = list.sortedBy { it.rawY }
            val resolvedYs = resolveCalloutYPositions(
                desiredYs = sorted.map { it.rawY },
                minGap = 82f,
                minY = chartTop + 36f,
                maxY = chartTop + chartHeight - 36f
            )

            namePaint.textAlign = if (isRight) Paint.Align.LEFT else Paint.Align.RIGHT
            durPaint.textAlign = if (isRight) Paint.Align.LEFT else Paint.Align.RIGHT
            val textAnchorX = if (isRight) rightTextStartX else leftTextEndX
            val maxW = if (isRight) maxRightWidth else maxLeftWidth

            sorted.forEachIndexed { idx, c ->
                val targetY = resolvedYs[idx]
                val lineEndX = if (isRight) rightTextStartX - 14f else leftTextEndX + 14f
                val elbowXClamped = if (isRight) {
                    max(c.elbowX, c.anchorX + 8f).coerceAtMost(lineEndX - 14f)
                } else {
                    minOf(c.elbowX, c.anchorX - 8f).coerceAtLeast(lineEndX + 14f)
                }

                // Glowing rim dot + 2-segment leader polyline + endpoint dot
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = adjustAlpha(c.slice.colorInt, 0.28f)
                }
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = c.slice.colorInt
                }
                canvas.drawCircle(c.anchorX, c.anchorY, 9.5f, glowPaint)
                canvas.drawCircle(c.anchorX, c.anchorY, 5f, dotPaint)

                val leaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = adjustAlpha(c.slice.colorInt, 0.78f)
                }
                val leaderPath = Path().apply {
                    moveTo(c.anchorX, c.anchorY)
                    lineTo(elbowXClamped, targetY)
                    lineTo(lineEndX, targetY)
                }
                canvas.drawPath(leaderPath, leaderPaint)
                canvas.drawCircle(lineEndX, targetY, 3.8f, dotPaint)

                val displayName = ellipsizeText(c.slice.name, namePaint, maxW)
                val displayDur = ellipsizeText(DurationFormatter.formatHuman(c.slice.seconds), durPaint, maxW)
                durPaint.color = c.slice.colorInt

                canvas.drawText(displayName, textAnchorX, targetY - 4f, namePaint)
                canvas.drawText(displayDur, textAnchorX, targetY + 28f, durPaint)
            }
        }

        drawSide(pendingRight, isRight = true)
        drawSide(pendingLeft, isRight = false)
    }

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end) + ellipsis
    }

    private fun adjustAlpha(color: Int, factor: Float): Int {
        val alpha = (255 * factor).roundToInt().coerceIn(0, 255)
        return (alpha shl 24) or (color and 0x00FFFFFF)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            if (paint.measureText(paragraph) <= maxWidth) {
                result += paragraph
            } else {
                var current = StringBuilder()
                val tokens = if (paragraph.contains(' ')) paragraph.split(' ') else paragraph.map { it.toString() }
                val sep = if (paragraph.contains(' ')) " " else ""
                for (token in tokens) {
                    val candidate = if (current.isEmpty()) token else "${current}$sep$token"
                    if (paint.measureText(candidate) <= maxWidth) {
                        current = StringBuilder(candidate)
                    } else {
                        if (current.isNotEmpty()) result += current.toString()
                        current = StringBuilder(token)
                    }
                }
                if (current.isNotEmpty()) result += current.toString()
            }
        }
        return result
    }
}
