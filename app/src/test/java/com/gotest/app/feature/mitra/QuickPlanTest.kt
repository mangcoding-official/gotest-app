package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.ChildStrength
import com.gotest.app.feature.mitra.domain.GotestFallback
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.OfficialTopic
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlanStudentOption
import com.gotest.app.feature.mitra.domain.PlanTask
import com.gotest.app.feature.mitra.domain.PlanWeek
import com.gotest.app.feature.mitra.domain.ProgressStudent
import com.gotest.app.feature.mitra.domain.QuickGoal
import com.gotest.app.feature.mitra.domain.QuickPlanDraft
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.domain.StudyPlanRow
import com.gotest.app.feature.mitra.domain.TopicOptions
import com.gotest.app.feature.mitra.domain.examDateUnset
import com.gotest.app.feature.mitra.domain.examsFor
import com.gotest.app.feature.mitra.domain.missingTasks
import com.gotest.app.feature.mitra.domain.quickPlanTasks
import com.gotest.app.feature.mitra.domain.quickPlanTopics
import com.gotest.app.feature.mitra.domain.studyDays
import com.gotest.app.feature.mitra.domain.weekInFocus
import com.gotest.app.feature.mitra.domain.weeklyPractices
import com.gotest.app.feature.ruang.domain.MitraProgress
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PlanCompletion
import com.gotest.app.feature.ruang.domain.PlanProgress
import com.gotest.app.feature.ruang.domain.PlanProgressPlan
import com.gotest.app.feature.ruang.domain.PlanProgressTopic
import com.gotest.app.feature.ruang.domain.PlanWeekProgress
import com.gotest.app.feature.ruang.domain.ProgressSubject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Mulai cepat" of Rencana Belajar (T-071 D7): the days, the topics, the titles, and what is still missing. */
class QuickPlanTest {
    private val org = MitraRef("Keluarga Pratama", "PRATAMA")
    private val tka = NamedOption(5, "TKA SD")

    private fun days(
        perWeek: Int,
        start: String,
        exam: String,
    ) = studyDays(perWeek, start, exam).map { it.toString() }

    private fun page(
        topics: List<OfficialTopic>,
        counts: Map<String, Int>,
        weeks: List<PlanWeek> = emptyList(),
        state: String = StudyPlanRow.STATE_RUNNING,
    ) = PlanDetailPage(
        organization = org,
        plan = StudyPlanRow(31, "Persiapan TKA SD", null, "2027-01-15", "2026-12-16", 5, state = state),
        weeks = weeks,
        topicOptions = TopicOptions(topics),
        gotestFallback = GotestFallback(questionCounts = counts),
    )

    @Test
    fun theExamsOfTheChildsLevelComeFirst() {
        val exams =
            listOf("SD/MI", "SD1", "SMA/SMK/MA", "TKA SD", "UTBK-SNBT").mapIndexed {
                i,
                n,
                ->
                NamedOption(i + 1L, n)
            }
        assertEquals(listOf("SD/MI", "TKA SD"), examsFor("sd", exams).map { it.name })
        assertEquals(listOf("SMA/SMK/MA", "UTBK-SNBT"), examsFor("sma", exams).map { it.name })
        assertEquals(exams, examsFor("kuliah", exams))
        assertEquals(exams, examsFor(null, exams))
    }

    @Test
    fun theDaysAreSpreadAndNeverBeforeTheStart() {
        // 16 December 2026 is a Wednesday: Monday falls in the next week.
        assertEquals(listOf("2026-12-21", "2026-12-16", "2026-12-18"), days(3, "2026-12-16", "2027-01-15"))
        assertEquals(listOf("2026-12-21", "2026-12-17"), days(2, "2026-12-16", "2027-01-15"))
        assertEquals(5, days(5, "2026-12-16", "2027-01-15").size)
    }

    @Test
    fun aShortPlanKeepsItsDaysInside() {
        assertEquals(listOf("2026-12-16", "2026-12-18"), days(3, "2026-12-16", "2026-12-18"))
        // Saturday and Sunday: no usual study day fits, so the plan's own days are used.
        assertEquals(listOf("2026-12-19", "2026-12-20"), days(3, "2026-12-19", "2026-12-20"))
        assertEquals(emptyList<String>(), days(3, "2026-12-19", "2026-12-18"))
    }

    @Test
    fun theTitleFollowsTheGoal() {
        val draft = QuickPlanDraft("2026-12-16", childId = 1)
        assertEquals("Persiapan TKA SD", draft.copy(goal = QuickGoal.Exam(tka)).title("Raka"))
        assertEquals("Persiapan ujian sekolah", draft.copy(goal = QuickGoal.School).title("Raka"))
        assertEquals("Belajar rutin Raka", draft.copy(goal = QuickGoal.Routine).title("Raka"))

        val body = draft.copy(goal = QuickGoal.Exam(tka)).body("Raka")
        assertEquals(5L, body.categoryId)
        assertEquals("TKA SD", body.examTarget)
        assertNull(body.examDate)
        assertEquals(listOf(1L), body.studentIds)
        assertNull(draft.copy(goal = QuickGoal.Routine).body("Raka").categoryId)
    }

