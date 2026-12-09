package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.richtext.RichText
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ExamEditorPage
import com.gotest.app.feature.mitra.domain.ExamPaperInfo
import com.gotest.app.feature.mitra.domain.ExamScheduleDraft
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.bank.PaperSourcesViewModel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.DialogHeading
import com.gotest.app.feature.mitra.ui.people.PortalCardDialog
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/**
 * Where a paper leads: its Pratinjau, a copy, the Ujian list, an editor of its questions, the web editor, and
 * Pengaturan for Ajukan paket.
 */
data class ExamPaperNavigation(
    val onBack: () -> Unit,
    val onOpenPreview: () -> Unit,
    val onOpenPaper: (Long) -> Unit,
    val onOpenList: () -> Unit,
    val onOpenWeb: (path: String) -> Unit,
    val onOpenSettings: () -> Unit,
    val onOpenEditor: (PaperEditorTarget) -> Unit = {},
    /** Ambil dari Bank Soal into this paper (T-059). */
    val onOpenBankPick: () -> Unit = {},
    /** Buat dengan AI for this paper (T-059). */
    val onOpenAi: () -> Unit = {},
)

/** Everything a paper's page does. */
data class ExamPaperActions(
    val frame: PortalFrameActions,
    val onPreview: () -> Unit = {},
    val onCopy: () -> Unit = {},
    val onSchedule: () -> Unit = {},
    val onEditSchedule: (ExamScheduleDraft) -> Unit = {},
    val onSubmitSchedule: () -> Unit = {},
    val onInfo: () -> Unit = {},
    val onEditInfo: (PaperDraft) -> Unit = {},
    val onSaveInfo: () -> Unit = {},
    /** The questions and passages: the editors, Naik and Turun, Hapus, Perbaiki kunci. */
    val list: PaperListActions = PaperListActions(),
    /** Hapus confirmed. */
    val onRemove: () -> Unit = {},
    val onOpenList: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

@Composable
fun ExamPaperRoute(
    navigation: ExamPaperNavigation,
    modifier: Modifier = Modifier,
    viewModel: ExamPaperViewModel = hiltViewModel(),
    notice: String? = null,
    onNoticeClear: () -> Unit = {},
    sourcesViewModel: PaperSourcesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sources by sourcesViewModel.sources.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel.code, viewModel.paperId) { sourcesViewModel.load(viewModel.code, viewModel.paperId) }
    val snackbar = remember { SnackbarHostState() }
    NoticeEffect(notice, snackbar, onNoticeClear)
    PortalEffectsHandler(
        viewModel.effects,
        snackbar,
        onOpenWeb = navigation.onOpenWeb,
        onOpenItem = navigation.onOpenPaper,
    )
    // Back from an editor or the web editor: the questions written there.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    ExamPaperScreen(
        state = state,
        words = portalWords(viewModel.family, viewModel.pages),
        manager = viewModel.manager,
        actions =
            ExamPaperActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onPreview = navigation.onOpenPreview,
                onCopy = viewModel::copy,
                onSchedule = { viewModel.openSchedule() },
                onEditSchedule = viewModel::editSchedule,
                onSubmitSchedule = viewModel::submitSchedule,
                onInfo = viewModel::openInfo,
                onEditInfo = viewModel::editInfo,
                onSaveInfo = viewModel::saveInfo,
                list =
                    PaperListWiring(
                        onOpenEditor = navigation.onOpenEditor,
                        onAsk = viewModel::ask,
                        onOpenWeb = viewModel::openWeb,
                        onMove = viewModel::move,
                        onMoveInGroup = viewModel::moveInGroup,
                    ).actions()
                        .copy(
                            onFromBank = navigation.onOpenBankPick.takeIf { sources?.bank != null },
                            onAi = navigation.onOpenAi.takeIf { sources?.ai != null },
                        ),
                onRemove = viewModel::remove,
                onOpenList = {
                    viewModel.open(null)
                    navigation.onOpenList()
                },
                onOpenSettings = navigation.onOpenSettings,
                onDismiss = { viewModel.open(null) },
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * One paper (web Mitra/Exams/Edit without its question editor): Jadwalkan, Pratinjau, Salin Naskah, the title and
 * instructions, and the questions and passages in order with their key.
 */
@Composable
fun ExamPaperScreen(
    state: PortalPageState<ExamEditorPage, ExamPaperDialog>,
    words: PortalWords,
    manager: Boolean,
    actions: ExamPaperActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = page?.assessment?.title ?: stringResource(R.string.portal_nav_exams),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = page?.let { stringResource(R.string.exam_paper_subtitle, it.questions.size) },
    ) { paper ->
        PaperButtons(paper, state.busy, manager, actions)
        if (paper.locked) {
            NoticeBox(text = stringResource(R.string.exam_paper_locked, words.student), tone = NoticeTone.Warning)
        }
        PaperInfo(paper.assessment, actions)
        PaperQuestions(
            content = PaperContent(paper.groups, paper.questions, paper.locked, true, MAX_QUESTIONS, quiz = false),
            words = words,
            actions = actions.list,
        )
    }
    if (page != null) PaperDialogs(state, words, manager, actions)
}

