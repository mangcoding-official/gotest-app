package com.gotest.app.feature.mitra.ui.students

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.PortalDownloads
import com.gotest.app.feature.mitra.data.PortalUploads
import com.gotest.app.feature.mitra.data.RosterTooLarge
import com.gotest.app.feature.mitra.domain.ChildForm
import com.gotest.app.feature.mitra.domain.ChildLogin
import com.gotest.app.feature.mitra.domain.InvitationLink
import com.gotest.app.feature.mitra.domain.JoinCode
import com.gotest.app.feature.mitra.domain.JoinCodeForm
import com.gotest.app.feature.mitra.domain.JoinCodeLink
import com.gotest.app.feature.mitra.domain.MitraChildrenRepository
import com.gotest.app.feature.mitra.domain.MitraStudentsRepository
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.PortalInvitation
import com.gotest.app.feature.mitra.domain.PortalStudent
import com.gotest.app.feature.mitra.domain.RosterPreview
import com.gotest.app.feature.mitra.domain.RosterResult
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.portalPages
import com.gotest.app.feature.ruang.domain.PortalPages
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The sheet or dialog open over Siswa/Anak. */
sealed interface StudentsDialog {
    data object Invite : StudentsDialog

    data class Upload(
        val problem: UploadProblem? = null,
    ) : StudentsDialog

    data object NewJoinCode : StudentsDialog

    data object AddChild : StudentsDialog

    data class EditChild(
        val student: PortalStudent,
    ) : StudentsDialog

    data class DeleteChild(
        val memberId: Long,
        val name: String,
        val removed: Boolean,
    ) : StudentsDialog

    data class ResetPin(
        val student: PortalStudent,
    ) : StudentsDialog

    /** The PIN, shown once; it lives only here until the dialog closes. */
    data class ChildLoginShown(
        val login: ChildLogin,
    ) : StudentsDialog

    data class Remove(
        val student: PortalStudent,
    ) : StudentsDialog

    data class Revoke(
        val invitation: PortalInvitation,
    ) : StudentsDialog

    data class Renew(
        val invitation: PortalInvitation,
    ) : StudentsDialog

    data class CloseCode(
        val joinCode: JoinCode,
    ) : StudentsDialog

    data class LinkShown(
        val link: InvitationLink,
    ) : StudentsDialog

    data class CodeShown(
        val link: JoinCodeLink,
    ) : StudentsDialog

    data class RosterChecked(
        val preview: RosterPreview,
    ) : StudentsDialog

    /**
     * The PIN file can be taken once: the dialog stays until it is (Ardy, 17 November). [pinsTaken] once the PIN file
     * is saved or shared; [pinsHeld] while it came from the server (which gives it once) but could not be saved, so
     * the dialog offers Simpan ulang and Bagikan.
     */
    data class RosterDone(
        val result: RosterResult,
        val token: String,
        val pinsTaken: Boolean = false,
        val pinsHeld: Boolean = false,
    ) : StudentsDialog

    data class ReleasePremium(
        val student: PortalStudent,
    ) : StudentsDialog

    data object NewFamilyCode : StudentsDialog
}

enum class UploadProblem { TooLarge, Unreadable }

/** Tampilkan: Semua, Premium, Belum Premium (paket-plan 6b.6). */
enum class PremiumFilter { All, Premium, NotPremium }

/** Writes of the student list: invitations, Keluarkan, event codes, and Premium siswa already held. */
sealed interface StudentAction {
    data class Invite(
        val name: String,
        val contact: String,
    ) : StudentAction

    data class Remove(
        val memberId: Long,
    ) : StudentAction

    data class Revoke(
        val invitationId: Long,
    ) : StudentAction

    data class Renew(
        val invitationId: Long,
    ) : StudentAction

    data class CreateCode(
        val form: JoinCodeForm,
    ) : StudentAction

    data class CloseCode(
        val joinCodeId: Long,
    ) : StudentAction

    data class GivePremium(
        val memberId: Long,
    ) : StudentAction

    data class ReleasePremium(
        val memberId: Long,
    ) : StudentAction
}

/** Writes of the child accounts (F5). */
sealed interface ChildAction {
    data class Add(
        val form: ChildForm,
    ) : ChildAction

