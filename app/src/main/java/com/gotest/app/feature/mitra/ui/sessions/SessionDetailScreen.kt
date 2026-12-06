package com.gotest.app.feature.mitra.ui.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.gotest.app.feature.mitra.domain.SessionDetailPage
import com.gotest.app.feature.mitra.domain.SessionInfo
import com.gotest.app.feature.mitra.domain.SessionParticipant
import com.gotest.app.feature.mitra.domain.SessionState
import com.gotest.app.feature.mitra.domain.SessionSummary
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.StatTile
import com.gotest.app.feature.mitra.ui.content.StudentPicker
import com.gotest.app.feature.mitra.ui.content.scoreText
import com.gotest.app.feature.mitra.ui.content.sessionStateLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.ui.components.serverWindow
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Everything one Try Out does; Ubah Peserta and Batalkan only while it is scheduled and the member may manage it. */
data class SessionDetailActions(
    val frame: PortalFrameActions,
    val onOpen: (SessionDialog?) -> Unit = {},
    val onOpenParticipants: () -> Unit = {},
    val onPick: (Set<Long>) -> Unit = {},
    val onSaveParticipants: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onDownload: () -> Unit = {},
    /** A participant's Perkembangan, by account id. */
    val onOpenProgress: (userId: Long) -> Unit = {},
)

@Composable
fun SessionDetailRoute(
    onBack: () -> Unit,
    onOpenProgress: (userId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SessionDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    // While it is scheduled or runs, the page follows who started and who finished (web: every 30 seconds).
    val live =
        state.page
            ?.session
            ?.state
            .let { it == SessionState.SCHEDULED || it == SessionState.RUNNING }
    if (live) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle, viewModel) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(REFRESH_MS)
                    viewModel.refresh()
                }
            }
        }
    }
    SessionDetailScreen(
        state = state,
        words = portalWords(viewModel.family),
        actions =
            SessionDetailActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onOpen = viewModel::open,
                onOpenParticipants = viewModel::openParticipants,
                onPick = viewModel::pick,
                onSaveParticipants = viewModel::saveParticipants,
                onCancel = viewModel::cancel,
                onDownload = viewModel::download,
                onOpenProgress = onOpenProgress,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

private const val REFRESH_MS = 30_000L

/** One Try Out (web Mitra/Sessions/Show): its figures, results per subtes once closed, and its participants. */
@Composable
fun SessionDetailScreen(
    state: PortalPageState<SessionDetailPage, SessionDialog>,
    words: PortalWords,
    actions: SessionDetailActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    val session = page?.session
    PortalPageFrame(
        title = session?.title ?: stringResource(R.string.portal_nav_sessions),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle =
            session?.let {
                stringResource(
                    R.string.session_subtitle,
                    it.packageName.orEmpty(),
                    serverWindow(it.startsAt),
                    serverWindow(it.endsAt),
                )
            },
    ) { loaded ->
        Body(stringResource(R.string.session_state_line, sessionStateLabel(loaded.session.state)))
        SessionButtons(loaded.session, state.busy, actions)
        SummaryTiles(loaded.summary, closed = loaded.session.state == SessionState.CLOSED)
        if (loaded.session.state == SessionState.CLOSED && loaded.sections.isNotEmpty()) {
            PortalSectionHeader(title = stringResource(R.string.session_sections))
            loaded.sections.forEach { section ->
                val score =
                    section.averageScore?.let {
                        stringResource(R.string.session_section_score, scoreText(it), scoreText(section.maxScore))
                    } ?: "-"
                val correct = scoreText(section.averageCorrect)
                PortalItemCard(
                    title = section.name,
                    lines = listOf(stringResource(R.string.session_section_correct, correct, section.total), score),
                )
            }
        }
        Participants(loaded, actions.onOpenProgress)
    }
    if (page != null) SessionDialogs(state, page, words, actions)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionButtons(
    session: SessionInfo,
    busy: Boolean,
    actions: SessionDetailActions,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        if (session.state == SessionState.SCHEDULED && session.canManage) {
            GotestButton(
                text = stringResource(R.string.session_edit_participants),
                onClick = actions.onOpenParticipants,
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
            )
            GotestButton(
                text = stringResource(R.string.session_cancel),
                onClick = { actions.onOpen(SessionDialog.Cancel) },
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
                contentColor = GotestTheme.colors.statusDanger,
            )
        }
        GotestButton(
            text = stringResource(R.string.session_download),
            onClick = actions.onDownload,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
            enabled = !busy,
        )
    }
}

/** Peserta, Belum mulai, Sedang mengerjakan, Selesai; the average and the highest score once it is closed. */
@Composable
private fun SummaryTiles(
    summary: SessionSummary,
    closed: Boolean,
) {
    val tiles =
        listOfNotNull(
            stringResource(R.string.session_stat_participants) to summary.participants.toString(),
            stringResource(R.string.session_stat_not_started) to summary.notStarted.toString(),
            stringResource(R.string.session_stat_running) to summary.running.toString(),
            stringResource(R.string.session_stat_finished) to summary.finished.toString(),
            (stringResource(R.string.session_stat_average) to scoreText(summary.averageScore))
                .takeIf { closed && summary.finished > 0 },
            (stringResource(R.string.session_stat_highest) to scoreText(summary.highestScore))
                .takeIf { closed && summary.finished > 0 },
        )
    tiles.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            row.forEach { (label, value) -> StatTile(label = label, value = value, modifier = Modifier.weight(1f)) }
        }
    }
}

