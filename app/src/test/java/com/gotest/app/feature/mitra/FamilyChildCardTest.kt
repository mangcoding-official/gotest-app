package com.gotest.app.feature.mitra

import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.domain.ChildLastAttempt
import com.gotest.app.feature.mitra.domain.ChildPlan
import com.gotest.app.feature.mitra.domain.ChildTopicRef
import com.gotest.app.feature.mitra.domain.FamilyChildRow
import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.PortalAppPage
import com.gotest.app.feature.mitra.domain.portalAppPage
import com.gotest.app.feature.mitra.ui.AttemptCounts
import com.gotest.app.feature.mitra.ui.ChildAction
import com.gotest.app.feature.mitra.ui.ChildText
import com.gotest.app.feature.mitra.ui.LastActive
import com.gotest.app.feature.mitra.ui.childAction
import com.gotest.app.feature.mitra.ui.counts
import com.gotest.app.feature.mitra.ui.daysLeftText
import com.gotest.app.feature.mitra.ui.lastActive
import com.gotest.app.feature.mitra.ui.subjectColor
import com.gotest.app.feature.mitra.ui.targetText
import com.gotest.app.feature.mitra.ui.weekTasksText
import com.gotest.app.feature.ruang.ui.tasks.topicColor
import com.gotest.app.feature.ruang.ui.tasks.weekStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The keluarga's child card (T-108 / DEC-194): `children[]` of `GET /mitra/{code}` and the web card's words. */
class FamilyChildCardTest {
    private val json = NetworkModule.provideJson()

    private fun page(children: String): MitraPortalPage =
        json.decodeFromString(
            MitraPortalPage.serializer(),
            """{"organization":{"name":"Keluarga Ayu","code":"KELAYU"},"role":"pengelola"$children}""",
        )

    @Test
    fun aChildWithEveryFieldReads() {
        val child = page(""","children":[$FULL]""").children!!.single()

        assertEquals(1201L, child.userId)
        assertEquals("SMP", child.educationLevelLabel)
        val attempt = checkNotNull(child.lastAttempt)
        assertEquals("Latihan Pecahan", attempt.practiceName)
        assertEquals(72.5, attempt.score, 0.0)
        assertEquals(100.0, attempt.scale)
        assertEquals(AttemptCounts(8, 1, 1), attempt.counts())
        assertEquals(2, child.openPracticeCount)
        val plan = checkNotNull(child.plan)
        assertEquals(31L, plan.id)
        assertEquals("TKA SMP 2027", plan.examTarget)
        assertEquals("2027-04-20", plan.examDate)
        assertEquals(128, plan.daysLeft)
        assertEquals(42.0, plan.percentDone)
        assertEquals("slipping", plan.weekStatus)
        assertEquals(listOf("red", "green"), plan.topics.map { it.color })
        assertEquals(ChildTopicRef("mat.pecahan", "Pecahan"), plan.suggestionTopic)
        assertEquals(5, child.activeDays7)
        assertEquals("2026-12-11T03:00:00+00:00", child.lastActiveAt)
        assertEquals("Fisika", child.weakestSubject?.name)
        assertEquals(81.5, child.strongestSubject?.percent)
        assertEquals(64, child.strongestSubject?.total)
    }

    @Test
    fun nullsAndANullPlanRead() {
        val child =
            page(
                ""","children":[{"userId":7,"name":"Tono","educationLevel":null,"educationLevelLabel":null,
                "lastAttempt":null,"openPracticeCount":0,"plan":null,"activeDays7":0,"lastActiveAt":null,
                "weakestSubject":null,"strongestSubject":null}]""",
            ).children!!.single()

        assertNull(child.plan)
        assertNull(child.lastAttempt)
        assertEquals(0, child.activeDays7)
        assertFalse(child.practiced)
        assertTrue(child.subjects.isEmpty())
        val noTarget =
            page(""","children":[{"userId":8,"name":"Ani","plan":$PLAN_WITHOUT_TARGET}]""").children!!.single().plan
        assertNull(checkNotNull(noTarget).examTarget)
        assertNull(noTarget.percentDone)
        assertNull(noTarget.suggestionTopic)
    }

    @Test
    fun anOlderServerWithoutTheNewKeysStillReads() {
        val child =
            page(
                ""","children":[{"userId":7,"name":"Raka","educationLevel":"sma","openPracticeCount":1,
                "lastAttempt":{"practiceName":"Latihan Lama","score":90,"scale":null,
                "submittedAt":"2026-12-01T02:00:00+00:00"}}]""",
            ).children!!.single()

        assertNull(child.plan)
        assertNull(child.activeDays7)
        assertNull(checkNotNull(child.lastAttempt).counts())
        // Without lastActiveAt the last attempt tells when the child practiced.
        assertEquals("2026-12-01T02:00:00+00:00", child.lastSeenAt)
        assertTrue(child.practiced)
        assertNull(page("").children)
    }

    @Test
    fun weekStatusAndTopicColoursFollowTheWeb() {
        assertEquals(R.string.week_on_track to GotestChipTone.Green, weekStatus("on_track"))
        assertEquals(R.string.week_slipping to GotestChipTone.Yellow, weekStatus("slipping"))
        assertEquals(R.string.week_behind to GotestChipTone.Red, weekStatus("behind"))
        assertEquals(R.string.week_upcoming to GotestChipTone.Grey, weekStatus("upcoming"))
        assertEquals(R.string.week_nothing_due to GotestChipTone.Grey, weekStatus("nothing_due"))
        assertEquals(R.string.topic_red to GotestChipTone.Red, topicColor("red"))
        assertEquals(R.string.topic_yellow to GotestChipTone.Yellow, topicColor("yellow"))
        assertEquals(R.string.topic_green to GotestChipTone.Green, topicColor("green"))
        assertEquals(R.string.topic_gray to GotestChipTone.Grey, topicColor("gray"))
        assertEquals("green", subjectColor(75.0))
        assertEquals("yellow", subjectColor(74.9))
        assertEquals("yellow", subjectColor(60.0))
        assertEquals("red", subjectColor(59.5))
    }

