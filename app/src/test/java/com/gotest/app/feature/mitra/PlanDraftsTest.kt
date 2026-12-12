package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.CopyDraft
import com.gotest.app.feature.mitra.domain.GotestFallback
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.OfficialTopic
import com.gotest.app.feature.mitra.domain.PickedPackage
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlanDraft
import com.gotest.app.feature.mitra.domain.PlanStudentOption
import com.gotest.app.feature.mitra.domain.PlanTask
import com.gotest.app.feature.mitra.domain.PlanWeek
import com.gotest.app.feature.mitra.domain.RecordDraft
import com.gotest.app.feature.mitra.domain.RecordMode
import com.gotest.app.feature.mitra.domain.StudyPlanRow
import com.gotest.app.feature.mitra.domain.StudyTaskForm
import com.gotest.app.feature.mitra.domain.TaskChild
import com.gotest.app.feature.mitra.domain.TaskDraft
import com.gotest.app.feature.mitra.domain.TaskFormRules
import com.gotest.app.feature.mitra.domain.TopicChoice
import com.gotest.app.feature.mitra.domain.TopicOptions
import com.gotest.app.feature.mitra.domain.weekCountOf
import com.gotest.app.feature.ruang.domain.MitraRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules of the web's plan forms (PlanFormModal, TaskFormModal, RecordModal, CopyModal), T-058 A4-5. */
class PlanDraftsTest {
    private val plan =
        StudyPlanRow(
            id = 31,
            title = "PTS",
            examDate = "2027-01-15",
            startsOn = "2026-12-02",
            weekCount = 7,
            state = StudyPlanRow.STATE_RUNNING,
            categoryId = 5,
        )
    private val topics =
        listOf(OfficialTopic(12, "Trigonometri", "Matematika"), OfficialTopic(7, "Peluang", "Matematika"))

    private fun page(categoryId: Long? = 5) =
        PlanDetailPage(
            organization = MitraRef("SMA Nusantara", "SMANUS"),
            plan = plan.copy(categoryId = categoryId),
            topicOptions = TopicOptions(topics),
            gotestFallback =
                GotestFallback(
                    "Belum ada soal Gotest untuk topik ini.",
                    questionCounts = mapOf("12" to 240),
                ),
            canManage = true,
            canCreate = true,
        )

    @Test
    fun weeksRunMondayToSundayFromTheStartToTheExam() {
        // Wednesday 2 December to Friday 15 January: the weeks of 30 November to 11 January.
        assertEquals(7, weekCountOf("2026-12-02", "2027-01-15"))
        assertEquals(1, weekCountOf("2026-12-07", "2026-12-13"))
        assertNull(weekCountOf("2026-12-07", ""))
        assertNull(weekCountOf("2026-12-07", "2026-12-01"))
    }

    @Test
    fun aNewPlanTakesTheExamOfTheFirstChildTickedWhileItIsEmpty() {
        val budi = PlanStudentOption(1101, "Budi", "TKA SD", "2027-04-20")
        val draft = PlanDraft.of(null, "2026-12-07").toggleStudent(1101, budi, creating = true)

        assertEquals(setOf(1101L), draft.studentIds)
        assertEquals("2027-04-20", draft.examDate)
        assertEquals("TKA SD", draft.examTarget)
        // Changing a plan keeps its own exam.
        val editing = PlanDraft.of(plan, "2026-12-07").toggleStudent(1101, budi, creating = false)
        assertEquals("2027-01-15", editing.examDate)
    }

