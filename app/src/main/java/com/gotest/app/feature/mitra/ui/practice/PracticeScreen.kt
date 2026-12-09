package com.gotest.app.feature.mitra.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBottomSheet
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PracticeDraft
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.domain.PracticeRow
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.ClosedSentences
import com.gotest.app.feature.mitra.ui.content.CreateClosedNotice
import com.gotest.app.feature.mitra.ui.content.countText
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.DialogHeading
import com.gotest.app.feature.mitra.ui.people.PortalCardDialog
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.mitra.ui.sessions.packagePath
import com.gotest.app.feature.ruang.domain.MitraRef

/** Where the Latihan list leads: one Latihan, a part on gotest.id, and Pengaturan for Ajukan paket. */
data class PracticeNavigation(
    val onBack: () -> Unit,
    val onOpenPackage: (Long) -> Unit,
    val onOpenWeb: (path: String) -> Unit,
    val onOpenSettings: () -> Unit,
)

/** Everything the Latihan list does. */
data class PracticeActions(
    val frame: PortalFrameActions,
    val onCreate: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onChooseGotest: () -> Unit = {},
    val onChooseBank: () -> Unit = {},
    val onEditDraft: (PracticeDraft) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onOpenPackage: (Long) -> Unit = {},
    val onOpenWeb: (path: String) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

@Composable
fun PracticeRoute(
    navigation: PracticeNavigation,
    modifier: Modifier = Modifier,
    viewModel: PracticeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    // A parent learns where the child finds the new Latihan before its page opens (T-061 L8).
    var published by rememberSaveable { mutableStateOf<Long?>(null) }
    PortalEffectsHandler(
        viewModel.effects,
        snackbar,
        onOpenWeb = navigation.onOpenWeb,
        onOpenItem = { id -> if (viewModel.family) published = id else navigation.onOpenPackage(id) },
    )
    published?.let { id ->
        PublishedDialog(
            onView = {
                published = null
                navigation.onOpenPackage(id)
            },
            onHome = {
                published = null
                navigation.onBack()
            },
        )
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    PracticeScreen(
        state = state,
        words = portalWords(viewModel.family, viewModel.pages),
        manager = viewModel.manager,
        actions =
            PracticeActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onCreate = viewModel::openCreate,
                onDismiss = { viewModel.open(null) },
                onChooseGotest = viewModel::chooseGotest,
                onChooseBank = viewModel::chooseBank,
                onEditDraft = { draft -> viewModel.editDraft { draft } },
                onSubmit = viewModel::submit,
                onOpenPackage = navigation.onOpenPackage,
                onOpenWeb = viewModel::openWeb,
                onOpenSettings = navigation.onOpenSettings,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The Mitra's Latihan (web Mitra/Practice/Index): drafts from the Bank Soal, then every Latihan with who gets it. */
@Composable
fun PracticeScreen(
    state: PortalPageState<PracticePage, PracticeDialog>,
    words: PortalWords,
    manager: Boolean,
    actions: PracticeActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_practice),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
    ) { loaded ->
        GotestButton(
            text = stringResource(R.string.practice_create),
            onClick = actions.onCreate,
            size = GotestButtonSize.Small,
            enabled = loaded.canCreate && (loaded.categories.isNotEmpty() || loaded.bankOpen),
        )
        if (!loaded.canCreate) {
            CreateClosedNotice(
                planEnded = loaded.planEnded,
                manager = manager,
                sentences =
                    ClosedSentences(
                        ended = stringResource(R.string.practice_closed_ended),
                        none = stringResource(R.string.practice_closed_none),
                    ),
                onOpenSettings = actions.onOpenSettings,
            )
        }
        if (loaded.drafts.isNotEmpty()) {
            PortalSectionHeader(title = stringResource(R.string.practice_drafts))
            loaded.drafts.forEach { draft ->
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
        }
        if (loaded.packages.isEmpty()) Body(stringResource(R.string.practice_school_empty))
        loaded.packages.forEach { row -> PracticeCard(row, words, onOpen = { actions.onOpenPackage(row.id) }) }
    }
    if (page == null) return
    when (val dialog = state.dialog) {
        PracticeDialog.Choose -> {
            ChooseSheet(page, words, actions)
        }

        // A pengajar of classes picks at least one; without Kelas (a keluarga) a Latihan is for every child.
        is PracticeDialog.Form -> {
            PracticeFormSheet(page, dialog.draft, state, words, teacher = !manager && words.pages.classes, actions)
        }

        null -> {
            Unit
        }
    }
}

/** One Latihan (a row of the web's table): kind, who gets it, how often it was finished, and Soal tidak cukup. */
@Composable
private fun PracticeCard(
    row: PracticeRow,
    words: PortalWords,
    onOpen: () -> Unit,
) {
    val kind =
        listOfNotNull(
            if (row.built) stringResource(R.string.practice_built) else row.categoryName,
            stringResource(R.string.practice_archived).takeIf { row.archived },
            row.people?.let { stringResource(R.string.content_people, countText(it)) },
        ).joinToString(" · ")
    val targets =
        when {
            row.targetsArchived -> stringResource(R.string.practice_targets_archived)
            row.targets.isNotEmpty() -> row.targets.joinToString(", ")
            else -> stringResource(R.string.content_all_students, words.student)
        }
    PortalItemCard(
        title = row.name,
        onOpen = onOpen,
        lines =
            listOfNotNull(
                kind.ifEmpty { null },
                stringResource(R.string.content_questions, row.questionCount),
                stringResource(R.string.practice_for, targets),
                stringResource(R.string.practice_finished, row.finishedCount),
            ),
        chips =
            listOfNotNull(
                CardChip(stringResource(R.string.practice_stock_short), GotestChipTone.Yellow)
                    .takeIf { row.stockShort },
            ),
    )
}

/**
 * Buat Latihan first asks how (S7): both ways are shown, a closed one with its reason. "Dari soal saya" opens the Bank
 * Soal on gotest.id.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooseSheet(
    page: PracticePage,
    words: PortalWords,
    actions: PracticeActions,
) {
    val spacing = GotestTheme.spacing
    GotestBottomSheet(onDismissRequest = actions.onDismiss) {
        Column(
            modifier =
                Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = spacing.lg)
                    .padding(bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            DialogHeading(stringResource(R.string.practice_create))
            val bank: @Composable () -> Unit = {
                ChoiceCard(
                    title = stringResource(R.string.practice_choose_bank),
                    text =
                        if (words.family) {
                            stringResource(R.string.practice_choose_bank_text_family)
                        } else {
                            stringResource(R.string.practice_choose_bank_text, words.student)
                        },
                    reason = stringResource(R.string.practice_choose_bank_closed).takeUnless { page.bankOpen },
                    onClick = actions.onChooseBank,
                )
            }
            val gotest: @Composable () -> Unit = {
                ChoiceCard(
                    title =
                        if (words.family) {
                            stringResource(R.string.practice_choose_gotest_family)
                        } else {
                            stringResource(R.string.practice_choose_gotest)
                        },
                    text =
                        if (words.family) {
                            stringResource(R.string.practice_choose_gotest_text_family)
                        } else {
                            stringResource(R.string.practice_choose_gotest_text, words.student)
                        },
                    reason = stringResource(R.string.practice_choose_gotest_empty).takeIf { page.categories.isEmpty() },
                    onClick = actions.onChooseGotest,
                )
            }
            // A parent rarely has questions of their own yet: Gotest's come first (T-061 L7).
            if (words.family) {
                gotest()
                bank()
            } else {
                bank()
                gotest()
            }
            GotestButton(
                text = stringResource(R.string.people_cancel),
                onClick = actions.onDismiss,
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
            )
        }
    }
}

/** One way to make a Latihan; with a [reason] it is closed and says why. */
@Composable
private fun ChoiceCard(
    title: String,
    text: String,
    reason: String?,
    onClick: () -> Unit,
) {
    val colors = GotestTheme.colors
    GotestCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (reason == null) onClick else null,
        containerColor = if (reason == null) colors.bgApp else colors.bgSubtle,
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = if (reason == null) colors.textPrimary else colors.textSecondary,
        )
        Body(text)
        reason?.let { Text(text = it, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary) }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun PracticeScreenPreview() {
    GotestTheme {
        PracticeScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        PracticePage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            packages =
                                listOf(
                                    PracticeRow(1, "Latihan Penalaran Umum", "UTBK-SNBT", 15, targets = listOf("XI")),
                                    PracticeRow(2, "Latihan Trigonometri", null, 10, built = true, people = 312),
                                ),
                            canCreate = true,
                            bankOpen = true,
                        ),
                ),
            words = portalWords(family = false),
            manager = true,
            actions = PracticeActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}

/** "Latihan sudah terbit" for a parent, with the way to the Latihan or back to Beranda keluarga (T-061 L8). */
@Composable
private fun PublishedDialog(
    onView: () -> Unit,
    onHome: () -> Unit,
) {
    PortalCardDialog(onDismiss = onView) {
        DialogHeading(stringResource(R.string.practice_published_title))
        Body(stringResource(R.string.practice_published_text))
        GotestButton(
            text = stringResource(R.string.practice_published_home),
            onClick = onHome,
            modifier = Modifier.fillMaxWidth(),
            size = GotestButtonSize.Medium,
        )
        GotestButton(
            text = stringResource(R.string.practice_published_view),
            onClick = onView,
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
        )
    }
}
