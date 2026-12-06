package com.gotest.app.feature.mitra.ui.sessions

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.PortalDownloads
import com.gotest.app.feature.mitra.domain.MitraSessionsRepository
import com.gotest.app.feature.mitra.domain.SessionDetailPage
import com.gotest.app.feature.mitra.domain.SessionDraft
import com.gotest.app.feature.mitra.domain.SessionsPage
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** What opens over the Try Out list: Jadwalkan Try Out with what is typed in it. */
sealed interface SessionsDialog {
    data class Create(
        val draft: SessionDraft,
    ) : SessionsDialog
}

/**
 * Try Out sekolah (web Mitra/Sessions/Index, T-058 A4-3): the Mitra's sessions, Jadwalkan Try Out from a published
 * package, and its own Try Outs built from the Bank Soal, which are built and changed on gotest.id.
 */
@HiltViewModel
class SessionsViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val sessions: MitraSessionsRepository,
    ) : PortalPageViewModel<SessionsPage, SessionsDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true

        /** "Jadwalkan Try Out" of Temukan Soal (web `?jadwalkan=`): the form opens once with that package. */
        private var schedule: Long? = savedStateHandle[ARG_SCHEDULE]

        init {
            start()
        }

        override suspend fun fetch(): Result<SessionsPage> =
            sessions.sessions(code).onSuccess { page ->
                // U1: a package refused meanwhile leaves the fresh list; the choice empties so the person picks again.
                editDraft { draft ->
                    draft.copy(packageId = draft.packageId?.takeIf { id -> page.packages.any { it.id == id } })
                }
                val id = schedule ?: return@onSuccess
                schedule = null
                if (page.canCreate && page.packages.any { it.id == id }) {
                    open(SessionsDialog.Create(SessionDraft.of(page, id)))
                }
            }

        /** Jadwalkan Try Out, or Jadwalkan on one of the Mitra's own Try Outs ([packageId]). */
        fun openCreate(packageId: Long? = null) {
            val page = state.value.page ?: return
            if (page.canCreate) open(SessionsDialog.Create(SessionDraft.of(page, packageId)))
        }

        fun editDraft(change: (SessionDraft) -> SessionDraft) =
            updateState { state ->
                val dialog = state.dialog as? SessionsDialog.Create ?: return@updateState state
                state.copy(dialog = dialog.copy(draft = change(dialog.draft)))
            }

        /** Schedules and publishes it; the new session opens, as on the web. */
        fun submit() {
            val dialog = state.value.dialog as? SessionsDialog.Create ?: return
            write(SESSION_FIELDS, { sessions.createSession(code, dialog.draft.body()).withReasons() }) { reply ->
                emit(PortalEffect.OpenItem(reply.id))
                null
            }
        }

        /** A part built on gotest.id: Susun Try Out Sendiri, a draft, or Ubah of an own Try Out. */
        fun openWeb(path: String) = emit(PortalEffect.OpenWeb(path))

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            const val ARG_SCHEDULE = "schedule"
            const val FIELD_SESSION = "session"
            val SESSION_FIELDS = setOf("title", "package_id", "start_time", "end_time", "participants", FIELD_SESSION)
        }
    }

/** What opens over one Try Out: Ubah Peserta with the students ticked, or the confirmation of Batalkan. */
sealed interface SessionDialog {
    data class Participants(
        val picked: Set<Long>,
    ) : SessionDialog

    data object Cancel : SessionDialog
}

/**
 * One Try Out sekolah (web Mitra/Sessions/Show): follow it while it runs, read its results after, change its
 * participants or cancel it while scheduled, and download its results.
 */
@HiltViewModel
class SessionDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val sessions: MitraSessionsRepository,
        private val downloads: PortalDownloads,
    ) : PortalPageViewModel<SessionDetailPage, SessionDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false
        private val sessionId: Long = checkNotNull(savedStateHandle[ARG_SESSION])

        init {
            start()
        }

        override suspend fun fetch(): Result<SessionDetailPage> = sessions.session(code, sessionId)

        /** Ubah Peserta starts from who takes part now (web ParticipantsModal `current`). */
        fun openParticipants() {
            val page = state.value.page ?: return
            open(SessionDialog.Participants(page.participants.map { it.userId }.toSet()))
        }

        fun pick(ids: Set<Long>) =
            updateState { state ->
                val dialog = state.dialog as? SessionDialog.Participants ?: return@updateState state
                state.copy(dialog = dialog.copy(picked = ids))
            }

        fun saveParticipants() {
            val dialog = state.value.dialog as? SessionDialog.Participants ?: return
            write(PARTICIPANT_FIELDS, { sessions.updateParticipants(code, sessionId, dialog.picked.toList()) })
        }

        fun cancel() = write(call = { sessions.cancelSession(code, sessionId) })

        /** Unduh Hasil: the CSV goes to Downloads with Bagikan. */
        fun download() =
            busyWhile {
                sessions
                    .exportSession(code, sessionId)
                    .onSuccess { file ->
                        downloads
                            .save(file)
                            .onSuccess { emit(PortalEffect.Saved(it, file.mime)) }
                            .onFailure { emit(PortalEffect.SaveFailed) }
                    }.onFailure { error ->
                        emit((error as? ApiError)?.let { PortalEffect.Message(it.message) } ?: PortalEffect.Failed)
                    }
            }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_SESSION = "sessionId"
            val PARTICIPANT_FIELDS = setOf("participants", SessionsViewModel.FIELD_SESSION)
        }
    }

/**
 * A refused Try Out lists every reason the server gave (`session`, `session.1`, …; web `sessionReasons`): they are
 * joined into one `session` error, a line each, which the form shows as a list.
 */
internal fun <T> Result<T>.withReasons(): Result<T> {
    val error = exceptionOrNull() as? ApiError
    val key = SessionsViewModel.FIELD_SESSION
    val reasons =
        error
            ?.fieldErrors
            ?.filterKeys { it == key || it.startsWith("$key.") }
            ?.values
            ?.flatten()
            .orEmpty()
    return if (error == null || reasons.size < 2) {
        this
    } else {
        val fields = error.fieldErrors + (key to listOf(reasons.joinToString("\n")))
        Result.failure(ApiError(error.status, error.message, error.code, fields, error.details))
    }
}
