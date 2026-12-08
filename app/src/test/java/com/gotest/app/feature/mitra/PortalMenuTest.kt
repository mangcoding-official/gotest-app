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
import com.gotest.app.feature.mitra.domain.schoolOnly
import com.gotest.app.feature.ruang.domain.MitraMembership
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The portal menu as MitraShell `NAV` filters it: role × type of Mitra × Isi paket (6a.5, DEC-089, K-F5c). */
class PortalMenuTest {
    private fun member(
        role: String,
        type: String = "sekolah",
        exams: Boolean = true,
        features: Map<String, Boolean> = emptyMap(),
        bankReadOnly: Boolean = false,
    ) = MitraMembership(
        code = "M1",
        name = "Mitra",
        type = type,
        role = role,
        exams = exams,
        features = features,
        bankReadOnly = bankReadOnly,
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
        // Ardy, 8 December: Kelas, Try Out sekolah, and Catatan Aktivitas are not part of a Mitra Keluarga.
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
    fun classesTryOutAndActivityAreTheSchoolOnlyPages() {
        assertTrue(checkNotNull(portalAppPage("kelas")).schoolOnly())
        assertTrue(checkNotNull(portalAppPage("simulasi")).schoolOnly())
        assertTrue(checkNotNull(portalAppPage("simulasi/501")).schoolOnly())
        assertTrue(checkNotNull(portalAppPage("aktivitas")).schoolOnly())
        listOf("siswa", "latihan", "latihan/812", "rencana", "ujian", "temukan-soal", "panduan").forEach { path ->
            assertFalse(path, checkNotNull(portalAppPage(path)).schoolOnly())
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
        assertNull(portalAppPage(checkNotNull(Bank.webPath)))
    }
}
