package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.AttemptAction
import com.gotest.app.feature.mitra.domain.ExamRecapPage
import com.gotest.app.feature.mitra.domain.ExamScheduleState
import com.gotest.app.feature.mitra.domain.RecapSchedule
import com.gotest.app.feature.mitra.domain.RecapSummary
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.StatTile
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.data.parseServerTime
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone
import com.gotest.app.feature.ruang.ui.components.serverWindow
import kotlinx.coroutines.delay

/** Everything the Rekap does. */
data class RecapActions(
    val frame: PortalFrameActions,
    val onAsk: (RecapConfirm) -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onExtend: () -> Unit = {},
    val onEditExtend: (String) -> Unit = {},
    val onSubmitExtend: () -> Unit = {},
    val onDownload: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    /** One student's answers, by attempt id. */
    val onOpenAnswers: (Long) -> Unit = {},
)

@Composable
fun ExamRecapRoute(
    onBack: () -> Unit,
    onOpenAnswers: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExamRecapViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    // While it runs, and until the last attempt is collected, the page follows on its own (web: every 20 seconds).
    if (state.page?.live == true) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle, viewModel) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(REFRESH_MS)
                    viewModel.tick()
                }
            }
        }
    }
    OpeningReload(state.page?.schedule, viewModel::tick)
    ExamRecapScreen(
        state = state,
        words = portalWords(viewModel.family),
        actions =
            RecapActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onAsk = viewModel::ask,
                onConfirm = viewModel::confirm,
                onExtend = viewModel::openExtend,
                onEditExtend = viewModel::editExtend,
                onSubmitExtend = viewModel::submitExtend,
                onDownload = viewModel::download,
                onDismiss = { viewModel.open(null) },
                onOpenAnswers = onOpenAnswers,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * A schedule not open yet is looked at again when its opening time comes (web Recap.tsx), at least 15 seconds apart
 * and only within a day of it, while the screen is in front; once it runs, the 20-second refresh takes over.
 */
@Composable
private fun OpeningReload(
    schedule: RecapSchedule?,
    onReload: () -> Unit,
) {
    if (schedule?.state != ExamScheduleState.SCHEDULED) return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reload by rememberUpdatedState(onReload)
    LaunchedEffect(lifecycle, schedule.opensAt) {
        val opens = runCatching { parseServerTime(schedule.opensAt) }.getOrNull() ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val wait = opens.toEpochMilli() - System.currentTimeMillis()
                if (wait > DAY_MS) break
                delay(maxOf(wait + OPENING_GRACE_MS, OPENING_MIN_MS))
                reload()
            }
        }
    }
}

/** The Rekap of one schedule (web Mitra/Exams/Recap). */
@Composable
fun ExamRecapScreen(
    state: PortalPageState<ExamRecapPage, RecapDialog>,
    words: PortalWords,
    actions: RecapActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = page?.schedule?.title ?: stringResource(R.string.exams_recap),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle =
            page?.schedule?.let {
                stringResource(
                    R.string.exam_recap_subtitle,
                    serverWindow(it.opensAt),
                    serverWindow(it.closesAt),
                    it.durationMinutes,
                )
            },
    ) { recap ->
        RecapButtons(recap, state.busy, actions)
        RecapNotes(recap, words)
        SummaryTiles(recap.summary)
        RecapStudents(recap, words, actions)
        RecapQuestions(recap, words)
    }
    if (page != null) RecapDialogs(state, page, words, actions)
}

/** Closed: Unduh CSV and Tampilkan Nilai; otherwise Perpanjang, Tutup sekarang, Buka sekarang for whoever runs it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecapButtons(
    recap: ExamRecapPage,
    busy: Boolean,
    actions: RecapActions,
) {
    val state = recap.schedule.state
    val chips =
        listOfNotNull(
            scheduleStateChip(state),
            CardChip(stringResource(R.string.exam_recap_provisional), GotestChipTone.Yellow)
                .takeIf { recap.provisional && state == ExamScheduleState.RUNNING },
        )
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        ChipRow(chips)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
        ) {
            if (recap.closed) {
                RecapButton(stringResource(R.string.exam_recap_download), actions.onDownload, enabled = !busy)
                if (recap.canRelease) {
                    RecapButton(
                        stringResource(R.string.exam_recap_release),
                        { actions.onAsk(RecapConfirm.Release) },
                        true,
                    )
                }
            } else if (recap.manage.canManage) {
                RecapButton(stringResource(R.string.exams_extend), actions.onExtend)
                if (state == ExamScheduleState.RUNNING) {
                    RecapButton(stringResource(R.string.exams_close_now), { actions.onAsk(RecapConfirm.Close) }, true)
                }
                if (state == ExamScheduleState.SCHEDULED) {
                    RecapButton(stringResource(R.string.exams_open_now), { actions.onAsk(RecapConfirm.OpenNow) })
                }
            }
        }
        if (!recap.closed && !recap.manage.canManage) Body(stringResource(R.string.exam_recap_manager_only))
    }
}

@Composable
private fun RecapButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    GotestButton(
        text = text,
        onClick = onClick,
        variant = if (primary) GotestButtonVariant.Filled else GotestButtonVariant.Plain,
        size = GotestButtonSize.Small,
        enabled = enabled,
    )
}

/** Sementara while it runs; whether the grades show to the students yet. */
@Composable
private fun RecapNotes(
    recap: ExamRecapPage,
    words: PortalWords,
) {
    val schedule: RecapSchedule = recap.schedule
    val released = schedule.resultsReleasedAt
    when {
        recap.provisional && schedule.state == ExamScheduleState.RUNNING -> {
            Body(stringResource(R.string.exam_recap_live))
        }

        recap.closed && released == null -> {
            NoticeBox(text = stringResource(R.string.exam_recap_not_released, words.student))
        }

        released != null -> {
            NoticeBox(
                text = stringResource(R.string.exam_recap_released, words.student, serverWindow(released)),
                tone = NoticeTone.Info,
            )
        }
    }
}