/** Jadwalkan first, as the main button once it can be used; then Pratinjau and Salin Naskah (R3). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaperButtons(
    paper: ExamEditorPage,
    busy: Boolean,
    manager: Boolean,
    actions: ExamPaperActions,
) {
    val block =
        paper.scheduleRefusal
            ?: stringResource(R.string.exam_paper_needs_questions).takeIf { paper.questions.isEmpty() }
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
        ) {
            GotestButton(
                text = stringResource(R.string.exam_paper_schedule),
                onClick = actions.onSchedule,
                variant = if (block == null) GotestButtonVariant.Filled else GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
                enabled = block == null && !busy,
            )
            PlainButton(stringResource(R.string.exams_preview), actions.onPreview)
            PlainButton(stringResource(R.string.exam_paper_copy), actions.onCopy, enabled = !busy)
        }
        block?.let { NoticeBox(text = it, tone = NoticeTone.Info) }
        // The plan refuses it: the pengelola may ask for a plan in Pengaturan, never buy here (T-058 P-1, P-5).
        if (paper.scheduleRefusal != null && manager) {
            PlainButton(stringResource(R.string.settings_request), actions.onOpenSettings)
        }
    }
}

@Composable
private fun PlainButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    GotestButton(
        text = text,
        onClick = onClick,
        variant = GotestButtonVariant.Plain,
        size = GotestButtonSize.Small,
        enabled = enabled,
    )
}

/** Judul dan petunjuk, with Ubah. */
@Composable
private fun PaperInfo(
    paper: ExamPaperInfo,
    actions: ExamPaperActions,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        PortalSectionHeader(
            title = stringResource(R.string.exam_paper_info),
            action = CardAction(stringResource(R.string.exams_edit), actions.onInfo),
        )
        Text(text = paper.title, style = MaterialTheme.typography.titleSmall, color = GotestTheme.colors.textPrimary)
        val instructions = paper.instructions
        if (instructions.isNullOrBlank()) {
            Body(stringResource(R.string.exam_paper_instructions_none))
        } else {
            RichText(content = instructions, isHtml = true, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PaperDialogs(
    state: PortalPageState<ExamEditorPage, ExamPaperDialog>,
    words: PortalWords,
    manager: Boolean,
    actions: ExamPaperActions,
) {
    val form = ExamFormState(state.busy, state.errors, {}, actions.onDismiss)
    when (val dialog = state.dialog) {
        is ExamPaperDialog.Info -> {
            PaperFormSheet(
                draft = dialog.draft,
                create = false,
                onChange = actions.onEditInfo,
                form = form.copy(onSubmit = actions.onSaveInfo),
                formatted = dialog.formatted,
            )
        }

        is ExamPaperDialog.Schedule -> {
            ScheduleFormSheet(
                draft = dialog.draft,
                choices =
                    ScheduleChoices(
                        dialog.scheduling.classes,
                        dialog.scheduling.students,
                        teacher = !manager && words.pages.classes,
                    ),
                words = words,
                onChange = actions.onEditSchedule,
                form = form.copy(onSubmit = actions.onSubmitSchedule),
            )
        }

        is ExamPaperDialog.Remove -> {
            RemoveConfirm(dialog.removal, quiz = false, onConfirm = actions.onRemove, onDismiss = actions.onDismiss)
        }

        is ExamPaperDialog.Scheduled -> {
            ScheduledDialog(dialog, actions)
        }

        null -> {
            Unit
        }
    }
}

/** "Jadwal dibuat: … sampai …" with Lihat di daftar Ujian (web: the status line after Jadwalkan). */
@Composable
private fun ScheduledDialog(
    dialog: ExamPaperDialog.Scheduled,
    actions: ExamPaperActions,
) {
    PortalCardDialog(onDismiss = actions.onDismiss) {
        val opens = inputWindow(dialog.opensAt)
        val window = stringResource(R.string.exam_paper_scheduled, opens, inputWindow(dialog.closesAt))
        DialogHeading(window)
        GotestButton(
            text = stringResource(R.string.exam_paper_to_list),
            onClick = actions.onOpenList,
            modifier = Modifier.fillMaxWidth(),
            size = GotestButtonSize.Medium,
        )
        GotestButton(
            text = stringResource(R.string.content_close),
            onClick = actions.onDismiss,
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun ExamPaperScreenPreview() {
    GotestTheme {
        ExamPaperScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        ExamEditorPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            assessment = ExamPaperInfo(1, "Ulangan Harian Bab 3", "<p>Kerjakan sendiri.</p>"),
                            scheduleRefusal = "Paket SMA Nusantara tidak termasuk Ujian.",
                        ),
                ),
            words = portalWords(family = false),
            manager = true,
            actions = ExamPaperActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
