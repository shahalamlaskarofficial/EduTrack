package com.edutrack.app

import com.edutrack.app.data.backup.ChapterBackupDto
import com.edutrack.app.data.backup.EduTrackBackupPayload
import com.edutrack.app.data.backup.JourneyBackupDto
import com.edutrack.app.data.backup.SubjectBackupDto
import com.edutrack.app.data.backup.TopicBackupDto
import com.edutrack.app.data.local.AcademicCategory
import com.edutrack.app.data.local.ChapterEntity
import com.edutrack.app.data.local.SubjectEntity
import com.edutrack.app.data.local.TopicStatus
import com.edutrack.app.data.syllabus.ChapterJson
import com.edutrack.app.data.syllabus.ChapterWithProgress
import com.edutrack.app.data.syllabus.DatasetEntryJson
import com.edutrack.app.data.syllabus.SubjectBankJson
import com.edutrack.app.data.syllabus.SubjectWithProgress
import com.edutrack.app.data.syllabus.SyllabusCatalogJson
import com.edutrack.app.ui.onboarding.AcademicCatalogOptions
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EduTrackCoreTests {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun chapterProgress_requiresAllTopicsCompleted() {
        val chapter = ChapterEntity(id = 1L, subjectId = 1L, officialKey = "p12_c1", title = "Electric Charges")

        val emptyChapter = ChapterWithProgress(chapter, totalTopics = 0, completedTopics = 0, inProgressTopics = 0, revisionRequiredTopics = 0)
        assertFalse("Empty chapter must not be marked completed", emptyChapter.isCompleted)
        assertEquals(0, emptyChapter.progressPercent)

        val partialChapter = ChapterWithProgress(chapter, totalTopics = 5, completedTopics = 3, inProgressTopics = 1, revisionRequiredTopics = 1)
        assertFalse(partialChapter.isCompleted)
        assertEquals(60, partialChapter.progressPercent)

        val finishedChapter = ChapterWithProgress(chapter, totalTopics = 5, completedTopics = 5, inProgressTopics = 0, revisionRequiredTopics = 0)
        assertTrue(finishedChapter.isCompleted)
        assertEquals(100, finishedChapter.progressPercent)
    }

    @Test
    fun subjectProgress_calculatesRemainingChaptersAndPercentageAccurately() {
        val subject = SubjectEntity(id = 1L, journeyId = 1L, officialKey = "ncert_11_physics", name = "Physics")
        val progress = SubjectWithProgress(
            subject = subject,
            totalChapters = 15,
            completedChapters = 6,
            totalTopics = 120,
            completedTopics = 60
        )

        assertEquals(9, progress.remainingChapters)
        assertEquals(50, progress.progressPercent)
        assertEquals(0.5f, progress.progressFraction, 0.001f)
    }

    @Test
    fun academicCatalogOptions_filtersClassesAndStreamsCorrectly() {
        assertEquals(listOf("Class 9", "Class 10"), AcademicCatalogOptions.classesForBoard("ICSE"))
        assertEquals(listOf("Class 11", "Class 12"), AcademicCatalogOptions.classesForBoard("ISC"))
        assertEquals(4, AcademicCatalogOptions.classesForBoard("CBSE").size)

        assertFalse(AcademicCatalogOptions.requiresStream(AcademicCategory.SCHOOL, "Class 10", "CBSE"))
        assertTrue(AcademicCatalogOptions.requiresStream(AcademicCategory.SCHOOL, "Class 11", "CBSE"))
        assertTrue(AcademicCatalogOptions.requiresStream(AcademicCategory.COMPETITIVE, "Target 2027", "CUET UG"))
        assertFalse(AcademicCatalogOptions.requiresStream(AcademicCategory.COMPETITIVE, "Target 2027", "NEET UG"))
    }

    @Test
    fun backupPayload_roundTripPreservesAllTopicsAndStatuses() {
        val original = EduTrackBackupPayload(
            formatVersion = 1,
            appName = "EduTrack",
            studentName = "Test Student",
            journeys = listOf(
                JourneyBackupDto(
                    title = "CBSE • Class 11 (Science (PCB))",
                    category = AcademicCategory.SCHOOL.name,
                    boardOrExam = "CBSE",
                    classOrLevel = "Class 11",
                    stream = "Science (PCB)",
                    academicSession = "2026–2027",
                    syllabusDatasetId = "school_cbse_class_11_science_pcb",
                    subjects = listOf(
                        SubjectBackupDto(
                            officialKey = "ncert_11_biology",
                            name = "Biology (Class 11)",
                            chapters = listOf(
                                ChapterBackupDto(
                                    officialKey = "b11_c1",
                                    title = "The Living World",
                                    topics = listOf(
                                        TopicBackupDto(
                                            originalId = 10L,
                                            officialKey = "b11_c1_t1",
                                            title = "Binomial Nomenclature",
                                            status = TopicStatus.COMPLETED.name
                                        ),
                                        TopicBackupDto(
                                            originalId = 11L,
                                            parentOriginalTopicId = 10L,
                                            title = "Custom ICBN Notes",
                                            status = TopicStatus.REVISION_REQUIRED.name,
                                            isCustom = true
                                        )
                                    )
                                )
                            )
                        )
                    )
                )
            )
        )

        val encoded = json.encodeToString(EduTrackBackupPayload.serializer(), original)
        val decoded = json.decodeFromString(EduTrackBackupPayload.serializer(), encoded)

        assertEquals("EduTrack", decoded.appName)
        assertEquals(1, decoded.journeys.size)
        val restoredTopics = decoded.journeys.first().subjects.first().chapters.first().topics
        assertEquals(2, restoredTopics.size)
        assertEquals(TopicStatus.COMPLETED.name, restoredTopics[0].status)
        assertEquals(10L, restoredTopics[1].parentOriginalTopicId)
        assertTrue(restoredTopics[1].isCustom)
    }

    @Test
    fun syllabusCatalogJson_deserializesMatchTokensAndChapters() {
        val sample = SyllabusCatalogJson(
            catalogVersion = "2026.3",
            verificationDate = "2026-11-22",
            subjectBanks = mapOf(
                "ncert_11_physics" to SubjectBankJson(
                    key = "ncert_11_physics",
                    name = "Physics (Class 11)",
                    chapters = listOf(
                        ChapterJson(
                            key = "p11_c1",
                            unit = "Unit I",
                            title = "Units and Measurements",
                            topics = listOf("SI System", "Dimensional Analysis")
                        )
                    )
                )
            ),
            datasets = listOf(
                DatasetEntryJson(
                    datasetId = "competitive_neet_ug",
                    matchTokens = listOf("competitive", "neet_ug"),
                    datasetVersion = "2026.3",
                    officialSourceRef = "NMC / NTA Official NEET Syllabus",
                    verificationDate = "2026-11-22",
                    isComplete = true,
                    subjectKeys = listOf("ncert_11_physics")
                )
            )
        )

        val encoded = json.encodeToString(SyllabusCatalogJson.serializer(), sample)
        val decoded = json.decodeFromString(SyllabusCatalogJson.serializer(), encoded)

        assertEquals("2026.3", decoded.catalogVersion)
        assertEquals(2, decoded.subjectBanks["ncert_11_physics"]?.chapters?.first()?.topics?.size)
        assertTrue(decoded.datasets.first().isComplete)
    }
}
