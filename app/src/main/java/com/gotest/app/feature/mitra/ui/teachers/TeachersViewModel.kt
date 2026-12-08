package com.gotest.app.feature.mitra.ui.teachers

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.InvitationLink
import com.gotest.app.feature.mitra.domain.MitraStudentsRepository
import com.gotest.app.feature.mitra.domain.MitraTeachersRepository
import com.gotest.app.feature.mitra.domain.PortalInvitation
import com.gotest.app.feature.mitra.domain.PortalTeacher
import com.gotest.app.feature.mitra.domain.TeacherAccountForm
import com.gotest.app.feature.mitra.domain.TeachersPage
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.portalPages
import com.gotest.app.feature.ruang.domain.PortalPages
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** The sheet or dialog open over Pengajar. */
sealed interface TeachersDialog {
    data object Add : TeachersDialog

    data class Remove(
        val teacher: PortalTeacher,
    ) : TeachersDialog

    data class Revoke(
        val invitation: PortalInvitation,
    ) : TeachersDialog

    data class Renew(
        val invitation: PortalInvitation,
    ) : TeachersDialog

    data class LinkShown(
        val link: InvitationLink,
    ) : TeachersDialog
}

/** Pengajar of the portal, the pengelola's only (web Mitra/Teachers, T-058 A4-2a). */
@HiltViewModel
class TeachersViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val teachers: MitraTeachersRepository,
        private val invitations: MitraStudentsRepository,
    ) : PortalPageViewModel<TeachersPage, TeachersDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])

        /** A Mitra Keluarga says Orang tua dan tutor (K6). */
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()

        init {
            start()
        }

        override suspend fun fetch(): Result<TeachersPage> = teachers.teachers(code)

        fun invite(
            name: String,
            contact: String,
        ) = write(INVITE_FIELDS, { teachers.inviteTeacher(code, name, contact) }) {
            TeachersDialog.LinkShown(it.invitationLink)
        }

        /** Buat akun: the sheet closes and the list shows the new teacher, as on the web. */
        fun createAccount(form: TeacherAccountForm) = write(ACCOUNT_FIELDS, { teachers.createTeacher(code, form) })

        fun remove(memberId: Long) = write(call = { teachers.removeTeacher(code, memberId) })

        fun revoke(invitationId: Long) = write(call = { invitations.revokeInvitation(code, invitationId) })

        fun renew(invitationId: Long) =
            write(call = { invitations.refreshInvitation(code, invitationId) }) {
                TeachersDialog.LinkShown(it.invitationLink)
            }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            private val INVITE_FIELDS = setOf("email", "name", "invitation")
            private val ACCOUNT_FIELDS = setOf("name", "email", "password", "password_confirmation")
        }
    }
