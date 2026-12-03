package com.edutrack.app.ui.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.edutrack.app.data.local.ChapterEntity
import com.edutrack.app.data.local.ExamCountdownEntity
import com.edutrack.app.data.local.RevisionScheduleEntity
import com.edutrack.app.data.local.StudyTaskEntity
import com.edutrack.app.data.local.SubjectEntity
import com.edutrack.app.data.local.TopicEntity
import com.edutrack.app.data.local.TopicStatus
import com.edutrack.app.data.repository.EduTrackRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class PlannerSection(val label: String) {
    PLANNER("Planner"),
    REVISION("Revision"),
    EXAMS("Countdowns")
}

data class TopicOptionItem(
    val topic: TopicEntity,
    val subjectName: String,
    val chapterTitle: String
)

data class TaskDisplayItem(
    val task: StudyTaskEntity,
    val linkedTopicLabel: String?
)

data class RevisionDisplayItem(
    val revision: RevisionScheduleEntity,
    val topicTitle: String,
    val subjectName: String,
    val chapterTitle: String,
    val daysFromToday: Long
)

data class ExamCountdownDisplay(
    val entity: ExamCountdownEntity,
    val daysRemaining: Long,
    val overallPercent: Int,
    val chaptersRemaining: Int,
    val pendingRevisions: Int
)

private data class PlannerControlState(
    val section: PlannerSection = PlannerSection.PLANNER,
    val selectedDateEpochDay: Long = LocalDate.now().toEpochDay(),
    val isCalendarMode: Boolean = true,
    val showPastTasks: Boolean = false
)

private data class SyllabusPart(
    val subjects: List<SubjectEntity>,
    val chapters: List<ChapterEntity>,
    val topics: List<TopicEntity>
)

private data class SchedulePart(
    val tasks: List<StudyTaskEntity>,
    val revisions: List<RevisionScheduleEntity>,
    val exams: List<ExamCountdownEntity>
)

data class PlannerUiState(
    val section: PlannerSection = PlannerSection.PLANNER,
    val selectedDateEpochDay: Long = LocalDate.now().toEpochDay(),
    val isCalendarMode: Boolean = true,
    val showPastTasks: Boolean = false,
    val dailyTasksForSelectedDate: List<TaskDisplayItem> = emptyList(),
    val allUpcomingTasks: List<TaskDisplayItem> = emptyList(),
    val weeklyGoals: List<TaskDisplayItem> = emptyList(),
    val pastTasks: List<TaskDisplayItem> = emptyList(),
    val revisionsDueToday: List<RevisionDisplayItem> = emptyList(),
    val upcomingRevisions: List<RevisionDisplayItem> = emptyList(),
    val completedRevisions: List<RevisionDisplayItem> = emptyList(),
    val practiceRequiredTopics: List<TopicOptionItem> = emptyList(),
    val completedTopicsForRevision: List<TopicOptionItem> = emptyList(),
    val allTopicOptions: List<TopicOptionItem> = emptyList(),
    val examCountdowns: List<ExamCountdownDisplay> = emptyList()
)