    @Test
    fun aNewPlanFillsTheExamDateThirtyDaysOutUntilSomeoneChoosesOne() {
        val draft = PlanDraft.of(null, "2026-12-07")
        assertEquals("2027-01-06", draft.examDate)
        // It follows a new start, gives way to the child's profile date, and stays once chosen by hand.
        assertEquals("2027-01-09", draft.withStart("2026-12-10").examDate)
        val budi = PlanStudentOption(1101, "Budi", "TKA SD", "2027-04-20")
        assertEquals("2027-04-20", draft.toggleStudent(1101, budi, creating = true).examDate)
        val chosen = draft.withExamDate("2027-02-01")
        assertEquals("2027-02-01", chosen.withStart("2026-12-10").examDate)
        assertEquals("2027-02-01", chosen.toggleStudent(1101, budi, creating = true).examDate)
    }

    @Test
    fun anEmptyExamDateIsLeftToTheServerAndRecordedScoresAlwaysCount() {
        val draft = PlanDraft.of(null, "2026-12-07").withExamDate("").copy(title = "PTS", studentIds = setOf(1101))

        // The server's default: 30 days after Monday 7 December is Wednesday 6 January, five weeks.
        assertEquals("2027-01-06", draft.examDateOrDefault)
        assertEquals(5, draft.weekCount())
        assertEquals(1, draft.tasksOutside(listOf(task(1, "2027-01-07"), task(2, "2027-01-06"))))
        assertNull(draft.body().examDate)
        assertTrue(draft.body().countManualScores)
        assertEquals("2027-01-15", draft.copy(examDate = "2027-01-15").body().examDate)
    }

    @Test
    fun movingTheDatesInwardCountsTheTasksWithoutResultsThatGo() {
        val tasks =
            listOf(
                task(1, "2027-01-14"),
                task(2, "2027-01-14", hasResults = true),
                task(3, "2026-12-03"),
            )
        assertEquals(1, PlanDraft.of(plan, "x").copy(examDate = "2027-01-10").tasksOutside(tasks))
        assertEquals(0, PlanDraft.of(plan, "x").tasksOutside(tasks))
    }

    @Test
    fun aTopicWithGotestQuestionsOffersGotestAndOneWithoutOffersTheFallback() {
        val withStock = TaskDraft(workOn = "2026-12-08").chooseTopic(TopicChoice.Official(12), topics)
        val rules = TaskFormRules.of(withStock, page(), null)
        assertTrue(rules.showGotest)
        assertFalse(rules.showFallback)
        assertEquals(240, rules.gotestStock)
        // The topic fills the subject and the empty title.
        assertEquals("Matematika", withStock.subjectText)
        assertEquals("Trigonometri", withStock.title)

        val without = withStock.copy(type = PlanTask.TYPE_PRACTICE).chooseTopic(TopicChoice.Official(7), topics)
        val noStock = TaskFormRules.of(without, page(), null)
        assertFalse(noStock.showGotest)
        assertTrue(noStock.showFallback)
        // The Gotest choice that went away is not sent silently.
        assertEquals("", noStock.settle(without).type)
        // A plan without a category has no Gotest practice either.
        assertTrue(TaskFormRules.of(withStock, page(categoryId = null), null).showFallback)
    }

    @Test
    fun aTaskWithResultsKeepsItsGotestType() {
        val editing =
            task(
                9,
                "2026-12-08",
                hasResults = true,
            ).copy(type = PlanTask.TYPE_PRACTICE, topic = NamedOption(7, "Peluang"))
        val draft = TaskDraft.edit(editing)
        val rules = TaskFormRules.of(draft, page(), editing)

        assertTrue(rules.typeLocked)
        assertTrue(rules.showGotest)
        assertEquals(PlanTask.TYPE_PRACTICE, rules.settle(draft).type)
    }

