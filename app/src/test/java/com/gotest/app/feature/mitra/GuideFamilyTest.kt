package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.GuideBlock
import com.gotest.app.feature.mitra.domain.GuideContext
import com.gotest.app.feature.mitra.domain.GuideFamily
import com.gotest.app.feature.mitra.domain.GuidePage
import com.gotest.app.feature.mitra.domain.GuidePlan
import com.gotest.app.feature.mitra.domain.GuideSection
import com.gotest.app.feature.mitra.domain.GuideTopic
import com.gotest.app.feature.mitra.domain.GuideWords
import com.gotest.app.feature.mitra.domain.StudentSeats
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PortalPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.text.RegexOption.IGNORE_CASE

/** Panduan of a keluarga (T-071 D11): six topics, a search, and the anchors Beranda opens. */
class GuideFamilyTest {
    private fun topics(
        role: String = "pengelola",
        plan: GuidePlan? = GuidePlan("Keluarga", 3, 2, "2027-04-01T00:00:00+07:00"),
        features: Map<String, Boolean> = emptyMap(),
        bankOpen: Boolean = true,
        aiAvailable: Boolean = true,
        neverHadPlan: Boolean = false,
    ): List<GuideTopic> =
        GuideFamily.topics(
            GuideContext(
                page =
                    GuidePage(
                        organization = MitraRef("Keluarga Uji", "KELUJI", "keluarga"),
                        role = role,
                        plan = plan,
                        seats = StudentSeats(used = 1, pending = 1, limit = 3),
                        neverHadPlan = neverHadPlan,
                        aiAvailable = aiAvailable,
                    ),
                words = GuideWords("anak", "Anak", "orang tua dan tutor", "Orang tua dan tutor"),
                features = features,
                bankOpen = bankOpen,
                pages = PortalPages(classes = false, eventCodes = false, sessions = false, activity = false),
                date = { "1 April 2027" },
            ),
        )

    private fun section(
        topics: List<GuideTopic>,
        id: String,
    ): GuideSection = topics.flatMap { it.sections }.first { it.id == id }

    private fun texts(topics: List<GuideTopic>): List<String> =
        topics.flatMap { it.sections }.flatMap { section ->
            listOf(section.title) +
                section.blocks.flatMap { block ->
                    when (block) {
                        is GuideBlock.Text -> listOf(block.text)
                        is GuideBlock.Steps -> block.items.map { "${it.lead.orEmpty()} ${it.text}" }
                        is GuideBlock.WebLink -> listOf(block.label)
                        is GuideBlock.HelpLink -> listOf(block.label)
                    }
                }
        }

    @Test
    fun aParentReadsTheSixTopicsInOrder() {
        assertEquals(
            listOf(
                "Memantau anak",
                "Memberi Latihan",
                "Menulis soal",
                "Buat dengan AI",
                "Cara masuk anak",
                "Paket",
            ),
            topics().map { it.title },
        )
        val ids = topics().flatMap { it.sections }.map { it.id }
        assertEquals(ids.distinct(), ids)
    }

    @Test
    fun berandasAnchorsStillFindTheirSection() {
        assertEquals("menulis-soal", GuideFamily.topicOf(topics(), "bank-soal"))
        assertEquals("memberi-latihan", GuideFamily.topicOf(topics(), "menyusun-latihan"))
        assertNull(GuideFamily.topicOf(topics(), null))
        assertNull(GuideFamily.topicOf(topics(bankOpen = false), "bank-soal"))
    }

    @Test
    fun aTopicOutsideThePlanIsLeftOut() {
        val closed = topics(features = mapOf("practice" to false, "study_plans" to false), bankOpen = false)

        assertFalse(closed.any { it.id == "menulis-soal" || it.id == "buat-dengan-ai" })
        assertEquals(listOf("main-bareng"), closed.first { it.id == "memberi-latihan" }.sections.map { it.id })
        assertFalse(topics(aiAvailable = false).any { it.id == "buat-dengan-ai" })
    }

    @Test
    fun aTutorReadsOnlyTambahAnakAndNothingAboutMembers() {
        fun ways(role: String) =
            (section(topics(role), "siswa").blocks.single() as GuideBlock.Steps).items.map { it.lead }

        assertEquals(listOf("Tambah anak.", "Undang lewat email."), ways("pengelola"))
        assertEquals(listOf("Tambah anak."), ways("pengajar"))
        assertFalse(topics("pengajar").flatMap { it.sections }.any { it.id == "pengajar" })
    }

    @Test
    fun theGuideSpeaksAParentsWords() {
        val words = Regex("\\b(mitra|portal|siswa|terbitkan|naratif|naskah|pengelola|kelas)\\b", IGNORE_CASE)

        listOf("pengelola", "pengajar").forEach { role ->
            assertEquals(emptyList<String>(), texts(topics(role)).filter { words.containsMatchIn(it) })
        }
    }

    @Test
    fun paketSaysThePlanPlacesAndWhenThereIsNone() {
        fun now(topics: List<GuideTopic>) = (section(topics, "pengaturan").blocks.first() as GuideBlock.Text).text

        assertEquals(
            "Paket saat ini Keluarga, berlaku sampai 1 April 2027. Tempat anak terisi 1 dari 3, ditambah 1 undangan " +
                "yang belum diterima.",
            now(topics()),
        )
        assertTrue(now(topics(plan = null)).startsWith("Paket keluarga sudah berakhir."))
        assertTrue(now(topics(plan = null, neverHadPlan = true)).startsWith("Keluarga Anda belum punya paket."))
    }

    @Test
    fun theSearchKeepsTheSectionsWithEveryWord() {
        val pin = GuideFamily.search(topics(), "  ganti PIN ")

        assertEquals(listOf("cara-masuk-anak"), pin.map { it.id })
        assertEquals(listOf("masuk-anak"), pin.single().sections.map { it.id })
        assertEquals(topics(), GuideFamily.search(topics(), " "))
        assertTrue(GuideFamily.search(topics(), "zebra").isEmpty())
    }
}
