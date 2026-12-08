package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.CommunityNews
import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.StartChecklist
import com.gotest.app.feature.mitra.ui.PortalBeranda
import com.gotest.app.feature.mitra.ui.newsPath
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PortalPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Beranda by the portal pages of the Mitra (`pages` in `GET /akun`, a19d89f1): no Kelas and no Try Out sekolah for a
 * keluarga, whose pages are closed; a Mitra whose pages are open, or that has no `pages`, is unchanged.
 */
class PortalFamilyTest {
    private companion object {
        val CLOSED = PortalPages(classes = false, eventCodes = false, sessions = false, activity = false)
    }

    private val practice = CommunityNews(1, "Latihan Pecahan", CommunityNews.MODE_PRACTICE, packageId = 812)
    private val tryout = CommunityNews(2, "Try Out Biologi", "tryout", packageId = 501, approved = true)

    private fun beranda(
        type: String,
        pages: PortalPages?,
        role: String = "pengajar",
    ) = PortalBeranda(
        page =
            MitraPortalPage(
                organization = MitraRef("Mitra", "M1"),
                role = role,
                planActive = true,
                classesCount = 0,
            ),
        member = MitraMembership(code = "M1", name = "Mitra", type = type, role = role, pages = pages),
        menu = emptyList(),
        checklist = StartChecklist(emptyList(), null),
    )

    @Test
    fun newsOfATryOutOpensTheTryOutListOnlyWhereTheMitraHasOne() {
        assertEquals("latihan/812", newsPath(practice, CLOSED))
        assertEquals("simulasi", newsPath(tryout, PortalPages()))
        // Without Try Out sekolah the news stays listed and Beranda stays (web: the link is Beranda).
        assertNull(newsPath(tryout, PortalPages(sessions = false)))
    }

    @Test
    fun aTutorWithoutAClassIsToldToAskForOneOnlyWhereTheMitraHasKelas() {
        assertFalse(beranda("keluarga", CLOSED).noClass)
        assertTrue(beranda("sekolah", PortalPages()).noClass)
        assertTrue(beranda("guru", null).noClass)
        // A sekolah whose `pages` close Kelas is not asked either; the decision follows `pages`, not the type.
        assertFalse(beranda("sekolah", PortalPages(classes = false)).noClass)
        assertTrue(beranda("keluarga", null).noClass)
    }

    @Test
    fun berandaReadsThePagesOfThisMitra() {
        assertEquals(CLOSED, beranda("keluarga", CLOSED).pages)
        assertEquals(PortalPages(), beranda("keluarga", null).pages)
        assertTrue(beranda("keluarga", CLOSED).family)
    }
}
