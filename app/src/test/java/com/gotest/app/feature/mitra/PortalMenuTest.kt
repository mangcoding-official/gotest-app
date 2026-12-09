package com.gotest.app.feature.mitra

import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.domain.PortalAppPage
import com.gotest.app.feature.mitra.domain.PortalMenu
import com.gotest.app.feature.mitra.domain.PortalMenuGroup
import com.gotest.app.feature.mitra.domain.PortalMenuItem
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Activity
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Bank
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Classes
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Dashboard
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Discover
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Exams
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Guide
import com.gotest.app.feature.mitra.domain.PortalMenuItem.MainBareng
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Plans
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Practice
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Progress
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Sessions
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Settings
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Students
import com.gotest.app.feature.mitra.domain.PortalMenuItem.Teachers
import com.gotest.app.feature.mitra.domain.portalAppPage
import com.gotest.app.feature.mitra.domain.portalWebPath
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.PortalPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The portal menu as MitraShell `NAV` filters it: role × type of Mitra × Isi paket × `pages` (6a.5, DEC-089, K-F5c,
 * a19d89f1).
 */
class PortalMenuTest {
    private companion object {
        /** A keluarga's `pages` from the server (Ardy, 8 December). */
        val FAMILY_PAGES = PortalPages(classes = false, eventCodes = false, sessions = false, activity = false)
    }

    private fun member(
        role: String,
        type: String = "sekolah",
        exams: Boolean = true,
        features: Map<String, Boolean> = emptyMap(),
        bankReadOnly: Boolean = false,
        pages: PortalPages? = if (type == "keluarga") FAMILY_PAGES else PortalPages(),
    ) = MitraMembership(
        code = "M1",
        name = "Mitra",
        type = type,
        role = role,
        exams = exams,
        features = features,
        bankReadOnly = bankReadOnly,
        pages = pages,
    )

    @Test
    fun managerWithEveryFeatureSeesTheWholeMenuInTheWebOrder() {
        val items = PortalMenu.items(member("pengelola"))

        assertEquals(
            listOf(
                Dashboard,
                Students,
                Teachers,
                Classes,
                Plans,
                Progress,
                Sessions,
                Bank,
                Discover,
                Practice,
                Exams,
                MainBareng,
                Activity,
                Settings,
                Guide,
            ),
            items,
        )
    }

    @Test
    fun teacherOfASchoolDoesNotSeeTheManagersPages() {
        val items = PortalMenu.items(member("pengajar"))

        assertEquals(
            listOf(Dashboard, Classes, Plans, Progress, Sessions, Bank, Discover, Practice, Exams, MainBareng, Guide),
            items,
        )
    }

    @Test
    fun teacherOfAFamilyAlsoOpensTheChildrenPage() {
        val items = PortalMenu.items(member("pengajar", type = "keluarga"))

        assertEquals(Students, items[1])
        assertEquals(false, Teachers in items)
        assertEquals(false, Settings in items)
    }

    @Test
    fun managerOfAFamilyHasNoClassesTryOutOrActivity() {
        // The server's `pages` of a keluarga close Kelas, Try Out sekolah, and Catatan Aktivitas (a19d89f1).
        val items = PortalMenu.items(member("pengelola", type = "keluarga"))

        assertEquals(
            listOf(
                Dashboard,
                Students,
                Teachers,
                Plans,
                Progress,
                Bank,
                Discover,
                Practice,
                Exams,
                MainBareng,
                Settings,
                Guide,
            ),
            items,
        )
    }

    @Test
    fun teacherOfAFamilyHasNoClassesOrTryOutEither() {
        val items = PortalMenu.items(member("pengajar", type = "keluarga"))

        assertEquals(
            listOf(Dashboard, Students, Plans, Progress, Bank, Discover, Practice, Exams, MainBareng, Guide),
            items,
        )
        assertEquals(
            listOf(Students, Plans, Progress),
            PortalMenu.sections(member("pengajar", type = "keluarga"))[1].items,
        )
    }