    @Test
    fun aSuggestionsFormOpensWithItsFallbackAndADayInsideThePlan() {
        val form =
            StudyTaskForm(
                planId = 31,
                title = "Latihan Puisi",
                topicText = "Puisi",
                workOn = "2026-12-14",
                dueOn = "2026-12-20",
            )
        val draft = TaskDraft.create(plan, null, "2026-12-07", form)

        assertEquals(TopicChoice.Typed, draft.topic)
        assertTrue(draft.forcedFallback)
        assertTrue(TaskFormRules.of(draft, page(), null).showFallback)
        assertEquals("70", draft.minScore)
        // The form travels to the plan page as a navigation argument.
        assertEquals(form, StudyTaskForm.fromArgument(form.toArgument()))
        assertNull(StudyTaskForm.fromArgument("{"))

        // A new task of a week starts today when today is in it, else on its first day.
        val week = PlanWeek(3, "2026-12-14", "2026-12-20")
        assertEquals("2026-12-14", TaskDraft.create(plan, week, "2026-12-07").workOn)
        assertEquals("2026-12-16", TaskDraft.create(plan, week, "2026-12-16").workOn)
    }

    @Test
    fun aQuizSendsNoTargetAndALatihanOfTheBankSoalIsNotRepeated() {
        val quiz = TaskDraft(type = PlanTask.TYPE_QUIZ, title = "Kuis", targetQuestions = "10", workOn = "2026-12-08")
        assertNull(quiz.body(null).targetQuestions)

        val practice =
            TaskDraft(title = "", workOn = "2026-12-08", repeatWeekly = true)
                .choosePractice(PickedPackage(801, "Latihan Bab 2", 15, own = true))
        val body = practice.body(null)
        assertEquals(PlanTask.TYPE_PRACTICE, body.type)
        assertEquals("Latihan Bab 2", body.title)
        assertEquals(801L, body.packageId)
        assertEquals(false, body.repeatWeekly)
        // The scope goes only with a weekly task.
        assertNull(practice.copy(scope = TaskDraft.SCOPE_FOLLOWING).body(task(1, "2026-12-08")).scope)
        assertEquals(
            "following",
            practice.copy(scope = TaskDraft.SCOPE_FOLLOWING).body(task(1, "2026-12-08").copy(repeat = true)).scope,
        )
    }

    @Test
    fun aRecordOpensInTheWayItWasMade() {
        val counted = TaskChild(1101, "Budi", "done", scoreLabel = "8 dari 10", score = 80.0, recordedBy = "staff")
        val draft = RecordDraft.of(task(1, "2026-12-08").copy(targetQuestions = 10), counted)
        assertEquals(RecordMode.Count, draft.mode)
        assertEquals("8", draft.correct)
        assertEquals("10", draft.total)
        assertEquals("", draft.score)

        val noScore = TaskChild(1102, "Ani", "done", recordedBy = "staff")
        assertEquals(RecordMode.None, RecordDraft.of(task(1, "2026-12-08"), noScore).mode)
        // Done without a score only for a task without a target.
        assertEquals(
            listOf(RecordMode.Score, RecordMode.Count),
            RecordDraft.modes(task(1, "x").copy(targetQuestions = 5)),
        )
        val scored = RecordDraft.of(task(1, "x"), TaskChild(1103, "Cici", "done", score = 82.5, recordedBy = "staff"))
        assertEquals("82,5", scored.score)
    }

    @Test
    fun aCopyTakesTheSharedProfileDateOrThePlans() {
        val students =
            listOf(
                PlanStudentOption(1, "A", examDate = "2027-02-01"),
                PlanStudentOption(2, "B", examDate = "2027-03-01"),
            )
        assertEquals("2027-02-01", CopyDraft(setOf(1)).fallbackDate(students, plan))
        assertEquals("2027-01-15", CopyDraft(setOf(1, 2)).fallbackDate(students, plan))
        assertEquals(1, CopyDraft().skipped(listOf(task(1, "2027-02-10"), task(2, "2027-01-10")), "2027-02-01"))
        assertNull(CopyDraft(setOf(1)).body().examDate)
    }

    private fun task(
        id: Long,
        workOn: String,
        hasResults: Boolean = false,
    ) = PlanTask(
        id = id,
        type = PlanTask.TYPE_EXTERNAL,
        title = "T$id",
        workOn = workOn,
        dueOn = workOn,
        hasResults = hasResults,
    )
}
