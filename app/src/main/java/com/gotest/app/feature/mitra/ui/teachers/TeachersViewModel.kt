package com.gotest.app.feature.mitra.ui.teachers

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.InvitationLink
import com.gotest.app.feature.mitra.domain.MitraPortalRepository
import com.gotest.app.feature.mitra.domain.MitraStudentsRepository
import com.gotest.app.feature.mitra.domain.MitraTeachersRepository
import com.gotest.app.feature.mitra.domain.PortalInvitation
import com.gotest.app.feature.mitra.domain.PortalTeacher
import com.gotest.app.feature.mitra.domain.TeacherAccountForm
import com.gotest.app.feature.mitra.domain.TeachersPage
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.portalPages
import com.gotest.app.feature.ruang.domain.PortalPages
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
        private val portal: MitraPortalRepository,
    ) : PortalPageViewModel<TeachersPage, TeachersDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])

        /** A Mitra Keluarga says Orang tua dan tutor (K6). */
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()

        init {
            start()
        }

        /** The page, with whether a plan runs from Beranda, so Tambah waits for a plan before a form is filled. */
        override suspend fun fetch(): Result<TeachersPage> =
            coroutineScope {
                val plan = async { portal.dashboard(code).getOrNull()?.planActive }
                teachers.teachers(code).map { page -> page.copy(planActive = plan.await() ?: true) }
            }

        /**
         * The server files a refusal about the Mitra itself (its plan or its limit) under `email`; such a sentence
         * names the Mitra, so it shows above the buttons rather than under the email field (review T-15).
         */
        override fun formErrors(errors: Map<String, String>): Map<String, String> {
            val name =
                state.value.page
                    ?.organization
                    ?.name
            val mitra = errors[EMAIL]?.takeIf { name != null && name in it }
            return if (mitra == null) errors else errors - EMAIL + (PortalPageState.FORM_ERROR to mitra)
        }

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
            private const val EMAIL = "email"
            private val INVITE_FIELDS = setOf("email", "name", "invitation")
            private val ACCOUNT_FIELDS = setOf("name", "email", "password", "password_confirmation")
        }
    }
