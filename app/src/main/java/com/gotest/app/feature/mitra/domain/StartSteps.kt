package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.PortalPages

/** The steps of "Mulai dari sini" (web Mitra/Dashboard `startSteps`, spesifikasi 4.1). */
enum class StartStepKey { Classes, Questions, Practice, Children, Students, Results }

/** Which sentence the "latihan" step shows (web `startSteps`). */
enum class PracticeStepText {
    /** A pengajar without a class waits for the pengelola (M5). */
    Waiting,

    /** "…, lalu terbitkan untuk satu kelas atau semua {siswa}." */
    ManagerSchool,

    /** "…, lalu terbitkan untuk {anak}." */
    Family,

    /** "…, lalu terbitkan untuk kelas Anda." */
    Teacher,
}

/**
 * One step. [count] gives the done text ("3 kelas", "12 soal di Bank Soal"); [webPath] is the page of its button
 * under `/mitra/{code}`, null when there is no button (a pengajar waiting for a class).
 */
data class StartStep(
    val key: StartStepKey,
    val count: Int,
    val webPath: String?,
    /** The "latihan" step: "Berikan latihan untuk kelas Anda" instead of "Berikan latihan". */
    val forOwnClass: Boolean = false,
    val practiceText: PracticeStepText? = null,
    /** The "latihan" step: "Pilih soal dari Bank Soal" when the Bank Soal is open, else "Pilih topik soal Gotest". */
    val fromBank: Boolean = false,
) {
    val done: Boolean get() = count > 0
}

/** The link under the checklist: Panduan at the part that fits the open pages. */
enum class StartGuide(
    val anchor: String,
) {
    Bank("bank-soal"),
    Practice("menyusun-latihan"),
}

data class StartChecklist(
    val steps: List<StartStep>,
    val guide: StartGuide?,
) {
    val doneCount: Int get() = steps.count { it.done }

    /** The first open step with a button: its button is filled, the others outlined. */
    val next: StartStep? get() = steps.firstOrNull { !it.done && it.webPath != null }

    companion object {
        /**
         * Each step only when the role and the plan open its page; the server sends a null count for a closed Bank
         * Soal or Latihan. A pengelola: kelas, soal, latihan, siswa (a Keluarga: soal, latihan, anak). A pengajar:
         * soal and latihan; without a class the latihan step waits for the pengelola (M5). A Mitra without Kelas
         * (`pages.classes`, a keluarga) has no Kelas step and no waiting for one.
         */
        fun of(
            page: MitraPortalPage,
            family: Boolean,
            pages: PortalPages = PortalPages(),
            childrenWithResults: Int = 0,
            /** A parent's Beranda shows a card per child, which offers the first Latihan itself (T4). */
            childCards: Boolean = false,
        ): StartChecklist {
            val manager = page.isManager
            if (family && manager) return familyManager(page, pages, childrenWithResults, childCards)
            val bank = page.bankQuestionsCount
            val practice = page.publishedPracticeCount
            val steps = mutableListOf<StartStep>()
            if (manager && pages.classes) steps += StartStep(StartStepKey.Classes, page.classesCount, PATH_CLASSES)
            if (bank != null) steps += StartStep(StartStepKey.Questions, bank, PATH_WRITE_QUESTION)
            if (practice != null) steps += practiceStep(page, family, pages, practice, fromBank = bank != null)
            if (manager) {
                steps +=
                    if (family) {
                        StartStep(StartStepKey.Children, page.studentsCount, PATH_STUDENTS)
                    } else {
                        StartStep(StartStepKey.Students, page.studentsCount, PATH_CLASSES)
                    }
            }
            val guide =
                when {
                    bank != null -> StartGuide.Bank
                    practice != null -> StartGuide.Practice
                    else -> null
                }
            return StartChecklist(steps, guide)
        }

        /**
         * A parent's steps (T-061 L6): add a child, give a Latihan from Gotest's questions, then see the results.
         * Writing one's own questions stays in the menu (Bank Soal) instead of being the first step. While the child
         * cards show, "Beri latihan pertama untuk {anak}" is there, so the Latihan step keeps its words and drops its
         * button: one main button on Beranda (uji ruang keluarga 13 Des, T4; web `childGivesPractice`).
         */
        private fun familyManager(
            page: MitraPortalPage,
            pages: PortalPages,
            childrenWithResults: Int,
            childCards: Boolean,
        ): StartChecklist {
            val steps = mutableListOf(StartStep(StartStepKey.Children, page.studentsCount, PATH_STUDENTS))
            val practice = page.publishedPracticeCount
            if (practice != null) {
                val step = practiceStep(page, family = true, pages = pages, count = practice, fromBank = false)
                steps += if (childCards && page.planActive) step.copy(webPath = null) else step
                steps += StartStep(StartStepKey.Results, childrenWithResults, webPath = null)
            }
            return StartChecklist(steps, StartGuide.Practice.takeIf { practice != null })
        }

        private fun practiceStep(
            page: MitraPortalPage,
            family: Boolean,
            pages: PortalPages,
            count: Int,
            fromBank: Boolean,
        ): StartStep {
            val manager = page.isManager
            // A pengajar without a class waits; in a Mitra without Kelas (a keluarga) the tutor never does.
            val waiting = !manager && pages.classes && page.classesCount == 0
            return StartStep(
                key = StartStepKey.Practice,
                count = count,
                webPath = PATH_PRACTICE.takeUnless { waiting },
                forOwnClass = !manager && !family,
                practiceText =
                    when {
                        waiting -> PracticeStepText.Waiting
                        manager && !family -> PracticeStepText.ManagerSchool
                        family -> PracticeStepText.Family
                        else -> PracticeStepText.Teacher
                    },
                fromBank = fromBank,
            )
        }

        /** The card shows while the plan runs and a step is left; once every step is done it goes by itself. */
        fun isOpen(
            page: MitraPortalPage,
            checklist: StartChecklist,
        ): Boolean = page.planActive && checklist.steps.any { !it.done }

        private const val PATH_CLASSES = "kelas"
        private const val PATH_WRITE_QUESTION = "bank-soal/tulis"
        private const val PATH_PRACTICE = "latihan"
        private const val PATH_STUDENTS = "siswa"
    }
}
