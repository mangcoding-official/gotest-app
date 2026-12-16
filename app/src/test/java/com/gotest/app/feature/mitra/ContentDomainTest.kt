package com.gotest.app.feature.mitra

import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.CopyRule
import com.gotest.app.feature.mitra.domain.DiscoverFilters
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PortalAppPage
import com.gotest.app.feature.mitra.domain.PracticeCategory
import com.gotest.app.feature.mitra.domain.PracticeCopy
import com.gotest.app.feature.mitra.domain.PracticeDraft
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.domain.PracticeSubject
import com.gotest.app.feature.mitra.domain.PracticeTimer
import com.gotest.app.feature.mitra.domain.PracticeTopic
import com.gotest.app.feature.mitra.domain.RuleDraft
import com.gotest.app.feature.mitra.domain.RuleStock
import com.gotest.app.feature.mitra.domain.SessionDraft
import com.gotest.app.feature.mitra.domain.SessionPackage
import com.gotest.app.feature.mitra.domain.SessionsPage
import com.gotest.app.feature.mitra.domain.portalAppPage
import com.gotest.app.feature.mitra.ui.sessions.withReasons
import com.gotest.app.feature.ruang.domain.MitraRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules behind the A4-3 forms and links, as the web pages apply them. */
class ContentDomainTest {
    @Test
    fun tryOutLatihanAndTemukanSoalLinksOpenTheAppsScreens() {
        assertEquals(PortalAppPage.Sessions, portalAppPage("simulasi"))
        assertEquals(PortalAppPage.Session(501), portalAppPage("simulasi/501"))
        assertEquals(PortalAppPage.Practice, portalAppPage("latihan"))
        assertEquals(PortalAppPage.PracticePackage(812), portalAppPage("latihan/812"))
        assertEquals(PortalAppPage.Discover, portalAppPage("temukan-soal"))
        // Building from the Bank Soal opens the app's builder (T-059).
        assertEquals(PortalAppPage.Build(tryout = false), portalAppPage("paket/susun?jenis=latihan"))
        assertEquals(PortalAppPage.Build(tryout = true), portalAppPage("paket/susun?jenis=tryout"))
        assertEquals(PortalAppPage.Package(952), portalAppPage("paket/952/susun"))
        assertEquals(PortalAppPage.Package(952, "salin"), portalAppPage("paket/952/salin"))
        assertNull(portalAppPage("latihan/abc"))
    }

    @Test
    fun aCopyKeepsItsRulesAndOnlyTheClassesThisMemberMayGiveTo() {
        val copy =
            PracticeCopy(
                id = 701,
                name = "Salinan PU",
                categoryId = 3,
                timerMode = PracticeTimer.PACKAGE,
                durationMinutes = 45,
                allowRetry = false,
                rules = listOf(CopyRule(11, 101, "hard", 12)),
                classIds = listOf(61, 99),
            )
        val draft = PracticeDraft.of(CATEGORIES, listOf(NamedOption(61, "XI IPA 1")), copy)

        assertEquals(3L, draft.categoryId)
        assertEquals(listOf(RuleDraft(11, 101, "hard", "12")), draft.rules)
        assertEquals(setOf(61L), draft.classIds)
        assertFalse(draft.copyCategoryGone)
        val body = draft.body()
        assertEquals(45, body.durationMinutes)
        assertNull(body.perQuestionSeconds)
        assertFalse(body.allowRetry)

        // A category Gotest no longer offers: the first one, with its rules chosen again.
        val gone = PracticeDraft.of(CATEGORIES, emptyList(), copy.copy(categoryId = 9))
        assertTrue(gone.copyCategoryGone)
        assertEquals(listOf(RuleDraft()), gone.rules)
    }

    @Test
    fun aRuleKnowsWhatGotestHoldsForItsLevelAndWhenItAsksTooMuch() {
        val category = CATEGORIES.single()
        val byLevel = RuleStock.of(RuleDraft(11, 101, "hard", "12"), category)
        assertEquals(10, byLevel.stock)
        assertEquals(10, byLevel.shortBy("12"))
        assertNull(byLevel.shortBy("10"))

        val goneTopic = RuleStock.of(RuleDraft(11, 999, "", "5"), category)
        assertTrue(goneTopic.topicGone)
        assertEquals(0, goneTopic.shortBy("5"))

        assertNull(RuleStock.of(RuleDraft(), category).stock)
        assertEquals(140, RuleStock.of(RuleDraft(11), category).stock)
    }

    @Test
    fun theRuleFormAddsRemovesAndResetsRulesLikeTheWeb() {
        val draft = PracticeDraft(categoryId = 3).addRule().withRule(1) { it.copy(count = "7") }
        assertEquals(17, draft.total)
        assertEquals(1, draft.removeRule(0).rules.size)
        assertEquals(
            1,
            draft
                .removeRule(0)
                .removeRule(0)
                .rules.size,
        )
        assertEquals(listOf(RuleDraft()), draft.withCategory(4).rules)
        assertEquals(setOf(61L), draft.toggleClass(61).classIds)
        assertEquals(emptySet<Long>(), draft.toggleClass(61).toggleClass(61).classIds)
        // An empty count is sent as missing, so the server answers "Isi jumlah soal."
        assertNull(RuleDraft(count = "").body().questionCount)
    }