/** Peringkat once closed (rank, or taken out of it), else Peserta; a name opens the student's Perkembangan. */
@Composable
private fun Participants(
    page: SessionDetailPage,
    onOpenProgress: (Long) -> Unit,
) {
    val closed = page.session.state == SessionState.CLOSED
    PortalSectionHeader(
        title = stringResource(if (closed) R.string.session_ranking else R.string.session_participants_title),
    )
    page.participants.forEach { row ->
        val chip =
            when {
                closed && row.disqualified -> {
                    CardChip(stringResource(R.string.session_disqualified), GotestChipTone.Red)
                }

                closed && row.rank != null -> {
                    CardChip(stringResource(R.string.session_rank, row.rank), GotestChipTone.Violet)
                }

                else -> {
                    null
                }
            }
        PortalItemCard(
            title = row.name,
            onOpen = { onOpenProgress(row.userId) },
            lines = listOfNotNull(row.email?.ifEmpty { null }, statusLabel(row.status), resultLine(row)),
            chips = listOfNotNull(chip),
        )
    }
}

@Composable
private fun statusLabel(status: String): String =
    stringResource(
        when (status) {
            SessionParticipant.FINISHED -> R.string.session_stat_finished
            SessionParticipant.RUNNING -> R.string.session_stat_running
            else -> R.string.session_stat_not_started
        },
    )

/** Skor, Benar, Salah, Kosong, Waktu of a finished attempt (the web's columns); null before it is finished. */
@Composable
private fun resultLine(row: SessionParticipant): String? {
    if (row.status != SessionParticipant.FINISHED) return null
    val minutes =
        row.durationUsed?.let { stringResource(R.string.session_minutes, (it / SECONDS_PER_MINUTE).roundToInt()) }
    return stringResource(
        R.string.session_result_line,
        scoreText(row.score),
        row.correct?.toString() ?: "-",
        row.wrong?.toString() ?: "-",
        row.empty?.toString() ?: "-",
        minutes ?: "-",
    )
}

private const val SECONDS_PER_MINUTE = 60.0

@Composable
private fun SessionDialogs(
    state: PortalPageState<SessionDetailPage, SessionDialog>,
    page: SessionDetailPage,
    words: PortalWords,
    actions: SessionDetailActions,
) {
    val close = { actions.onOpen(null) }
    when (val dialog = state.dialog) {
        null -> {}

        is SessionDialog.Participants -> {
            PortalFormSheet(
                spec =
                    PortalFormSpec(
                        title = stringResource(R.string.session_edit_participants),
                        submitText = stringResource(R.string.people_save),
                        busyText = stringResource(R.string.people_saving),
                    ),
                busy = state.busy,
                onSubmit = actions.onSaveParticipants,
                onDismiss = close,
                formError =
                    state.error("participants")
                        ?: state.error(SessionsViewModel.FIELD_SESSION)
                        ?: state.error(PortalPageState.FORM_ERROR),
            ) {
                StudentPicker(
                    students = page.students,
                    classes = page.classes,
                    selected = dialog.picked,
                    onChange = actions.onPick,
                    words = words,
                    emptyText = stringResource(R.string.picker_empty, words.student, words.studentCap),
                )
            }
        }

        SessionDialog.Cancel -> {
            PortalConfirm(
                title = stringResource(R.string.session_cancel_title),
                message = stringResource(R.string.session_cancel_text, words.student),
                confirmText = stringResource(R.string.session_cancel_confirm),
                onConfirm = actions.onCancel,
                onDismiss = close,
                danger = true,
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun SessionDetailScreenPreview() {
    GotestTheme {
        SessionDetailScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        SessionDetailPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            session =
                                SessionInfo(
                                    1,
                                    "Try Out UTBK Gelombang 1",
                                    "Try Out UTBK-SNBT Lengkap",
                                    SessionState.CLOSED,
                                    "2026-11-20T01:00:00Z",
                                    "2026-11-21T01:00:00Z",
                                ),
                            summary = SessionSummary(2, 0, 0, 2, 650.5, 712.5),
                            participants =
                                listOf(
                                    SessionParticipant(11, "Alya", "alya@mail.com", "finished", 712.5, rank = 1),
                                    SessionParticipant(12, "Bagas", null, "finished", 588.5, 98, 20, 6, 10200, true),
                                ),
                        ),
                ),
            words = portalWords(family = false),
            actions = SessionDetailActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
