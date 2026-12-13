package com.gotest.app.feature.mitra.ui.students

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.feature.mitra.domain.InvitationLink
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalLinkDialog
import com.gotest.app.feature.mitra.ui.people.PortalPageState

/** The sheet or dialog open over Siswa/Anak, with the web's sentences. */
@Composable
internal fun StudentsDialogs(
    state: PortalPageState<StudentsPage, StudentsDialog>,
    page: StudentsPage,
    words: PortalWords,
    actions: StudentsActions,
) {
    when (val dialog = state.dialog) {
        null -> {}

        is StudentsDialog.LinkShown -> {
            PortalLinkDialog(
                title = stringResource(R.string.people_invitation_title, words.student),
                description = invitationText(dialog.link),
                url = dialog.link.url,
                onDismiss = { actions.onOpen(null) },
            )
        }

        is StudentsDialog.CodeShown -> {
            PortalLinkDialog(
                title = stringResource(R.string.codes_link_title, dialog.link.code),
                description = stringResource(R.string.codes_link_message, dialog.link.label, dialog.link.code),
                url = dialog.link.url,
                onDismiss = { actions.onOpen(null) },
            )
        }

        is StudentsDialog.ChildLoginShown -> {
            ChildLoginDialog(login = dialog.login, onDismiss = { actions.onOpen(null) })
        }

        is StudentsDialog.RosterChecked -> {
            RosterPreviewDialog(dialog.preview, page, words, state.busy, actions)
        }

        is StudentsDialog.RosterDone -> {
            RosterResultDialog(dialog, words, state.busy, actions)
        }

        else -> {
            StudentsForms(state = state, page = page, words = words, actions = actions)
            StudentsConfirms(dialog = dialog, page = page, words = words, actions = actions)
        }
    }
}

/** "Kirim tautan ini ke …. Berlaku 7 hari." (web LinkCopyDialog for an invitation). */
@Composable
internal fun invitationText(link: InvitationLink): String {
    val first =
        if (link.whatsapp) {
            stringResource(R.string.people_invitation_whatsapp, link.email)
        } else {
            stringResource(R.string.people_invitation_email, link.email)
        }
    val days = stringResource(R.string.people_invitation_days, first, link.expiresDays)
    return if (link.refreshed) stringResource(R.string.people_invitation_refreshed, days) else days
}

@Composable
private fun StudentsConfirms(
    dialog: StudentsDialog,
    page: StudentsPage,
    words: PortalWords,
    actions: StudentsActions,
) {
    val close = { actions.onOpen(null) }
    when (dialog) {
        is StudentsDialog.Remove -> {
            val student = dialog.student
            val message =
                if (words.family) {
                    stringResource(R.string.students_remove_message_family)
                } else {
                    stringResource(R.string.students_remove_message, words.studentCap, words.student)
                }
            val child = student.managed && page.replacements.limit != null
            PortalConfirm(
                title = stringResource(R.string.people_remove_title, student.name.orEmpty()),
                message =
                    when {
                        !child -> message
                        words.family -> stringResource(R.string.students_remove_child_family, message)
                        else -> stringResource(R.string.students_remove_child, message)
                    },
                confirmText = stringResource(R.string.people_remove),
                onConfirm = { actions.onStudent(StudentAction.Remove(student.id)) },
                onDismiss = close,
                danger = true,
            )
        }

        is StudentsDialog.Revoke -> {
            PortalConfirm(
                title = stringResource(R.string.people_revoke_title),
                message =
                    if (words.family) {
                        stringResource(R.string.students_revoke_message_family, dialog.invitation.email)
                    } else {
                        stringResource(R.string.students_revoke_message, dialog.invitation.email, words.student)
                    },
                confirmText = stringResource(R.string.people_revoke_confirm),
                onConfirm = { actions.onStudent(StudentAction.Revoke(dialog.invitation.id)) },
                onDismiss = close,
                danger = true,
            )
        }

        is StudentsDialog.Renew -> {
            PortalConfirm(
                title = stringResource(R.string.people_renew_title),
                message = stringResource(R.string.people_renew_message, dialog.invitation.email),
                confirmText = stringResource(R.string.people_renew_link),
                onConfirm = { actions.onStudent(StudentAction.Renew(dialog.invitation.id)) },
                onDismiss = close,
            )
        }

        is StudentsDialog.CloseCode -> {
            PortalConfirm(
                title = stringResource(R.string.codes_close_title, dialog.joinCode.code),
                message = stringResource(R.string.codes_close_message),
                confirmText = stringResource(R.string.codes_close_confirm),
                onConfirm = { actions.onStudent(StudentAction.CloseCode(dialog.joinCode.id)) },
                onDismiss = close,
                danger = true,
            )
        }

        else -> {
            ChildConfirms(dialog = dialog, family = words.family, actions = actions)
        }
    }
}

@Composable
private fun ChildConfirms(
    dialog: StudentsDialog,
    family: Boolean,
    actions: StudentsActions,
) {
    val close = { actions.onOpen(null) }
    when (dialog) {
        is StudentsDialog.ResetPin -> {
            PortalConfirm(
                title =
                    stringResource(
                        if (family) R.string.pin_title_family else R.string.pin_title,
                        dialog.student.name.orEmpty(),
                    ),
                message = stringResource(R.string.pin_message),
                confirmText = stringResource(if (family) R.string.pin_confirm_family else R.string.pin_confirm),
                onConfirm = { actions.onChild(ChildAction.ResetPin(dialog.student.id)) },
                onDismiss = close,
            )
        }

        is StudentsDialog.ReleasePremium -> {
            PortalConfirm(
                title = stringResource(R.string.students_release_title),
                message = stringResource(R.string.students_release_message, dialog.student.name.orEmpty()),
                confirmText = stringResource(R.string.students_release),
                onConfirm = { actions.onStudent(StudentAction.ReleasePremium(dialog.student.id)) },
                onDismiss = close,
            )
        }

        StudentsDialog.NewFamilyCode -> {
            PortalConfirm(
                title = stringResource(R.string.family_code_renew_title),
                message = stringResource(R.string.family_code_renew_message),
                confirmText = stringResource(R.string.family_code_renew_confirm),
                onConfirm = { actions.onChild(ChildAction.NewFamilyCode) },
                onDismiss = close,
            )
        }

        else -> {}
    }
}
