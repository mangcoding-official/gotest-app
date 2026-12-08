package com.gotest.app.feature.mitra.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.SavedStateHandle
import com.gotest.app.R
import com.gotest.app.feature.mitra.domain.PortalMenuGroup
import com.gotest.app.feature.mitra.domain.PortalMenuItem
import com.gotest.app.feature.ruang.domain.PortalPages

/**
 * How the portal names the members of a Mitra (web lib/mitra.ts `portalWords`, K6): a Mitra Keluarga says
 * "Anak" and "Orang tua dan tutor", every other kind "Siswa" and "Pengajar". [pages] are the portal pages the Mitra
 * has (`pages` in `GET /akun`), so a screen does not name or link a page the Mitra does not have.
 */
@Immutable
data class PortalWords(
    val student: String,
    val studentCap: String,
    val teacher: String,
    val teacherCap: String,
    val pages: PortalPages = PortalPages(),
)

@Composable
fun portalWords(
    family: Boolean,
    pages: PortalPages = PortalPages(),
): PortalWords =
    if (family) {
        PortalWords(
            student = stringResource(R.string.portal_word_student_family),
            studentCap = stringResource(R.string.portal_word_student_family_cap),
            teacher = stringResource(R.string.portal_word_teacher_family),
            teacherCap = stringResource(R.string.portal_word_teacher_family_cap),
            pages = pages,
        )
    } else {
        PortalWords(
            student = stringResource(R.string.portal_word_student),
            studentCap = stringResource(R.string.portal_word_student_cap),
            teacher = stringResource(R.string.portal_word_teacher),
            teacherCap = stringResource(R.string.portal_word_teacher_cap),
            pages = pages,
        )
    }

/** "Portal mitra", or "Portal pengajar" / "Portal orang tua dan tutor" for a pengajar (MitraShell `roleLabel`). */
@Composable
fun portalRoleLabel(
    manager: Boolean,
    words: PortalWords,
): String =
    if (manager) {
        stringResource(R.string.portal_role_manager)
    } else {
        stringResource(R.string.portal_role_teacher, words.teacher)
    }

/** The label of a menu item (MitraShell `labelOf`). */
@Composable
fun menuLabel(
    item: PortalMenuItem,
    words: PortalWords,
): String =
    when (item) {
        PortalMenuItem.Students -> words.studentCap
        PortalMenuItem.Teachers -> words.teacherCap
        PortalMenuItem.Progress -> stringResource(R.string.portal_nav_progress, words.studentCap)
        else -> stringResource(checkNotNull(MENU_LABELS[item]))
    }

/** The fixed labels; Siswa, Pengajar, and Progres follow the Mitra's words. */
private val MENU_LABELS: Map<PortalMenuItem, Int> =
    mapOf(
        PortalMenuItem.Dashboard to R.string.portal_nav_dashboard,
        PortalMenuItem.Classes to R.string.portal_nav_classes,
        PortalMenuItem.Plans to R.string.portal_nav_plans,
        PortalMenuItem.Sessions to R.string.portal_nav_sessions,
        PortalMenuItem.Bank to R.string.portal_nav_bank,
        PortalMenuItem.Discover to R.string.portal_nav_discover,
        PortalMenuItem.Practice to R.string.portal_nav_practice,
        PortalMenuItem.Exams to R.string.portal_nav_exams,
        PortalMenuItem.MainBareng to R.string.portal_nav_main_bareng,
        PortalMenuItem.Activity to R.string.portal_nav_activity,
        PortalMenuItem.Settings to R.string.portal_nav_settings,
        PortalMenuItem.Guide to R.string.portal_nav_guide,
    )

@Composable
fun menuGroupTitle(
    group: PortalMenuGroup,
    words: PortalWords,
): String =
    when (group) {
        // Without Kelas (`pages.classes`, a keluarga) the group is just "{Siswa}" (MitraShell `groupTitles`).
        PortalMenuGroup.People -> {
            if (words.pages.classes) {
                stringResource(R.string.portal_group_people, words.studentCap)
            } else {
                words.studentCap
            }
        }

        PortalMenuGroup.Content -> {
            stringResource(R.string.portal_group_content)
        }

        PortalMenuGroup.Other -> {
            stringResource(R.string.portal_group_other)
        }
    }

/** The route argument with the portal pages the Mitra does not have (`PortalPages.closedFlags`). */
private const val ARG_CLOSED = "closed"

/** The portal pages a screen's route carries; every page open when it carries none. */
fun SavedStateHandle.portalPages(): PortalPages = PortalPages.fromClosedFlags(get<Int>(ARG_CLOSED) ?: 0)
