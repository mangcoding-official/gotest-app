package com.gotest.app.feature.mitra.ui.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.DiscoverCard
import com.gotest.app.feature.mitra.domain.DiscoverFilters
import com.gotest.app.feature.mitra.domain.DiscoverPage
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.SourceLabel
import com.gotest.app.feature.mitra.ui.content.SourceChip
import com.gotest.app.feature.mitra.ui.content.countText
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.ruang.domain.MitraRef

/** Where Temukan Soal leads: a Rencana Belajar, the plan list, Try Out sekolah to schedule, and Pengaturan. */
data class DiscoverNavigation(
    val onBack: () -> Unit,
    val onOpenPlan: (PortalEffect.OpenPlan) -> Unit,
    val onOpenPlans: () -> Unit,
    /** Jadwalkan Try Out of a Try Out package (web `simulasi?jadwalkan={id}`). */
    val onSchedule: (packageId: Long) -> Unit,
    val onOpenSettings: () -> Unit,
    /** The page of one package, in a keluarga (T-071 D6). */
    val onOpenPackage: (packageId: Long) -> Unit,
)

/** Everything Temukan Soal does. */
data class DiscoverActions(
    val frame: PortalFrameActions,
    val onSearch: (String) -> Unit = {},
    val onApply: (DiscoverFilters) -> Unit = {},
    val onOpenFilter: () -> Unit = {},
    val onEditFilter: (DiscoverFilters) -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onOpenPreview: (DiscoverCard) -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onPickPlan: (Long?) -> Unit = {},
    val onOpenAdd: () -> Unit = {},
    val onEditAdd: (DiscoverDialog.Add) -> Unit = {},
    val onSubmitAdd: () -> Unit = {},
    val onOpenPlans: () -> Unit = {},
    /** Jadwalkan Try Out; null without Try Out sekolah (`pages.sessions`, a keluarga), which also hides Jenis. */
    val onSchedule: ((Long) -> Unit)? = {},
    val onOpenSettings: () -> Unit = {},
)

@Composable
fun DiscoverRoute(
    navigation: DiscoverNavigation,
    modifier: Modifier = Modifier,
    viewModel: DiscoverViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val children by viewModel.children.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenPlan = navigation.onOpenPlan)
    val leave = { go: () -> Unit ->
        viewModel.open(null)
        go()
    }
    DiscoverScreen(
        state = state,
        filters = filters,
        actions =
            DiscoverActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onSearch = viewModel::search,
                onApply = viewModel::apply,
                onOpenFilter = viewModel::openFilter,
                onEditFilter = viewModel::editFilter,
                onLoadMore = viewModel::loadMore,
                onOpenPreview = { card ->
                    if (viewModel.family) {
                        viewModel.openPackage(card)
                        navigation.onOpenPackage(card.id)
                    } else {
                        viewModel.openPreview(card)
                    }
                },
                onDismiss = { viewModel.open(null) },
                onPickPlan = viewModel::pickPlan,
                onOpenAdd = viewModel::openAdd,
                onEditAdd = { add -> viewModel.editAdd { add } },
                onSubmitAdd = viewModel::submitAdd,
                onOpenPlans = { leave(navigation.onOpenPlans) },
                onSchedule = { id: Long -> leave { navigation.onSchedule(id) } }.takeIf { viewModel.pages.sessions },
                onOpenSettings = { leave(navigation.onOpenSettings) },
            ),
        snackbar = snackbar,
        modifier = modifier,
        family = viewModel.family,
        children = children,
    )
}

/**
 * Temukan Soal (web Mitra/Discover/Index): search, Saring, Urutkan, the chips set, and the packages as cards. A
 * keluarga has its children and the exams as pills above the list (T-071 D6).
 */
@Composable
fun DiscoverScreen(
    state: PortalPageState<DiscoverPage, DiscoverDialog>,
    filters: DiscoverFilters,
    actions: DiscoverActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    family: Boolean = false,
    children: List<FamilyChild> = emptyList(),
) {
    val page = state.page
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_discover),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle =
            if (family) {
                stringResource(R.string.family_discover_subtitle)
            } else {
                page?.let { stringResource(R.string.discover_count, countText(it.total)) }
            },
    ) { loaded ->
        if (family) FamilyDiscoverPills(loaded.options, children, filters, actions.onApply)
        SearchBar(filters, actions, filterCount = if (family) filters.countWithoutExam else filters.chipCount)
        FilterChips(loaded, filters, actions.onApply, showExam = !family)
        if (loaded.packages.isEmpty()) {
            Body(stringResource(R.string.discover_empty))
            if (filters.filtered) {
                GotestButton(
                    text = stringResource(R.string.discover_clear),
                    onClick = { actions.onApply(DiscoverFilters(urut = filters.urut)) },
                    variant = GotestButtonVariant.Plain,
                    size = GotestButtonSize.Small,
                )
            }
        }
        loaded.packages.forEach { card ->
            PackageCard(card, plus = loaded.plus, family = family, onOpen = { actions.onOpenPreview(card) })
        }
        if (loaded.hasMore) {
            GotestButton(
                text = stringResource(R.string.discover_more),
                onClick = actions.onLoadMore,
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
                enabled = !state.isRefreshing,
            )
        }
    }
    if (page != null) DiscoverSheets(state, page, actions, family)
}