class PlannerViewModel(
    private val repository: EduTrackRepository,
    private val journeyId: Long
) : ViewModel() {

    private val controlState = MutableStateFlow(PlannerControlState())

    private val syllabusPartFlow = combine(
        repository.observeSubjects(journeyId),
        repository.observeChaptersForJourney(journeyId),
        repository.observeTopicsForJourney(journeyId)
    ) { subjects, chapters, topics ->
        SyllabusPart(subjects, chapters, topics)
    }

    private val schedulePartFlow = combine(
        repository.observeAllTasks(journeyId),
        repository.observeAllRevisions(journeyId),
        repository.observeExamCountdowns(journeyId)
    ) { tasks, revisions, exams ->
        SchedulePart(tasks, revisions, exams)
    }

    val uiState: StateFlow<PlannerUiState> = combine(
        syllabusPartFlow,
        schedulePartFlow,
        controlState
    ) { syl, sched, ctrl ->
        val today = LocalDate.now().toEpochDay()
        val subjectMap = syl.subjects.associateBy { it.id }
        val chapterMap = syl.chapters.associateBy { it.id }
        val topicMap = syl.topics.associateBy { it.id }

        val allTopicOptions = syl.topics.mapNotNull { topic ->
            val ch = chapterMap[topic.chapterId] ?: return@mapNotNull null
            val sub = subjectMap[ch.subjectId] ?: return@mapNotNull null
            TopicOptionItem(topic = topic, subjectName = sub.name, chapterTitle = ch.title)
        }

        val topicOptionById = allTopicOptions.associateBy { it.topic.id }

        fun toTaskDisplay(task: StudyTaskEntity): TaskDisplayItem {
            val label = task.linkedTopicId?.let { tid ->
                topicOptionById[tid]?.let { "${it.subjectName}: ${it.topic.title}" }
            }
            return TaskDisplayItem(task = task, linkedTopicLabel = label)
        }

        val dailySelected = sched.tasks
            .filter { !it.isWeeklyGoal && it.targetEpochDay == ctrl.selectedDateEpochDay }
            .map(::toTaskDisplay)

        val upcomingList = sched.tasks
            .filter { !it.isWeeklyGoal && it.targetEpochDay >= today }
            .sortedWith(compareBy<StudyTaskEntity> { it.targetEpochDay }.thenBy { it.isCompleted })
            .map(::toTaskDisplay)

        val weeklyGoals = sched.tasks
            .filter { it.isWeeklyGoal }
            .sortedWith(compareBy<StudyTaskEntity> { it.isCompleted }.thenBy { it.targetEpochDay })
            .map(::toTaskDisplay)

        val pastTasks = sched.tasks
            .filter { !it.isWeeklyGoal && it.targetEpochDay < today }
            .sortedByDescending { it.targetEpochDay }
            .map(::toTaskDisplay)

        val allRevItems = sched.revisions.mapNotNull { rev ->
            val opt = topicOptionById[rev.topicId]
            val topicTitle = opt?.topic?.title ?: topicMap[rev.topicId]?.title ?: return@mapNotNull null
            RevisionDisplayItem(
                revision = rev,
                topicTitle = topicTitle,
                subjectName = opt?.subjectName ?: "Subject",
                chapterTitle = opt?.chapterTitle ?: "Chapter",
                daysFromToday = ChronoUnit.DAYS.between(
                    LocalDate.ofEpochDay(today),
                    LocalDate.ofEpochDay(rev.dueEpochDay)
                )
            )
        }

        val dueToday = allRevItems
            .filter { !it.revision.isCompleted && it.revision.dueEpochDay <= today }
            .sortedBy { it.revision.dueEpochDay }

        val upcomingRevs = allRevItems
            .filter { !it.revision.isCompleted && it.revision.dueEpochDay > today }
            .sortedBy { it.revision.dueEpochDay }

        val completedRevs = allRevItems
            .filter { it.revision.isCompleted }
            .sortedByDescending { it.revision.completedAtMillis ?: 0L }

        val practiceTopics = allTopicOptions.filter { it.topic.status == TopicStatus.REVISION_REQUIRED }
        val completedTopics = allTopicOptions.filter { it.topic.status == TopicStatus.COMPLETED }

        // Metrics for Exam Countdowns
        val topicsByChapter = syl.topics.groupBy { it.chapterId }
        val totalTopics = syl.topics.size
        val completedTopicCount = syl.topics.count { it.status == TopicStatus.COMPLETED }
        val overallPercent = if (totalTopics > 0) ((completedTopicCount * 100f) / totalTopics).toInt() else 0
        val completedChapters = syl.chapters.count { ch ->
            val list = topicsByChapter[ch.id].orEmpty()
            list.isNotEmpty() && list.all { it.status == TopicStatus.COMPLETED }
        }
        val chaptersRemaining = (syl.chapters.size - completedChapters).coerceAtLeast(0)
        val pendingRevisionCount = dueToday.size + upcomingRevs.size

        val examDisplays = sched.exams.map { exam ->
            ExamCountdownDisplay(
                entity = exam,
                daysRemaining = ChronoUnit.DAYS.between(
                    LocalDate.now(),
                    LocalDate.ofEpochDay(exam.examEpochDay)
                ),
                overallPercent = overallPercent,
                chaptersRemaining = chaptersRemaining,
                pendingRevisions = pendingRevisionCount
            )
        }

        PlannerUiState(
            section = ctrl.section,
            selectedDateEpochDay = ctrl.selectedDateEpochDay,
            isCalendarMode = ctrl.isCalendarMode,
            showPastTasks = ctrl.showPastTasks,
            dailyTasksForSelectedDate = dailySelected,
            allUpcomingTasks = upcomingList,
            weeklyGoals = weeklyGoals,
            pastTasks = pastTasks,
            revisionsDueToday = dueToday,
            upcomingRevisions = upcomingRevs,
            completedRevisions = completedRevs,
            practiceRequiredTopics = practiceTopics,
            completedTopicsForRevision = completedTopics,
            allTopicOptions = allTopicOptions,
            examCountdowns = examDisplays
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlannerUiState()
    )

    fun selectSection(section: PlannerSection) {
        controlState.update { it.copy(section = section) }
    }

    fun selectDate(epochDay: Long) {
        controlState.update { it.copy(selectedDateEpochDay = epochDay) }
    }

    fun shiftWeek(deltaDays: Long) {
        controlState.update { it.copy(selectedDateEpochDay = it.selectedDateEpochDay + deltaDays) }
    }

    fun toggleCalendarMode(calendarMode: Boolean) {
        controlState.update { it.copy(isCalendarMode = calendarMode) }
    }

    fun toggleShowPastTasks() {
        controlState.update { it.copy(showPastTasks = !it.showPastTasks) }
    }

    fun addStudyTask(
        title: String,
        notes: String,
        linkedTopicId: Long?,
        targetEpochDay: Long,
        isWeeklyGoal: Boolean,
        reminderDelayMinutes: Long?,
        onTaskInserted: (Long) -> Unit = {}
    ) {
        if (title.isBlank() || journeyId <= 0) return
        viewModelScope.launch {
            val reminderMillis = reminderDelayMinutes?.let {
                System.currentTimeMillis() + it * 60_000L
            }
            val newId = repository.addStudyTask(
                StudyTaskEntity(
                    journeyId = journeyId,
                    title = title.trim(),
                    notes = notes.trim(),
                    linkedTopicId = linkedTopicId,
                    targetEpochDay = targetEpochDay,
                    isWeeklyGoal = isWeeklyGoal,
                    isCompleted = false,
                    reminderTimeMillis = reminderMillis
                )
            )
            onTaskInserted(newId)
        }
    }

    fun toggleTaskCompleted(task: StudyTaskEntity) {
        viewModelScope.launch {
            repository.updateStudyTask(task.copy(isCompleted = !task.isCompleted))
        }
    }

    fun deleteTask(task: StudyTaskEntity) {
        viewModelScope.launch { repository.deleteStudyTask(task) }
    }

    fun scheduleDefaultSpacedRevisions(topicId: Long) {
        if (journeyId <= 0) return
        viewModelScope.launch {
            repository.scheduleSpacedRevisions(
                journeyId = journeyId,
                topicId = topicId,
                intervals = listOf(1, 3, 7, 14, 30)
            )
        }
    }

    fun scheduleCustomRevision(topicId: Long, intervalDays: Int) {
        if (journeyId <= 0 || intervalDays <= 0) return
        viewModelScope.launch {
            repository.scheduleSpacedRevisions(
                journeyId = journeyId,
                topicId = topicId,
                intervals = listOf(intervalDays)
            )
        }
    }

    fun completeRevision(revision: RevisionScheduleEntity) {
        viewModelScope.launch {
            repository.completeRevision(revision)
        }
    }

    fun deleteRevision(revision: RevisionScheduleEntity) {
        viewModelScope.launch { repository.deleteRevision(revision) }
    }

    fun addExamCountdown(examName: String, examEpochDay: Long) {
        if (examName.isBlank() || journeyId <= 0) return
        viewModelScope.launch {
            repository.addExamCountdown(journeyId, examName.trim(), examEpochDay)
        }
    }

    fun deleteExamCountdown(exam: ExamCountdownEntity) {
        viewModelScope.launch { repository.deleteExamCountdown(exam) }
    }

    companion object {
        fun factory(repository: EduTrackRepository, journeyId: Long): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PlannerViewModel(repository, journeyId) as T
                }
            }
    }
}
