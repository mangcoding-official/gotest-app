package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.PracticeStepText
import com.gotest.app.feature.mitra.domain.StartChecklist
import com.gotest.app.feature.mitra.domain.StartGuide
import com.gotest.app.feature.mitra.domain.StartStepKey
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PortalPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Mulai dari sini" as the web's `startSteps` builds it (Mitra/Dashboard, spesifikasi 4.1, M5). */
class StartChecklistTest {
    private companion object {
        /** A Mitra without Kelas (`pages.classes` false, a keluarga). */
        val NO_CLASSES = PortalPages(classes = false, eventCodes = false, sessions = false, activity = false)
    }

    private fun page(
        role: String = "pengelola",
        classes: Int = 0,
        students: Int = 0,
        bank: Int? = 0,
        practice: Int? = 0,
        planActive: Boolean = true,
    ) = MitraPortalPage(
        organization = MitraRef("Mitra", "M1"),
        role = role,
        planActive = planActive,
        classesCount = classes,
        studentsCount = students,
        bankQuestionsCount = bank,
        publishedPracticeCount = practice,
    )

    @Test
    fun managerOfASchoolHasClassesQuestionsPracticeAndStudents() {
        val checklist = StartChecklist.of(page(classes = 2, bank = 0, practice = 1, students = 0), family = false)

        assertEquals(
            listOf(StartStepKey.Classes, StartStepKey.Questions, StartStepKey.Practice, StartStepKey.Students),
            checklist.steps.map { it.key },
        )
        assertEquals(listOf(true, false, true, false), checklist.steps.map { it.done })
        assertEquals(listOf("kelas", "bank-soal/tulis", "latihan", "kelas"), checklist.steps.map { it.webPath })
        val practice = checklist.steps[2]
        assertEquals(PracticeStepText.ManagerSchool, practice.practiceText)
        assertFalse(practice.forOwnClass)
        assertTrue(practice.fromBank)
        assertEquals(2, checklist.doneCount)
        // The first open step with a button gets the filled button.
        assertEquals(StartStepKey.Questions, checklist.next?.key)
        assertEquals(StartGuide.Bank, checklist.guide)
    }

    @Test
    fun managerOfAFamilyHasNoClassStepAndAddsChildren() {
        val checklist = StartChecklist.of(page(bank = null, practice = 0, students = 2), family = true, NO_CLASSES)

        // T-061 L6: a parent adds a child, gives a Latihan from Gotest's questions, then sees the results.
        assertEquals(
            listOf(StartStepKey.Children, StartStepKey.Practice, StartStepKey.Results),
            checklist.steps.map { it.key },
        )
        assertEquals(PracticeStepText.Family, checklist.steps[1].practiceText)
        assertFalse(checklist.steps[1].fromBank)
        assertEquals("siswa", checklist.steps[0].webPath)
        assertTrue(checklist.steps[0].done)
        assertNull("The results show in the card above, so the step has no button", checklist.steps[2].webPath)
        assertFalse(checklist.steps[2].done)
        assertEquals(StartGuide.Practice, checklist.guide)
        // A parent with a bank still starts with the children, not with writing questions.
        val withBank = StartChecklist.of(page(bank = 0, practice = 0, students = 0), true, NO_CLASSES, 1)
        assertEquals(StartStepKey.Children, withBank.steps.first().key)
        assertTrue(withBank.steps.none { it.key == StartStepKey.Questions })
        assertTrue(withBank.steps.last().done)
    }

