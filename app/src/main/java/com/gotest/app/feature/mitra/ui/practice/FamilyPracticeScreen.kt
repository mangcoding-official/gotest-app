package com.gotest.app.feature.mitra.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBottomSheet
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.ClosedSentences
import com.gotest.app.feature.mitra.ui.content.CreateClosedNotice
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.DialogHeading
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.sessions.packagePath

/**
 * Latihan of a keluarga (T-071 D3): the list with "Beri Latihan" under it, the ways to give one, and over the whole
 * screen the form and "Latihan terkirim".
 */
@Composable
fun FamilyPracticeScreen(
    state: PortalPageState<PracticePage, PracticeDialog>,
    children: List<FamilyChild>,
    words: PortalWords,
    manager: Boolean,
    actions: PracticeActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    val dialog = state.dialog
    when {
        page != null && dialog is PracticeDialog.Form -> {
            FamilyPracticeForm(page, dialog.draft, state, children, words, actions, snackbar, modifier)
        }

        dialog is PracticeDialog.Sent -> {
            FamilyPracticeSent(dialog, children, onDone = actions.onDismiss, modifier = modifier)
        }

        else -> {
            FamilyPracticeList(state, words, manager, actions, snackbar, modifier)
            if (page != null && dialog == PracticeDialog.Choose) WaysSheet(page, actions)
        }
    }
}

@Composable
private fun FamilyPracticeList(
    state: PortalPageState<PracticePage, PracticeDialog>,
    words: PortalWords,
    manager: Boolean,
    actions: PracticeActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_practice),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        bottomBar = { page ->
            if (page.canCreate) {
                FamilyBottomBar(FamilyAction(stringResource(R.string.family_practice_give), actions.onCreate))
            }
        },
    ) { page ->
        if (!page.canCreate) {
            CreateClosedNotice(
                planEnded = page.planEnded,
                manager = manager,
                sentences =
                    ClosedSentences(
                        ended = stringResource(R.string.family_practice_closed_ended),
                        none = stringResource(R.string.family_practice_closed_none),
                    ),
                onOpenSettings = actions.onOpenSettings,
            )
        }
        if (page.drafts.isNotEmpty()) PortalSectionHeader(title = stringResource(R.string.practice_drafts))
        page.drafts.forEach { draft ->
            PortalItemCard(
                title = draft.name,
                lines = listOf(stringResource(R.string.content_questions, draft.questionCount)),
                actions =
                    listOf(
                        CardAction(
                            stringResource(R.string.content_continue),
                            { actions.onOpenWeb(packagePath(draft.id)) },
                        ),
                    ),
            )
        }
        if (page.packages.isEmpty()) {
            val empty = if (page.canCreate) R.string.family_practice_empty else R.string.practice_school_empty
            Body(stringResource(empty))
        }
        page.packages.forEach { row -> PracticeCard(row, words, onOpen = { actions.onOpenPackage(row.id) }) }
    }
}

/**
 * "Beri Latihan": the ways to give one. A way this keluarga does not have is left out: Gotest's questions without any,
 * and the three of the Bank Soal while it is closed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WaysSheet(
    page: PracticePage,
    actions: PracticeActions,
) {
    val spacing = GotestTheme.spacing
    GotestBottomSheet(onDismissRequest = actions.onDismiss) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = spacing.lg)
                    .padding(bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            DialogHeading(stringResource(R.string.family_practice_give))
            if (page.categories.isNotEmpty()) {
                WayCard(
                    title = stringResource(R.string.family_practice_way_gotest),
                    text = stringResource(R.string.family_practice_way_gotest_text),
                    onClick = actions.onChooseGotest,
                    badge = stringResource(R.string.family_practice_way_fastest),
                )
            }
            WayCard(
                title = stringResource(R.string.family_practice_way_package),
                text = stringResource(R.string.family_practice_way_package_text),
                onClick = { actions.onChooseWay(PracticeViewModel.DISCOVER_PATH) },
            )
            if (page.bankOpen) {
                WayCard(
                    title = stringResource(R.string.family_practice_way_write),
                    text = stringResource(R.string.family_practice_way_write_text),
                    onClick = { actions.onChooseWay(PracticeViewModel.WRITE_PATH) },
                )
                WayCard(
                    title = stringResource(R.string.family_practice_way_ai),
                    text = stringResource(R.string.family_practice_way_ai_text),
                    onClick = { actions.onChooseWay(PracticeViewModel.AI_PATH) },
                )
                GotestButton(
                    text = stringResource(R.string.family_practice_way_bank),
                    onClick = { actions.onChooseWay(PracticeViewModel.BANK_PATH) },
                    modifier = Modifier.fillMaxWidth(),
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Medium,
                )
            }
        }
    }
}

@Composable
private fun WayCard(
    title: String,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    GotestCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
            badge?.let { GotestChip(text = it) }
        }
        Body(text)
    }
}
