package com.gotest.app.feature.mitra.ui.build

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.BuilderDraft
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.Draw
import com.gotest.app.feature.mitra.domain.PublishReply
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.bank.MoreMenu
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords

/** Where the builder leads. */
data class BuilderNavigation(
    val onBack: () -> Unit,
    /** Tambah soal of a section from the Bank Soal: the ids already in the package are shown as used. */
    val onPick: (section: Int, exclude: List<Long>, tryout: Boolean) -> Unit,
    /** Tulis soal baru: the Bank Soal editor puts it into this draft and section. */
    val onWrite: (packageId: Long, section: Int) -> Unit,
    val onPublished: (PublishReply) -> Unit,
    /** A copy opens in the builder. */
    val onOpenPackage: (Long) -> Unit,
)

/** Everything the builder does. */
data class BuilderActions(
    val frame: PortalFrameActions,
    val navigation: BuilderNavigation,
    val onEdit: ((BuilderDraft) -> BuilderDraft) -> Unit = {},
    val onGoTo: (Int) -> Unit = {},
    val onSaveThen: ((Long) -> Unit) -> Unit = {},
    val onDialog: (BuilderDialog?) -> Unit = {},
    val onEditGotest: (BuilderDialog.Gotest) -> Unit = {},
    val onAddDraw: (Long, Draw) -> Unit = { _, _ -> },
    val onPublish: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onCopy: () -> Unit = {},
)

