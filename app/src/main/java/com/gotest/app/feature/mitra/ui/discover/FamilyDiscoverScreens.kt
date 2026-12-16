package com.gotest.app.feature.mitra.ui.discover

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.DiscoverCard
import com.gotest.app.feature.mitra.domain.DiscoverFilters
import com.gotest.app.feature.mitra.domain.DiscoverOptions
import com.gotest.app.feature.mitra.domain.DiscoverPage
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.ui.content.SourceChip
import com.gotest.app.feature.mitra.ui.content.countText
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.family.FamilyChildPicker
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.plans.QuickPlanResultScreen
import com.gotest.app.feature.mitra.ui.plans.QuickPlanSheet
import com.gotest.app.feature.mitra.ui.plans.QuickPlanViewModel
import com.gotest.app.feature.mitra.ui.plans.quickPlanActions

/**
 * The pills above the packages of a keluarga: its children, the exams, then the subjects. A child filters on their
 * level; tapping the chosen child again shows every level.
 */
@Composable
internal fun FamilyDiscoverPills(
    options: DiscoverOptions,
    children: List<FamilyChild>,
    filters: DiscoverFilters,
    onApply: (DiscoverFilters) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        // Two children of one level give the same list: the one tapped last is marked.
        var tapped by rememberSaveable { mutableStateOf<Long?>(null) }
        val matching = children.filter { it.level != null && it.level == filters.jenjang }
        val chosen = matching.firstOrNull { it.userId == tapped } ?: matching.firstOrNull()
        FamilyChildPicker(
            children = children.filter { it.level != null },
            selectedId = chosen?.userId,
            onSelect = { child ->
                val level = child.level.takeUnless { child.userId == chosen?.userId }
                tapped = child.userId
                if (level != filters.jenjang) onApply(filters.copy(jenjang = level, mapel = null))
            },
        )
        OptionPills(stringResource(R.string.discover_exam_all), options.categories, filters.ujian) {
            onApply(filters.copy(ujian = it, mapel = null, topik = null))
        }
        if (options.subjects.size > 1) {
            OptionPills(stringResource(R.string.family_discover_subject_all), options.subjects, filters.mapel) {
                onApply(filters.copy(mapel = it))
            }
        }
    }
}

/** One row of pills: [all], then every option. Tapping the chosen one does nothing. */
@Composable
private fun OptionPills(
    all: String,
    options: List<NamedOption>,
    selected: Long?,
    onChoose: (Long?) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
    ) {
        GotestFilterPill(text = all, selected = selected == null, onClick = { if (selected != null) onChoose(null) })
        options.forEach { option ->
            GotestFilterPill(
                text = option.name,
                selected = selected == option.id,
                onClick = { if (selected != option.id) onChoose(option.id) },
            )
        }
    }
}

/** Where the page of one package leads. */
data class DiscoverPackageNavigation(
    val onBack: () -> Unit,
    val onOpenPlan: (PortalEffect.OpenPlan) -> Unit,
    val onOpenSettings: () -> Unit,
)

/** What the page of one package does, besides the sheet of its task ([sheet]). */
data class DiscoverPackageActions(
    val sheet: DiscoverActions,
    /** Masukkan ke Rencana Belajar: the task sheet, or "Mulai cepat" while there is no plan. */
    val onAddToPlan: () -> Unit = {},
    val onRetryPreview: () -> Unit = {},
)

/**
 * One package of Temukan Soal on its own page (T-071 D6). [viewModel] is the list's. Without a plan "Mulai cepat" opens
 * over the package and leads back to it.
 */
