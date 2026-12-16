package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.ActivityEntry
import com.gotest.app.feature.mitra.domain.ActivityLabels
import com.gotest.app.feature.mitra.domain.GuideBlock
import com.gotest.app.feature.mitra.domain.GuideContent
import com.gotest.app.feature.mitra.domain.GuideContext
import com.gotest.app.feature.mitra.domain.GuidePage
import com.gotest.app.feature.mitra.domain.GuidePlan
import com.gotest.app.feature.mitra.domain.GuideWords
import com.gotest.app.feature.mitra.domain.StudentSeats
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PortalPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Panduan (web Mitra/Guide) and Catatan Aktivitas wording (web Mitra/Activity `describe`), T-058 A4-2b. */
class GuideContentTest {
    private companion object {
        val SEATS = StudentSeats(used = 5, pending = 2, limit = 1000)

        /** A Mitra without the pages that can be closed. */
        val CLOSED = PortalPages(classes = false, eventCodes = false, sessions = false, activity = false)
    }

    private val school = GuideWords("siswa", "Siswa", "pengajar", "Pengajar")

    private fun context(
        role: String = "pengelola",
        plan: GuidePlan? = GuidePlan("Sekolah 1000", 1000, 5, "2027-04-01T00:00:00+07:00"),
        features: Map<String, Boolean> = emptyMap(),
        bankOpen: Boolean = true,
        neverHadPlan: Boolean = false,
        aiAvailable: Boolean = false,
        pages: PortalPages = PortalPages(),
    ) = GuideContext(
        page = GuidePage(MitraRef("SMA Nusantara", "SMANUS"), role, plan, SEATS, neverHadPlan, aiAvailable),
        words = school,
        features = features,
        bankOpen = bankOpen,
        pages = pages,
        date = { "1 April 2027" },
    )

    private fun ids(context: GuideContext) = GuideContent.sections(context).map { it.id }

    @Test
    fun aManagerWithEverythingReadsEverySectionInTheWebsOrderButAi() {
        assertEquals(
            listOf(
                "mulai",
                "siswa",
                "pengajar",
                "kelas",
                "bank-soal",
                "menyusun-latihan",
                "menyusun-tryout",
                "ujian",
                "temukan-soal",
                "rencana",
                "simulasi",
                "latihan",
                "main-bareng",
                "perkembangan",
                "pengaturan",
                "bantuan",
            ),
            ids(context()),
        )
    }

    @Test
    fun aiShowsAfterTheBankWhenTheServerOpensItAndLinksToTheBankOnTheWeb() {
        val sections = GuideContent.sections(context(aiAvailable = true))
        val ids = sections.map { it.id }

        assertEquals(ids.indexOf("bank-soal") + 1, ids.indexOf("ai"))
        val ai = sections.first { it.id == "ai" }
        assertEquals("Buat soal dengan AI", ai.title)
        assertEquals(GuideBlock.WebLink("Buka Bank Soal", "bank-soal"), ai.blocks.last())
        val keys = (ai.blocks[1] as GuideBlock.Text).text
        assertTrue(keys.contains("(Pengaturan → Kunci AI, atau Pengaturan Mitra → Kunci AI) atau di gotest.id"))
        // Without the Bank Soal there is no AI either, as on the web.
        assertFalse("ai" in ids(context(aiAvailable = true, bankOpen = false)))
        val teacher = GuideContent.sections(context(role = "pengajar", aiAvailable = true)).first { it.id == "ai" }
        assertFalse((teacher.blocks[1] as GuideBlock.Text).text.contains("Pengaturan Mitra"))
    }

    @Test
    fun aTeacherWithoutBankOrStudyPlansReadsOnlyTheirParts() {
        val sections = ids(context(role = "pengajar", features = mapOf("study_plans" to false), bankOpen = false))

        assertFalse("siswa" in sections)
        assertFalse("pengaturan" in sections)
        assertFalse("bank-soal" in sections)
        assertFalse("ujian" in sections)
        assertFalse("rencana" in sections)
        assertTrue("menyusun-latihan" in sections)
    }

    @Test
    fun theStartSaysThePlanSeatsAndRole() {
        val start = GuideContent.sections(context()).first()
        val texts = start.blocks.filterIsInstance<GuideBlock.Text>().map { it.text }

        assertEquals(
            "Paket saat ini Sekolah 1000, berlaku sampai 1 April 2027. Kursi siswa terpakai 5 dari 1.000, termasuk 2 " +
                "undangan yang belum diterima.",
            texts[1],
        )
        assertTrue(texts[2].startsWith("Sebagai pengelola"))
    }

    @Test
    fun withoutAPlanTheStartTellsANewMitraToChooseOne() {
        val never = GuideContent.sections(context(plan = null, neverHadPlan = true)).first()
        val ended = GuideContent.sections(context(plan = null)).first()

        assertEquals(
            "Paket SMA Nusantara belum ada. Pilih paket di Pengaturan untuk mulai menambah siswa.",
            (never.blocks[1] as GuideBlock.Text).text,
        )
        assertTrue((ended.blocks[1] as GuideBlock.Text).text.contains("Siswa tidak bisa mengerjakan"))
    }