    @Test
    fun aChildBringsTheExamAndDateOfTheirProfile() {
        val draft = QuickPlanDraft("2026-12-16")
        val chosen = draft.choose(PlanStudentOption(1, "Raka", "tka sd", "2027-03-01"), listOf(tka))
        assertEquals(QuickGoal.Exam(tka), chosen.goal)
        assertEquals("2027-03-01", chosen.examDate)
        assertTrue(chosen.complete)

        // A date already past is left empty, and an exam Gotest does not have is not guessed.
        val other = draft.choose(PlanStudentOption(2, "Nisa", "PTS", "2026-01-01"), listOf(tka))
        assertNull(other.goal)
        assertEquals("", other.examDate)
        assertFalse(other.complete)
    }

    @Test
    fun theWeakestTopicComesFirstThenTheSubjectsInTurn() {
        val topics =
            listOf(
                OfficialTopic(1, "Pecahan", "Matematika"),
                OfficialTopic(2, "Bangun datar", "Matematika"),
                OfficialTopic(3, "Teks cerita", "Bahasa Indonesia"),
                OfficialTopic(4, "Pantun", "Bahasa Indonesia"),
                OfficialTopic(5, "Sedikit soal", "Matematika"),
            )
        val page = page(topics, mapOf("1" to 40, "2" to 10, "3" to 25, "4" to 12, "5" to 9))
        val strength = ChildStrength(weakTopics = mapOf(4L to 40.0, 5L to 10.0), subjects = mapOf("matematika" to 30))
        assertEquals(listOf(4L, 1L, 3L, 2L), quickPlanTopics(page, strength, 5).map { it.id })
        assertEquals(listOf(1L, 3L), quickPlanTopics(page, ChildStrength(), 2).map { it.id })
    }

    @Test
    fun theStrengthReadsWeakOfficialTopicsOnly() {
        val progress =
            PlanProgress(
                plan = PlanProgressPlan(7, "Lama", "2026-11-01", "2026-12-30", "running"),
                completion = PlanCompletion(),
                week = PlanWeekProgress(status = "on_track"),
                topics =
                    listOf(
                        PlanProgressTopic("t:4", "Pantun", "red", 40.0),
                        PlanProgressTopic("t:1", "Pecahan", "green", 90.0),
                        PlanProgressTopic("bangun datar", "Bangun datar", "red", 20.0),
                    ),
            )
        val page =
            StudentProgressPage(
                organization = org,
                student = ProgressStudent(1, "Raka"),
                progress = MitraProgress(subjects = listOf(ProgressSubject("Matematika", 1, 10, 10))),
                planProgress = progress,
            )
        assertEquals(ChildStrength(mapOf(4L to 40.0), mapOf("matematika" to 10)), ChildStrength.of(page))
    }

    @Test
    fun everyStudyDayGetsAWeeklyPracticeAndOnlyTheMissingOnesAreSentAgain() {
        val topics = listOf(OfficialTopic(1, "Pecahan", "Matematika"), OfficialTopic(3, "Teks", "Bahasa Indonesia"))
        val tasks = quickPlanTasks(studyDays(3, "2026-12-16", "2027-01-15"), topics)
        assertEquals(listOf("2026-12-16", "2026-12-18", "2026-12-21"), tasks.map { it.workOn })
        assertEquals(listOf(1L, 3L, 1L), tasks.map { it.topicId })
        assertEquals("Latihan Pecahan", tasks.first().title)
        assertTrue(tasks.all { it.repeatWeekly == true && it.type == PlanTask.TYPE_PRACTICE && it.dueOn == null })
        assertEquals(emptyList<Any>(), quickPlanTasks(studyDays(3, "2026-12-16", "2027-01-15"), emptyList()))

        val present =
            listOf(
                PlanTask(
                    id = 9,
                    type = PlanTask.TYPE_PRACTICE,
                    title = "Latihan Pecahan",
                    topic = NamedOption(1, "Pecahan"),
                    workOn = "2026-12-16",
                    dueOn = "2026-12-20",
                ),
            )
        assertEquals(listOf("2026-12-18", "2026-12-21"), missingTasks(tasks, present).map { it.workOn })
    }

    @Test
    fun thePlanSumsUpItsSeriesAndKnowsItsWeek() {
        val task =
            PlanTask(
                id = 1,
                seriesKey = "a",
                type = PlanTask.TYPE_PRACTICE,
                title = "Latihan Pecahan",
                workOn = "2026-12-16",
                dueOn = "2026-12-20",
                repeat = true,
            )
        val weeks =
            listOf(
                PlanWeek(1, "2026-12-16", "2026-12-20", tasks = listOf(task, task.copy(id = 2, seriesKey = "b"))),
                PlanWeek(2, "2026-12-21", "2026-12-27", isCurrent = true, tasks = listOf(task.copy(id = 3))),
            )
        val page = page(emptyList(), emptyMap(), weeks)
        assertEquals(2, page.weeklyPractices())
        assertEquals(2, page.weekInFocus()?.number)
        assertTrue(page.plan.examDateUnset())
        assertFalse(page.plan.copy(examDate = "2027-02-01").examDateUnset())

        val later = weeks.map { it.copy(isCurrent = false) }
        assertEquals(1, page(emptyList(), emptyMap(), later, StudyPlanRow.STATE_UPCOMING).weekInFocus()?.number)
        assertNull(page(emptyList(), emptyMap(), later, "finished").weekInFocus())
    }
}
