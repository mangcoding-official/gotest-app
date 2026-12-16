package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.BankFilters
import com.gotest.app.feature.mitra.domain.BankPage
import com.gotest.app.feature.mitra.domain.BankRow
import com.gotest.app.feature.mitra.ui.exams.questionTypeLabel
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState

/** Where the Bank Soal leads: a question, Tulis Soal, its other pages, the builder, and Pengaturan. */
data class BankNavigation(
    val onBack: () -> Unit,
    val onOpenQuestion: (Long) -> Unit,
    val onWrite: () -> Unit,
    val onOpenAi: () -> Unit,
    /** Riwayat Buat dengan AI. */
    val onOpenAiHistory: () -> Unit,
    val onOpenFromExam: () -> Unit,
    val onOpenPassages: () -> Unit,
    val onOpenTopics: () -> Unit,
    /** "Atau susun paket baru": a Latihan or Try Out with the chosen questions. */
    val onBuild: (tryout: Boolean, ids: List<Long>) -> Unit,
    val onOpenSettings: () -> Unit,
    /** "Jadikan Latihan" of the chosen questions (a keluarga, T-071 D4). */
    val onReview: (List<Long>) -> Unit = {},
)

/** Everything the list does. */
data class BankActions(
    val frame: PortalFrameActions,
    val navigation: BankNavigation,
    val onSearch: (String) -> Unit = {},
    val onApply: (BankFilters) -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onToggle: (Long) -> Unit = {},
    val onLongPress: (Long) -> Unit = {},
    /** "Pilih soal" of a keluarga: choosing several without a long press. */
    val onSelect: () -> Unit = {},
    val onStopSelecting: () -> Unit = {},
    val onCopy: (Long) -> Unit = {},
    val onRestore: (Long) -> Unit = {},
    val onDialog: (BankDialog?) -> Unit = {},
    val onConfirmArchive: () -> Unit = {},
    val onMove: (Long?) -> Unit = {},
    val onCreateTopic: (TopicFields) -> Unit = {},
    val onEditPlace: (BankDialog.Place) -> Unit = {},
    val onPlace: () -> Unit = {},
)

@Composable
fun BankRoute(
    navigation: BankNavigation,
    modifier: Modifier = Modifier,
    viewModel: BankViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val list by viewModel.list.collectAsStateWithLifecycle()
    val maker by viewModel.topicMaker.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenItem = navigation.onOpenQuestion)
    // Back from a question, Tulis Soal, or Buat dengan AI: the list again.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    BankScreen(
        state = state,
        list = list,
        maker = maker,
        manager = viewModel.manager,
        family = viewModel.family,
        actions =
            BankActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                navigation = navigation,
                onSearch = viewModel::search,
                onApply = viewModel::apply,
                onLoadMore = viewModel::loadMore,
                onToggle = viewModel::toggle,
                onLongPress = viewModel::startSelecting,
                onSelect = { viewModel.startSelecting() },
                onStopSelecting = viewModel::stopSelecting,
                onCopy = viewModel::copy,
                onRestore = viewModel::restore,
                onDialog = viewModel::open,
                onConfirmArchive = viewModel::confirmArchive,
                onMove = viewModel::move,
                onCreateTopic = { fields -> viewModel.topicMaker.make(fields) { viewModel.move(it.id) } },
                onEditPlace = viewModel::editPlace,
                onPlace = viewModel::place,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * Bank Soal (web Mitra/Bank/Index on a phone): Tulis Soal and the menu, search and Saring, the questions as cards with
 * a long press to choose several, then Masukkan ke paket, Pindah topik, or Arsipkan for the chosen ones. A keluarga
 * reads it as "Soal saya" (T-071 D4), where the main thing to do with the chosen ones is "Jadikan Latihan".
 */
@Composable
fun BankScreen(
    state: PortalPageState<BankPage, BankDialog>,
    list: BankListState,
    maker: TopicMakerState,
    manager: Boolean,
    family: Boolean,
    actions: BankActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = stringResource(if (family) R.string.family_bank_title else R.string.bank_title),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = page?.let { stringResource(R.string.content_questions, it.activeTotal) },
        topActions = {
            if (page != null) {
                MoreMenu(pageMenu(page, family, actions.navigation), stringResource(R.string.bank_menu))
            }
        },
        bottomBar = { loaded -> if (family && list.selecting && !loaded.archivedView) ReviewBar(list, actions) },
    ) { loaded -> BankContent(loaded, list, manager, family, actions) }
    if (page != null) BankDialogs(state, list, maker, family, actions)
}

