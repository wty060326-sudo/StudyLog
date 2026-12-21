package com.studylog.app.domain.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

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
        val breakdownHeight = if (subjectTotals.isNotEmpty() && data.totalSeconds > 0L) 126f else 0f
        val sessionsBlockHeight = if (sortedSessions.isEmpty()) 176f else sortedSessions.size * perSessionHeight + 18f
        val mainQuoteHeight = wrappedMainLines.size * (if (quote.translation != null) 40f else 48f)
        val transQuoteHeight = if (wrappedTransLines.isNotEmpty()) 6f + wrappedTransLines.size * 42f else 0f
        val quoteBlockHeight = 56f + mainQuoteHeight + transQuoteHeight + 22f

        val contentEndY = cardOuterVerticalMargin + cardInnerPaddingY +
            96f + 42f + 236f + 42f +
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

        // 3. Top Brand Tag & Streak Pill
        val brandPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = adjustAlpha(data.primaryColorArgb, 0.14f)
        }
        val brandTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = data.primaryColorArgb
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val brandLabel = "学迹 · 每日学习总结"
        val brandW = brandTextPaint.measureText(brandLabel)
        canvas.drawRoundRect(RectF(contentLeft, y, contentLeft + brandW + 44f, y + 52f), 26f, 26f, brandPillPaint)
        canvas.drawText(brandLabel, contentLeft + 22f, y + 36f, brandTextPaint)

        if (data.streakDays > 0) {
            val streakLabel = "连续打卡 ${data.streakDays} 天"
            val streakW = brandTextPaint.measureText(streakLabel)
            val sLeft = contentRight - streakW - 44f
            canvas.drawRoundRect(RectF(sLeft, y, contentRight, y + 52f), 26f, 26f, brandPillPaint)
            canvas.drawText(streakLabel, sLeft + 22f, y + 36f, brandTextPaint)
        }

        y += 96f

        // Date Title
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(data.date.format(dateFmt), contentLeft, y, datePaint)

        y += 42f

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

        y = heroRect.bottom + 42f

        // 5. Subject Proportion Stacked Bar (if sessions exist)
        if (subjectTotals.isNotEmpty() && data.totalSeconds > 0L) {
            val barTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("科目时间分布", contentLeft, y, barTitlePaint)
            y += 22f

            val barHeight = 20f
            val barRect = RectF(contentLeft, y, contentRight, y + barHeight)
            val clipPath = android.graphics.Path().apply {
                addRoundRect(barRect, 10f, 10f, android.graphics.Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)
            var cursorX = contentLeft
            subjectTotals.forEachIndexed { idx, (_, colorInt, secs) ->
                val w = if (idx == subjectTotals.lastIndex) {
                    (contentRight - cursorX).coerceAtLeast(0f)
                } else {
                    (secs.toFloat() / data.totalSeconds.toFloat()) * contentWidth
                }
                val segPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorInt }
                canvas.drawRect(cursorX, y, cursorX + w, y + barHeight, segPaint)
                cursorX += w + 4f
            }
            canvas.restore()

            y += barHeight + 34f
            // Compact inline subject chips row (up to 4 top subjects)
            val chipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bodyColor
                textSize = 24f
            }
            var chipX = contentLeft
            subjectTotals.take(4).forEach { (name, colorInt, secs) ->
                val text = "$name ${DurationFormatter.formatHuman(secs)}"
                val textW = chipTextPaint.measureText(text)
                if (chipX + 26f + textW <= contentRight) {
                    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorInt }
                    canvas.drawCircle(chipX + 8f, y - 8f, 8f, dotPaint)
                    canvas.drawText(text, chipX + 24f, y, chipTextPaint)
                    chipX += 24f + textW + 28f
                }
            }
            y += 50f
        }

        // 6. Completed Study Content Timeline
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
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
