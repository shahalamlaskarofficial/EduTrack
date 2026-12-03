package com.edutrack.app.data.backup

import android.content.Context
import android.net.Uri
import com.edutrack.app.data.local.AcademicCategory
import com.edutrack.app.data.local.AcademicJourneyEntity
import com.edutrack.app.data.local.AchievementEntity
import com.edutrack.app.data.local.ChapterEntity
import com.edutrack.app.data.local.EduTrackDao
import com.edutrack.app.data.local.ExamCountdownEntity
import com.edutrack.app.data.local.RevisionScheduleEntity
import com.edutrack.app.data.local.StudySessionEntity
import com.edutrack.app.data.local.StudyTaskEntity
import com.edutrack.app.data.local.SubjectEntity
import com.edutrack.app.data.local.TopicEntity
import com.edutrack.app.data.local.TopicStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class EduTrackBackupPayload(
    val formatVersion: Int = 1,
    val appName: String = "EduTrack",
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val studentName: String = "",
    val journeys: List<JourneyBackupDto> = emptyList()
)

@Serializable
data class JourneyBackupDto(
    val title: String,
    val category: String,
    val boardOrExam: String,
    val classOrLevel: String,
    val stream: String = "",
    val academicSession: String,
    val targetExamDateEpochDay: Long? = null,
    val syllabusDatasetId: String,
    val syllabusDatasetVersion: String = "2026.3",
    val syllabusSourceRef: String = "",
    val syllabusVerifiedDate: String = "",
    val isDatasetComplete: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val subjects: List<SubjectBackupDto> = emptyList(),
    val tasks: List<StudyTaskBackupDto> = emptyList(),
    val revisions: List<RevisionBackupDto> = emptyList(),
    val examCountdowns: List<ExamBackupDto> = emptyList(),
    val achievements: List<AchievementBackupDto> = emptyList(),
    val studySessions: List<StudySessionBackupDto> = emptyList()
)

@Serializable
data class SubjectBackupDto(
    val officialKey: String? = null,
    val name: String,
    val orderIndex: Int = 0,
    val isCustom: Boolean = false,
    val isArchived: Boolean = false,
    val chapters: List<ChapterBackupDto> = emptyList()
)

@Serializable
data class ChapterBackupDto(
    val officialKey: String? = null,
    val title: String,
    val unitName: String = "",
    val orderIndex: Int = 0,
    val isCustom: Boolean = false,
    val isArchived: Boolean = false,
    val topics: List<TopicBackupDto> = emptyList()
)

@Serializable
data class TopicBackupDto(
    val originalId: Long,
    val parentOriginalTopicId: Long? = null,
    val officialKey: String? = null,
    val title: String,
    val status: String = TopicStatus.NOT_STARTED.name,
    val orderIndex: Int = 0,
    val isCustom: Boolean = false,
    val isArchived: Boolean = false,
    val lastUpdatedMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long? = null
)

@Serializable
data class StudyTaskBackupDto(
    val title: String,
    val notes: String = "",
    val linkedOriginalTopicId: Long? = null,
    val targetEpochDay: Long,
    val isWeeklyGoal: Boolean = false,
    val isCompleted: Boolean = false,
    val reminderTimeMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class RevisionBackupDto(
    val originalTopicId: Long,
    val intervalDays: Int,
    val dueEpochDay: Long,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null
)

@Serializable
data class ExamBackupDto(
    val examName: String,
    val examEpochDay: Long
)

@Serializable
data class AchievementBackupDto(
    val code: String,
    val title: String,
    val description: String,
    val unlockedAtMillis: Long? = null
)

@Serializable
data class StudySessionBackupDto(
    val epochDay: Long,
    val topicsCompletedCount: Int = 0,
    val revisionsCompletedCount: Int = 0
)

data class BackupValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val payload: EduTrackBackupPayload? = null,
    val journeyCount: Int = 0,
    val totalTopics: Int = 0,
    val completedTopics: Int = 0
)

