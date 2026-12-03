package com.edutrack.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EduTrackDao {

    // Academic Journeys
    @Query("SELECT * FROM academic_journeys ORDER BY createdAtMillis ASC")
    fun observeAllJourneys(): Flow<List<AcademicJourneyEntity>>

    @Query("SELECT * FROM academic_journeys ORDER BY createdAtMillis ASC")
    suspend fun getAllJourneysSync(): List<AcademicJourneyEntity>

    @Query("SELECT * FROM academic_journeys WHERE id = :journeyId")
    fun observeJourneyById(journeyId: Long): Flow<AcademicJourneyEntity?>

    @Query("SELECT * FROM academic_journeys WHERE id = :journeyId")
    suspend fun getJourneyById(journeyId: Long): AcademicJourneyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJourney(journey: AcademicJourneyEntity): Long

    @Update
    suspend fun updateJourney(journey: AcademicJourneyEntity)

    @Delete
    suspend fun deleteJourney(journey: AcademicJourneyEntity)

    @Query("DELETE FROM academic_journeys")
    suspend fun deleteAllJourneys()

    // Subjects
    @Query("SELECT * FROM subjects WHERE journeyId = :journeyId AND isArchived = 0 ORDER BY orderIndex ASC, id ASC")
    fun observeSubjectsForJourney(journeyId: Long): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE journeyId = :journeyId ORDER BY orderIndex ASC, id ASC")
    suspend fun getSubjectsForJourneySync(journeyId: Long): List<SubjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Update
    suspend fun updateSubject(subject: SubjectEntity)

    @Delete
    suspend fun deleteSubject(subject: SubjectEntity)

    // Chapters
    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId AND isArchived = 0 ORDER BY orderIndex ASC, id ASC")
    fun observeChaptersForSubject(subjectId: Long): Flow<List<ChapterEntity>>

    @Query(
        """
        SELECT c.* FROM chapters c
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE s.journeyId = :journeyId AND s.isArchived = 0 AND c.isArchived = 0
        ORDER BY c.orderIndex ASC, c.id ASC
        """
    )
    fun observeChaptersForJourney(journeyId: Long): Flow<List<ChapterEntity>>

    @Query(
        """
        SELECT c.* FROM chapters c
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE s.journeyId = :journeyId AND s.isArchived = 0 AND c.isArchived = 0
        ORDER BY c.orderIndex ASC, c.id ASC
        """
    )
    suspend fun getChaptersForJourneySync(journeyId: Long): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId ORDER BY orderIndex ASC, id ASC")
    suspend fun getChaptersForSubjectSync(subjectId: Long): List<ChapterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapter(chapter: ChapterEntity): Long

    @Update
    suspend fun updateChapter(chapter: ChapterEntity)

    @Delete
    suspend fun deleteChapter(chapter: ChapterEntity)

    // Topics
    @Query("SELECT * FROM topics WHERE chapterId = :chapterId AND isArchived = 0 ORDER BY orderIndex ASC, id ASC")
    fun observeTopicsForChapter(chapterId: Long): Flow<List<TopicEntity>>

    @Query(
        """
        SELECT t.* FROM topics t
        INNER JOIN chapters c ON t.chapterId = c.id
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE s.journeyId = :journeyId AND s.isArchived = 0 AND c.isArchived = 0 AND t.isArchived = 0
        ORDER BY t.orderIndex ASC, t.id ASC
        """
    )
    fun observeTopicsForJourney(journeyId: Long): Flow<List<TopicEntity>>

    @Query(
        """
        SELECT t.* FROM topics t
        INNER JOIN chapters c ON t.chapterId = c.id
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE s.journeyId = :journeyId AND s.isArchived = 0 AND c.isArchived = 0 AND t.isArchived = 0
        ORDER BY t.orderIndex ASC, t.id ASC
        """
    )
    suspend fun getTopicsForJourneySync(journeyId: Long): List<TopicEntity>

    @Query("SELECT * FROM topics WHERE chapterId = :chapterId ORDER BY orderIndex ASC, id ASC")
    suspend fun getTopicsForChapterSync(chapterId: Long): List<TopicEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopic(topic: TopicEntity): Long

    @Update
    suspend fun updateTopic(topic: TopicEntity)

    @Delete
    suspend fun deleteTopic(topic: TopicEntity)

    @Query(
        """
        UPDATE topics SET status = 'NOT_STARTED', completedAtMillis = NULL, lastUpdatedMillis = :now
        WHERE chapterId IN (
            SELECT c.id FROM chapters c
            INNER JOIN subjects s ON c.subjectId = s.id
            WHERE s.journeyId = :journeyId
        )
        """
    )
    suspend fun resetTopicStatusesForJourney(journeyId: Long, now: Long)

    @Query(
        """
        SELECT COUNT(*) FROM topics t
        INNER JOIN chapters c ON t.chapterId = c.id
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE s.journeyId = :journeyId AND s.isArchived = 0 AND c.isArchived = 0 AND t.isArchived = 0
        """
    )
    fun observeTotalTopicCount(journeyId: Long): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM topics t
        INNER JOIN chapters c ON t.chapterId = c.id
        INNER JOIN subjects s ON c.subjectId = s.id
        WHERE s.journeyId = :journeyId AND s.isArchived = 0 AND c.isArchived = 0 AND t.isArchived = 0
        AND t.status = 'COMPLETED'
        """
    )
    fun observeCompletedTopicCount(journeyId: Long): Flow<Int>

    // Study Tasks
    @Query("SELECT * FROM study_tasks WHERE journeyId = :journeyId ORDER BY targetEpochDay ASC, isCompleted ASC, id DESC")
    fun observeAllTasks(journeyId: Long): Flow<List<StudyTaskEntity>>

    @Query("SELECT * FROM study_tasks WHERE journeyId = :journeyId ORDER BY targetEpochDay ASC")
    suspend fun getAllTasksForJourneySync(journeyId: Long): List<StudyTaskEntity>

    @Query("SELECT * FROM study_tasks WHERE journeyId = :journeyId AND targetEpochDay = :epochDay ORDER BY isCompleted ASC, id DESC")
    fun observeTasksForDay(journeyId: Long, epochDay: Long): Flow<List<StudyTaskEntity>>

    @Query("SELECT COUNT(*) FROM study_tasks WHERE targetEpochDay = :epochDay AND isCompleted = 0")
    suspend fun getPendingTasksCountForDaySync(epochDay: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyTask(task: StudyTaskEntity): Long

    @Update
    suspend fun updateStudyTask(task: StudyTaskEntity)

    @Delete
    suspend fun deleteStudyTask(task: StudyTaskEntity)

    @Query("DELETE FROM study_tasks WHERE journeyId = :journeyId")
    suspend fun deleteTasksForJourney(journeyId: Long)

    // Revision Schedules
    @Query("SELECT * FROM revision_schedules WHERE journeyId = :journeyId ORDER BY dueEpochDay ASC, id ASC")
    fun observeAllRevisions(journeyId: Long): Flow<List<RevisionScheduleEntity>>

    @Query("SELECT * FROM revision_schedules WHERE journeyId = :journeyId ORDER BY dueEpochDay ASC")
    suspend fun getAllRevisionsForJourneySync(journeyId: Long): List<RevisionScheduleEntity>

    @Query("SELECT * FROM revision_schedules WHERE journeyId = :journeyId AND isCompleted = 0 AND dueEpochDay <= :upToEpochDay ORDER BY dueEpochDay ASC")
    fun observeDueRevisions(journeyId: Long, upToEpochDay: Long): Flow<List<RevisionScheduleEntity>>

    @Query("SELECT COUNT(*) FROM revision_schedules WHERE isCompleted = 0 AND dueEpochDay <= :upToEpochDay")
    suspend fun getDueRevisionsCountSync(upToEpochDay: Long): Int

    @Query("SELECT COUNT(*) FROM revision_schedules WHERE journeyId = :journeyId AND isCompleted = 1")
    suspend fun getCompletedRevisionsCount(journeyId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevisionSchedule(revision: RevisionScheduleEntity): Long

    @Update
    suspend fun updateRevisionSchedule(revision: RevisionScheduleEntity)

    @Delete
    suspend fun deleteRevisionSchedule(revision: RevisionScheduleEntity)

    @Query("DELETE FROM revision_schedules WHERE journeyId = :journeyId")
    suspend fun deleteRevisionsForJourney(journeyId: Long)

    // Exam Countdowns
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamCountdown(countdown: ExamCountdownEntity): Long

    @Delete
    suspend fun deleteExamCountdown(countdown: ExamCountdownEntity)

    @Query("SELECT * FROM exam_countdowns WHERE journeyId = :journeyId ORDER BY examEpochDay ASC")
    fun observeExamCountdowns(journeyId: Long): Flow<List<ExamCountdownEntity>>

    @Query("SELECT * FROM exam_countdowns WHERE journeyId = :journeyId ORDER BY examEpochDay ASC")
    suspend fun getExamCountdownsSync(journeyId: Long): List<ExamCountdownEntity>

    // Achievements
    @Query("SELECT * FROM achievements WHERE journeyId = :journeyId ORDER BY id ASC")
    fun observeAchievements(journeyId: Long): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements WHERE journeyId = :journeyId ORDER BY id ASC")
    suspend fun getAchievementsSync(journeyId: Long): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAchievement(achievement: AchievementEntity): Long

    @Update
    suspend fun updateAchievement(achievement: AchievementEntity)

    @Query("UPDATE achievements SET unlockedAtMillis = NULL WHERE journeyId = :journeyId")
    suspend fun resetAchievementsForJourney(journeyId: Long)

    // Study Sessions
    @Query("SELECT * FROM study_sessions WHERE journeyId = :journeyId ORDER BY epochDay DESC")
    fun observeStudySessions(journeyId: Long): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE journeyId = :journeyId ORDER BY epochDay DESC")
    suspend fun getStudySessionsSync(journeyId: Long): List<StudySessionEntity>

    @Query("SELECT * FROM study_sessions WHERE journeyId = :journeyId AND epochDay = :epochDay LIMIT 1")
    suspend fun getStudySessionByDay(journeyId: Long, epochDay: Long): StudySessionEntity?

    @Query("SELECT COUNT(*) FROM study_sessions WHERE journeyId = :journeyId AND (topicsCompletedCount > 0 OR revisionsCompletedCount > 0)")
    suspend fun getActiveStudyDaysCount(journeyId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudySession(session: StudySessionEntity): Long

    @Update
    suspend fun updateStudySession(session: StudySessionEntity)

    @Query("DELETE FROM study_sessions WHERE journeyId = :journeyId")
    suspend fun deleteSessionsForJourney(journeyId: Long)

    // Lookup Journey from Chapter
    @Query("SELECT s.journeyId FROM subjects s INNER JOIN chapters c ON c.subjectId = s.id WHERE c.id = :chapterId LIMIT 1")
    suspend fun getJourneyIdForChapter(chapterId: Long): Long?
}