    @Test
    fun aMitraWithoutThePagesReadsNoSectionOrStepAboutThem() {
        // No Kelas, Kode event, Try Out sekolah, or Catatan Aktivitas (web Guide, a19d89f1).
        val manager = GuideContent.sections(context(pages = CLOSED))
        val ids = manager.map { it.id }
        val links = manager.flatMap { it.blocks }.filterIsInstance<GuideBlock.WebLink>().map { it.path }
        val students = manager.first { it.id == "siswa" }
        val teachers = manager.first { it.id == "pengajar" }

        assertFalse("kelas" in ids || "menyusun-tryout" in ids || "simulasi" in ids)
        assertFalse("simulasi" in links)
        assertEquals("Ada dua cara dari menu Siswa:", (students.blocks[0] as GuideBlock.Text).text)
        val ways = (students.blocks[1] as GuideBlock.Steps).items.map { it.lead }
        assertEquals(listOf("Undang satu per satu.", "Unggah daftar."), ways)
        assertEquals(1, teachers.blocks.size)
        assertEquals("Pengaturan", manager.first { it.id == "pengaturan" }.title)
        assertEquals(
            "Sebagai pengelola, Anda mengatur siswa, pengajar, dan latihan Mitra.",
            (manager.first().blocks[2] as GuideBlock.Text).text,
        )
        val teacher = ids(context(role = "pengajar", pages = CLOSED))
        assertFalse("kelas" in teacher || "menyusun-tryout" in teacher || "simulasi" in teacher)
    }

    @Test
    fun aSchoolWithOneClosedPageLosesOnlyThatPage() {
        val sections = GuideContent.sections(context(pages = PortalPages(sessions = false)))
        val ids = sections.map { it.id }

        assertFalse("menyusun-tryout" in ids || "simulasi" in ids)
        assertTrue("kelas" in ids)
        val ways = sections.first { it.id == "siswa" }.blocks[1] as GuideBlock.Steps
        assertEquals("Kode event.", ways.items.last().lead)
        assertEquals("Catatan Aktivitas dan Pengaturan", sections.first { it.id == "pengaturan" }.title)
        assertEquals(
            "Sebagai pengelola, Anda mengatur siswa, pengajar, kelas, dan latihan Mitra.",
            (sections.first().blocks[2] as GuideBlock.Text).text,
        )
    }

    @Test
    fun aSchoolStillReadsAboutClassesTryOutEventCodesAndActivity() {
        val sections = GuideContent.sections(context())
        val students = sections.first { it.id == "siswa" }.blocks[1] as GuideBlock.Steps

        assertEquals("Kode event.", students.items.last().lead)
        assertEquals(2, sections.first { it.id == "pengajar" }.blocks.size)
        assertEquals("Catatan Aktivitas dan Pengaturan", sections.first { it.id == "pengaturan" }.title)
    }

    @Test
    fun aTeacherReadsAboutTheirOwnClasses() {
        val blocks = GuideContent.sections(context(role = "pengajar")).flatMap { it.blocks }

        assertTrue(blocks.filterIsInstance<GuideBlock.Text>().any { "kelas Anda" in it.text })
    }

    @Test
    fun guideLinksOpenTheWebPagesTheyExplainAndHelpOpensBantuan() {
        val sections = GuideContent.sections(context())
        val links = sections.flatMap { it.blocks }.filterIsInstance<GuideBlock.WebLink>().map { it.path }

        assertEquals(listOf("bank-soal", "latihan", "simulasi", "ujian", "temukan-soal"), links)
        assertTrue(sections.last().blocks.last() is GuideBlock.HelpLink)
        assertEquals("Tak terbatas", GuideContent.seatLimit(null))
    }

    @Test
    fun activityRowsUseTheSpecialWordingThenActionAndThing() {
        fun entry(
            action: String,
            type: String?,
        ) = ActivityEntry(1, "2026-12-01T09:00:00+07:00", "Ardy", "pengelola", action, type)

        assertEquals("Membuat Try Out", ActivityLabels.describe(entry("created", "ExamSession"), "siswa", "pengajar"))
        assertEquals(
            "Membuat akun orang tua dan tutor",
            ActivityLabels.describe(entry("created", "OrganizationMember"), "anak", "orang tua dan tutor"),
        )
        val invited = ActivityLabels.describe(entry("invited", "OrganizationInvitation"), "siswa", "pengajar")
        assertEquals("Mengundang", invited)
        assertEquals("something_new", ActivityLabels.describe(entry("something_new", null), "siswa", "pengajar"))
        assertEquals("Orang tua dan tutor", ActivityLabels.roleLabel("pengajar", "Anak", "Orang tua dan tutor"))
    }
}
