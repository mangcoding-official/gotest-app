package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.PortalPage
import com.gotest.app.feature.ruang.domain.PortalPages

/**
 * The heading over a group of the portal menu (MitraShell D7): "{Siswa} dan kelas" ("{Siswa}" alone when the Mitra has
 * no Kelas, `pages.classes`), content, "Lainnya".
 */
enum class PortalMenuGroup { People, Content, Other }

/**
 * One item of the portal menu, in the order of the web's `NAV` (MitraShell). [webPath] is the page under
 * `/mitra/{code}` on gotest.id; null for Beranda (in the app) and Main Bareng (the app's own screen).
 * [feature] is the Isi paket switch that hides the item; `exam` is read from `exams` like the web. [page] is the
 * portal page the item opens that a kind of Mitra may not have (`pages` in `GET /akun`, MitraShell `page`).
 */
enum class PortalMenuItem(
    val webPath: String?,
    val group: PortalMenuGroup? = null,
    val managerOnly: Boolean = false,
    val feature: String? = null,
    val page: PortalPage? = null,
) {
    Dashboard(null),
    Students("siswa", PortalMenuGroup.People, managerOnly = true),
    Teachers("pengajar", PortalMenuGroup.People, managerOnly = true),
    Classes("kelas", PortalMenuGroup.People, page = PortalPage.Classes),
    Plans("rencana", PortalMenuGroup.People, feature = "study_plans"),
    Progress("progres", PortalMenuGroup.People, feature = "progress"),
    Sessions("simulasi", PortalMenuGroup.Content, feature = "tryout", page = PortalPage.Sessions),
    Bank("bank-soal", PortalMenuGroup.Content, feature = FEATURE_EXAM),
    Discover("temukan-soal", PortalMenuGroup.Content, feature = "study_plans"),
    Practice("latihan", PortalMenuGroup.Content, feature = "practice"),
    Exams("ujian", PortalMenuGroup.Content, feature = FEATURE_EXAM),
    MainBareng(null, PortalMenuGroup.Other),
    Activity("aktivitas", PortalMenuGroup.Other, managerOnly = true, page = PortalPage.Activity),
    Settings("pengaturan", PortalMenuGroup.Other, managerOnly = true),
    Guide("panduan", PortalMenuGroup.Other),
}

private const val FEATURE_EXAM = "exam"

/** Consecutive items of one group under one heading; Beranda has no heading. */
data class PortalMenuSection(
    val group: PortalMenuGroup?,
    val items: List<PortalMenuItem>,
)

object PortalMenu {
    /**
     * The items [member] sees (MitraShell `nav`): an item whose feature is not in the plan is left out, never shown
     * locked (6a.5), and so is a page the Mitra does not have (`pages`); the manager's pages are the pengelola's,
     * except Anak for a pengajar of a keluarga (K-F5c). The Bank Soal stays to read after the plan ended when the
     * Mitra used it (`bankReadOnly`, D4a), like MitraShell.
     */
    fun items(member: MitraMembership): List<PortalMenuItem> =
        PortalMenuItem.entries.filter { item ->
            (included(member, item.feature) || (item == PortalMenuItem.Bank && member.bankReadOnly)) &&
                allowed(member, item)
        }

    fun sections(member: MitraMembership): List<PortalMenuSection> =
        items(member).fold(mutableListOf<PortalMenuSection>()) { list, item ->
            val last = list.lastOrNull()
            if (last != null && last.group == item.group) {
                list[list.lastIndex] = last.copy(items = last.items + item)
            } else {
                list += PortalMenuSection(item.group, listOf(item))
            }
            list
        }

    private fun included(
        member: MitraMembership,
        feature: String?,
    ): Boolean =
        when (feature) {
            null -> true
            FEATURE_EXAM -> member.exams
            else -> member.features[feature] != false
        }

    private fun allowed(
        member: MitraMembership,
        item: PortalMenuItem,
    ): Boolean = member.openPages.opens(item.page) && roleAllowed(member, item)