@Composable
fun BuilderRoute(
    navigation: BuilderNavigation,
    picked: Pair<Int, List<Long>>?,
    onPickClear: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BuilderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val builder by viewModel.builder.collectAsStateWithLifecycle()
    val published by viewModel.published.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(
        viewModel.effects,
        snackbar,
        onClose = navigation.onBack,
        onOpenItem = navigation.onOpenPackage,
    )
    val clear by rememberUpdatedState(onPickClear)
    LaunchedEffect(picked) {
        if (picked != null) {
            viewModel.addPicked(picked.first, picked.second)
            clear()
        }
    }
    LaunchedEffect(published) { published?.let(navigation.onPublished) }
    BuilderScreen(
        state = state,
        builder = builder,
        words = portalWords(viewModel.family),
        teacher = !viewModel.manager,
        actions =
            BuilderActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                navigation = navigation,
                onEdit = viewModel::edit,
                onGoTo = viewModel::goTo,
                onSaveThen = viewModel::saveThen,
                onDialog = viewModel::open,
                onEditGotest = viewModel::editGotest,
                onAddDraw = viewModel::addDraw,
                onPublish = viewModel::publish,
                onDelete = viewModel::delete,
                onCopy = viewModel::copy,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * Pilih soal sendiri or Susun Try Out (web Mitra/Packages/Build): Langkah N dari 3, the step, then Kembali and Lanjut,
 * or Terbitkan (Latihan) and Simpan Paket (Try Out) at the last step.
 */
@Composable
fun BuilderScreen(
    state: PortalPageState<BuilderPage, BuilderDialog>,
    builder: BuilderState,
    words: PortalWords,
    teacher: Boolean,
    actions: BuilderActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    val tryout = page?.tryout == true
    PortalPageFrame(
        title = stringResource(if (tryout) R.string.build_title_tryout else R.string.build_title_practice),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = page?.let { stringResource(R.string.build_step, builder.step, stepTitle(builder.step, tryout)) },
        topActions = {
            if (page != null &&
                deletable(page, builder)
            ) {
                BuilderMenu { actions.onDialog(BuilderDialog.Delete) }
            }
        },
    ) { loaded ->
        val draft = builder.draft
        if (draft != null) BuilderContent(loaded, draft, builder.step, BuilderWho(words, teacher), state, actions)
    }
    if (page != null) BuilderDialogs(state, builder, actions)
}

/** Isi dasar, Soal, or Periksa & Simpan/Terbitkan. */
@Composable
private fun stepTitle(
    step: Int,
    tryout: Boolean,
): String =
    when (step) {
        BuilderViewModel.STEP_BASICS -> stringResource(R.string.build_step_basics)
        BuilderViewModel.STEP_QUESTIONS -> stringResource(R.string.build_step_questions)
        else -> stringResource(if (tryout) R.string.build_step_check_tryout else R.string.build_step_check_practice)
    }

/** Hapus draf: a saved draft nobody worked yet. */
private fun deletable(
    page: BuilderPage,
    builder: BuilderState,
): Boolean = builder.draft?.id != null && page.pack?.published != true && !page.frozen

@Composable
private fun BuilderMenu(onDelete: () -> Unit) {
    MoreMenu(
        listOf(CardAction(stringResource(R.string.build_delete), onDelete, danger = true)),
        stringResource(R.string.build_menu),
    )
}

/** Who builds: the words for the Mitra's students, and whether a pengajar (classes are then required). */
private data class BuilderWho(
    val words: PortalWords,
    val teacher: Boolean,
)

/** The notices, the step on screen, a message of no field, and the step's buttons. */
@Composable
private fun BuilderContent(
    page: BuilderPage,
    draft: BuilderDraft,
    step: Int,
    who: BuilderWho,
    state: PortalPageState<BuilderPage, BuilderDialog>,
    actions: BuilderActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        if (page.frozen) FrozenNotice(who.words, actions.onCopy)
        val noClass = !page.tryout && who.teacher && page.classes.isEmpty()
        if (noClass) Body(stringResource(R.string.build_no_class))
        val errors = state.errors
        when (step) {
            BuilderViewModel.STEP_BASICS -> BasicsStep(draft, page, who.words, errors, actions)
            BuilderViewModel.STEP_QUESTIONS -> QuestionsStep(draft, page, errors, actions)
            else -> CheckStep(draft, page, who.words, who.teacher, noClass, errors, actions)
        }
        errors
            .filterKeys { !inlineKey(step, it) }
            .values
            .firstOrNull()
            ?.let { FieldError(it) }
        StepButtons(BuilderState(draft, step), page, state.busy, actions)
    }
}

/** The fields each step shows its own message under; any other message shows above the buttons (web INLINE_KEYS). */
private fun inlineKey(
    step: Int,
    key: String,
): Boolean =
    when (step) {
        BuilderViewModel.STEP_BASICS -> {
            key in
                setOf("name", "description", "timer_mode", "duration_minutes", "per_question_seconds", "allow_retry")
        }

        BuilderViewModel.STEP_QUESTIONS -> {
            SECTION_FIELD.matches(key)
        }

        else -> {
            key == "class_ids"
        }
    }

private val SECTION_FIELD = Regex("^sections\\.\\d+\\.(title|duration_minutes)$")

@Composable
private fun FrozenNotice(
    words: PortalWords,
    onCopy: () -> Unit,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        Body(stringResource(R.string.build_frozen, words.student))
        GotestButton(
            text = stringResource(R.string.content_copy),
            onClick = onCopy,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
    }
}

/** Kembali and Lanjut, or at the last step Terbitkan / Simpan Paket. */
@Composable
private fun StepButtons(
    builder: BuilderState,
    page: BuilderPage,
    busy: Boolean,
    actions: BuilderActions,
) {
    val draft = builder.draft ?: return
    val last = builder.step == BuilderViewModel.STEP_CHECK
    Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        if (builder.step > BuilderViewModel.STEP_BASICS) {
            GotestButton(
                text = stringResource(R.string.people_back),
                onClick = { actions.onGoTo(builder.step - 1) },
                modifier = Modifier.weight(1f),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
                enabled = !busy,
            )
        }
        val text =
            when {
                busy -> stringResource(R.string.editor_saving)
                !last -> stringResource(R.string.build_next)
                page.tryout -> stringResource(R.string.build_save_tryout)
                else -> stringResource(R.string.build_publish)
            }
        GotestButton(
            text = text,
            onClick = { if (last) actions.onPublish() else actions.onGoTo(builder.step + 1) },
            modifier = Modifier.weight(1f),
            size = GotestButtonSize.Medium,
            enabled = !busy && draft.name.isNotBlank() && !(last && page.frozen),
        )
    }
}

@Composable
private fun BuilderDialogs(
    state: PortalPageState<BuilderPage, BuilderDialog>,
    builder: BuilderState,
    actions: BuilderActions,
) {
    val page = state.page ?: return
    when (val dialog = state.dialog) {
        BuilderDialog.Delete -> {
            PortalConfirm(
                title = stringResource(R.string.build_delete_title),
                message =
                    stringResource(
                        if (page.tryout) R.string.build_delete_text_tryout else R.string.build_delete_text_practice,
                    ),
                confirmText = stringResource(R.string.build_delete_confirm),
                onConfirm = actions.onDelete,
                onDismiss = { actions.onDialog(null) },
                danger = true,
            )
        }

        is BuilderDialog.Gotest -> {
            GotestDrawSheet(page, builder.draft ?: return, dialog, actions)
        }

        null -> {
            Unit
        }
    }
}