object BackupRestoreManager {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        dao: EduTrackDao,
        studentName: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val journeys = dao.getAllJourneysSync()
            val journeyDtos = journeys.map { journey ->
                val subjects = dao.getSubjectsForJourneySync(journey.id)
                val subjectDtos = subjects.map { sub ->
                    val chapters = dao.getChaptersForSubjectSync(sub.id)
                    val chapterDtos = chapters.map { ch ->
                        val topics = dao.getTopicsForChapterSync(ch.id)
                        ChapterBackupDto(
                            officialKey = ch.officialKey,
                            title = ch.title,
                            unitName = ch.unitName,
                            orderIndex = ch.orderIndex,
                            isCustom = ch.isCustom,
                            isArchived = ch.isArchived,
                            topics = topics.map { t ->
                                TopicBackupDto(
                                    originalId = t.id,
                                    parentOriginalTopicId = t.parentTopicId,
                                    officialKey = t.officialKey,
                                    title = t.title,
                                    status = t.status.name,
                                    orderIndex = t.orderIndex,
                                    isCustom = t.isCustom,
                                    isArchived = t.isArchived,
                                    lastUpdatedMillis = t.lastUpdatedMillis,
                                    completedAtMillis = t.completedAtMillis
                                )
                            }
                        )
                    }
                    SubjectBackupDto(
                        officialKey = sub.officialKey,
                        name = sub.name,
                        orderIndex = sub.orderIndex,
                        isCustom = sub.isCustom,
                        isArchived = sub.isArchived,
                        chapters = chapterDtos
                    )
                }

                val tasks = dao.getAllTasksForJourneySync(journey.id).map { task ->
                    StudyTaskBackupDto(
                        title = task.title,
                        notes = task.notes,
                        linkedOriginalTopicId = task.linkedTopicId,
                        targetEpochDay = task.targetEpochDay,
                        isWeeklyGoal = task.isWeeklyGoal,
                        isCompleted = task.isCompleted,
                        reminderTimeMillis = task.reminderTimeMillis,
                        createdAtMillis = task.createdAtMillis
                    )
                }

                val revisions = dao.getAllRevisionsForJourneySync(journey.id).map { rev ->
                    RevisionBackupDto(
                        originalTopicId = rev.topicId,
                        intervalDays = rev.intervalDays,
                        dueEpochDay = rev.dueEpochDay,
                        isCompleted = rev.isCompleted,
                        completedAtMillis = rev.completedAtMillis
                    )
                }

                val exams = dao.getExamCountdownsSync(journey.id).map { ex ->
                    ExamBackupDto(examName = ex.examName, examEpochDay = ex.examEpochDay)
                }

                val achievements = dao.getAchievementsSync(journey.id).map { ach ->
                    AchievementBackupDto(
                        code = ach.code,
                        title = ach.title,
                        description = ach.description,
                        unlockedAtMillis = ach.unlockedAtMillis
                    )
                }

                val sessions = dao.getStudySessionsSync(journey.id).map { ses ->
                    StudySessionBackupDto(
                        epochDay = ses.epochDay,
                        topicsCompletedCount = ses.topicsCompletedCount,
                        revisionsCompletedCount = ses.revisionsCompletedCount
                    )
                }

                JourneyBackupDto(
                    title = journey.title,
                    category = journey.category.name,
                    boardOrExam = journey.boardOrExam,
                    classOrLevel = journey.classOrLevel,
                    stream = journey.stream,
                    academicSession = journey.academicSession,
                    targetExamDateEpochDay = journey.targetExamDateEpochDay,
                    syllabusDatasetId = journey.syllabusDatasetId,
                    syllabusDatasetVersion = journey.syllabusDatasetVersion,
                    syllabusSourceRef = journey.syllabusSourceRef,
                    syllabusVerifiedDate = journey.syllabusVerifiedDate,
                    isDatasetComplete = journey.isDatasetComplete,
                    createdAtMillis = journey.createdAtMillis,
                    subjects = subjectDtos,
                    tasks = tasks,
                    revisions = revisions,
                    examCountdowns = exams,
                    achievements = achievements,
                    studySessions = sessions
                )
            }

            val payload = EduTrackBackupPayload(
                formatVersion = 1,
                appName = "EduTrack",
                exportedAtMillis = System.currentTimeMillis(),
                studentName = studentName,
                journeys = journeyDtos
            )

