package com.gotest.app.feature.mitra.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.feature.mitra.domain.ActivityEntry
import com.gotest.app.feature.mitra.domain.ActivityLabels
import com.gotest.app.feature.mitra.domain.ActivityPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.ui.components.serverWindow

@Composable
fun ActivityRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ActivityViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val loadingMore by viewModel.loadingMore.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    ActivityScreen(
        state = state,
        words = portalWords(viewModel.family),
        loadingMore = loadingMore,
        actions = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
        onLoadMore = viewModel::loadMore,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** Catatan Aktivitas as cards (a row of the web's table on a phone): what was done, by whom, and when. */
@Composable
fun ActivityScreen(
    state: PortalPageState<ActivityPage, ActivityDialog>,
    words: PortalWords,
    loadingMore: Boolean,
    actions: PortalFrameActions,
    onLoadMore: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_activity),
        state = state,
        actions = actions,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = stringResource(R.string.activity_subtitle),
    ) { page ->
        val entries = page.entries
        if (entries.data.isEmpty()) Body(stringResource(R.string.activity_empty))
        entries.data.forEach { EntryCard(it, words) }
        if (entries.lastPage > 1) Body(stringResource(R.string.activity_count, entries.data.size, entries.total))
        if (entries.hasMore) {
            GotestButton(
                text = stringResource(if (loadingMore) R.string.state_loading else R.string.activity_more),
                onClick = onLoadMore,
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
                enabled = !loadingMore,
            )
        }
    }
}

@Composable
private fun EntryCard(
    entry: ActivityEntry,
    words: PortalWords,
) {
    val actor =
        entry.role?.let { "${entry.actor} · ${ActivityLabels.roleLabel(it, words.studentCap, words.teacherCap)}" }
            ?: entry.actor
    PortalItemCard(
        title = ActivityLabels.describe(entry, words.student, words.teacher),
        lines = listOfNotNull(entry.subjectLabel, actor, serverWindow(entry.at)),
    )
}