    @Test
    fun everyOtherKindOfMitraKeepsClassesTryOutAndActivity() {
        listOf("sekolah", "bimbel", "guru").forEach { type ->
            val manager = PortalMenu.items(member("pengelola", type = type))
            val teacher = PortalMenu.items(member("pengajar", type = type))

            assertTrue(type, manager.containsAll(listOf(Classes, Sessions, Activity)))
            assertTrue(type, teacher.containsAll(listOf(Classes, Sessions)))
        }
    }

    @Test
    fun aClosedPageHidesOnlyItsOwnItemWhateverTheType() {
        val noTryout = PortalMenu.items(member("pengelola", pages = PortalPages(sessions = false)))
        val noActivity = PortalMenu.items(member("pengelola", pages = PortalPages(activity = false)))
        val noClasses = PortalMenu.items(member("pengajar", type = "guru", pages = PortalPages(classes = false)))

        assertEquals(PortalMenu.items(member("pengelola")) - Sessions, noTryout)
        assertEquals(PortalMenu.items(member("pengelola")) - Activity, noActivity)
        assertEquals(PortalMenu.items(member("pengajar", type = "guru")) - Classes, noClasses)
        // Kode event has no menu item: it is a part of Siswa.
        assertEquals(
            PortalMenu.items(member("pengelola")),
            PortalMenu.items(member("pengelola", pages = PortalPages(eventCodes = false))),
        )
    }

    @Test
    fun withoutPagesFromTheServerEveryPageIsOpenEvenForAFamily() {
        // An older server sends no `pages`: like the web's `!== false`, nothing is hidden by guessing from the type.
        val family = PortalMenu.items(member("pengelola", type = "keluarga", pages = null))

        assertTrue(family.containsAll(listOf(Classes, Sessions, Activity)))
        assertEquals(PortalPages(), member("pengelola", type = "keluarga", pages = null).openPages)
    }

    @Test
    fun pagesAreReadFromTheAccountsMitraAndAMissingKeyStaysOpen() {
        val json = NetworkModule.provideJson()
        val family =
            json.decodeFromString<MitraMembership>(
                """{"code":"K1","name":"Keluarga","type":"keluarga","role":"pengelola","pages":""" +
                    """{"classes":false,"event_codes":false,"sessions":false,"activity":false}}""",
            )
        val partial =
            json.decodeFromString<MitraMembership>(
                """{"code":"S1","name":"Sekolah","role":"pengelola","pages":{"sessions":false}}""",
            )
        val none = json.decodeFromString<MitraMembership>("""{"code":"S1","name":"Sekolah","role":"pengelola"}""")
        val nulled =
            json.decodeFromString<MitraMembership>("""{"code":"S1","name":"Sekolah","role":"pengelola","pages":null}""")

        assertEquals(FAMILY_PAGES, family.openPages)
        assertEquals(PortalPages(sessions = false), partial.openPages)
        assertEquals(PortalPages(), none.openPages)
        assertEquals(PortalPages(), nulled.openPages)
    }

    @Test
    fun pagesTravelThroughARouteAsClosedFlags() {
        assertEquals(0, PortalPages().closedFlags())
        assertEquals(PortalPages(), PortalPages.fromClosedFlags(0))
        listOf(FAMILY_PAGES, PortalPages(sessions = false), PortalPages(classes = false, activity = false)).forEach {
            assertEquals(it, PortalPages.fromClosedFlags(it.closedFlags()))
        }
    }

    @Test
    fun featuresOutsideThePlanAreLeftOutNotLocked() {
        val items =
            PortalMenu.items(
                member(
                    "pengelola",
                    exams = false,
                    features = mapOf("practice" to false, "study_plans" to false, "tryout" to true),
                ),
            )

        // Ujian and Bank Soal follow `exams`; Rencana Belajar and Temukan Soal follow `study_plans`.
        assertEquals(
            listOf(Dashboard, Students, Teachers, Classes, Progress, Sessions, MainBareng, Activity, Settings, Guide),
            items,
        )
    }