/** Cari nama paket, Saring (with how many are set), and the two orders as pills. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchBar(
    filters: DiscoverFilters,
    actions: DiscoverActions,
    filterCount: Int,
) {
    var text by rememberSaveable(filters.q) { mutableStateOf(filters.q) }
    GotestTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = stringResource(R.string.discover_search),
        leadingIcon = GotestIcons.Linear.SearchNormal,
        onClear = {
            text = ""
            actions.onSearch("")
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { actions.onSearch(text) }),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
    ) {
        GotestButton(
            text =
                if (filterCount > 0) {
                    stringResource(R.string.discover_filter_count, filterCount)
                } else {
                    stringResource(R.string.discover_filter)
                },
            onClick = actions.onOpenFilter,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
        listOf(
            DiscoverFilters.SORT_USED to R.string.discover_sort_used,
            DiscoverFilters.SORT_NEWEST to R.string.discover_sort_newest,
        ).forEach { (sort, label) ->
            GotestFilterPill(
                text = stringResource(label),
                selected = filters.urut == sort,
                onClick = { if (filters.urut != sort) actions.onApply(filters.copy(urut = sort)) },
            )
        }
    }
}

/** The filters set, each removed with a tap (web chips). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChips(
    page: DiscoverPage,
    filters: DiscoverFilters,
    onApply: (DiscoverFilters) -> Unit,
    showExam: Boolean,
) {
    val exam = stringResource(R.string.discover_exam)
    val topic = stringResource(R.string.discover_topic)
    val tryout = filters.jenis == DiscoverFilters.KIND_TRYOUT
    val kind = stringResource(if (tryout) R.string.content_mode_tryout else R.string.content_mode_practice)
    val source =
        stringResource(
            if (filters.sumber == DiscoverFilters.SOURCE_COMMUNITY) {
                R.string.discover_source_community
            } else {
                R.string.discover_source_gotest
            },
        )
    val categories = page.options.categories
    val topics = page.options.topics
    val chips =
        listOfNotNull(
            filters.ujian?.takeIf { showExam }?.let { id ->
                (categories.firstOrNull { it.id == id }?.name ?: exam) to filters.copy(ujian = null, topik = null)
            },
            filters.topik?.let { id ->
                (topics.firstOrNull { it.id == id }?.name ?: topic) to filters.copy(topik = null)
            },
            (kind to filters.copy(jenis = "")).takeIf { filters.jenis.isNotEmpty() },
            (source to filters.copy(sumber = "")).takeIf { filters.sumber.isNotEmpty() },
        )
    if (chips.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
    ) {
        chips.forEach { (label, cleared) ->
            val description = stringResource(R.string.discover_chip_remove_label, label)
            GotestFilterPill(
                text = stringResource(R.string.discover_chip_remove, label),
                selected = true,
                onClick = { onApply(cleared) },
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
}

/** One package (web card): source, Premium, its name, questions, kind and main topic, and how many used it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PackageCard(
    card: DiscoverCard,
    plus: Boolean,
    family: Boolean,
    onOpen: () -> Unit,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen, verticalSpacing = GotestTheme.spacing.xs) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            SourceChip(card.source)
            if (card.premium) GotestChip(text = stringResource(R.string.people_premium), tone = GotestChipTone.Yellow)
            if (card.premium && !plus) {
                Body(stringResource(if (family) R.string.family_discover_premium_only else R.string.discover_plus_only))
            }
        }
        Text(text = card.name, style = MaterialTheme.typography.titleSmall, color = GotestTheme.colors.textPrimary)
        val line = stringResource(R.string.discover_card_line, card.questionCount, modeLabel(card))
        Body(listOfNotNull(line, card.mainSubject, card.mainTopic).joinToString(" · "))
        Body(stringResource(R.string.content_people, countText(card.users)))
    }
}

@Composable
fun modeLabel(card: DiscoverCard): String =
    stringResource(if (card.tryout) R.string.content_mode_tryout else R.string.content_mode_practice)

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun DiscoverScreenPreview() {
    GotestTheme {
        DiscoverScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        DiscoverPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            packages =
                                listOf(
                                    DiscoverCard(1, "Latihan Aljabar", null, "practice", null, SourceLabel("Gotest")),
                                    DiscoverCard(2, "Try Out Biologi", null, "tryout", null, SourceLabel("Komunitas")),
                                ),
                            total = 2,
                        ),
                ),
            filters = DiscoverFilters(jenis = DiscoverFilters.KIND_PRACTICE),
            actions = DiscoverActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
