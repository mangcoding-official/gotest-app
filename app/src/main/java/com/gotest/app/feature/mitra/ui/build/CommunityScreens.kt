package com.gotest.app.feature.mitra.ui.build

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.CommunityBody
import com.gotest.app.feature.mitra.domain.CommunityCheck
import com.gotest.app.feature.mitra.domain.MitraPackagesRepository
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import com.gotest.app.feature.mitra.ui.plans.PlanSelectField
import com.gotest.app.feature.mitra.ui.plans.SelectOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** "Bagikan ke Komunitas" as typed (web CommunityShare form). */
@Immutable
data class CommunityForm(
    val categoryId: String = "",
    val description: String = "",
    val showName: Boolean = true,
    val declared: Boolean = false,
    val started: Boolean = false,
) {
    fun body(): CommunityBody = CommunityBody(categoryId.toLongOrNull(), description.trim(), showName, declared)
}

/**
 * Bagikan ke Komunitas or Kirim Versi Baru of a published package, and Tarik dari Komunitas (web CommunityShare,
 * T-059): the pengelola's only; the server checks every question has its pembahasan.
 */
@HiltViewModel
class CommunityViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val packages: MitraPackagesRepository,
    ) : PortalPageViewModel<CommunityCheck, Unit>() {
        val code: String = checkNotNull(savedStateHandle["code"])
        private val packageId: Long = checkNotNull(savedStateHandle["packageId"])
        val live: Boolean = savedStateHandle["live"] ?: false
        val canShare: Boolean = savedStateHandle["canShare"] ?: true
        val canWithdraw: Boolean = savedStateHandle["canWithdraw"] ?: false
        private val typing = MutableStateFlow(CommunityForm())
        val form: StateFlow<CommunityForm> = typing.asStateFlow()

        init {
            start()
        }

        override suspend fun fetch(): Result<CommunityCheck> =
            packages.communityCheck(code, packageId).onSuccess { check ->
                if (!typing.value.started) {
                    val defaults = check.defaults
                    typing.value =
                        CommunityForm(
                            defaults.categoryId?.toString().orEmpty(),
                            defaults.description.orEmpty(),
                            defaults.showPartnerName,
                            started = true,
                        )
                }
            }

        fun edit(change: (CommunityForm) -> CommunityForm) = typing.update(change)

        /** Kirim untuk Diperiksa: the server's sentence, then back. */
        fun send() =
            write(FIELDS, {
                packages.share(code, packageId, typing.value.body())
            }, announce = false) { reply -> closed(reply.message) }

        /** The server's sentence, shown on the page behind. */
        var notice: String? = null
            private set

        private fun closed(message: String?): Unit? {
            notice = message
            emit(PortalEffect.Closed)
            return null
        }

        /** Tarik dari Komunitas, confirmed. */
        fun withdraw() =
            write(call = {
                packages.withdraw(code, packageId)
            }, announce = false) { reply -> closed(reply.message) }

        override fun afterWrite() = Unit

        private companion object {
            val FIELDS = setOf("category_id", "description", "show_partner_name", "declaration", "package")
        }
    }

@Composable
fun CommunityRoute(
    onDone: (String?) -> Unit,
    onBack: () -> Unit,
    onOpenQuestion: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CommunityViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onClose = { onDone(viewModel.notice) })
    CommunityScreen(
        state = state,
        form = form,
        flags = CommunityFlags(viewModel.live, viewModel.canShare, viewModel.canWithdraw),
        actions =
            CommunityActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onEdit = viewModel::edit,
                onSend = viewModel::send,
                onWithdraw = viewModel::withdraw,
                onAskWithdraw = { viewModel.open(Unit) },
                onDismiss = { viewModel.open(null) },
                onOpenQuestion = onOpenQuestion,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** What the package's sharing allows (web `community`). */
data class CommunityFlags(
    val live: Boolean,
    val canShare: Boolean,
    val canWithdraw: Boolean,
)

data class CommunityActions(
    val frame: PortalFrameActions,
    val onEdit: ((CommunityForm) -> CommunityForm) -> Unit = {},
    val onSend: () -> Unit = {},
    val onWithdraw: () -> Unit = {},
    val onAskWithdraw: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onOpenQuestion: (Long) -> Unit = {},
)

/** The check before sending (counts, questions without pembahasan), the form, and Tarik dari Komunitas. */
@Composable
fun CommunityScreen(
    state: PortalPageState<CommunityCheck, Unit>,
    form: CommunityForm,
    flags: CommunityFlags,
    actions: CommunityActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title =
            stringResource(
                when {
                    !flags.canShare -> R.string.community_withdraw
                    flags.live -> R.string.community_new_version
                    else -> R.string.community_share
                },
            ),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
    ) { check ->
        if (flags.canShare) ShareSection(check, form, state, actions)
        if (flags.canWithdraw) {
            GotestButton(
                text = stringResource(R.string.community_withdraw),
                onClick = actions.onAskWithdraw,
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
                enabled = !state.busy,
                contentColor = GotestTheme.colors.statusDanger,
            )
        }
    }
    if (state.dialog != null) {
        PortalConfirm(
            title = stringResource(R.string.community_withdraw_title),
            message =
                stringResource(
                    if (flags.live) R.string.community_withdraw_live else R.string.community_withdraw_pending,
                ),
            confirmText = stringResource(R.string.community_withdraw_confirm),
            onConfirm = actions.onWithdraw,
            onDismiss = actions.onDismiss,
            danger = true,
        )
    }
}