    @Test
    fun theBankStaysToReadAfterThePlanEndedWhenTheMitraUsedIt() {
        val ended = PortalMenu.items(member("pengajar", exams = false, bankReadOnly = true))
        assertEquals(true, Bank in ended)
        // Ujian follows `exams` only, as on the web.
        assertEquals(false, Exams in ended)
        assertEquals(false, Bank in PortalMenu.items(member("pengajar", exams = false)))
    }

    @Test
    fun bankReadOnlyIsReadFromTheAccountsMitraAndDefaultsToFalse() {
        val json = NetworkModule.provideJson()
        val ended =
            json.decodeFromString<MitraMembership>(
                """{"code":"M1","name":"Mitra","type":"guru","role":"pengajar","exams":false,"bankReadOnly":true}""",
            )
        val older = json.decodeFromString<MitraMembership>("""{"code":"M1","name":"Mitra","role":"pengelola"}""")

        assertEquals(true, ended.bankReadOnly)
        assertEquals(false, older.bankReadOnly)
    }

    @Test
    fun aMissingSwitchStaysOpen() {
        val items = PortalMenu.items(member("pengajar", features = mapOf("progress" to false)))

        assertEquals(false, Progress in items)
        assertEquals(true, Practice in items)
        assertEquals(true, Sessions in items)
    }

    @Test
    fun consecutiveItemsOfAGroupShareOneHeading() {
        val sections = PortalMenu.sections(member("pengajar"))

        assertEquals(
            listOf(null, PortalMenuGroup.People, PortalMenuGroup.Content, PortalMenuGroup.Other),
            sections.map { it.group },
        )
        assertEquals(listOf(Dashboard), sections[0].items)
        assertEquals(listOf(Classes, Plans, Progress), sections[1].items)
        assertEquals(listOf(MainBareng, Guide), sections[3].items)
    }

    @Test
    fun itemsOpenTheWebPagesOfThePortal() {
        assertEquals("/mitra/M1/siswa", portalWebPath("M1", checkNotNull(Students.webPath)))
        assertEquals("/mitra/M1/simulasi", portalWebPath("M1", checkNotNull(Sessions.webPath)))
        assertEquals("/mitra/M1/bank-soal", portalWebPath("M1", checkNotNull(Bank.webPath)))
        assertEquals("/mitra/M1/temukan-soal", portalWebPath("M1", checkNotNull(Discover.webPath)))
        assertEquals("/mitra/M1", portalWebPath("M1", ""))
        // Beranda is the app's screen and Main Bareng the app's own; neither opens the web.
        assertEquals(listOf(Dashboard, MainBareng), PortalMenuItem.entries.filter { it.webPath == null })
    }

    @Test
    fun portalPathsWithAnAppScreenOpenItAndTheRestStayOnTheWeb() {
        assertEquals(PortalAppPage.Students, portalAppPage("siswa"))
        assertEquals(PortalAppPage.Progress, portalAppPage(checkNotNull(Progress.webPath)))
        assertEquals(PortalAppPage.Activity, portalAppPage(checkNotNull(Activity.webPath)))
        assertEquals(PortalAppPage.Settings, portalAppPage(checkNotNull(Settings.webPath)))
        assertEquals(PortalAppPage.Guide(), portalAppPage(checkNotNull(Guide.webPath)))
        // "Mulai dari sini" opens Panduan at its section.
        assertEquals(PortalAppPage.Guide("bank-soal"), portalAppPage("panduan#bank-soal"))
        assertEquals(PortalAppPage.StudentProgress(1102), portalAppPage("perkembangan/1102"))
        assertNull(portalAppPage("perkembangan/abc"))
        // Rencana Belajar and one plan are the app's since A4-5.
        assertEquals(PortalAppPage.Plans, portalAppPage(checkNotNull(Plans.webPath)))
        assertEquals(PortalAppPage.Plan(31), portalAppPage("rencana/31"))
        assertNull(portalAppPage("rencana/31/tugas/5/kuis"))
        // The Bank Soal is the app's since T-059.
        assertEquals(PortalAppPage.Bank, portalAppPage(checkNotNull(Bank.webPath)))
    }
}
