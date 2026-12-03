package com.edutrack.app.ui.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.edutrack.app.data.local.AcademicJourneyEntity
import com.edutrack.app.data.local.AchievementEntity
import com.edutrack.app.data.local.ChapterEntity
import com.edutrack.app.data.local.RevisionScheduleEntity
import com.edutrack.app.data.local.StudySessionEntity
import com.edutrack.app.data.local.SubjectEntity
import com.edutrack.app.data.local.TopicEntity
import com.edutrack.app.data.local.TopicStatus
import com.edutrack.app.data.repository.EduTrackRepository
import com.edutrack.app.data.syllabus.SubjectWithProgress
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class DailyActivityPoint(
    val dayShort: String,
    val dateLabel: String,
    val topicsCompleted: Int,
    val revisionsCompleted: Int
) {
    val totalActivity: Int get() = topicsCompleted + revisionsCompleted
}

data class WeeklyBucketPoint(
    val label: String,
    val topicsCompleted: Int,
    val revisionsCompleted: Int
) {
    val totalActivity: Int get() = topicsCompleted + revisionsCompleted
}

data class ConsistencyDayCell(
    val epochDay: Long,
    val activityCount: Int,
    val isToday: Boolean
)

data class HistoryLogItem(
    val epochDay: Long,
    val dateFormatted: String,
    val topicsCompleted: Int,
    val revisionsCompleted: Int
)

private data class StatsSyllabusGroup(
    val journey: AcademicJourneyEntity?,
    val subjects: List<SubjectEntity>,
    val chapters: List<ChapterEntity>,
    val topics: List<TopicEntity>
)

private data class StatsActivityGroup(
    val revisions: List<RevisionScheduleEntity>,
    val sessions: List<StudySessionEntity>,
    val achievements: List<AchievementEntity>
)

data class StatisticsUiState(
    val journey: AcademicJourneyEntity? = null,
    val overallFraction: Float = 0f,
    val overallPercent: Int = 0,
    val totalTopics: Int = 0,
    val completedTopics: Int = 0,
    val inProgressTopics: Int = 0,
    val revisionRequiredTopics: Int = 0,
    val notStartedTopics: Int = 0,
    val remainingTopics: Int = 0,
    val totalChapters: Int = 0,
    val completedChapters: Int = 0,
    val subjects: List<SubjectWithProgress> = emptyList(),
    val last7DaysActivity: List<DailyActivityPoint> = emptyList(),
    val weeklyTopicsTotal: Int = 0,
    val weeklyRevisionsTotal: Int = 0,
    val monthlyBuckets: List<WeeklyBucketPoint> = emptyList(),
    val monthlyTopicsTotal: Int = 0,
    val monthlyRevisionsTotal: Int = 0,
    val completedRevisionsTotal: Int = 0,
    val pendingRevisionsDue: Int = 0,
    val upcomingRevisionsTotal: Int = 0,
    val revisionCompletionPercent: Int = 0,
    val activeStudyDaysTotal: Int = 0,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val consistencyGrid28Days: List<ConsistencyDayCell> = emptyList(),
    val historicalLogs: List<HistoryLogItem> = emptyList()
)

