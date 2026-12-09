package com.gotest.app.feature.notice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBackButton
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestEmptyView
import com.gotest.app.core.designsystem.component.GotestErrorView
import com.gotest.app.core.designsystem.component.GotestLoadingView
import com.gotest.app.core.designsystem.component.GotestTopAppBar
import com.gotest.app.core.designsystem.component.GotestTopAppBarStyle
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.core.ui.ObserveAsEvents
import com.gotest.app.feature.notice.domain.Notice
import com.gotest.app.feature.notice.domain.NoticeGeneration
import com.gotest.app.feature.notice.domain.NoticePage
import java.time.Instant
import java.time.format.DateTimeParseException

@Composable
fun NoticesRoute(
    onBack: () -> Unit,
    onOpenGeneration: (NoticeGeneration) -> Unit,
    onOpenHistory: (NoticeGeneration) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NoticesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Back from the drafts: what is read now, as the server has it.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    ObserveAsEvents(viewModel.opens, onEvent = onOpenGeneration)
    NoticesScreen(state, onBack, viewModel::retry, viewModel::open, onOpenHistory, modifier)
}

/** Pemberitahuan: how many are not read, then each one, newest first; a tap opens its drafts. */
@Composable
fun NoticesScreen(
    state: NoticesState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (Notice) -> Unit,
    onOpenHistory: (NoticeGeneration) -> Unit,
    modifier: Modifier = Modifier,
) {
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(GotestTheme.colors.bgSubtle)
                .windowInsetsPadding(insets),
    ) {
        val page = state.page
        GotestTopAppBar(
            title = stringResource(R.string.notice_title),
            subtitle = page?.unread?.takeIf { it > 0 }?.let { stringResource(R.string.notice_unread, it) },
            style = GotestTopAppBarStyle.Leading,
            navigationIcon = { GotestBackButton(onClick = onBack) },
        )
        val fill = Modifier.fillMaxWidth().weight(1f)
        when {
            page != null && page.data.isEmpty() -> {
                GotestEmptyView(
                    icon = GotestIcons.Bold.Notification,
                    title = stringResource(R.string.notice_empty_title),
                    message = stringResource(R.string.notice_empty_body),
                    modifier = fill,
                )
            }

            page != null -> {
                NoticeList(page, onOpen, onOpenHistory, fill)
            }

            state.failed -> {
                GotestErrorView(onRetry = onRetry, modifier = fill)
            }

            else -> {
                GotestLoadingView(modifier = fill)
            }
        }
    }
}

@Composable
private fun NoticeList(
    page: NoticePage,
    onOpen: (Notice) -> Unit,
    onOpenHistory: (NoticeGeneration) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(spacing.screenHorizontal, spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        items(page.data, key = { it.id }) { notice ->
            NoticeCard(notice, onOpen = { onOpen(notice) }, onOpenHistory = onOpenHistory)
        }
    }
}

/** One notice: its title with the unread dot, why it stopped, when, and where a tap leads. */
@Composable
private fun NoticeCard(
    notice: Notice,
    onOpen: () -> Unit,
    onOpenHistory: (NoticeGeneration) -> Unit,
) {
    val colors = GotestTheme.colors
    GotestCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen,
        containerColor = if (notice.stopped) colors.bgYellowSoft else colors.bgApp,
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = notice.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            if (!notice.read) {
                val unread = stringResource(R.string.notice_not_read)
                Box(
                    modifier =
                        Modifier
                            .size(GotestTheme.sizes.badgeDot)
                            .background(colors.bgBrand, GotestTheme.shapes.full)
                            .semantics { contentDescription = unread },
                )
            }
        }
        notice.body?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        notice.createdAt?.let(::instantOrNull)?.let {
            Text(
                text = GotestFormat.windowInstant(it),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
        }
        NoticeLinks(notice, onOpenHistory)
    }
}

/** Where a tap leads, and Riwayat Buat dengan AI of the bank or the paper. */
@Composable
private fun NoticeLinks(
    notice: Notice,
    onOpenHistory: (NoticeGeneration) -> Unit,
) {
    val generation = notice.generation ?: return
    if (!generation.opensInApp && !generation.historyInApp) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                if (generation.opensInApp) {
                    stringResource(if (notice.stopped) R.string.notice_see else R.string.notice_check_drafts)
                } else {
                    ""
                },
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textBrandDark,
        )
        if (generation.historyInApp) {
            GotestButton(
                text = stringResource(R.string.ai_history),
                onClick = { onOpenHistory(generation) },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        }
    }
}

private fun instantOrNull(text: String): Instant? =
    try {
        Instant.parse(text)
    } catch (_: DateTimeParseException) {
        null
    }

@Preview(showBackground = true, widthDp = 400, heightDp = 700)
@Composable
private fun NoticesScreenPreview() {
    val generation = NoticeGeneration(9, "ujian_mitra", "SMANUS", null, true, "https://gotest.id")
    val page =
        NoticePage(
            listOf(
                Notice(
                    "1",
                    Notice.KIND_AI,
                    Notice.STATE_DONE,
                    "20 soal selesai dibuat. Periksa draf.",
                    null,
                    false,
                    null,
                    generation,
                ),
                Notice(
                    "2",
                    Notice.KIND_AI,
                    Notice.STATE_STOPPED,
                    "Pembuatan soal berhenti. 4 dari 20 soal jadi.",
                    "Coba lagi nanti.",
                    true,
                    null,
                    generation,
                ),
            ),
            unread = 1,
        )
    GotestTheme { NoticesScreen(NoticesState(page), onBack = {}, onRetry = {}, onOpen = {}, onOpenHistory = {}) }
}
