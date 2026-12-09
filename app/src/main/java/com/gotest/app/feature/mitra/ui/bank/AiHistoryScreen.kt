package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestProgressBar
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiHistoryPage
import com.gotest.app.feature.mitra.domain.AiHistoryPaging
import com.gotest.app.feature.mitra.domain.AiHistoryRow
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import java.time.OffsetDateTime

/** Everything Riwayat Buat dengan AI does. */
data class AiHistoryActions(
    val frame: PortalFrameActions,
    /** Lihat draf or Lihat perkembangan of a row with an address. */
    val onOpen: (AiHistoryRow) -> Unit = {},
    val onPage: (Int) -> Unit = {},
    /** Buat dengan AI, from the empty list. */
    val onOpenAi: () -> Unit = {},
)

@Composable
fun AiHistoryRoute(
    onBack: () -> Unit,
    onOpen: (AiHistoryRow) -> Unit,
    onOpenAi: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiHistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    // Asked again only while shown; back from the drafts, what was saved or thrown away is read at once.
    LifecycleResumeEffect(viewModel) {
        viewModel.setShown(true)
        onPauseOrDispose { viewModel.setShown(false) }
    }
    AiHistoryScreen(
        state = state,
        actions =
            AiHistoryActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onOpen = onOpen,
                onPage = viewModel::goTo,
                onOpenAi = onOpenAi,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** Riwayat Buat dengan AI (web Mitra/Bank/AiHistory): Sedang dibuat, Pembuatan lain, and the pages. */
@Composable
fun AiHistoryScreen(
    state: PortalPageState<AiHistoryPage, Unit>,
    actions: AiHistoryActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val current = state.page?.page?.current
    LaunchedEffect(current) { scroll.scrollTo(0) }
    PortalPageFrame(
        title = stringResource(R.string.ai_history_title),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = stringResource(R.string.ai_history_subtitle),
        scrollState = scroll,
    ) { page ->
        if (page.isEmpty) {
            HistoryEmpty(actions.onOpenAi)
            return@PortalPageFrame
        }
        if (page.running.isNotEmpty()) {
            HistorySection(stringResource(R.string.ai_history_running), page.running, actions.onOpen)
        }
        if (page.items.isNotEmpty()) {
            val title = stringResource(R.string.ai_history_others).takeIf { page.running.isNotEmpty() }
            HistorySection(title, page.items, actions.onOpen)
        }
        if (page.page.last > 1) HistoryPager(page.page, state.isRefreshing, actions.onPage)
    }
}

@Composable
private fun HistoryEmpty(onOpenAi: () -> Unit) {
    GotestCard(modifier = Modifier.fillMaxWidth()) {
        Body(stringResource(R.string.ai_history_empty))
        GotestButton(
            text = stringResource(R.string.bank_ai),
            onClick = onOpenAi,
            size = GotestButtonSize.Medium,
        )
    }
}

@Composable
private fun HistorySection(
    title: String?,
    rows: List<AiHistoryRow>,
    onOpen: (AiHistoryRow) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        title?.let {
            Text(
                text = it,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
        }
        rows.forEach { row -> HistoryRowCard(row) { onOpen(row) } }
    }
}

/** One generation: its topic, where and how it was made and when, its state, why it stopped, and its drafts. */
@Composable
private fun HistoryRowCard(
    row: AiHistoryRow,
    onOpen: () -> Unit,
) {
    val colors = GotestTheme.colors
    GotestCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen.takeIf { row.opens },
        verticalSpacing = GotestTheme.spacing.sm,
    ) {
        Text(text = row.topic, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
        val meta =
            listOfNotNull(
                row.place,
                row.modeLabel,
                whenText(row.createdAt),
                row.owner,
            ).filter { it.isNotBlank() }
        Body(meta.joinToString(" · "))
        GotestChip(text = row.stateText, tone = stateTone(row))
        if (row.following) GotestProgressBar(progress = row.share, modifier = Modifier.fillMaxWidth())
        row.reason?.takeIf { it.isNotBlank() }?.let { Body(it) }
        if (row.draftsText != null || row.opens) DraftsLine(row, onOpen)
    }
}

/** The drafts not saved yet, with Lihat draf or Lihat perkembangan. */
@Composable
private fun DraftsLine(
    row: AiHistoryRow,
    onOpen: () -> Unit,
) {
    val strong = row.pending > 0
    val typography = MaterialTheme.typography
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
    ) {
        Text(
            text = row.draftsText.orEmpty(),
            modifier = Modifier.weight(1f),
            style = if (strong) typography.labelLarge else typography.bodySmall,
            color = if (strong) GotestTheme.colors.textPrimary else GotestTheme.colors.textSecondary,
        )
        if (row.opens) {
            val label = if (row.showsProgress) R.string.ai_history_view_progress else R.string.ai_history_view_drafts
            GotestButton(
                text = stringResource(label),
                onClick = onOpen,
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
            )
        }
    }
}

@Composable
private fun HistoryPager(
    paging: AiHistoryPaging,
    busy: Boolean,
    onPage: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
    ) {
        GotestButton(
            text = stringResource(R.string.ai_history_previous),
            onClick = { onPage(paging.current - 1) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
            enabled = !busy && paging.current > 1,
        )
        Body(
            text = stringResource(R.string.ai_history_page, paging.current, paging.last),
            modifier = Modifier.weight(1f),
        )
        GotestButton(
            text = stringResource(R.string.ai_history_next),
            onClick = { onPage(paging.current + 1) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
            enabled = !busy && paging.current < paging.last,
        )
    }
}

private fun stateTone(row: AiHistoryRow): GotestChipTone =
    when (row.state) {
        AiHistoryRow.STATE_RUNNING, AiHistoryRow.STATE_WAITING -> GotestChipTone.Blue
        AiHistoryRow.STATE_STOPPED -> GotestChipTone.Yellow
        else -> GotestChipTone.Grey
    }

/** "9 Des 2026, 14.30 WIB", or null when the server sent no time. */
private fun whenText(iso: String?): String? =
    iso?.let { runCatching { GotestFormat.windowInstant(OffsetDateTime.parse(it).toInstant()) }.getOrNull() }

@Preview(showBackground = true, widthDp = 400, heightDp = 800)
@Composable
private fun AiHistoryScreenPreview() {
    val running =
        AiHistoryRow(
            id = 1,
            createdAt = "2026-12-09T14:30:00+07:00",
            place = "Bank Soal",
            topic = "Biologi · Sel",
            mode = AiGeneration.MODE_BACKGROUND,
            modeLabel = "Di latar belakang",
            state = AiHistoryRow.STATE_RUNNING,
            stateText = "Sedang dibuat, 5 dari 20 soal",
            requested = 20,
            produced = 5,
            viewUrl = "https://gotest.id",
        )
    val done =
        running.copy(
            id = 2,
            topic = "Bahasa Arab · Mufradat",
            state = AiHistoryRow.STATE_DONE,
            stateText = "Selesai, 2 dari 2 soal jadi",
            pending = 2,
            draftsText = "2 draf belum disimpan",
        )
    val page = AiHistoryPage(listOf(running), listOf(done), AiHistoryPaging(1, 2, 21))
    GotestTheme {
        AiHistoryScreen(
            state = PortalPageState(isLoading = false, page = page),
            actions = AiHistoryActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
