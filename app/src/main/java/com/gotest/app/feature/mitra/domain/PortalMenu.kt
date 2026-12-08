package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraMembership

/**
 * The heading over a group of the portal menu (MitraShell D7): "Siswa dan kelas" ("Anak" for a keluarga, which has
 * no Kelas), content, "Lainnya".
 */
enum class PortalMenuGroup { People, Content, Other }

/**
 * One item of the portal menu, in the order of the web's `NAV` (MitraShell). [webPath] is the page under
 * `/mitra/{code}` on gotest.id; null for Beranda (in the app) and Main Bareng (the app's own screen).
 * [feature] is the Isi paket switch that hides the item; `exam` is read from `exams` like the web. [schoolOnly] items
 * are not part of a Mitra Keluarga (Ardy, 8 December): Kelas, Try Out sekolah, and Catatan Aktivitas.
 */
enum class PortalMenuItem(
    val webPath: String?,
    val group: PortalMenuGroup? = null,
    val managerOnly: Boolean = false,
    val feature: String? = null,
    val schoolOnly: Boolean = false,
) {
    Dashboard(null),
    Students("siswa", PortalMenuGroup.People, managerOnly = true),
    Teachers("pengajar", PortalMenuGroup.People, managerOnly = true),
    Classes("kelas", PortalMenuGroup.People, schoolOnly = true),
    Plans("rencana", PortalMenuGroup.People, feature = "study_plans"),
    Progress("progres", PortalMenuGroup.People, feature = "progress"),
    Sessions("simulasi", PortalMenuGroup.Content, feature = "tryout", schoolOnly = true),
    Bank("bank-soal", PortalMenuGroup.Content, feature = FEATURE_EXAM),
    Discover("temukan-soal", PortalMenuGroup.Content, feature = "study_plans"),
    Practice("latihan", PortalMenuGroup.Content, feature = "practice"),
    Exams("ujian", PortalMenuGroup.Content, feature = FEATURE_EXAM),
    MainBareng(null, PortalMenuGroup.Other),
    Activity("aktivitas", PortalMenuGroup.Other, managerOnly = true, schoolOnly = true),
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
     * locked (6a.5); the manager's pages are the pengelola's, except Anak for a pengajar of a keluarga (K-F5c). The
     * Bank Soal stays to read after the plan ended when the Mitra used it (`bankReadOnly`, D4a), like MitraShell.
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
    ): Boolean = !(item.schoolOnly && member.isFamily) && roleAllowed(member, item)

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

private val MitraMembership.isFamily: Boolean get() = type == MitraMembership.TYPE_FAMILY

/**
 * Kelas, one class, Try Out sekolah, one Try Out, and Catatan Aktivitas: a Mitra Keluarga has none of them (Ardy,
 * 8 December), so a link that still leads there shows that the page is not available.
 */
fun PortalAppPage.schoolOnly(): Boolean =
    this == PortalAppPage.Classes ||
        this == PortalAppPage.Sessions ||
        this is PortalAppPage.Session ||
        this == PortalAppPage.Activity

/** A page of the portal on gotest.id: `/mitra/{code}` plus [path] (which may carry a `#anchor`). */
fun portalWebPath(
    code: String,
    path: String,
): String = if (path.isEmpty()) "/mitra/$code" else "/mitra/$code/$path"

/**
 * The portal pages the app has its own screen for (T-058 A4-2, A4-3, A4-4a); every other page, such as the Bank Soal
 * and the question editor of Ujian, still opens on gotest.id.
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

    /** Perkembangan of one student, by account id. */
    data class StudentProgress(
        val userId: Long,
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
}

/**
 * The app's screen for a portal [path] under `/mitra/{code}` (`siswa`, `panduan#bank-soal`, `perkembangan/12`,
 * `rencana/31`, `simulasi/501`, `latihan/812`, `ujian`, `ujian/801`), or null for a page on gotest.id.
 */
fun portalAppPage(path: String): PortalAppPage? {
    val page = path.substringBefore('#')
    val anchor = path.substringAfter('#', "").ifEmpty { null }
    return FIXED_PAGES[page] ?: if (page == "panduan") PortalAppPage.Guide(anchor) else itemPage(page)
}

/**
 * A page of one item: `perkembangan/{user}`, `rencana/{plan}`, `simulasi/{session}`, `latihan/{package}`, or
 * `ujian/{assessment}`.
 */
private fun itemPage(page: String): PortalAppPage? {
    val prefix = ITEM_PAGES.keys.firstOrNull { page.startsWith(it) }
    val id = prefix?.let { page.removePrefix(it).toLongOrNull() }
    return if (prefix == null || id == null) null else ITEM_PAGES.getValue(prefix)(id)
}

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
    )

private val ITEM_PAGES: Map<String, (Long) -> PortalAppPage> =
    mapOf(
        "perkembangan/" to { id -> PortalAppPage.StudentProgress(id) },
        "rencana/" to { id -> PortalAppPage.Plan(id) },
        "simulasi/" to { id -> PortalAppPage.Session(id) },
        "latihan/" to { id -> PortalAppPage.PracticePackage(id) },
        "ujian/" to { id -> PortalAppPage.Exam(id) },
    )