/** The list under the top bar: Tulis Soal, search and Saring, what is chosen, and the questions. */
@Composable
private fun ColumnScope.BankContent(
    loaded: BankPage,
    list: BankListState,
    manager: Boolean,
    family: Boolean,
    actions: BankActions,
) {
    if (loaded.readOnly) BankReadOnlyNotice(manager, actions.navigation.onOpenSettings)
    if (!loaded.readOnly) WriteButtons(loaded, actions.navigation)
    SearchRow(loaded.filters, actions)
    FilterChips(loaded, actions)
    val rows = loaded.questions.data + list.more
    if (list.selecting) SelectionBar(loaded, list, barred = family && !loaded.archivedView, actions)
    if (family && rows.isNotEmpty()) SelectButton(loaded, list, actions)
    if (rows.isEmpty()) EmptyBank(loaded, actions)
    rows.forEach { row -> BankRowCard(row, loaded, list, actions) }
    if (loaded.questions.lastPage > list.lastPage) {
        GotestButton(
            text = stringResource(if (list.loadingMore) R.string.bank_loading else R.string.bank_load_more),
            onClick = actions.onLoadMore,
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
            enabled = !list.loadingMore,
        )
    }
}

/** "Pilih soal" of a keluarga: choosing several without knowing the long press. */
@Composable
private fun SelectButton(
    page: BankPage,
    list: BankListState,
    actions: BankActions,
) {
    if (list.selecting || page.readOnly || page.archivedView) return
    GotestButton(
        text = stringResource(R.string.family_bank_select),
        onClick = actions.onSelect,
        variant = GotestButtonVariant.Text,
        size = GotestButtonSize.Small,
    )
}

/** "Jadikan Latihan" of the chosen questions: Tinjau opens, and choosing ends. */
@Composable
private fun ReviewBar(
    list: BankListState,
    actions: BankActions,
) {
    val ids = list.selected.toList()
    FamilyBottomBar(
        primary =
            FamilyAction(
                text = stringResource(R.string.family_make_practice),
                onClick = {
                    actions.onStopSelecting()
                    actions.navigation.onReview(ids)
                },
                enabled = ids.isNotEmpty(),
            ),
        summary = stringResource(R.string.bank_selected, ids.size),
        secondary = FamilyAction(stringResource(R.string.people_cancel), actions.onStopSelecting),
    )
}

/** Tulis Soal, and Buat dengan AI beside it when the Mitra has AI (T-063 B1): no longer hidden in the menu. */
@Composable
private fun WriteButtons(
    page: BankPage,
    navigation: BankNavigation,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        GotestButton(
            text = stringResource(R.string.bank_write),
            onClick = navigation.onWrite,
            modifier = Modifier.weight(1f),
            size = GotestButtonSize.Small,
        )
        if (page.aiAvailable) {
            GotestButton(
                text = stringResource(R.string.bank_ai),
                onClick = navigation.onOpenAi,
                modifier = Modifier.weight(1f),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
            )
        }
    }
}

/** The menu of the page (web "Menu Bank Soal"). */
@Composable
private fun pageMenu(
    page: BankPage,
    family: Boolean,
    navigation: BankNavigation,
): List<CardAction> =
    listOfNotNull(
        CardAction(stringResource(R.string.bank_from_exam), navigation.onOpenFromExam).takeIf { page.hasExams },
        CardAction(stringResource(R.string.ai_history_title), navigation.onOpenAiHistory).takeIf { page.aiAvailable },
        CardAction(
            stringResource(if (family) R.string.family_passage else R.string.bank_passages),
            navigation.onOpenPassages,
        ),
        CardAction(stringResource(R.string.bank_topics), navigation.onOpenTopics),
    )