    @Test
    fun aParentWithChildCardsHasOneMainButton() {
        // uji ruang keluarga 13 Des, T4: a child card offers "Beri latihan pertama", so the step keeps its words only.
        val page = page(bank = null, practice = 0, students = 1)
        val withCards = StartChecklist.of(page, family = true, pages = NO_CLASSES, childCards = true)
        val practice = withCards.steps.single { it.key == StartStepKey.Practice }

        assertNull(practice.webPath)
        assertEquals(PracticeStepText.Family, practice.practiceText)
        assertFalse(practice.done)
        assertNull("No filled button in the checklist", withCards.next)
        // Without the cards (still loading, or no child yet) the step keeps Buat Latihan.
        val withoutCards = StartChecklist.of(page, family = true, pages = NO_CLASSES)
        assertEquals("latihan", withoutCards.steps.single { it.key == StartStepKey.Practice }.webPath)
        // A plan that ended: the web keeps the step as it was.
        val ended = page(bank = null, students = 1, planActive = false)
        val endedSteps = StartChecklist.of(ended, family = true, pages = NO_CLASSES, childCards = true).steps
        assertEquals("latihan", endedSteps.single { it.key == StartStepKey.Practice }.webPath)
    }

    @Test
    fun teacherWithoutAClassWaitsForThePengelola() {
        val checklist = StartChecklist.of(page(role = "pengajar", classes = 0, bank = 3), family = false)

        assertEquals(listOf(StartStepKey.Questions, StartStepKey.Practice), checklist.steps.map { it.key })
        val practice = checklist.steps[1]
        assertEquals(PracticeStepText.Waiting, practice.practiceText)
        assertNull(practice.webPath)
        assertTrue(practice.forOwnClass)
        // Nothing left with a button: the waiting step has none.
        assertNull(checklist.next)
    }

    @Test
    fun teacherWithAClassPublishesForTheirClass() {
        val checklist = StartChecklist.of(page(role = "pengajar", classes = 1, bank = null), family = false)

        val practice = checklist.steps.single()
        assertEquals(PracticeStepText.Teacher, practice.practiceText)
        assertEquals("latihan", practice.webPath)
    }

    @Test
    fun theClassStepAndTheWaitFollowPagesNotTheType() {
        // A Mitra whose `pages` close Kelas has no Kelas step; one whose pages are open keeps it (web `classesOpen`).
        val school = StartChecklist.of(page(classes = 0, bank = null, practice = 0), family = false, NO_CLASSES)
        val teacher = StartChecklist.of(page(role = "pengajar", classes = 0, bank = null), family = false, NO_CLASSES)

        assertFalse(school.steps.any { it.key == StartStepKey.Classes })
        assertEquals("latihan", teacher.steps.single().webPath)
    }

    @Test
    fun teacherOfAFamilyNeverWaitsForAClass() {
        // Without Kelas (`pages.classes`, a keluarga) the tutor gives Latihan to the children, never "Menunggu kelas".
        val checklist = StartChecklist.of(page(role = "pengajar", classes = 0, bank = null), family = true, NO_CLASSES)

        val practice = checklist.steps.single()
        assertEquals(PracticeStepText.Family, practice.practiceText)
        assertEquals("latihan", practice.webPath)
        // A Keluarga's pengajar reads "Berikan latihan" like the pengelola.
        assertFalse(practice.forOwnClass)
        assertFalse(checklist.steps.any { it.webPath == "kelas" })
    }

    @Test
    fun closedPagesLeaveTheirStepsOut() {
        val checklist = StartChecklist.of(page(role = "pengajar", bank = null, practice = null), family = false)

        assertTrue(checklist.steps.isEmpty())
        assertNull(checklist.guide)
    }

    @Test
    fun theCardShowsWhileThePlanRunsAndAStepIsLeft() {
        val open = page(classes = 1, bank = 0, practice = 0, students = 0)
        assertTrue(StartChecklist.isOpen(open, StartChecklist.of(open, family = false)))

        val ended = page(planActive = false)
        assertFalse(StartChecklist.isOpen(ended, StartChecklist.of(ended, family = false)))

        val done = page(classes = 1, bank = 4, practice = 2, students = 30)
        assertFalse(StartChecklist.isOpen(done, StartChecklist.of(done, family = false)))
    }
}
