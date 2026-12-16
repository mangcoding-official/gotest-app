package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ExamPaperRow
import com.gotest.app.feature.mitra.domain.ExamScheduleDraft
import com.gotest.app.feature.mitra.domain.ExamScheduleRow
import com.gotest.app.feature.mitra.domain.ExamScheduleState
import com.gotest.app.feature.mitra.domain.ExamTargets
import com.gotest.app.feature.mitra.domain.ExamsPage
import com.gotest.app.feature.mitra.domain.ScheduleAction
import com.gotest.app.feature.mitra.domain.ScheduleRef
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone
import com.gotest.app.feature.ruang.ui.components.serverWindow

/** Where the Ujian list leads: a paper's page, its Pratinjau, a schedule's Rekap, and Pengaturan for Ajukan paket. */
data class ExamsNavigation(
    val onBack: () -> Unit,
    val onOpenPaper: (Long) -> Unit,
    val onOpenPreview: (Long) -> Unit,
    val onOpenRecap: (ScheduleRef) -> Unit,
    val onOpenSettings: () -> Unit,
)

/** Everything the Ujian list does. */
data class ExamsActions(
    val frame: PortalFrameActions,
    val onCreate: () -> Unit = {},
    val onEditPaper: (PaperDraft) -> Unit = {},
    val onSubmitPaper: () -> Unit = {},
    val onCopy: (ExamPaperRow) -> Unit = {},
    val onSchedule: (ExamPaperRow, ExamScheduleRow?) -> Unit = { _, _ -> },
    val onEditSchedule: (ExamScheduleDraft) -> Unit = {},
    val onSubmitSchedule: () -> Unit = {},
    val onExtend: (ExamPaperRow, ExamScheduleRow) -> Unit = { _, _ -> },
    val onEditExtend: (String) -> Unit = {},
    val onSubmitExtend: () -> Unit = {},
    val onAsk: (ExamConfirm) -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val navigation: ExamsNavigation? = null,
)

@Composable
fun ExamsRoute(
    navigation: ExamsNavigation,
    modifier: Modifier = Modifier,
    viewModel: ExamsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenItem = navigation.onOpenPaper)
    // Back from a paper, a Rekap, or gotest.id: the list again.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    ExamsScreen(
        state = state,
        words = portalWords(viewModel.family, viewModel.pages),
        manager = viewModel.manager,
        actions =
            ExamsActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onCreate = viewModel::openCreate,
                onEditPaper = viewModel::editPaper,
                onSubmitPaper = viewModel::submitPaper,
                onCopy = viewModel::copy,
                onSchedule = { paper, row -> viewModel.openSchedule(paper, row) },
                onEditSchedule = viewModel::editSchedule,
                onSubmitSchedule = viewModel::submitSchedule,
                onExtend = viewModel::openExtend,
                onEditExtend = viewModel::editExtend,
                onSubmitExtend = viewModel::submitExtend,
                onAsk = viewModel::ask,
                onConfirm = viewModel::confirm,
                onDismiss = { viewModel.open(null) },
                navigation = navigation,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The Mitra's Ujian papers with their schedules (web Mitra/Exams/Index). */
@Composable
fun ExamsScreen(
    state: PortalPageState<ExamsPage, ExamsDialog>,
    words: PortalWords,
    manager: Boolean,
    actions: ExamsActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_exams),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle =
            if (words.family) {
                stringResource(R.string.exams_family_subtitle)
            } else {
                stringResource(R.string.exams_subtitle, words.student)
            },
    ) { loaded ->
        GotestButton(
            text = stringResource(if (words.family) R.string.exams_family_create else R.string.exams_create),
            onClick = actions.onCreate,
            size = GotestButtonSize.Small,
            enabled = loaded.canCreate && !state.busy,
        )
        if (!loaded.canCreate) ClosedNotice(manager, words.family, actions)
        if (loaded.assessments.isEmpty()) {
            NoPapers(words)
        }
        loaded.assessments.forEach { paper -> PaperCard(paper, loaded.canCreate, words, actions) }
    }
    if (page != null) ExamsDialogs(state, page, words, manager, actions)
}

/** No paper yet, and how to start; a keluarga reads it shorter, as "Ujian" (T-071 D10). */
@Composable
private fun NoPapers(words: PortalWords) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        if (words.family) {
            PortalSectionHeader(title = stringResource(R.string.exams_family_empty_title))
            Body(stringResource(R.string.exams_family_empty_text))
        } else {
            PortalSectionHeader(title = stringResource(R.string.exams_empty_title))
            Body(stringResource(R.string.exams_empty_text, words.student))
        }
    }
}

