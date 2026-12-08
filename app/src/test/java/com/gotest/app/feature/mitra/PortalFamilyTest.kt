package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.CommunityNews
import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.StartChecklist
import com.gotest.app.feature.mitra.ui.PortalBeranda
import com.gotest.app.feature.mitra.ui.communityNews
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.MitraRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Beranda of a Mitra Keluarga: no Kelas and no Try Out sekolah (Ardy, 8 December); other Mitra are unchanged. */
class PortalFamilyTest {
    private val news =
        listOf(
            CommunityNews(1, "Latihan Pecahan", CommunityNews.MODE_PRACTICE, packageId = 812, approved = true),
            CommunityNews(2, "Try Out Biologi", "tryout", packageId = 501, approved = true),
            CommunityNews(3, "Latihan tanpa paket", CommunityNews.MODE_PRACTICE),
        )

    private fun beranda(
        type: String,
        role: String = "pengajar",
    ) = PortalBeranda(
        page =
            MitraPortalPage(
                organization = MitraRef("Mitra", "M1"),
                role = role,
                planActive = true,
                classesCount = 0,
            ),
        member = MitraMembership(code = "M1", name = "Mitra", type = type, role = role),
        menu = emptyList(),
        checklist = StartChecklist(emptyList(), null),
    )

    @Test
    fun aFamilyListsOnlyTheNewsThatOpenALatihan() {
        assertEquals(listOf(1L), communityNews(news, family = true).map { it.id })
        assertEquals(news, communityNews(news, family = false))
    }

    @Test
    fun aFamilyTutorWithoutAClassIsNotToldToAskForOne() {
        assertFalse(beranda("keluarga").noClass)
        assertTrue(beranda("sekolah").noClass)
        assertTrue(beranda("guru").noClass)
        assertTrue(beranda("keluarga").family)
    }
}