/** The check before sending, the form, and Kirim untuk Diperiksa (web CommunityShare dialog). */
@Composable
private fun ShareSection(
    check: CommunityCheck,
    form: CommunityForm,
    state: PortalPageState<CommunityCheck, Unit>,
    actions: CommunityActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        val line =
            listOfNotNull(
                stringResource(R.string.content_questions, check.questionCount),
                stringResource(
                    R.string.community_missing_count,
                    check.missing.size,
                ).takeIf { check.missing.isNotEmpty() },
            ).joinToString(" · ")
        Body(line)
        val blocked = check.questionCount == 0 || check.missing.isNotEmpty()
        if (check.questionCount == 0) FieldError(stringResource(R.string.community_no_questions))
        if (check.missing.isNotEmpty()) MissingList(check, actions.onOpenQuestion)
        if (check.gotestCount > 0) Body(stringResource(R.string.community_gotest, check.gotestCount))
        if (!blocked) CommunityFields(check, form, state, actions)
        state.errors["package"]?.let { FieldError(it) }
        GotestButton(
            text = stringResource(if (state.busy) R.string.community_sending else R.string.community_send),
            onClick = actions.onSend,
            modifier = Modifier.fillMaxWidth(),
            size = GotestButtonSize.Medium,
            enabled = !state.busy && !blocked && form.declared,
        )
    }
}

@Composable
private fun MissingList(
    check: CommunityCheck,
    onOpenQuestion: (Long) -> Unit,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        FieldError(stringResource(R.string.community_missing, check.missing.size))
        check.missing.take(MISSING_SHOWN).forEach { question ->
            GotestButton(
                text = question.prompt.ifBlank { stringResource(R.string.community_no_text) },
                onClick = { onOpenQuestion(question.id) },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        }
        if (check.missing.size >
            MISSING_SHOWN
        ) {
            Body(stringResource(R.string.community_more, check.missing.size - MISSING_SHOWN))
        }
    }
}

@Composable
private fun CommunityFields(
    check: CommunityCheck,
    form: CommunityForm,
    state: PortalPageState<CommunityCheck, Unit>,
    actions: CommunityActions,
) {
    PlanSelectField(
        label = stringResource(R.string.community_exam),
        options = check.categories.map { SelectOption(it.value, it.label) },
        selected = form.categoryId.ifEmpty { null },
        onSelect = { value -> actions.onEdit { it.copy(categoryId = value) } },
        placeholder = stringResource(R.string.community_exam_pick),
        error = state.errors["category_id"],
    )
    GotestTextField(
        value = form.description,
        onValueChange = { text -> actions.onEdit { it.copy(description = text.take(DESCRIPTION_MAX)) } },
        label = stringResource(R.string.community_description),
        supportingText = state.errors["description"],
        isError = state.errors["description"] != null,
        singleLine = false,
    )
    PlanCheckRow(stringResource(R.string.community_show_name), form.showName, {
        actions.onEdit { it.copy(showName = !it.showName) }
    })
    PlanCheckRow(stringResource(R.string.community_declare), form.declared, {
        actions.onEdit { it.copy(declared = !it.declared) }
    })
    state.errors["declaration"]?.let { FieldError(it) }
    Body(stringResource(R.string.community_private))
}

private const val MISSING_SHOWN = 6
private const val DESCRIPTION_MAX = 300