class StatisticsViewModel(
    repository: EduTrackRepository,
    journeyId: Long
) : ViewModel() {

    private val syllabusGroupFlow = combine(
        repository.observeJourney(journeyId),
        repository.observeSubjects(journeyId),
        repository.observeChaptersForJourney(journeyId),
        repository.observeTopicsForJourney(journeyId)
    ) { journey, subjects, chapters, topics ->
        StatsSyllabusGroup(journey, subjects, chapters, topics)
    }

    private val activityGroupFlow = combine(
        repository.observeAllRevisions(journeyId),
        repository.observeStudySessions(journeyId),
        repository.observeAchievements(journeyId)
    ) { revisions, sessions, achievements ->
        StatsActivityGroup(revisions, sessions, achievements)
    }

    val uiState: StateFlow<StatisticsUiState> = combine(
        syllabusGroupFlow,
        activityGroupFlow
    ) { syl, act ->
        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        val dateFmt = DateTimeFormatter.ofPattern("dd MMM")
        val fullDateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy")

        val topicsByChapter = syl.topics.groupBy { it.chapterId }
        val chaptersBySubject = syl.chapters.groupBy { it.subjectId }

        val totalTopics = syl.topics.size
        val completedTopics = syl.topics.count { it.status == TopicStatus.COMPLETED }
        val inProgressTopics = syl.topics.count { it.status == TopicStatus.IN_PROGRESS }
        val revisionRequiredTopics = syl.topics.count { it.status == TopicStatus.REVISION_REQUIRED }
        val notStartedTopics = syl.topics.count { it.status == TopicStatus.NOT_STARTED }
        val remainingTopics = (totalTopics - completedTopics).coerceAtLeast(0)
        val overallFraction = if (totalTopics > 0) completedTopics.toFloat() / totalTopics else 0f
        val overallPercent = (overallFraction * 100).toInt()

        val completedChapters = syl.chapters.count { ch ->
            val list = topicsByChapter[ch.id].orEmpty()
            list.isNotEmpty() && list.all { it.status == TopicStatus.COMPLETED }
        }

        val subjectsWithProgress = syl.subjects.map { sub ->
            val subChapters = chaptersBySubject[sub.id].orEmpty()
            val subTopics = subChapters.flatMap { topicsByChapter[it.id].orEmpty() }
            val subDoneTopics = subTopics.count { it.status == TopicStatus.COMPLETED }
            val subDoneChapters = subChapters.count { ch ->
                val list = topicsByChapter[ch.id].orEmpty()
                list.isNotEmpty() && list.all { it.status == TopicStatus.COMPLETED }
            }
            SubjectWithProgress(
                subject = sub,
                totalChapters = subChapters.size,
                completedChapters = subDoneChapters,
                totalTopics = subTopics.size,
                completedTopics = subDoneTopics
            )
        }

        // Real session map by epochDay
        val sessionByDay = act.sessions.associateBy { it.epochDay }

        // Last 7 days daily breakdown
        val last7Days = (6 downTo 0).map { daysAgo ->
            val d = today.minusDays(daysAgo.toLong())
            val s = sessionByDay[d.toEpochDay()]
            DailyActivityPoint(
                dayShort = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                dateLabel = d.format(dateFmt),
                topicsCompleted = s?.topicsCompletedCount ?: 0,
                revisionsCompleted = s?.revisionsCompletedCount ?: 0
            )
        }

        val weeklyTopicsTotal = last7Days.sumOf { it.topicsCompleted }
        val weeklyRevisionsTotal = last7Days.sumOf { it.revisionsCompleted }

        // Last 4 weeks (28 days) bucketed by week
        val monthlyBuckets = (3 downTo 0).map { weekOffset ->
            val startDay = todayEpoch - ((weekOffset + 1) * 7L) + 1L
            val endDay = todayEpoch - (weekOffset * 7L)
            val weekSessions = act.sessions.filter { it.epochDay in startDay..endDay }
            val label = when (weekOffset) {
                0 -> "This Wk"
                1 -> "Last Wk"
                else -> "${weekOffset}w Ago"
            }
            WeeklyBucketPoint(
                label = label,
                topicsCompleted = weekSessions.sumOf { it.topicsCompletedCount },
                revisionsCompleted = weekSessions.sumOf { it.revisionsCompletedCount }
            )
        }

        val last30Start = todayEpoch - 29L
        val last30Sessions = act.sessions.filter { it.epochDay in last30Start..todayEpoch }
        val monthlyTopicsTotal = last30Sessions.sumOf { it.topicsCompletedCount }
        val monthlyRevisionsTotal = last30Sessions.sumOf { it.revisionsCompletedCount }

        // Revision stats
        val completedRevs = act.revisions.count { it.isCompleted }
        val pendingDue = act.revisions.count { !it.isCompleted && it.dueEpochDay <= todayEpoch }
        val upcomingRevs = act.revisions.count { !it.isCompleted && it.dueEpochDay > todayEpoch }
        val revCompletionPct = if (act.revisions.isNotEmpty()) {
            ((completedRevs * 100f) / act.revisions.size).toInt()
        } else 0

        // Consistency & Streaks
        val activeDays = act.sessions
            .filter { it.topicsCompletedCount > 0 || it.revisionsCompletedCount > 0 }
            .map { it.epochDay }
            .toSet()

        val currentStreak = computeCurrentStreak(activeDays, todayEpoch)
        val bestStreak = computeBestStreak(activeDays)

        val grid28 = (27 downTo 0).map { daysAgo ->
            val epoch = todayEpoch - daysAgo
            val s = sessionByDay[epoch]
            val count = (s?.topicsCompletedCount ?: 0) + (s?.revisionsCompletedCount ?: 0)
            ConsistencyDayCell(
                epochDay = epoch,
                activityCount = count,
                isToday = epoch == todayEpoch
            )
        }

        val history = act.sessions
            .filter { it.topicsCompletedCount > 0 || it.revisionsCompletedCount > 0 }
            .sortedByDescending { it.epochDay }
            .take(15)
            .map { s ->
                HistoryLogItem(
                    epochDay = s.epochDay,
                    dateFormatted = LocalDate.ofEpochDay(s.epochDay).format(fullDateFmt),
                    topicsCompleted = s.topicsCompletedCount,
                    revisionsCompleted = s.revisionsCompletedCount
                )
            }

        StatisticsUiState(
            journey = syl.journey,
            overallFraction = overallFraction,
            overallPercent = overallPercent,
            totalTopics = totalTopics,
            completedTopics = completedTopics,
            inProgressTopics = inProgressTopics,
            revisionRequiredTopics = revisionRequiredTopics,
            notStartedTopics = notStartedTopics,
            remainingTopics = remainingTopics,
            totalChapters = syl.chapters.size,
            completedChapters = completedChapters,
            subjects = subjectsWithProgress,
            last7DaysActivity = last7Days,
            weeklyTopicsTotal = weeklyTopicsTotal,
            weeklyRevisionsTotal = weeklyRevisionsTotal,
            monthlyBuckets = monthlyBuckets,
            monthlyTopicsTotal = monthlyTopicsTotal,
            monthlyRevisionsTotal = monthlyRevisionsTotal,
            completedRevisionsTotal = completedRevs,
            pendingRevisionsDue = pendingDue,
            upcomingRevisionsTotal = upcomingRevs,
            revisionCompletionPercent = revCompletionPct,
            activeStudyDaysTotal = activeDays.size,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            consistencyGrid28Days = grid28,
            historicalLogs = history
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StatisticsUiState()
    )

    private fun computeCurrentStreak(activeDays: Set<Long>, todayEpoch: Long): Int {
        if (activeDays.isEmpty()) return 0
        var cursor = if (todayEpoch in activeDays) todayEpoch else todayEpoch - 1
        var streak = 0
        while (cursor in activeDays) {
            streak++
            cursor--
        }
        return streak
    }

    private fun computeBestStreak(activeDays: Set<Long>): Int {
        if (activeDays.isEmpty()) return 0
        val sorted = activeDays.sorted()
        var best = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] == sorted[i - 1] + 1L) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }
        return best
    }

    companion object {
        fun factory(repository: EduTrackRepository, journeyId: Long): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StatisticsViewModel(repository, journeyId) as T
                }
            }
    }
}
