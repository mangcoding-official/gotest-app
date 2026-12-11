package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.GuideBlock
import com.gotest.app.feature.mitra.domain.GuideContent
import com.gotest.app.feature.mitra.domain.GuideContext
import com.gotest.app.feature.mitra.domain.GuidePage
import com.gotest.app.feature.mitra.domain.GuideSection
import com.gotest.app.feature.mitra.domain.GuideWords
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PortalPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Mendaftarkan anak/siswa" of Panduan follows `organization.type` of `GET /mitra/{kode}/panduan`. */
class GuideFamilyTest {
    private val school = GuideWords("siswa", "Siswa", "pengajar", "Pengajar")
    private val family = GuideWords("anak", "Anak", "orang tua dan tutor", "Orang tua dan tutor")
    private val closed = PortalPages(classes = false, eventCodes = false, sessions = false, activity = false)

    private fun context(
        type: String?,
        role: String,
        words: GuideWords = if (type == "keluarga") family else school,
    ) = GuideContext(
        page = GuidePage(MitraRef("Mitra", "M1", type), role),
        words = words,
        family = words == family,
        features = emptyMap(),
        bankOpen = true,
        pages = if (words == family) closed else PortalPages(),
        date = { "1 April 2027" },
    )

    private fun enrolment(context: GuideContext): GuideSection? =
        GuideContent.sections(context).firstOrNull { it.id == "siswa" }

    private fun leads(section: GuideSection): List<String?> =
        section.blocks
            .filterIsInstance<GuideBlock.Steps>()
            .single()
            .items
            .map { it.lead }

    @Test
    fun aKeluargaManagerReadsTheThreeWaysWithTambahAnakFirst() {
        val section = checkNotNull(enrolment(context("keluarga", "pengelola")))

        assertEquals("Mendaftarkan anak", section.title)
        assertEquals(
            GuideBlock.Text("Ada tiga cara dari menu Anak. Cara pertama yang paling mudah."),
            section.blocks.first(),
        )
        assertEquals(listOf("Tambah anak.", "Undang lewat email.", "Unggah daftar."), leads(section))
        val steps = section.blocks.filterIsInstance<GuideBlock.Steps>().single()
        assertTrue(steps.ordered)
        assertTrue(steps.items[0].text.startsWith("Di menu Anak, tekan Tambah anak"))
        assertTrue(steps.items[0].text.endsWith("Bila lupa, tekan Atur ulang PIN."))
        assertTrue(steps.items[1].text.endsWith("Tautan berlaku sekali pakai selama 7 hari."))
        assertTrue(steps.items[2].text.endsWith("Anak tanpa email ditambahkan lewat Tambah anak."))
        assertFalse(section.blocks.any { it is GuideBlock.Text && it.text.contains("Undang satu per satu") })
    }

    @Test
    fun aKeluargaTutorSeesTheSectionWithOnlyTambahAnak() {
        val section = checkNotNull(enrolment(context("keluarga", "pengajar")))

        assertEquals(listOf("Tambah anak."), leads(section))
        assertEquals(1, section.blocks.size)
    }

    @Test
    fun aSchoolKeepsTheOldTextForTheManagerOnly() {
        val section = checkNotNull(enrolment(context("sekolah", "pengelola")))

        assertEquals(GuideBlock.Text("Ada tiga cara dari menu Siswa:"), section.blocks.first())
        assertEquals(listOf("Undang satu per satu.", "Unggah daftar.", "Kode event."), leads(section))
        assertNull(enrolment(context("sekolah", "pengajar")))
    }

    @Test
    fun withoutATypeFromAnOlderServerTheOldRulesStay() {
        // Keluarga words but no `organization.type`: the email invitation text, and no section for the tutor.
        val section = checkNotNull(enrolment(context(null, "pengelola", family)))

        assertEquals("Undang satu per satu.", leads(section).first())
        assertNull(enrolment(context(null, "pengajar", family)))
    }
}
