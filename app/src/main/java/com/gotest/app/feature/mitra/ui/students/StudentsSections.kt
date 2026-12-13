package com.gotest.app.feature.mitra.ui.students

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.JoinCode
import com.gotest.app.feature.mitra.domain.JoinCodeLink
import com.gotest.app.feature.mitra.domain.PortalInvitation
import com.gotest.app.feature.mitra.domain.PortalStudent
import com.gotest.app.feature.mitra.domain.RemovedChild
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.PortalItemActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalNote
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.people.levelLabel
import com.gotest.app.feature.mitra.ui.people.rememberPortalSharing
import com.gotest.app.feature.mitra.ui.people.wibDate

/** No student yet; "... tampil di Kelas" only where the Mitra has Kelas (web Students, `pages.classes`). */
@Composable
private fun emptyText(
    page: StudentsPage,
    words: PortalWords,
): String =
    if (page.canManageStudents || !words.pages.classes) {
        stringResource(R.string.students_empty, words.student)
    } else {
        stringResource(R.string.students_empty_teacher, words.student, words.studentCap)
    }

/** Premium siswa, the family code, then the open invitations and the students (the web's table, as cards). */
@Composable
internal fun StudentsList(
    page: StudentsPage,
    filter: PremiumFilter,
    words: PortalWords,
    actions: StudentsActions,
) {
    val premium = page.premium
    if (premium != null) PremiumBar(page = page, filter = filter, onFilter = actions.onFilter)
    // A keluarga shows the family code under Cara anak masuk, and the replacements on Keluarkan (until they run out).
    if (page.canAddChild && !words.family) {
        FamilyCodeCard(page = page, onRenew = { actions.onOpen(StudentsDialog.NewFamilyCode) })
    }
    ReplacementsNote(page = page, family = words.family)
    if (page.students.isEmpty() && page.invitations.isEmpty()) {
        Body(emptyText(page, words))
        return
    }
    page.invitations.forEach { invitation -> InvitationCard(invitation, actions.onOpen) }
    shownStudents(page, filter).forEach { student ->
        if (words.family) {
            FamilyStudentCard(student = student, page = page, actions = actions)
        } else {
            StudentCard(student = student, page = page, actions = actions)
        }
    }
}

/** The students the Premium filter keeps. */
private fun shownStudents(
    page: StudentsPage,
    filter: PremiumFilter,
): List<PortalStudent> =
    when {
        page.premium == null || filter == PremiumFilter.All -> page.students
        filter == PremiumFilter.Premium -> page.students.filter { it.premium }
        else -> page.students.filterNot { it.premium }
    }

/** Penggantian anak: always for others; for a keluarga only once they run out (Keluarkan shows the count). */
@Composable
private fun ReplacementsNote(
    page: StudentsPage,
    family: Boolean,
) {
    val limit = page.replacements.limit ?: return
    val note = stringResource(R.string.replacements_note, page.replacements.used, limit)
    val full = page.replacements.used >= limit
    if (full || !family) PortalNote(if (full) stringResource(R.string.replacements_full, note) else note)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PremiumBar(
    page: StudentsPage,
    filter: PremiumFilter,
    onFilter: (PremiumFilter) -> Unit,
) {
    val premium = page.premium ?: return
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        Text(
            text = stringResource(R.string.students_premium_used, premium.used, premium.seats),
            style = MaterialTheme.typography.bodySmall,
            color = GotestTheme.colors.textPrimary,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
            listOf(
                PremiumFilter.All to R.string.students_filter_all,
                PremiumFilter.Premium to R.string.students_filter_premium,
                PremiumFilter.NotPremium to R.string.students_filter_not,
            ).forEach { (value, label) ->
                GotestFilterPill(
                    text = stringResource(label),
                    selected = filter == value,
                    onClick = { onFilter(value) },
                )
            }
        }
    }
}

@Composable
private fun InvitationCard(
    invitation: PortalInvitation,
    onOpen: (StudentsDialog) -> Unit,
) {
    val delivery =
        when (invitation.delivery.takeUnless { invitation.expired }) {
            PortalInvitation.DELIVERY_QUEUED -> stringResource(R.string.students_delivery_queued)
            PortalInvitation.DELIVERY_SENT -> stringResource(R.string.students_delivery_sent)
            PortalInvitation.DELIVERY_FAILED -> stringResource(R.string.students_delivery_failed)
            else -> null
        }
    PortalItemCard(
        title = invitation.name ?: invitation.email,
        lines = listOfNotNull(invitation.email.takeIf { invitation.name != null }, delivery),
        chips = listOf(invitationChip(invitation)),
        actions =
            listOf(
                CardAction(stringResource(R.string.people_renew_link), { onOpen(StudentsDialog.Renew(invitation)) }),
                CardAction(stringResource(R.string.people_revoke), { onOpen(StudentsDialog.Revoke(invitation)) }),
            ),
    )
}

/** "Undangan kedaluwarsa" or "Diundang, berlaku sampai …", for students and teachers. */
@Composable
internal fun invitationChip(invitation: PortalInvitation): CardChip =
    if (invitation.expired) {
        CardChip(stringResource(R.string.people_invitation_expired), GotestChipTone.Red)
    } else {
        CardChip(stringResource(R.string.people_invitation_until, wibDate(invitation.expiresAt)), GotestChipTone.Yellow)
    }