    private fun roleAllowed(
        member: MitraMembership,
        item: PortalMenuItem,
    ): Boolean =
        !item.managerOnly ||
            member.role == MitraMembership.ROLE_MANAGER ||
            (
                item == PortalMenuItem.Students &&
                    member.role == MitraMembership.ROLE_TEACHER &&
                    member.type == MitraMembership.TYPE_FAMILY
            )
}

/** No [page] (Beranda, Latihan, ...) is always open. */
fun PortalPages.opens(page: PortalPage?): Boolean = page == null || isOpen(page)

/** A page of the portal on gotest.id: `/mitra/{code}` plus [path] (which may carry a `#anchor`). */
fun portalWebPath(
    code: String,
    path: String,
): String = if (path.isEmpty()) "/mitra/$code" else "/mitra/$code/$path"

/**
 * The portal pages the app has its own screen for (T-058 A4-2, A4-3, A4-4a; T-059 Bank Soal, Buat dengan AI, Susun
 * paket); every other page still opens on gotest.id.
 */
sealed interface PortalAppPage {
    data object Students : PortalAppPage

    data object Teachers : PortalAppPage

    data object Classes : PortalAppPage

    data object Progress : PortalAppPage

    data object Activity : PortalAppPage

    data object Settings : PortalAppPage

    data object Plans : PortalAppPage

    /** One Rencana Belajar, by id. */
    data class Plan(
        val id: Long,
    ) : PortalAppPage

    /** Panduan, scrolled to the section [anchor] (`bank-soal`, `menyusun-latihan`) when given. */
    data class Guide(
        val anchor: String? = null,
    ) : PortalAppPage

    /** Perkembangan of one student, by account id, on [planId] when given (`?rencana=`). */
    data class StudentProgress(
        val userId: Long,
        val planId: Long? = null,
    ) : PortalAppPage

    /** Try Out sekolah. */
    data object Sessions : PortalAppPage

    /** One Try Out sekolah, by id. */
    data class Session(
        val id: Long,
    ) : PortalAppPage

    /** Latihan sekolah. */
    data object Practice : PortalAppPage

    /** One Latihan sekolah, by package id. */
    data class PracticePackage(
        val id: Long,
    ) : PortalAppPage

    /** Temukan Soal. */
    data object Discover : PortalAppPage

    /** Ujian. */
    data object Exams : PortalAppPage

    /** One Ujian paper, by id. */
    data class Exam(
        val id: Long,
    ) : PortalAppPage

    /** Bank Soal (T-059). */
    data object Bank : PortalAppPage

    /** Tulis Soal of the Bank Soal. */
    data object BankWrite : PortalAppPage

    /** One question of the Bank Soal, by id. */
    data class BankQuestion(
        val id: Long,
    ) : PortalAppPage

    data object BankTopics : PortalAppPage

    data object BankPassages : PortalAppPage

    /** Buat dengan AI of the Bank Soal. */
    data object BankAi : PortalAppPage

    data object BankFromExam : PortalAppPage

    /** Susun paket: a new Latihan "Pilih soal sendiri" or a new Try Out ([tryout]). */
    data class Build(
        val tryout: Boolean,
    ) : PortalAppPage

    /** A built package: its builder ([part] null), `salin` (a copy), `statistik`, or `komunitas`. */
    data class Package(
        val id: Long,
        val part: String? = null,
        val query: Map<String, String> = emptyMap(),
    ) : PortalAppPage
}

/**
 * The app's screen for a portal [path] under `/mitra/{code}` (`siswa`, `panduan#bank-soal`, `perkembangan/12`,
 * `rencana/31`, `simulasi/501`, `latihan/812`, `ujian`, `ujian/801`), or null for a page on gotest.id.
 */