    @Test
    fun aKeluargaStartsOnTheJenjangOfItsChildAndThePelajaranByName() {
        assertEquals(6L, PracticeDraft.forFamily(FAMILY_PAGE).categoryId)

        val known = PracticeDraft.forFamily(FAMILY_PAGE, " matematika ")
        assertEquals(6L, known.categoryId)
        assertEquals(RuleDraft(subjectId = 21), known.rules.single())

        // Only in another Jenjang: that one. Unknown: nothing chosen.
        assertEquals(3L, PracticeDraft.forFamily(FAMILY_PAGE, "Penalaran Umum").categoryId)
        assertEquals(listOf(RuleDraft()), PracticeDraft.forFamily(FAMILY_PAGE, "Sejarah").rules)
        assertNull(PracticeDraft.forFamily(FAMILY_PAGE.copy(categories = emptyList()), "Matematika").categoryId)
    }

    @Test
    fun aKeluargasLatihanIsNamedAfterItsPelajaranUntilAParentNamesIt() {
        val draft = PracticeDraft(categoryId = 6)
        assertEquals("", draft.shownName(SD))
        val maths = draft.withRule(0) { it.copy(subjectId = 21) }
        assertEquals("Latihan Matematika", maths.shownName(SD))
        val topic = maths.withRule(0) { it.copy(topicId = 201) }
        assertEquals("Latihan Matematika: Pecahan", topic.shownName(SD))
        val two = topic.addRule().withRule(1) { it.copy(subjectId = 22) }
        assertEquals("Latihan Matematika, IPA", two.shownName(SD))

        val own = topic.copy(name = "Persiapan ulangan", ownName = true)
        assertEquals("Persiapan ulangan", own.withRule(0) { it.copy(subjectId = 22) }.named(SD).name)
        // Emptied by the parent: sent with the name of its pelajaran.
        assertEquals("Latihan Matematika: Pecahan", own.copy(name = " ").named(SD).name)
    }

    @Test
    fun aKeluargasRuleFitsWhatGotestHolds() {
        // 12 soal Matematika, none of them hard.
        assertEquals(RuleDraft(21, count = "10"), RuleDraft(21, difficulty = "hard", count = "30").fitted(SD))
        assertEquals("3", RuleDraft(22).fitted(SD).count)
        assertEquals(RuleDraft(), RuleDraft().fitted(SD))

        val draft = PracticeDraft(categoryId = 6)
        assertFalse(draft.ready(SD))
        assertTrue(draft.withRule(0) { it.copy(subjectId = 21) }.ready(SD))
        assertFalse(draft.withRule(0) { it.copy(subjectId = 22) }.ready(SD))
        assertFalse(draft.withRule(0) { it.copy(subjectId = 99) }.ready(SD))
    }

    @Test
    fun jadwalkanStartsWithEveryStudentAndAKnownPackage() {
        val page =
            SessionsPage(
                organization = MitraRef("SMA Nusantara", "SMANUS"),
                packages = listOf(SessionPackage(911, "UTBK"), SessionPackage(912, "TKA")),
            )
        assertEquals(912L, SessionDraft.of(page, 912).packageId)
        assertEquals(911L, SessionDraft.of(page, 404).packageId)
        assertEquals(911L, SessionDraft.of(page, null).packageId)
    }

    @Test
    fun theDiscoverQueryHoldsOnlyWhatIsSet() {
        assertEquals(emptyMap<String, String>(), DiscoverFilters().query())
        val filters = DiscoverFilters(q = "aljabar", topik = 7, sumber = "komunitas", urut = "dipakai")
        assertEquals(mapOf("q" to "aljabar", "topik" to "7", "sumber" to "komunitas"), filters.query())
        val child = DiscoverFilters(mapel = 4, jenjang = "sd")
        assertEquals(mapOf("mapel" to "4", "jenjang" to "sd"), child.query())
        assertTrue(child.filtered)
        assertEquals(2, filters.chipCount)
        assertTrue(filters.filtered)
        assertFalse(DiscoverFilters(urut = DiscoverFilters.SORT_NEWEST).filtered)
    }

    @Test
    fun oneReasonStaysAsItIsAndSeveralBecomeLines() {
        val one = Result.failure<Unit>(ApiError(422, "A", "validation", mapOf("session" to listOf("A"))))
        assertEquals(listOf("A"), (one.withReasons().exceptionOrNull() as ApiError).fieldErrors["session"])

        val many =
            Result.failure<Unit>(
                ApiError(422, "A", "validation", mapOf("session" to listOf("A", "B"), "title" to listOf("T"))),
            )
        val joined = many.withReasons().exceptionOrNull() as ApiError
        assertEquals(listOf("A\nB"), joined.fieldErrors["session"])
        assertEquals(listOf("T"), joined.fieldErrors["title"])
    }

    private companion object {
        val LEVELS = mapOf("easy" to 20, "medium" to 30, "hard" to 10)
        val CATEGORIES =
            listOf(
                PracticeCategory(
                    3,
                    "UTBK-SNBT",
                    listOf(
                        PracticeSubject(
                            11,
                            "Penalaran Umum",
                            available = 140,
                            levels = mapOf("easy" to 50, "medium" to 80, "hard" to 10),
                            topics = listOf(PracticeTopic(101, "Deduktif", 60, LEVELS)),
                        ),
                    ),
                ),
            )
        val SD =
            PracticeCategory(
                6,
                "SD/MI",
                listOf(
                    PracticeSubject(
                        21,
                        "Matematika",
                        available = 12,
                        levels = mapOf("easy" to 7, "medium" to 5, "hard" to 0),
                        topics = listOf(PracticeTopic(201, "Pecahan", 12)),
                    ),
                    PracticeSubject(22, "IPA", available = 3, levels = mapOf("easy" to 3)),
                ),
            )
        val FAMILY_PAGE =
            PracticePage(
                organization = MitraRef("Keluarga Contoh", "CONTOH"),
                categories = CATEGORIES + SD,
                childLevels = listOf("sd"),
            )
    }
}