    data class Edit(
        val memberId: Long,
        val form: ChildForm,
    ) : ChildAction

    data class ResetPin(
        val memberId: Long,
    ) : ChildAction

    data class Delete(
        val memberId: Long,
        val confirmation: String,
    ) : ChildAction

    data object NewFamilyCode : ChildAction

    data class Download(
        val memberId: Long,
    ) : ChildAction
}

/** Unggah Daftar: check a picked file, send it, and take its files. */
sealed interface RosterAction {
    data class Check(
        val uri: String,
        val educationLevel: String?,
    ) : RosterAction

    data class Confirm(
        val token: String,
    ) : RosterAction

    data class DownloadLinks(
        val token: String,
    ) : RosterAction

    data class DownloadPins(
        val token: String,
    ) : RosterAction

    /** The PIN file that came but could not be saved, through the share sheet. */
    data object SharePins : RosterAction
}

/** Siswa/Anak of the portal (web Mitra/Students, T-058 A4-2a). */
@HiltViewModel
class StudentsViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val students: MitraStudentsRepository,
        private val children: MitraChildrenRepository,
        private val downloads: PortalDownloads,
        private val uploads: PortalUploads,
    ) : PortalPageViewModel<StudentsPage, StudentsDialog>() {
        // Read by name (the destination's fields), so the view model also runs in unit tests.
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])

        /** A Mitra Keluarga says Anak and Orang tua dan tutor (K6). */
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()

        private val mutableFilter = MutableStateFlow(PremiumFilter.All)

        /** The PIN file of Unggah Daftar after it came and before it was saved; never written anywhere else. */
        private var heldPins: PortalFile? = null
        val filter: StateFlow<PremiumFilter> = mutableFilter.asStateFlow()

        init {
            start()
        }

        override suspend fun fetch(): Result<StudentsPage> = students.students(code)

        fun setFilter(filter: PremiumFilter) {
            mutableFilter.value = filter
        }

        fun onStudentAction(action: StudentAction) {
            when (action) {
                is StudentAction.Invite -> {
                    write(INVITE_FIELDS, { students.inviteStudent(code, action.name, action.contact) }) {
                        StudentsDialog.LinkShown(it.invitationLink)
                    }
                }

                is StudentAction.Remove -> {
                    write(call = { students.removeStudent(code, action.memberId) })
                }

                is StudentAction.Revoke -> {
                    write(call = { students.revokeInvitation(code, action.invitationId) })
                }

                is StudentAction.Renew -> {
                    write(call = { students.refreshInvitation(code, action.invitationId) }) {
                        StudentsDialog.LinkShown(it.invitationLink)
                    }
                }

                is StudentAction.CreateCode -> {
                    write(CODE_FIELDS, { students.createJoinCode(code, action.form) }) {
                        StudentsDialog.CodeShown(it.joinCodeLink)
                    }
                }

                is StudentAction.CloseCode -> {
                    write(call = { students.closeJoinCode(code, action.joinCodeId) })
                }

                is StudentAction.GivePremium -> {
                    write(call = { students.givePremium(code, listOf(action.memberId)) })
                }

                is StudentAction.ReleasePremium -> {
                    write(call = { students.releasePremium(code, action.memberId) })
                }
            }
        }

        fun onChildAction(action: ChildAction) {
            when (action) {
                is ChildAction.Add -> {
                    write(CHILD_FIELDS, { children.addChild(code, action.form) }) {
                        StudentsDialog.ChildLoginShown(it.childLogin)
                    }
                }

                is ChildAction.Edit -> {
                    write(CHILD_FIELDS, { children.updateChild(code, action.memberId, action.form) })
                }

                is ChildAction.ResetPin -> {
                    write(call = { children.resetPin(code, action.memberId) }) {
                        StudentsDialog.ChildLoginShown(it.childLogin)
                    }
                }

                is ChildAction.Delete -> {
                    write(
                        setOf(FIELD_CONFIRMATION),
                        { children.deleteChild(code, action.memberId, action.confirmation) },
                    )
                }

                ChildAction.NewFamilyCode -> {
                    write(call = { children.newFamilyCode(code) })
                }

                is ChildAction.Download -> {
                    download { children.downloadChild(code, action.memberId) }
                }
            }
        }

        fun onRosterAction(action: RosterAction) {
            when (action) {
                is RosterAction.Check -> check(action.uri, action.educationLevel)
                is RosterAction.Confirm -> confirm(action.token)
                is RosterAction.DownloadLinks -> download { students.rosterLinks(code, action.token) }
                is RosterAction.DownloadPins -> downloadPins(action.token)
                is RosterAction.SharePins -> sharePins()
            }
        }

        private fun check(
            uri: String,
            educationLevel: String?,
        ) {
            if (state.value.busy) return
            updateState { it.copy(busy = true, errors = emptyMap()) }
            viewModelScope.launch {
                uploads
                    .read(uri, MAX_ROSTER_BYTES)
                    .onSuccess { upload ->
                        // The preview is one write like the others; it marks the page busy again at once.
                        updateState { it.copy(busy = false) }
                        write(ROSTER_FIELDS, { students.previewRoster(code, upload, educationLevel) }) {
                            StudentsDialog.RosterChecked(it.rosterPreview)
                        }
                    }.onFailure { error ->
                        val problem = if (error is RosterTooLarge) UploadProblem.TooLarge else UploadProblem.Unreadable
                        updateState { it.copy(busy = false, dialog = StudentsDialog.Upload(problem)) }
                    }
            }
        }

        private fun confirm(token: String) =
            write(call = { students.confirmRoster(code, token) }) { reply ->
                StudentsDialog.RosterDone(
                    reply.rosterResult,
                    token,
                    pinsTaken =
                        reply.rosterResult.childLoginUrl == null,
                )
            }

        /**
         * The server gives the PIN file once (API-K10). Offline, the button stays; once it came, it is kept here until
         * it is saved, so a failed save can be tried again or the file shared. Only a saved file closes the matter.
         */
        private fun downloadPins(token: String) {
            busyWhile {
                val file =
                    heldPins ?: students.rosterLogins(code, token).getOrElse { error ->
                        emit((error as? ApiError)?.let { PortalEffect.Message(it.message) } ?: PortalEffect.Failed)
                        return@busyWhile
                    }
                heldPins = file
                downloads
                    .save(file)
                    .onSuccess { uri ->
                        heldPins = null
                        markPins(taken = true)
                        emit(PortalEffect.Saved(uri, file.mime))
                    }.onFailure {
                        markPins(taken = false)
                        emit(PortalEffect.SaveFailed)
                    }
            }
        }

        /** Bagikan when Downloads would not take the PIN file: it leaves the app through the share sheet. */
        private fun sharePins() {
            val file = heldPins ?: return
            busyWhile {
                downloads
                    .shareable(file)
                    .onSuccess { uri ->
                        heldPins = null
                        markPins(taken = true)
                        emit(PortalEffect.Share(uri, file.mime))
                    }.onFailure { emit(PortalEffect.SaveFailed) }
            }
        }

        private fun markPins(taken: Boolean) =
            updateState { state ->
                val done = state.dialog as? StudentsDialog.RosterDone ?: return@updateState state
                state.copy(dialog = done.copy(pinsTaken = taken, pinsHeld = !taken))
            }

        private fun download(call: suspend () -> Result<PortalFile>) {
            busyWhile {
                call()
                    .onSuccess { file ->
                        downloads
                            .save(file)
                            .onSuccess { emit(PortalEffect.Saved(it, file.mime)) }
                            .onFailure { emit(PortalEffect.SaveFailed) }
                    }.onFailure { error ->
                        emit((error as? ApiError)?.let { PortalEffect.Message(it.message) } ?: PortalEffect.Failed)
                    }
            }
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val FIELD_CONFIRMATION = "confirmation"

            /** 2 MB, as the server takes (API-K10). */
            const val MAX_ROSTER_BYTES = 2L * 1024 * 1024
            private val INVITE_FIELDS = setOf("email", "name", "invitation")
            private val CODE_FIELDS = setOf("label", "seat_quota", "expires_on")
            private val CHILD_FIELDS = setOf("name", "education_level", "exam_target", "exam_date", "child")
            private val ROSTER_FIELDS = setOf("file", "education_level")
        }
    }