    @Test
    fun lastAttemptCountsNeedTheCorrectCount() {
        assertEquals(AttemptCounts(8, 0, 0), ChildLastAttempt("L", 80.0, correct = 8).counts())
        assertEquals(AttemptCounts(3, 2, 1), ChildLastAttempt("L", 50.0, correct = 3, wrong = 2, empty = 1).counts())
        assertNull(ChildLastAttempt("L", 80.0, wrong = 2).counts())
    }

    @Test
    fun targetDaysLeftAndThisWeek() {
        val plan = ChildPlan(id = 1, title = "Rencana", examTarget = "UTBK 2027", examDate = "2027-04-20")
        assertEquals(ChildText(R.string.family_child_target_exam, listOf("UTBK 2027", "20 Apr")), targetText(plan))
        assertEquals(
            ChildText(R.string.family_child_target_plan, listOf("20 Apr")),
            targetText(plan.copy(examTarget = null)),
        )
        assertEquals(ChildText(R.string.family_child_days_left, listOf(12)), daysLeftText(12))
        assertEquals(ChildText(R.string.family_child_today), daysLeftText(0))
        assertNull(weekTasksText(plan))
        assertEquals(
            ChildText(R.string.family_child_week_done_left, listOf(1, 3)),
            weekTasksText(plan.copy(weekDone = 1, weekCounted = 4)),
        )
        assertEquals(
            ChildText(R.string.family_child_week_done, listOf(3)),
            weekTasksText(plan.copy(weekDone = 3, weekCounted = 3)),
        )
    }

    @Test
    fun lastActiveIsRelativeInJakartaTime() {
        val today = LocalDate.parse("2026-12-12")
        // 17.00 UTC on the 11th is 00.00 WIB on the 12th.
        assertEquals(LastActive.Today, lastActive("2026-12-11T17:00:00+00:00", today))
        assertEquals(LastActive.Yesterday, lastActive("2026-12-11T16:59:00+00:00", today))
        assertEquals(LastActive.DaysAgo(6), lastActive("2026-12-06T03:00:00+00:00", today))
        assertEquals(LastActive.On(LocalDate.parse("2026-12-05")), lastActive("2026-12-05T03:00:00+00:00", today))
        assertEquals(LastActive.Today, lastActive("2026-12-13T01:00:00+00:00", today))
        assertNull(lastActive("kemarin", today))
    }

    @Test
    fun theNextStepFollowsThePlanAndPractice() {
        val plan = ChildPlan(id = 31, title = "Rencana", examDate = "2027-04-20")
        val child =
            FamilyChildRow(userId = 7, name = "Raka", plan = plan.copy(suggestionTopic = ChildTopicRef("k", "Peluang")))
        assertEquals(
            ChildAction(
                ChildText(R.string.family_child_action_suggest, listOf("Peluang")),
                "perkembangan/7?rencana=31",
            ),
            childAction(child, practiceOpen = true),
        )
        assertEquals(
            ChildAction(ChildText(R.string.family_child_action_open_plan), "rencana/31"),
            childAction(child.copy(plan = plan), practiceOpen = true),
        )
        val practiced = FamilyChildRow(userId = 7, name = "Raka", lastActiveAt = "2026-12-11T03:00:00+00:00")
        assertEquals(
            ChildAction(ChildText(R.string.family_child_action_create_plan, listOf("Raka")), "rencana"),
            childAction(practiced, practiceOpen = false),
        )
        val never = FamilyChildRow(userId = 7, name = "Raka")
        assertEquals(
            ChildAction(ChildText(R.string.family_child_action_first_practice, listOf("Raka")), "latihan"),
            childAction(never, practiceOpen = true),
        )
        assertNull(childAction(never, practiceOpen = false))
        assertEquals(PortalAppPage.StudentProgress(7, 31), portalAppPage("perkembangan/7?rencana=31"))
        assertNull(portalAppPage("rencana/31?x=1"))
    }

    private companion object {
        const val PLAN_WITHOUT_TARGET =
            """{"id":2,"title":"Latihan rutin","examTarget":null,"examDate":"2027-01-10","daysLeft":29,
            "percentDone":null,"weekStatus":"nothing_due","weekDone":0,"weekCounted":0,"topics":[],
            "suggestionTopic":null}"""

        const val FULL =
            """{"userId":1201,"name":"Budi","educationLevel":"smp","educationLevelLabel":"SMP",
            "lastAttempt":{"practiceName":"Latihan Pecahan","score":72.5,"scale":100,
            "submittedAt":"2026-12-11T03:00:00+00:00","correct":8,"wrong":1,"empty":1},
            "openPracticeCount":2,
            "plan":{"id":31,"title":"Persiapan TKA","examTarget":"TKA SMP 2027","examDate":"2027-04-20",
            "daysLeft":128,"percentDone":42,"weekStatus":"slipping","weekDone":1,"weekCounted":3,
            "topics":[{"key":"mat.pecahan","name":"Pecahan","color":"red"},
            {"key":"mat.bilangan","name":"Bilangan Bulat","color":"green"}],
            "suggestionTopic":{"key":"mat.pecahan","name":"Pecahan"}},
            "activeDays7":5,"lastActiveAt":"2026-12-11T03:00:00+00:00",
            "weakestSubject":{"name":"Fisika","percent":48,"total":25},
            "strongestSubject":{"name":"Matematika","percent":81.5,"total":64}}"""
    }
}