@Composable
private fun SearchRow(
    filters: BankFilters,
    actions: BankActions,
) {
    var text by rememberSaveable(filters.q) { mutableStateOf(filters.q) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
    ) {
        GotestTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = stringResource(R.string.bank_search),
            leadingIcon = GotestIcons.Linear.SearchNormal,
            onClear = {
                text = ""
                actions.onSearch("")
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { actions.onSearch(text) }),
        )
        GotestButton(
            text =
                if (filters.count > 0) {
                    stringResource(R.string.bank_filter_count, filters.count)
                } else {
                    stringResource(R.string.bank_filter)
                },
            onClick = { actions.onDialog(BankDialog.Filter(filters)) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
    }
}

/** The filters that are on, each taken away with a tap (web chips). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChips(
    page: BankPage,
    actions: BankActions,
) {
    val filters = page.filters
    val topics = page.topics
    val chips =
        listOfNotNull(
            (stringResource(R.string.bank_no_topic) to filters.copy(tanpaTopik = false)).takeIf { filters.tanpaTopik },
            filters.kategori?.takeIf { !filters.tanpaTopik }?.let { id ->
                (
                    topics.firstOrNull { it.categoryId == id }?.category ?: stringResource(
                        R.string.bank_topic_category,
                    )
                ) to
                    filters.copy(kategori = null, mapel = null, topik = null)
            },
            filters.mapel?.takeIf { !filters.tanpaTopik }?.let { id ->
                (topics.firstOrNull { it.subjectId == id }?.subject ?: stringResource(R.string.bank_topic_subject)) to
                    filters.copy(mapel = null, topik = null)
            },
            filters.topik?.takeIf { !filters.tanpaTopik }?.let { id ->
                (topics.firstOrNull { it.id == id }?.topic ?: stringResource(R.string.bank_topic)) to
                    filters.copy(topik = null)
            },
            filters.tipe.takeIf { it.isNotEmpty() }?.let { questionTypeLabel(it) to filters.copy(tipe = "") },
            (stringResource(R.string.bank_filter_mine) to filters.copy(saya = false)).takeIf { filters.saya },
            (
                stringResource(
                    R.string.bank_archived,
                ) to filters.copy(status = BankFilters.ACTIVE)
            ).takeIf { filters.archived },
        )
    if (chips.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        chips.forEach { (label, without) ->
            GotestFilterPill(stringResource(R.string.bank_chip_clear, label), true, { actions.onApply(without) })
        }
    }
}

@Composable
private fun EmptyBank(
    page: BankPage,
    actions: BankActions,
) {
    val filtered =
        page.filters
            .copy(status = BankFilters.ACTIVE)
            .query()
            .isNotEmpty() || page.archivedView
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        when {
            filtered -> {
                Body(stringResource(R.string.bank_no_match))
                GotestButton(
                    text = stringResource(R.string.bank_clear_filters),
                    onClick = { actions.onApply(BankFilters()) },
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Small,
                )
            }

            page.readOnly -> {
                Body(stringResource(R.string.bank_empty_read_only))
            }

            else -> {
                Body(stringResource(emptyText(page)))
                if (page.hasExams) {
                    GotestButton(
                        text = stringResource(R.string.bank_from_exam),
                        onClick = actions.navigation.onOpenFromExam,
                        variant = GotestButtonVariant.Text,
                        size = GotestButtonSize.Small,
                    )
                }
            }
        }
    }
}

@Composable
private fun BankRowCard(
    row: BankRow,
    page: BankPage,
    list: BankListState,
    actions: BankActions,
) {
    val readOnly = page.readOnly
    QuestionCard(
        spec =
            QuestionCardSpec(
                row.prompt,
                row.type,
                row.topicName,
                row.creatorName,
                row.packages,
                row.ai,
                row.archived,
            ),
        onClick = { if (list.selecting) actions.onToggle(row.id) else actions.navigation.onOpenQuestion(row.id) },
        selected = if (list.selecting) row.id in list.selected else null,
        onLongClick = { actions.onLongPress(row.id) }.takeIf { !readOnly },
        actions =
            if (list.selecting) {
                emptyList()
            } else {
                listOfNotNull(
                    CardAction(stringResource(R.string.content_copy), { actions.onCopy(row.id) }).takeIf { !readOnly },
                    CardAction(stringResource(R.string.bank_place), {
                        actions.onDialog(BankDialog.Place(listOf(row.id), page.drafts.firstOrNull()?.id))
                    }).takeIf { !readOnly && !row.archived },
                    CardAction(
                        stringResource(R.string.bank_archive),
                        { actions.onDialog(BankDialog.Archive(listOf(row.id))) },
                    ).takeIf { row.canEdit && !row.archived },
                    CardAction(stringResource(R.string.bank_restore), { actions.onRestore(row.id) })
                        .takeIf { row.canEdit && row.archived },
                )
            },
    )
}

/** "N soal dipilih" with what can be done to them (web selection bar); [barred] when [ReviewBar] has N and Batal. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectionBar(
    page: BankPage,
    list: BankListState,
    barred: Boolean,
    actions: BankActions,
) {
    val ids = list.selected.toList()
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        if (!barred) Body(stringResource(R.string.bank_selected, ids.size))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
            if (!page.archivedView) {
                SelectionButton(stringResource(R.string.bank_place), ids.isNotEmpty()) {
                    actions.onDialog(BankDialog.Place(ids, page.drafts.firstOrNull()?.id))
                }
            }
            SelectionButton(stringResource(R.string.bank_move), ids.isNotEmpty()) { actions.onDialog(BankDialog.Move) }
            if (!page.archivedView) {
                SelectionButton(stringResource(R.string.bank_archive), ids.isNotEmpty()) {
                    actions.onDialog(BankDialog.Archive(ids))
                }
            }
            if (!barred) SelectionButton(stringResource(R.string.people_cancel), true, actions.onStopSelecting)
        }
    }
}

@Composable
private fun SelectionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    GotestButton(
        text = text,
        onClick = onClick,
        variant = GotestButtonVariant.Plain,
        size = GotestButtonSize.Small,
        enabled = enabled,
    )
}

/** The empty Bank Soal names every way to get questions that this Mitra has (T-063 B1). */
private fun emptyText(page: BankPage): Int =
    when {
        page.hasExams && page.aiAvailable -> R.string.bank_empty_exams_ai
        page.hasExams -> R.string.bank_empty_exams
        page.aiAvailable -> R.string.bank_empty_ai
        else -> R.string.bank_empty
    }