/** Peserta, Belum mulai, Sedang mengerjakan, Terkumpul; then Rata-rata, Tertinggi, Terendah. */
@Composable
private fun SummaryTiles(summary: RecapSummary) {
    val tiles =
        listOf(
            stringResource(R.string.exam_recap_participants) to summary.participants.toString(),
            stringResource(R.string.exam_recap_not_started) to summary.notStarted.toString(),
            stringResource(R.string.exam_recap_in_progress) to summary.inProgress.toString(),
            stringResource(R.string.exam_recap_submitted) to summary.submitted.toString(),
            stringResource(R.string.exam_recap_average) to examNumber(summary.average, 1),
            stringResource(R.string.exam_recap_highest) to examNumber(summary.highest, 1),
            stringResource(R.string.exam_recap_lowest) to examNumber(summary.lowest, 1),
        )
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
                row.forEach { (label, value) -> StatTile(label, value, modifier = Modifier.weight(1f)) }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RecapDialogs(
    state: PortalPageState<ExamRecapPage, RecapDialog>,
    page: ExamRecapPage,
    words: PortalWords,
    actions: RecapActions,
) {
    when (val dialog = state.dialog) {
        is RecapDialog.Extend -> {
            ExtendFormSheet(
                draft = dialog.draft,
                words = words,
                onChange = actions.onEditExtend,
                form = ExamFormState(state.busy, state.errors, actions.onSubmitExtend, actions.onDismiss),
            )
        }

        is RecapDialog.Confirm -> {
            val texts = recapConfirmTexts(dialog.confirm, page.schedule, words)
            PortalConfirm(
                title = texts.title,
                message = texts.message,
                confirmText = texts.confirm,
                onConfirm = actions.onConfirm,
                onDismiss = actions.onDismiss,
                danger = texts.danger,
            )
        }

        null -> {
            Unit
        }
    }
}

@Composable
private fun recapConfirmTexts(
    confirm: RecapConfirm,
    schedule: RecapSchedule,
    words: PortalWords,
): ConfirmTexts =
    when (confirm) {
        RecapConfirm.Close -> {
            closeNowTexts(words)
        }

        RecapConfirm.OpenNow -> {
            ConfirmTexts(
                stringResource(R.string.exams_open_now_title),
                stringResource(R.string.exams_open_now_text, words.studentCap, schedule.title),
                stringResource(R.string.exams_open_now_confirm),
            )
        }

        RecapConfirm.Release -> {
            val text =
                if (schedule.showAnswerKey) R.string.exam_recap_release_text_key else R.string.exam_recap_release_text
            ConfirmTexts(
                stringResource(R.string.exam_recap_release_title, words.student),
                stringResource(text, words.studentCap, schedule.title),
                stringResource(R.string.exam_recap_release),
            )
        }

        is RecapConfirm.Attempt -> {
            val name = confirm.student.name
            if (confirm.action == AttemptAction.Submit) {
                ConfirmTexts(
                    stringResource(R.string.exam_recap_submit_title, name),
                    stringResource(R.string.exam_recap_submit_text, name),
                    stringResource(R.string.exam_recap_submit),
                )
            } else {
                ConfirmTexts(
                    stringResource(R.string.exam_recap_reopen_title, name),
                    stringResource(R.string.exam_recap_reopen_text, name),
                    stringResource(R.string.exam_recap_reopen_confirm),
                )
            }
        }
    }

private const val REFRESH_MS = 20_000L
private const val OPENING_GRACE_MS = 2_000L
private const val OPENING_MIN_MS = 15_000L
private const val DAY_MS = 86_400_000L

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun ExamRecapScreenPreview() {
    GotestTheme {
        ExamRecapScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        ExamRecapPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            schedule =
                                RecapSchedule(
                                    id = 1,
                                    assessmentId = 2,
                                    title = "Ulangan Harian Bab 3",
                                    opensAt = "2026-12-08T01:00:00Z",
                                    closesAt = "2026-12-08T03:00:00Z",
                                    durationMinutes = 60,
                                    state = ExamScheduleState.CLOSED,
                                ),
                            summary = RecapSummary(30, 2, 0, 28, 78.4, 98.0, 45.0),
                            canRelease = true,
                        ),
                ),
            words = portalWords(family = false),
            actions = RecapActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