@Composable
fun DiscoverPackageRoute(
    viewModel: DiscoverViewModel,
    navigation: DiscoverPackageNavigation,
    modifier: Modifier = Modifier,
    quick: QuickPlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val opened by viewModel.opened.collectAsStateWithLifecycle()
    val quickState by quick.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenPlan = navigation.onOpenPlan)
    val made = quickState.result
    LaunchedEffect(made?.planId) { if (made != null) viewModel.planMade(made.planId, made.title) }
    if (made != null) {
        BackHandler { quick.finish() }
        QuickPlanResultScreen(
            result = made,
            state = quickState,
            next = FamilyAction(stringResource(R.string.family_discover_back_to_package), quick::finish),
            onRetry = quick::retry,
            modifier = modifier,
        )
        return
    }
    DiscoverPackageScreen(
        state = state,
        opened = opened,
        actions =
            DiscoverPackageActions(
                sheet =
                    DiscoverActions(
                        frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                        onDismiss = { viewModel.open(null) },
                        onEditAdd = { add -> viewModel.editAdd { add } },
                        onSubmitAdd = viewModel::submitAdd,
                        onOpenSettings = navigation.onOpenSettings,
                    ),
                onAddToPlan = {
                    if (state.page?.plans.isNullOrEmpty()) quick.open() else viewModel.openAddOpened()
                },
                onRetryPreview = { opened?.let { viewModel.openPackage(it.card) } },
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
    if (quickState.open) QuickPlanSheet(quickState, quickPlanActions(quick))
}

/** The package: its name and facts, then its sample questions, with the one main action in the bar. */
@Composable
fun DiscoverPackageScreen(
    state: PortalPageState<DiscoverPage, DiscoverDialog>,
    opened: DiscoverPackageState?,
    actions: DiscoverPackageActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(R.string.family_discover_package),
        state = state,
        actions = actions.sheet.frame,
        snackbar = snackbar,
        modifier = modifier,
        bottomBar = { page -> opened?.let { PackageBar(page, it.card, state.isRefreshing, actions) } },
    ) {
        if (opened == null) {
            Body(stringResource(R.string.family_discover_package_gone))
        } else {
            PackageContent(opened, actions.onRetryPreview)
        }
    }
    val page = state.page
    val dialog = state.dialog
    if (page != null && dialog is DiscoverDialog.Add) AddSheet(dialog, state, actions.sheet, page.plans)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.PackageContent(
    opened: DiscoverPackageState,
    onRetry: () -> Unit,
) {
    val card = opened.card
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        Text(text = card.name, style = MaterialTheme.typography.titleMedium, color = GotestTheme.colors.textPrimary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            SourceChip(card.source)
            if (card.premium) GotestChip(text = stringResource(R.string.people_premium), tone = GotestChipTone.Yellow)
            card.source.byline?.let { Body(it) }
        }
        val facts =
            listOfNotNull(
                stringResource(R.string.content_questions, card.questionCount),
                card.categoryName,
                stringResource(R.string.content_people, countText(card.users)),
            )
        Body(facts.joinToString(" · "))
        card.description?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
    }
    PortalSectionHeader(stringResource(R.string.family_discover_samples))
    PreviewBody(opened.preview, opened.failed)
    if (opened.failed) {
        GotestButton(
            text = stringResource(R.string.quick_plan_retry),
            onClick = onRetry,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
    }
}

/**
 * "Masukkan ke Rencana Belajar". A Premium package outside the keluarga's plan
 * says so, and the parent may ask for another plan; without a running plan the bar says why nothing can be added.
 */
@Composable
private fun PackageBar(
    page: DiscoverPage,
    card: DiscoverCard,
    refreshing: Boolean,
    actions: DiscoverPackageActions,
) {
    val locked = card.premium && !page.plus
    when {
        locked && page.isManager -> {
            FamilyBottomBar(
                primary = FamilyAction(stringResource(R.string.settings_request), actions.sheet.onOpenSettings),
                summary = stringResource(R.string.family_discover_premium_text),
            )
        }

        locked || (page.plans.isEmpty() && !page.canCreatePlan) -> {
            val reason = if (locked) R.string.family_discover_premium_text else R.string.discover_plan_closed
            FamilyBottomBar(
                primary = FamilyAction(stringResource(R.string.family_discover_add), {}, enabled = false),
                summary = stringResource(reason),
            )
        }

        else -> {
            FamilyBottomBar(
                primary =
                    FamilyAction(
                        text = stringResource(R.string.family_discover_add),
                        onClick = actions.onAddToPlan,
                        enabled = !refreshing,
                    ),
            )
        }
    }
}