/** "Naskah baru belum bisa dibuat", with Ajukan paket for the pengelola and never a price (T-058 P-1, P-5). */
@Composable
private fun ClosedNotice(
    manager: Boolean,
    family: Boolean,
    actions: ExamsActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        NoticeBox(
            text = stringResource(if (family) R.string.exams_family_closed else R.string.exams_closed),
            tone = NoticeTone.Info,
        )
        if (manager) {
            GotestButton(
                text = stringResource(R.string.settings_request),
                onClick = { actions.navigation?.onOpenSettings?.invoke() },
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
            )
        }
    }
}

/** One paper: title, counts, Lihat/Ubah, Pratinjau, Salin, Hapus, then its schedules. */
@Composable
private fun PaperCard(
    paper: ExamPaperRow,
    canCreate: Boolean,
    words: PortalWords,
    actions: ExamsActions,
) {
    val navigation = actions.navigation
    val line =
        listOfNotNull(
            stringResource(R.string.exams_paper_line, paper.questionCount, examNumber(paper.totalPoints)),
            paper.createdBy?.let { stringResource(R.string.exams_paper_by, it) },
        ).joinToString(" · ")
    val lockedNote = stringResource(R.string.exams_locked_note, words.student).takeIf { paper.locked }
    val lockedChip = CardChip(stringResource(R.string.exams_locked), GotestChipTone.Yellow).takeIf { paper.locked }
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        PortalItemCard(
            title = paper.title,
            onOpen = { navigation?.onOpenPaper?.invoke(paper.id) },
            lines = listOfNotNull(line, lockedNote),
            chips = listOfNotNull(lockedChip),
            actions =
                listOf(
                    CardAction(
                        stringResource(if (paper.locked) R.string.exams_view else R.string.exams_edit),
                        { navigation?.onOpenPaper?.invoke(paper.id) },
                    ),
                    CardAction(stringResource(R.string.exams_preview), { navigation?.onOpenPreview?.invoke(paper.id) }),
                    CardAction(stringResource(R.string.exams_copy), { actions.onCopy(paper) }, enabled = canCreate),
                    CardAction(
                        stringResource(R.string.exams_delete),
                        { actions.onAsk(ExamConfirm.DeletePaper(paper)) },
                        danger = true,
                    ),
                ),
        )
        PaperSchedules(paper, canCreate, words, actions)
    }
}

@Composable
private fun PaperSchedules(
    paper: ExamPaperRow,
    canCreate: Boolean,
    words: PortalWords,
    actions: ExamsActions,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.md) {
        PortalSectionHeader(
            title = stringResource(R.string.exams_schedules),
            action =
                CardAction(
                    stringResource(R.string.exams_schedule_create),
                    { actions.onSchedule(paper, null) },
                    enabled = canCreate && paper.questionCount > 0,
                ),
        )
        if (paper.schedules.isEmpty()) {
            Body(
                if (paper.questionCount == 0) {
                    stringResource(R.string.exams_no_questions)
                } else {
                    stringResource(R.string.exams_not_scheduled, words.studentCap)
                },
            )
        }
        paper.schedules.forEach { schedule -> ScheduleRow(paper, schedule, words, actions) }
    }
}

/** One schedule: state, window, duration and targets, who handed in, and what this member may do with it. */
@Composable
private fun ScheduleRow(
    paper: ExamPaperRow,
    schedule: ExamScheduleRow,
    words: PortalWords,
    actions: ExamsActions,
) {
    val closed = schedule.state == ExamScheduleState.CLOSED
    val target = ScheduleRef(paper.id, schedule.id)
    val window = stringResource(R.string.exams_window, serverWindow(schedule.opensAt), serverWindow(schedule.closesAt))
    val targets = targetsText(schedule.targets, words)
    val handed = schedule.submittedCount
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        ChipRow(listOfNotNull(scheduleStateChip(schedule.state), releasedChip(schedule).takeIf { closed }))
        Text(text = window, style = MaterialTheme.typography.bodyMedium, color = GotestTheme.colors.textPrimary)
        Body(stringResource(R.string.exams_duration_for, schedule.durationMinutes, targets))
        Body(stringResource(R.string.exams_submitted, handed, schedule.participantCount, words.student))
        if (!schedule.canManage) Body(stringResource(R.string.exams_schedule_manager_only))
        PortalItemActions(scheduleActions(paper, schedule, target, actions))
    }
}