fun portalAppPage(path: String): PortalAppPage? {
    val page = path.substringBefore('#')
    val anchor = path.substringAfter('#', "").ifEmpty { null }
    return FIXED_PAGES[page] ?: if (page == "panduan") PortalAppPage.Guide(anchor) else bankPage(page) ?: itemPage(page)
}

/**
 * The pages of T-059: `paket/susun?jenis=latihan|tryout`, `paket/{p}/susun`, `paket/{p}/salin`, `paket/{p}/statistik`,
 * `paket/{p}/komunitas?…`, and `bank-soal/{q}`.
 */
private fun bankPage(page: String): PortalAppPage? {
    val path = page.substringBefore('?')
    val query =
        page
            .substringAfter('?', "")
            .split('&')
            .filter { it.contains('=') }
            .associate { it.substringBefore('=') to it.substringAfter('=') }
    val parts = path.split('/')
    val id = parts.getOrNull(1)?.toLongOrNull()
    return when {
        path == "paket/susun" -> {
            PortalAppPage.Build(tryout = query["jenis"] == "tryout")
        }

        id == null -> {
            null
        }

        parts.first() == "bank-soal" && parts.size == ITEM_PARTS -> {
            PortalAppPage.BankQuestion(id)
        }

        parts.first() == "paket" && parts.size <= PACKAGE_PARTS -> {
            PortalAppPage.Package(id, parts.getOrNull(ITEM_PARTS)?.takeIf { it != "susun" }, query)
        }

        else -> {
            null
        }
    }
}

private const val ITEM_PARTS = 2
private const val PACKAGE_PARTS = 3

/**
 * A page of one item: `perkembangan/{user}` (with `?rencana={plan}`), `rencana/{plan}`, `simulasi/{session}`,
 * `latihan/{package}`, or `ujian/{assessment}`.
 */
private fun itemPage(page: String): PortalAppPage? {
    val prefix = ITEM_PAGES.keys.firstOrNull { page.startsWith(it) }
    val rest = prefix?.let { page.removePrefix(it) }
    val id = rest?.substringBefore('?')?.toLongOrNull()
    val plan = rest?.substringAfter("?rencana=", "")?.toLongOrNull()
    return when {
        prefix == null || id == null -> null
        prefix == PROGRESS_PREFIX -> PortalAppPage.StudentProgress(id, plan)
        rest?.contains('?') == true -> null
        else -> ITEM_PAGES.getValue(prefix)(id)
    }
}

private const val PROGRESS_PREFIX = "perkembangan/"

private val FIXED_PAGES: Map<String, PortalAppPage> =
    mapOf(
        "siswa" to PortalAppPage.Students,
        "pengajar" to PortalAppPage.Teachers,
        "kelas" to PortalAppPage.Classes,
        "progres" to PortalAppPage.Progress,
        "aktivitas" to PortalAppPage.Activity,
        "pengaturan" to PortalAppPage.Settings,
        "rencana" to PortalAppPage.Plans,
        "simulasi" to PortalAppPage.Sessions,
        "latihan" to PortalAppPage.Practice,
        "temukan-soal" to PortalAppPage.Discover,
        "ujian" to PortalAppPage.Exams,
        "bank-soal" to PortalAppPage.Bank,
        "bank-soal/tulis" to PortalAppPage.BankWrite,
        "bank-soal/topik" to PortalAppPage.BankTopics,
        "bank-soal/naratif" to PortalAppPage.BankPassages,
        "bank-soal/ai" to PortalAppPage.BankAi,
        "bank-soal/ambil-ujian" to PortalAppPage.BankFromExam,
    )

private val ITEM_PAGES: Map<String, (Long) -> PortalAppPage> =
    mapOf(
        "perkembangan/" to { id -> PortalAppPage.StudentProgress(id) },
        "rencana/" to { id -> PortalAppPage.Plan(id) },
        "simulasi/" to { id -> PortalAppPage.Session(id) },
        "latihan/" to { id -> PortalAppPage.PracticePackage(id) },
        "ujian/" to { id -> PortalAppPage.Exam(id) },
    )
