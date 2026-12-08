package com.gotest.app.feature.mitra.ui.people

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.PortalReply
import com.gotest.app.feature.mitra.domain.StudyTaskForm
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One page of the portal: [page] as the server sends it, the open sheet or dialog [D], and the errors of its form.
 * [unavailable] is the server's sentence for a page that cannot be opened (404), shown with Kembali.
 */
@Immutable
data class PortalPageState<P : Any, D : Any>(
    val isLoading: Boolean = true,
    val page: P? = null,
    val unavailable: String? = null,
    val isRefreshing: Boolean = false,
    /** A write is on its way; buttons wait for it. */
    val busy: Boolean = false,
    val dialog: D? = null,
    /** 422 per field of the open form; [FORM_ERROR] holds a refusal that names no field of it. */
    val errors: Map<String, String> = emptyMap(),
) {
    fun error(field: String): String? = errors[field]

    companion object {
        const val FORM_ERROR = "_form"
    }
}

/** One-off results a page shows: the server's sentence, a saved download, or a failure. */
sealed interface PortalEffect {
    data class Message(
        val text: String,
    ) : PortalEffect

    /** Offline or an unreadable answer: the screen's own sentence. */
    data object Failed : PortalEffect

    data class Saved(
        val uri: Uri,
        val mime: String,
    ) : PortalEffect

    data object SaveFailed : PortalEffect

    /** The phone's share sheet for a file kept in the app's cache. */
    data class Share(
        val uri: Uri,
        val mime: String,
    ) : PortalEffect

    /** A class was made: its page opens (web Buat Kelas). */
    data class OpenClass(
        val id: Long,
    ) : PortalEffect

    /** A Try Out or Latihan was made: its page opens, as the web redirects to it. */
    data class OpenItem(
        val id: Long,
    ) : PortalEffect

    /** The page is gone, such as an archived class: back to the list. */
    data object Closed : PortalEffect

    /** A page of the portal on gotest.id, by its path under `/mitra/{code}` (a part the app does not have). */
    data class OpenWeb(
        val path: String,
    ) : PortalEffect

    /**
     * A Rencana Belajar opens (a new plan or copy, or the plan of a suggestion): [notice] is the server's sentence it
     * shows, [taskForm] the filled-in task form it opens with.
     */
    data class OpenPlan(
        val id: Long,
        val notice: String? = null,
        val taskForm: StudyTaskForm? = null,
    ) : PortalEffect
}

/**
 * The shared behaviour of the portal's people pages (T-058 A4-2a), like Inertia on the web: load the page, keep it on
 * screen while it loads again, and after a write show the server's `message` and load the page again. A 422 keeps the
 * form open with its errors under the fields; any other refusal closes a confirmation and shows the server's sentence.
 */
abstract class PortalPageViewModel<P : Any, D : Any> : ViewModel() {
    private val mutableState = MutableStateFlow(PortalPageState<P, D>())
    val state: StateFlow<PortalPageState<P, D>> = mutableState.asStateFlow()

    private val effectChannel = Channel<PortalEffect>(Channel.BUFFERED)
    val effects: Flow<PortalEffect> = effectChannel.receiveAsFlow()

    private var request: Job? = null

    protected abstract suspend fun fetch(): Result<P>

    /** Called by the page's `init`, once its repositories are set. */
    protected fun start() = load()

    fun retry() = load()

    /** Back from a page on gotest.id: the page again, keeping what is on screen. */
    fun refresh() {
        if (mutableState.value.page != null) reload()
    }

    fun pullRefresh() {
        if (mutableState.value.page == null) return
        mutableState.update { it.copy(isRefreshing = true) }
        reload()
    }

    /** Opens a sheet or dialog, or closes it with null; nothing closes while a write is on its way. */
    fun open(dialog: D?) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(dialog = dialog, errors = emptyMap()) }
    }

    protected fun updateState(change: (PortalPageState<P, D>) -> PortalPageState<P, D>) = mutableState.update(change)

    protected fun emit(effect: PortalEffect) {
        effectChannel.trySend(effect)
    }

    /**
     * Sends one write. [fields] are the fields of the open form (empty for a confirmation); [next] is what shows after
     * it, such as the link of a new invitation, or null to close the sheet. [announce] false leaves the server's
     * sentence to [next], for a write that leads to another page which shows it.
     */
    protected fun <R : PortalReply> write(
        fields: Set<String> = emptySet(),
        call: suspend () -> Result<R>,
        announce: Boolean = true,
        next: (R) -> D? = { null },
    ) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true, errors = emptyMap()) }
        viewModelScope.launch {
            call()
                .onSuccess { reply ->
                    mutableState.update { it.copy(busy = false, dialog = next(reply)) }
                    if (announce) reply.message?.let { emit(PortalEffect.Message(it)) }
                    afterWrite()
                }.onFailure { error -> refused(error, fields) }
        }
    }

    /**
     * The errors a refused form shows, by field ([PortalPageState.FORM_ERROR] above the buttons); a page may move a
     * sentence that is not about its field.
     */
    protected open fun formErrors(errors: Map<String, String>): Map<String, String> = errors

    /** What follows a write; the page again by default. */
    protected open fun afterWrite() = reload()

    /** Runs [block] while the page shows a write on its way. */
    protected fun busyWhile(block: suspend () -> Unit) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true) }
        viewModelScope.launch {
            block()
            mutableState.update { it.copy(busy = false) }
        }
    }

    private fun refused(
        error: Throwable,
        fields: Set<String>,
    ) {
        val api = error as? ApiError
        val form = fields.isNotEmpty()
        val named =
            api
                ?.fieldErrors
                .orEmpty()
                .filterKeys { it in fields }
                .mapValues { it.value.first() }
        when {
            form && api?.status == UNPROCESSABLE -> {
                val errors = formErrors(named.ifEmpty { mapOf(PortalPageState.FORM_ERROR to api.message) })
                mutableState.update { it.copy(busy = false, errors = errors) }
            }

            form && api == null -> {
                mutableState.update { it.copy(busy = false) }
                emit(PortalEffect.Failed)
            }

            else -> {
                mutableState.update { it.copy(busy = false, dialog = null) }
                emit(api?.let { PortalEffect.Message(it.message) } ?: PortalEffect.Failed)
                // Something changed meanwhile (a 404 for a member already gone, a 422 for a full plan).
                if (api != null) reload()
            }
        }
    }

    private fun load() {
        mutableState.update { it.copy(isLoading = true, unavailable = null) }
        reload()
    }

    protected fun reload() {
        request?.cancel()
        request =
            viewModelScope.launch {
                fetch()
                    .onSuccess { page ->
                        mutableState.update {
                            it.copy(isLoading = false, isRefreshing = false, page = page, unavailable = null)
                        }
                    }.onFailure { error ->
                        val gone = (error as? ApiError)?.status?.let { it == NOT_FOUND || it == FORBIDDEN } == true
                        mutableState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                page = it.page.takeUnless { gone },
                                unavailable = error.message.takeIf { gone },
                                dialog = it.dialog.takeUnless { gone },
                            )
                        }
                    }
            }
    }

    private companion object {
        const val UNPROCESSABLE = 422
        const val NOT_FOUND = 404
        const val FORBIDDEN = 403
    }
}
