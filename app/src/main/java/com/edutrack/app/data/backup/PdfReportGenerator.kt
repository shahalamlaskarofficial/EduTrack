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
    private const val MARGIN = 40f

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

            val document = PdfDocument()
            try {
                var pageNumber = 1
                var page = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                var canvas = page.canvas
                var y = MARGIN

                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#0F172A")
                    textSize = 20f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1D4ED8")
                    textSize = 13f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#0F172A")
                    textSize = 11f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#334155")
                    textSize = 10.5f
                }
                val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#64748B")
                    textSize = 9.5f
                }
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#CBD5E1")
                    strokeWidth = 1f
                }
                val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#E2E8F0")
                }
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#3B82F6")
                }
                val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#16A34A")
                }

                fun ensureSpace(neededHeight: Float) {
                    if (y + neededHeight > PAGE_HEIGHT - 55f) {
                        canvas.drawText(
                            "EduTrack Offline Academic Report • Page $pageNumber",
                            MARGIN,
                            PAGE_HEIGHT - 22f,
                            mutedPaint
                        )
                        document.finishPage(page)
                        pageNumber++
                        page = document.startPage(
                            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                        )
                        canvas = page.canvas
                        y = MARGIN
                    }
                }

                // Header
                canvas.drawText("EduTrack — Academic Progress Report", MARGIN, y + 18f, titlePaint)
                y += 28f
                val dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                val studentPart = if (studentName.isNotBlank()) "Student: $studentName  •  " else ""
                canvas.drawText("${studentPart}Generated: $dateStr", MARGIN, y + 10f, mutedPaint)
                y += 18f
                canvas.drawText(
                    "Journey: ${journey.title} (${journey.academicSession})",
                    MARGIN,
                    y + 12f,
                    bodyBoldPaint
                )
                y += 22f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 18f

                // Overall Summary
                canvas.drawText("OVERALL SUMMARY", MARGIN, y, sectionPaint)
                y += 16f
                canvas.drawText(
                    "Overall Completion: $overallPercent%   ($completedTopics / $totalTopics topics completed, $remainingTopics remaining)",
                    MARGIN,
                    y,
                    bodyBoldPaint
                )
                y += 14f
                val barWidth = PAGE_WIDTH - (MARGIN * 2)
                canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + barWidth, y + 8f), 4f, 4f, trackPaint)
                val fillW = (barWidth * (overallPercent / 100f)).coerceAtLeast(0f)
                if (fillW > 0f) {
                    canvas.drawRoundRect(
                        RectF(MARGIN, y, MARGIN + fillW, y + 8f),
                        4f,
                        4f,
                        if (overallPercent == 100) greenPaint else barPaint
                    )
                }
                y += 22f
                canvas.drawText(
                    "Chapters Completed: $completedChapters / ${chapters.size}   •   In Progress: $inProgressTopics   •   Revision Needed: $revisionTopics",
                    MARGIN,
                    y,
                    bodyPaint
                )
                y += 16f
                canvas.drawText(
                    "Revisions Completed: $completedRevisions   •   Active Study Days: $activeStudyDays   •   Achievements Unlocked: $unlockedBadges / ${achievements.size}",
                    MARGIN,
                    y,
                    bodyPaint
                )
                y += 26f

                // Subject Breakdown
                canvas.drawText("SUBJECT-WISE PROGRESS", MARGIN, y, sectionPaint)
                y += 18f

                subjects.forEach { subject ->
                    ensureSpace(46f)
                    val subChapters = chaptersBySubject[subject.id].orEmpty()
                    val subTopics = subChapters.flatMap { topicsByChapter[it.id].orEmpty() }
                    val subDone = subTopics.count { it.status == TopicStatus.COMPLETED }
                    val subChDone = subChapters.count { ch ->
                        val list = topicsByChapter[ch.id].orEmpty()
                        list.isNotEmpty() && list.all { it.status == TopicStatus.COMPLETED }
                    }
                    val subPct = if (subTopics.isNotEmpty()) ((subDone * 100f) / subTopics.size).toInt() else 0

                    canvas.drawText(
                        "${subject.name} — $subPct%  ($subChDone/${subChapters.size} chapters, $subDone/${subTopics.size} topics)",
                        MARGIN,
                        y,
                        bodyBoldPaint
                    )
                    y += 8f
                    canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + barWidth, y + 6f), 3f, 3f, trackPaint)
                    val subFill = barWidth * (subPct / 100f)
                    if (subFill > 0f) {
                        canvas.drawRoundRect(
                            RectF(MARGIN, y, MARGIN + subFill, y + 6f),
                            3f,
                            3f,
                            if (subPct == 100) greenPaint else barPaint
                        )
                    }
                    y += 22f
                }

                // Detailed Chapter Breakdown
                y += 6f
                ensureSpace(30f)
                canvas.drawText("CHAPTER-WISE STATUS", MARGIN, y, sectionPaint)
                y += 16f

                subjects.forEach { subject ->
                    ensureSpace(28f)
                    canvas.drawText(subject.name, MARGIN, y, bodyBoldPaint)
                    y += 14f
                    val subChapters = chaptersBySubject[subject.id].orEmpty()
                    subChapters.forEach { ch ->
                        ensureSpace(16f)
                        val chTopics = topicsByChapter[ch.id].orEmpty()
                        val chDone = chTopics.count { it.status == TopicStatus.COMPLETED }
                        val chPct = if (chTopics.isNotEmpty()) ((chDone * 100f) / chTopics.size).toInt() else 0
                        val truncatedTitle = if (ch.title.length > 56) ch.title.take(53) + "..." else ch.title
                        canvas.drawText("• $truncatedTitle", MARGIN + 8f, y, bodyPaint)
                        canvas.drawText("$chDone/${chTopics.size} ($chPct%)", PAGE_WIDTH - MARGIN - 85f, y, mutedPaint)
                        y += 14f
                    }
                    y += 8f
                }

                // Footer on final page
                canvas.drawText(
                    "Generated offline by EduTrack • Every chapter brings you closer. • Page $pageNumber",
                    MARGIN,
                    PAGE_HEIGHT - 22f,
                    mutedPaint
                )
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