@Composable
private fun StudentCard(
    student: PortalStudent,
    page: StudentsPage,
    actions: StudentsActions,
) {
    val premium = page.premium
    val open = actions.onOpen
    val level = levelLabel(student.educationLevel)
    val detail = listOfNotNull(level, student.examTarget, student.examDate?.let { wibDate(it) }).joinToString(" · ")
    val cardActions =
        buildList {
            if (student.managed) {
                add(CardAction(stringResource(R.string.students_edit), { open(StudentsDialog.EditChild(student)) }))
                add(CardAction(stringResource(R.string.students_reset_pin), { open(StudentsDialog.ResetPin(student)) }))
                add(
                    CardAction(
                        stringResource(R.string.students_download),
                        { actions.onChild(ChildAction.Download(student.id)) },
                    ),
                )
                val delete = StudentsDialog.DeleteChild(student.id, student.name.orEmpty(), removed = false)
                add(CardAction(stringResource(R.string.students_delete), { open(delete) }, danger = true))
            }
            if (premium != null && student.premium) {
                add(
                    CardAction(
                        stringResource(R.string.students_release),
                        { open(StudentsDialog.ReleasePremium(student)) },
                    ),
                )
            } else if (premium != null && premium.left > 0) {
                val give = StudentAction.GivePremium(student.id)
                add(CardAction(stringResource(R.string.students_give), { actions.onStudent(give) }))
            }
            if (page.canManageStudents) {
                add(
                    CardAction(
                        stringResource(R.string.people_remove),
                        { open(StudentsDialog.Remove(student)) },
                        danger = true,
                    ),
                )
            }
        }
    PortalItemCard(
        title = student.name.orEmpty(),
        lines = listOfNotNull(if (student.managed) detail.ifEmpty { null } else student.email),
        chips =
            listOfNotNull(
                CardChip(stringResource(R.string.students_child_badge), GotestChipTone.Grey).takeIf { student.managed },
                CardChip(stringResource(R.string.people_joined, wibDate(student.joinedAt)), GotestChipTone.Green),
                CardChip(stringResource(R.string.people_premium), GotestChipTone.Violet).takeIf { student.premium },
            ),
        actions = cardActions,
        onOpen = if (student.canOpenProgress) ({ actions.onOpenProgress(student.userId) }) else null,
    )
}

/** The family code, where children sign in, Salin, and Buat kode baru (web FamilyCodeCard). */
@Composable
private fun FamilyCodeCard(
    page: StudentsPage,
    onRenew: () -> Unit,
) {
    val sharing = rememberPortalSharing()
    var copied by remember(page.familyCode) { mutableStateOf(false) }
    val familyCode = page.familyCode
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        PortalSectionHeader(title = stringResource(R.string.family_code_title))
        if (familyCode == null) {
            Body(stringResource(R.string.family_code_none))
        } else {
            Text(
                text = familyCode,
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Monospace,
                color = GotestTheme.colors.textPrimary,
            )
            Body(stringResource(R.string.family_code_where, page.childLoginUrl))
            PortalItemActions(
                listOf(
                    CardAction(stringResource(if (copied) R.string.people_copied else R.string.people_copy), {
                        sharing.copy(familyCode)
                        copied = true
                    }),
                    CardAction(stringResource(R.string.family_code_renew), onRenew),
                ),
            )
        }
    }
}

/** Children removed with Keluarkan whose data is kept (web RemovedChildren): Unduh data and Hapus data only. */
@Composable
internal fun RemovedChildren(
    rows: List<RemovedChild>,
    actions: StudentsActions,
) {
    if (rows.isEmpty()) return
    PortalSectionHeader(title = stringResource(R.string.removed_title), text = stringResource(R.string.removed_text))
    rows.forEach { child ->
        val delete = StudentsDialog.DeleteChild(child.memberId, child.name.orEmpty(), removed = true)
        PortalItemCard(
            title = child.name.orEmpty(),
            lines = listOfNotNull(child.removedAt?.let { stringResource(R.string.removed_at, wibDate(it)) }),
            actions =
                listOfNotNull(
                    CardAction(stringResource(R.string.students_download), {
                        actions.onChild(ChildAction.Download(child.memberId))
                    }).takeIf { child.canDownload },
                    CardAction(stringResource(R.string.students_delete), { actions.onOpen(delete) }, danger = true)
                        .takeIf { child.canDelete },
                ),
        )
    }
}

/** Kode event (the pengelola's): the codes, Salin Tautan and Akhiri while open, and Buat Kode. */
@Composable
internal fun JoinCodes(
    codes: List<JoinCode>,
    onOpen: (StudentsDialog) -> Unit,
) {
    PortalSectionHeader(
        title = stringResource(R.string.codes_title),
        text = stringResource(R.string.codes_text),
        action = CardAction(stringResource(R.string.codes_create), { onOpen(StudentsDialog.NewJoinCode) }),
    )
    codes.forEach { code ->
        val used =
            code.quota?.let { stringResource(R.string.codes_used_quota, code.used, it) }
                ?: stringResource(R.string.codes_used, code.used)
        val line =
            if (code.open) {
                stringResource(R.string.codes_open_until, used, wibDate(code.expiresAt))
            } else {
                stringResource(R.string.codes_ended, used)
            }
        val link = StudentsDialog.CodeShown(JoinCodeLink(code.label, code.url, code.code))
        PortalItemCard(
            title = "${code.label} · ${code.code}",
            lines = listOf(line),
            actions =
                if (code.open) {
                    listOf(
                        CardAction(stringResource(R.string.codes_copy_link), { onOpen(link) }),
                        CardAction(
                            stringResource(R.string.codes_close),
                            { onOpen(StudentsDialog.CloseCode(code)) },
                            danger = true,
                        ),
                    )
                } else {
                    emptyList()
                },
        )
    }
}
