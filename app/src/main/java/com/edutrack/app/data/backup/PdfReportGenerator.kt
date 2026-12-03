package com.edutrack.app.data.backup

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.edutrack.app.data.local.EduTrackDao
import com.edutrack.app.data.local.TopicStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 34f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2)

    suspend fun exportJourneyReportToUri(
        context: Context,
        uri: Uri,
        dao: EduTrackDao,
        journeyId: Long,
        studentName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val journey = dao.getJourneyById(journeyId)
                ?: error("No active academic journey found.")
            val subjects = dao.getSubjectsForJourneySync(journeyId).filter { !it.isArchived }
            val chapters = dao.getChaptersForJourneySync(journeyId)
            val topics = dao.getTopicsForJourneySync(journeyId)
            val revisions = dao.getAllRevisionsForJourneySync(journeyId)
            val sessions = dao.getStudySessionsSync(journeyId)
            val achievements = dao.getAchievementsSync(journeyId)

            val topicsByChapter = topics.groupBy { it.chapterId }
            val chaptersBySubject = chapters.groupBy { it.subjectId }

            val totalTopics = topics.size
            val completedTopics = topics.count { it.status == TopicStatus.COMPLETED }
            val inProgressTopics = topics.count { it.status == TopicStatus.IN_PROGRESS }
            val revisionTopics = topics.count { it.status == TopicStatus.REVISION_REQUIRED }
            val remainingTopics = (totalTopics - completedTopics).coerceAtLeast(0)
            val overallPercent = if (totalTopics > 0) ((completedTopics * 100f) / totalTopics).toInt() else 0

            val completedChapters = chapters.count { ch ->
                val list = topicsByChapter[ch.id].orEmpty()
                list.isNotEmpty() && list.all { it.status == TopicStatus.COMPLETED }
            }
            val completedRevisions = revisions.count { it.isCompleted }
            val activeStudyDays = sessions.count { it.topicsCompletedCount > 0 || it.revisionsCompletedCount > 0 }
            val unlockedBadges = achievements.count { it.unlockedAtMillis != null }
            val dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy"))

            // Colors
            val navyBg = Color.parseColor("#0F172A")
            val slateCard = Color.parseColor("#F8FAFC")
            val zebraBg = Color.parseColor("#F1F5F9")
            val borderLight = Color.parseColor("#E2E8F0")
            val bluePrimary = Color.parseColor("#2563EB")
            val blueBright = Color.parseColor("#3B82F6")
            val blueSoft = Color.parseColor("#DBEAFE")
            val greenMain = Color.parseColor("#16A34A")
            val greenSoft = Color.parseColor("#DCFCE7")
            val amberMain = Color.parseColor("#D97706")
            val amberSoft = Color.parseColor("#FEF3C7")
            val textDark = Color.parseColor("#0F172A")
            val textBody = Color.parseColor("#334155")
            val textMuted = Color.parseColor("#64748B")

            // Paints
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = borderLight
            }
            val heroBrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#93C5FD")
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.12f
            }
            val heroTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val heroSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 10.5f
            }
            val sectionHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bluePrimary
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.06f
            }
            val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textDark
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textMuted
                textSize = 8.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val cardTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textDark
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textBody
                textSize = 9.5f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textMuted
                textSize = 8.5f
            }
            val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 8.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bluePrimary
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textMuted
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val document = PdfDocument()
            try {
                var pageNumber = 1
                var page = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                var canvas = page.canvas
                var y = 0f

                fun drawFooter(pageNum: Int) {
                    val footY = PAGE_HEIGHT - 30f
                    strokePaint.color = borderLight
                    canvas.drawLine(MARGIN, footY - 12f, PAGE_WIDTH - MARGIN, footY - 12f, strokePaint)
                    canvas.drawText(
                        "EduTrack Offline Report • Verify chapters with your official textbook • Shahalam Laskar",
                        MARGIN,
                        footY,
                        mutedPaint
                    )
                    val pPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
                    canvas.drawText("Page $pageNum", PAGE_WIDTH - MARGIN, footY, pPaint)
                }

                fun ensureSpace(neededHeight: Float) {
                    if (y + neededHeight > PAGE_HEIGHT - 54f) {
                        drawFooter(pageNumber)
                        document.finishPage(page)
                        pageNumber++
                        page = document.startPage(
                            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                        )
                        canvas = page.canvas

                        // Slim continuation top banner
                        fillPaint.color = navyBg
                        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 36f, fillPaint)
                        fillPaint.color = blueBright
                        canvas.drawRect(0f, 36f, PAGE_WIDTH.toFloat(), 39f, fillPaint)
                        val contPaint = Paint(heroSubPaint).apply { color = Color.WHITE; textSize = 9.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                        canvas.drawText("EDUTRACK  •  ${journey.title}", MARGIN, 23f, contPaint)
                        val dateRight = Paint(heroSubPaint).apply { textAlign = Paint.Align.RIGHT; textSize = 9f }
                        canvas.drawText(dateStr, PAGE_WIDTH - MARGIN, 23f, dateRight)
                        y = 58f
                    }
                }

                fun drawProgressBar(x: Float, top: Float, width: Float, height: Float, pct: Int) {
                    fillPaint.color = borderLight
                    canvas.drawRoundRect(RectF(x, top, x + width, top + height), height / 2f, height / 2f, fillPaint)
                    val fillW = (width * (pct.coerceIn(0, 100) / 100f))
                    if (fillW > 0f) {
                        fillPaint.color = if (pct >= 100) greenMain else blueBright
                        canvas.drawRoundRect(RectF(x, top, x + fillW.coerceAtLeast(height), top + height), height / 2f, height / 2f, fillPaint)
                    }
                }

                fun drawPill(x: Float, top: Float, text: String, bgColor: Int, fgColor: Int): Float {
                    pillTextPaint.color = fgColor
                    val tw = pillTextPaint.measureText(text)
                    val pillW = tw + 14f
                    val pillH = 16f
                    fillPaint.color = bgColor
                    canvas.drawRoundRect(RectF(x, top, x + pillW, top + pillH), 8f, 8f, fillPaint)
                    canvas.drawText(text, x + 7f, top + 11f, pillTextPaint)
                    return pillW
                }

                // === PAGE 1 HERO HEADER BANNER ===
                fillPaint.color = navyBg
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 116f, fillPaint)
                fillPaint.color = blueBright
                canvas.drawRect(0f, 116f, PAGE_WIDTH.toFloat(), 120f, fillPaint)

                canvas.drawText("EDUTRACK • ACADEMIC PROGRESS REPORT", MARGIN, 32f, heroBrandPaint)
                canvas.drawText(
                    if (journey.title.length > 44) journey.title.take(41) + "..." else journey.title,
                    MARGIN,
                    58f,
                    heroTitlePaint
                )
                val studentLine = buildString {
                    if (studentName.isNotBlank()) append("Student: $studentName   •   ")
                    append("Session: ${journey.academicSession}   •   Generated: $dateStr")
                }
                canvas.drawText(studentLine, MARGIN, 80f, heroSubPaint)
                canvas.drawText("\"Every chapter brings you closer.\"", MARGIN, 99f, Paint(heroSubPaint).apply {
                    color = Color.parseColor("#93C5FD")
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                })

                // Overall % badge inside top-right of banner
                val badgeRect = RectF(PAGE_WIDTH - MARGIN - 86f, 24f, PAGE_WIDTH - MARGIN, 92f)
                fillPaint.color = Color.parseColor("#1E293B")
                canvas.drawRoundRect(badgeRect, 12f, 12f, fillPaint)
                strokePaint.color = blueBright
                canvas.drawRoundRect(badgeRect, 12f, 12f, strokePaint)
                strokePaint.color = borderLight
                val bigPctPaint = Paint(heroTitlePaint).apply {
                    textSize = 22f
                    textAlign = Paint.Align.CENTER
                    color = if (overallPercent == 100) Color.parseColor("#4ADE80") else Color.parseColor("#60A5FA")
                }
                canvas.drawText("$overallPercent%", badgeRect.centerX(), 58f, bigPctPaint)
                val smallLblPaint = Paint(heroSubPaint).apply { textSize = 8.5f; textAlign = Paint.Align.CENTER }
                canvas.drawText("COMPLETE", badgeRect.centerX(), 76f, smallLblPaint)

                y = 140f

                // === 4 KPI METRIC CARDS ===
                val cardGap = 10f
                val kpiWidth = (CONTENT_WIDTH - cardGap * 3) / 4f
                val kpiHeight = 60f
                val kpis = listOf(
                    Triple("$completedTopics / $totalTopics", "TOPICS DONE", bluePrimary),
                    Triple("$completedChapters / ${chapters.size}", "CHAPTERS DONE", greenMain),
                    Triple("$completedRevisions", "REVISIONS DONE", amberMain),
                    Triple("$unlockedBadges / ${achievements.size}", "BADGES • ${activeStudyDays}d", bluePrimary)
                )
                kpis.forEachIndexed { idx, (value, label, accent) ->
                    val left = MARGIN + idx * (kpiWidth + cardGap)
                    val rect = RectF(left, y, left + kpiWidth, y + kpiHeight)
                    fillPaint.color = slateCard
                    canvas.drawRoundRect(rect, 10f, 10f, fillPaint)
                    canvas.drawRoundRect(rect, 10f, 10f, strokePaint)
                    // Left accent bar
                    fillPaint.color = accent
                    canvas.drawRoundRect(RectF(left + 6f, y + 12f, left + 9.5f, y + kpiHeight - 12f), 2f, 2f, fillPaint)
                    kpiValuePaint.color = textDark
                    canvas.drawText(value, left + 16f, y + 30f, kpiValuePaint)
                    canvas.drawText(label, left + 16f, y + 46f, kpiLabelPaint)
                }
                y += kpiHeight + 16f

                // === OVERALL PROGRESS CARD ===
                val progCardRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f)
                fillPaint.color = Color.WHITE
                canvas.drawRoundRect(progCardRect, 10f, 10f, fillPaint)
                canvas.drawRoundRect(progCardRect, 10f, 10f, strokePaint)

                canvas.drawText("Overall Syllabus Progress", MARGIN + 14f, y + 20f, cardTitlePaint)
                canvas.drawText("$remainingTopics topics remaining", PAGE_WIDTH - MARGIN - 14f, y + 20f, Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT })
                drawProgressBar(MARGIN + 14f, y + 29f, CONTENT_WIDTH - 28f, 9f, overallPercent)

                var pillX = MARGIN + 14f
                pillX += drawPill(pillX, y + 44f, "Done: $completedTopics", greenSoft, greenMain) + 8f
                pillX += drawPill(pillX, y + 44f, "Active: $inProgressTopics", blueSoft, bluePrimary) + 8f
                pillX += drawPill(pillX, y + 44f, "Revision: $revisionTopics", amberSoft, amberMain) + 8f
                drawPill(pillX, y + 44f, "Pending: ${(totalTopics - completedTopics - inProgressTopics - revisionTopics).coerceAtLeast(0)}", zebraBg, textMuted)

                y += 84f

                // === SUBJECT-WISE BREAKDOWN CARDS ===
                canvas.drawText("SUBJECT-WISE BREAKDOWN", MARGIN, y, sectionHeaderPaint)
                y += 12f

                subjects.forEach { subject ->
                    ensureSpace(50f)
                    val subChapters = chaptersBySubject[subject.id].orEmpty()
                    val subTopics = subChapters.flatMap { topicsByChapter[it.id].orEmpty() }
                    val subDone = subTopics.count { it.status == TopicStatus.COMPLETED }
                    val subChDone = subChapters.count { ch ->
                        val list = topicsByChapter[ch.id].orEmpty()
                        list.isNotEmpty() && list.all { it.status == TopicStatus.COMPLETED }
                    }
                    val subPct = if (subTopics.isNotEmpty()) ((subDone * 100f) / subTopics.size).toInt() else 0

                    val cardRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 42f)
                    fillPaint.color = slateCard
                    canvas.drawRoundRect(cardRect, 8f, 8f, fillPaint)
                    canvas.drawRoundRect(cardRect, 8f, 8f, strokePaint)

                    canvas.drawText(subject.name, MARGIN + 12f, y + 17f, cardTitlePaint)
                    val subMeta = "$subPct%  •  $subChDone/${subChapters.size} ch  •  $subDone/${subTopics.size} topics"
                    rightBoldPaint.color = if (subPct == 100) greenMain else bluePrimary
                    canvas.drawText(subMeta, PAGE_WIDTH - MARGIN - 12f, y + 17f, rightBoldPaint)

                    drawProgressBar(MARGIN + 12f, y + 26f, CONTENT_WIDTH - 24f, 7f, subPct)
                    y += 48f
                }

                y += 8f

                // === DETAILED CHAPTER TABLES ===
                ensureSpace(44f)
                canvas.drawText("CHAPTER-WISE PROGRESS TABLE", MARGIN, y, sectionHeaderPaint)
                y += 14f

                subjects.forEach { subject ->
                    ensureSpace(52f)
                    // Subject sub-header strip
                    fillPaint.color = navyBg
                    canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f), 6f, 6f, fillPaint)
                    val whiteBold = Paint(cardTitlePaint).apply { color = Color.WHITE; textSize = 10f }
                    canvas.drawText(subject.name, MARGIN + 10f, y + 14.5f, whiteBold)
                    y += 26f

                    // Column headers
                    canvas.drawText("CHAPTER", MARGIN + 8f, y + 10f, tableHeaderPaint)
                    canvas.drawText("TOPICS", MARGIN + 330f, y + 10f, tableHeaderPaint)
                    canvas.drawText("PROGRESS", MARGIN + 392f, y + 10f, tableHeaderPaint)
                    canvas.drawText("STATUS", PAGE_WIDTH - MARGIN - 42f, y + 10f, tableHeaderPaint)
                    y += 15f
                    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
                    y += 2f

                    val subChapters = chaptersBySubject[subject.id].orEmpty()
                    subChapters.forEachIndexed { rowIdx, ch ->
                        ensureSpace(22f)
                        val chTopics = topicsByChapter[ch.id].orEmpty()
                        val chDone = chTopics.count { it.status == TopicStatus.COMPLETED }
                        val chActive = chTopics.count { it.status == TopicStatus.IN_PROGRESS }
                        val chPct = if (chTopics.isNotEmpty()) ((chDone * 100f) / chTopics.size).toInt() else 0

                        val rowRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f)
                        if (rowIdx % 2 == 1) {
                            fillPaint.color = zebraBg
                            canvas.drawRect(rowRect, fillPaint)
                        }

                        val truncated = if (ch.title.length > 48) ch.title.take(45) + "..." else ch.title
                        canvas.drawText("${rowIdx + 1}. $truncated", MARGIN + 8f, y + 13.5f, bodyPaint)
                        canvas.drawText("$chDone/${chTopics.size}", MARGIN + 332f, y + 13.5f, mutedPaint)

                        drawProgressBar(MARGIN + 382f, y + 7f, 62f, 6f, chPct)
                        canvas.drawText("$chPct%", MARGIN + 450f, y + 13.5f, mutedPaint)

                        val (stLabel, stBg, stFg) = when {
                            chTopics.isNotEmpty() && chDone == chTopics.size -> Triple("Done", greenSoft, greenMain)
                            chDone > 0 || chActive > 0 -> Triple("Active", blueSoft, bluePrimary)
                            else -> Triple("Todo", borderLight, textMuted)
                        }
                        drawPill(PAGE_WIDTH - MARGIN - 46f, y + 2f, stLabel, stBg, stFg)

                        y += 20f
                    }
                    y += 12f
                }

                drawFooter(pageNumber)
                document.finishPage(page)

                context.contentResolver.openOutputStream(uri)?.use { out ->
                    document.writeTo(out)
                    out.flush()
                } ?: error("Unable to open PDF destination file.")
            } finally {
                document.close()
            }
        }
    }
}