            val encoded = json.encodeToString(EduTrackBackupPayload.serializer(), payload)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(encoded.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open destination file for writing.")

            journeyDtos.size
        }
    }

    suspend fun validateFromUri(context: Context, uri: Uri): BackupValidationResult =
        withContext(Dispatchers.IO) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                } ?: return@withContext BackupValidationResult(
                    isValid = false,
                    errorMessage = "Could not read selected file."
                )

                if (raw.isBlank()) {
                    return@withContext BackupValidationResult(
                        isValid = false,
                        errorMessage = "Selected backup file is empty."
                    )
                }

                val payload = json.decodeFromString(EduTrackBackupPayload.serializer(), raw)

                if (payload.appName != "EduTrack" || payload.formatVersion < 1) {
                    return@withContext BackupValidationResult(
                        isValid = false,
                        errorMessage = "This file is not a valid EduTrack backup."
                    )
                }

                if (payload.journeys.isEmpty()) {
                    return@withContext BackupValidationResult(
                        isValid = false,
                        errorMessage = "Backup contains no academic journeys."
                    )
                }

                var totalTopics = 0
                var completedTopics = 0
                payload.journeys.forEach { j ->
                    AcademicCategory.valueOf(j.category)
                    j.subjects.forEach { s ->
                        s.chapters.forEach { c ->
                            c.topics.forEach { t ->
                                val st = TopicStatus.valueOf(t.status)
                                if (!s.isArchived && !c.isArchived && !t.isArchived) {
                                    totalTopics++
                                    if (st == TopicStatus.COMPLETED) completedTopics++
                                }
                            }
                        }
                    }
                }

                BackupValidationResult(
                    isValid = true,
                    payload = payload,
                    journeyCount = payload.journeys.size,
                    totalTopics = totalTopics,
                    completedTopics = completedTopics
                )
            } catch (e: Exception) {
                BackupValidationResult(
                    isValid = false,
                    errorMessage = "Invalid backup format: ${e.localizedMessage ?: "corrupted JSON"}"
                )
            }
        }

    suspend fun restoreValidatedPayload(
        dao: EduTrackDao,
        payload: EduTrackBackupPayload
    ): Long = withContext(Dispatchers.IO) {
        dao.deleteAllJourneys()
        var firstRestoredJourneyId = -1L

        payload.journeys.forEach { jDto ->
            val category = runCatching { AcademicCategory.valueOf(jDto.category) }
                .getOrDefault(AcademicCategory.SCHOOL)

            val newJourneyId = dao.insertJourney(
                AcademicJourneyEntity(
                    title = jDto.title,
                    category = category,
                    boardOrExam = jDto.boardOrExam,
                    classOrLevel = jDto.classOrLevel,
                    stream = jDto.stream,
                    academicSession = jDto.academicSession,
                    targetExamDateEpochDay = jDto.targetExamDateEpochDay,
                    syllabusDatasetId = jDto.syllabusDatasetId,
                    syllabusDatasetVersion = jDto.syllabusDatasetVersion,
                    syllabusSourceRef = jDto.syllabusSourceRef,
                    syllabusVerifiedDate = jDto.syllabusVerifiedDate,
                    isDatasetComplete = jDto.isDatasetComplete,
                    createdAtMillis = jDto.createdAtMillis
                )
            )
            if (firstRestoredJourneyId == -1L) firstRestoredJourneyId = newJourneyId

            val topicIdMap = mutableMapOf<Long, Long>()

            jDto.subjects.forEach { sDto ->
                val newSubId = dao.insertSubject(
                    SubjectEntity(
                        journeyId = newJourneyId,
                        officialKey = sDto.officialKey,
                        name = sDto.name,
                        orderIndex = sDto.orderIndex,
                        isCustom = sDto.isCustom,
                        isArchived = sDto.isArchived
                    )
                )

                sDto.chapters.forEach { cDto ->
                    val newChId = dao.insertChapter(
                        ChapterEntity(
                            subjectId = newSubId,
                            officialKey = cDto.officialKey,
                            title = cDto.title,
                            unitName = cDto.unitName,
                            orderIndex = cDto.orderIndex,
                            isCustom = cDto.isCustom,
                            isArchived = cDto.isArchived
                        )
                    )

                    // Insert parent topics first, then subtopics with remapped parentTopicId
                    val rootTopics = cDto.topics.filter { it.parentOriginalTopicId == null }
                    val childTopics = cDto.topics.filter { it.parentOriginalTopicId != null }

                    rootTopics.forEach { tDto ->
                        val status = runCatching { TopicStatus.valueOf(tDto.status) }
                            .getOrDefault(TopicStatus.NOT_STARTED)
                        val newTopicId = dao.insertTopic(
                            TopicEntity(
                                chapterId = newChId,
                                parentTopicId = null,
                                officialKey = tDto.officialKey,
                                title = tDto.title,
                                status = status,
                                orderIndex = tDto.orderIndex,
                                isCustom = tDto.isCustom,
                                isArchived = tDto.isArchived,
                                lastUpdatedMillis = tDto.lastUpdatedMillis,
                                completedAtMillis = tDto.completedAtMillis
                            )
                        )
                        topicIdMap[tDto.originalId] = newTopicId
                    }

                    childTopics.forEach { tDto ->
                        val status = runCatching { TopicStatus.valueOf(tDto.status) }
                            .getOrDefault(TopicStatus.NOT_STARTED)
                        val remappedParent = tDto.parentOriginalTopicId?.let { topicIdMap[it] }
                        val newTopicId = dao.insertTopic(
                            TopicEntity(
                                chapterId = newChId,
                                parentTopicId = remappedParent,
                                officialKey = tDto.officialKey,
                                title = tDto.title,
                                status = status,
                                orderIndex = tDto.orderIndex,
                                isCustom = tDto.isCustom,
                                isArchived = tDto.isArchived,
                                lastUpdatedMillis = tDto.lastUpdatedMillis,
                                completedAtMillis = tDto.completedAtMillis
                            )
                        )
                        topicIdMap[tDto.originalId] = newTopicId
                    }
                }
            }

            jDto.tasks.forEach { taskDto ->
                dao.insertStudyTask(
                    StudyTaskEntity(
                        journeyId = newJourneyId,
                        title = taskDto.title,
                        notes = taskDto.notes,
                        linkedTopicId = taskDto.linkedOriginalTopicId?.let { topicIdMap[it] },
                        targetEpochDay = taskDto.targetEpochDay,
                        isWeeklyGoal = taskDto.isWeeklyGoal,
                        isCompleted = taskDto.isCompleted,
                        reminderTimeMillis = taskDto.reminderTimeMillis,
                        createdAtMillis = taskDto.createdAtMillis
                    )
                )
            }

            jDto.revisions.forEach { revDto ->
                val mappedTopicId = topicIdMap[revDto.originalTopicId] ?: return@forEach
                dao.insertRevisionSchedule(
                    RevisionScheduleEntity(
                        journeyId = newJourneyId,
                        topicId = mappedTopicId,
                        intervalDays = revDto.intervalDays,
                        dueEpochDay = revDto.dueEpochDay,
                        isCompleted = revDto.isCompleted,
                        completedAtMillis = revDto.completedAtMillis
                    )
                )
            }

            jDto.examCountdowns.forEach { exDto ->
                dao.insertExamCountdown(
                    ExamCountdownEntity(
                        journeyId = newJourneyId,
                        examName = exDto.examName,
                        examEpochDay = exDto.examEpochDay
                    )
                )
            }

            jDto.achievements.forEach { achDto ->
                dao.insertAchievement(
                    AchievementEntity(
                        journeyId = newJourneyId,
                        code = achDto.code,
                        title = achDto.title,
                        description = achDto.description,
                        unlockedAtMillis = achDto.unlockedAtMillis
                    )
                )
            }

            jDto.studySessions.forEach { sesDto ->
                dao.insertStudySession(
                    StudySessionEntity(
                        journeyId = newJourneyId,
                        epochDay = sesDto.epochDay,
                        topicsCompletedCount = sesDto.topicsCompletedCount,
                        revisionsCompletedCount = sesDto.revisionsCompletedCount
                    )
                )
            }
        }

        firstRestoredJourneyId
    }
}