@Composable
private fun releasedChip(schedule: ExamScheduleRow): CardChip =
    CardChip(
        stringResource(if (schedule.resultsReleased) R.string.exams_released else R.string.exams_not_released),
        GotestChipTone.White,
    )

@Composable
private fun scheduleActions(
    paper: ExamPaperRow,
    schedule: ExamScheduleRow,
    target: ScheduleRef,
    actions: ExamsActions,
): List<CardAction> {
    val ask = { action: ScheduleAction -> actions.onAsk(ExamConfirm.Schedule(paper.title, target, action)) }
    val recap = CardAction(stringResource(R.string.exams_recap), { actions.navigation?.onOpenRecap?.invoke(target) })
    if (!schedule.canManage) return listOf(recap)
    return listOfNotNull(
        recap,
        CardAction(stringResource(R.string.exams_edit), { actions.onSchedule(paper, schedule) }),
        CardAction(stringResource(R.string.exams_open_now), { ask(ScheduleAction.OpenNow) })
            .takeIf { schedule.state == ExamScheduleState.SCHEDULED },
        CardAction(stringResource(R.string.exams_close_now), { ask(ScheduleAction.Close) })
            .takeIf { schedule.state == ExamScheduleState.RUNNING },
        CardAction(stringResource(R.string.exams_extend), { actions.onExtend(paper, schedule) })
            .takeIf { schedule.state != ExamScheduleState.CLOSED },
        CardAction(stringResource(R.string.exams_delete), { ask(ScheduleAction.Delete) }, danger = true),
    )
}

/** "Semua siswa", or the classes and up to three names (web `targetsText`). */
@Composable
private fun targetsText(
    targets: ExamTargets,
    words: PortalWords,
): String {
    if (targets.all) return stringResource(R.string.exams_targets_all, words.student)
    val parts = targets.classes.map { it.name }.toMutableList()
    val students = targets.students
    if (students.isNotEmpty()) {
        parts +=
            if (students.size <= NAMES_SHOWN) {
                students.joinToString(", ") { it.name }
            } else {
                stringResource(R.string.exams_targets_some, students.size, words.student)
            }
    }
    return parts.joinToString(", ")
}

@Composable
private fun ExamsDialogs(
    state: PortalPageState<ExamsPage, ExamsDialog>,
    page: ExamsPage,
    words: PortalWords,
    manager: Boolean,
    actions: ExamsActions,
) {
    val form = ExamFormState(state.busy, state.errors, {}, actions.onDismiss)
    when (val dialog = state.dialog) {
        is ExamsDialog.CreatePaper -> {
            PaperFormSheet(
                draft = dialog.draft,
                create = true,
                onChange = actions.onEditPaper,
                form = form.copy(onSubmit = actions.onSubmitPaper),
                family = words.family,
            )
        }

        is ExamsDialog.Schedule -> {
            ScheduleFormSheet(
                draft = dialog.draft,
                choices = ScheduleChoices(page.classes, page.students, teacher = !manager && words.pages.classes),
                words = words,
                onChange = actions.onEditSchedule,
                form = form.copy(onSubmit = actions.onSubmitSchedule),
            )
        }

        is ExamsDialog.Extend -> {
            ExtendFormSheet(dialog.draft, words, actions.onEditExtend, form.copy(onSubmit = actions.onSubmitExtend))
        }

        is ExamsDialog.Confirm -> {
            ExamConfirmDialog(dialog.confirm, words, actions.onConfirm, actions.onDismiss)
        }

        null -> {
            Unit
        }
    }
}

private const val NAMES_SHOWN = 3

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun ExamsScreenPreview() {
    GotestTheme {
        ExamsScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        ExamsPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            assessments =
                                listOf(
                                    ExamPaperRow(
                                        id = 1,
                                        title = "Ulangan Harian Bab 3",
                                        questionCount = 20,
                                        totalPoints = 40.0,
                                        locked = true,
                                        createdBy = "Ibu Ratna",
                                        schedules =
                                            listOf(
                                                ExamScheduleRow(
                                                    id = 2,
                                                    opensAt = "2026-12-08T01:00:00Z",
                                                    closesAt = "2026-12-08T03:00:00Z",
                                                    canManage = true,
                                                    durationMinutes = 60,
                                                    state = ExamScheduleState.RUNNING,
                                                    submittedCount = 12,
                                                    participantCount = 30,
                                                ),
                                            ),
                                    ),
                                ),
                            canCreate = false,
                        ),
                ),
            words = portalWords(family = false),
            manager = true,
            actions = ExamsActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
