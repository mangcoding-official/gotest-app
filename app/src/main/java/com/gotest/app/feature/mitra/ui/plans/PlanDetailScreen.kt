package com.gotest.app.feature.mitra.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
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
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.GotestSuggestion
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlanTask
import com.gotest.app.feature.mitra.domain.PlanWeek
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.people.wibDate
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone
import com.gotest.app.feature.ruang.ui.tasks.dayDate
import kotlinx.coroutines.launch

/** Where a plan leads: back, another plan (a copy), the quiz of a task. */
data class PlanDetailNavigation(
    val onBack: () -> Unit,
    val onOpenPlan: (PortalEffect.OpenPlan) -> Unit,
    val onOpenQuiz: (taskId: Long) -> Unit,
)

/** Everything a plan's page does; dialogs open with [onOpen] and change with [onUpdate]. */
data class PlanDetailActions(
    val frame: PortalFrameActions,
    val onOpen: (PlanDialog?) -> Unit = {},
    val onUpdate: (PlanDialog) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onEditPlan: () -> Unit = {},
    val onUnarchive: () -> Unit = {},
    val onMakePrimary: (Long) -> Unit = {},
    val onSuggestion: (GotestSuggestion) -> Unit = {},
    val onTaskForm: (PlanWeek?, PlanTask?) -> Unit = { _, _ -> },
    val onOpenQuiz: (Long) -> Unit = {},
)

@Composable
fun PlanDetailRoute(
    navigation: PlanDetailNavigation,
    modifier: Modifier = Modifier,
    viewModel: PlanDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenPlan = navigation.onOpenPlan)
    // Back from a quiz: its question count again.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    PlanDetailScreen(
        state = state,
        spec = PlanSpec(portalWords(viewModel.family, viewModel.pages), viewModel.family, !viewModel.manager),
        actions =
            PlanDetailActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onOpen = viewModel::open,
                onUpdate = viewModel::update,
                onSubmit = viewModel::submit,
                onEditPlan = viewModel::editPlan,
                onUnarchive = viewModel::unarchive,
                onMakePrimary = viewModel::makePrimary,
                onSuggestion = viewModel::addSuggestion,
                onTaskForm = viewModel::openTaskForm,
                onOpenQuiz = navigation.onOpenQuiz,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** How the page words itself: the Mitra's words, keluarga ("orang tua" or "guru"), and a pengajar's form. */
data class PlanSpec(
    val words: PortalWords,
    val family: Boolean,
    val teacher: Boolean,
)

/**
 * One plan (web Mitra/Plans/Show): its head and actions, notes for a read-only plan, the main plan per child, the
 * Gotest suggestions, and every week with its tasks. "Ke minggu ini" scrolls to the current week.
 */
@Composable
fun PlanDetailScreen(
    state: PortalPageState<PlanDetailPage, PlanDialog>,
    spec: PlanSpec,
    actions: PlanDetailActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val offsets = remember { mutableStateMapOf<Int, Int>() }
    val words = spec.words
    PortalPageFrame(
        title = page?.plan?.title ?: stringResource(R.string.portal_nav_plans),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle =
            page?.let {
                stringResource(R.string.plans_for, targetsText(it.plan.targets, words)) + " · " +
                    stringResource(R.string.insight_exam_on, wibDate(it.plan.examDate))
            },
        scrollState = scrollState,
        bottomBar = { loaded -> if (spec.family) FamilyPlanBar(loaded, actions) },
    ) { loaded ->
        if (spec.family) {
            FamilyPlanContent(loaded, state.busy, spec, actions)
            return@PortalPageFrame
        }
        PlanActionsRow(loaded, state.busy, actions)
        PlanNotes(loaded)
        PlanHead(loaded) {
            loaded.weeks.firstOrNull { it.isCurrent }?.let { week ->
                offsets[week.number]?.let { scope.launch { scrollState.animateScrollTo(it) } }
            }
        }
        if (loaded.recipients.isNotEmpty() && !loaded.plan.archived) Recipients(loaded, words, state.busy, actions)
        if (loaded.canAdd) {
            loaded.gotestSuggestions.forEach { SuggestionCard(it, state.busy, actions.onSuggestion) }
        }
        loaded.weeks.forEach { week ->
            WeekCard(
                week = week,
                page = loaded,
                spec = spec,
                actions = actions,
                modifier = Modifier.onGloballyPositioned { offsets[week.number] = it.positionInParent().y.toInt() },
            )
        }
    }
    if (page != null) PlanDialogs(state, page, spec, actions)
}

/** Ubah Rencana, Salin, and Arsipkan or Buka Arsip, as the web's header buttons. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanActionsRow(
    page: PlanDetailPage,
    busy: Boolean,
    actions: PlanDetailActions,
) {
    if (!page.editable && !page.canCreate && !page.canManage) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
    ) {
        if (page.editable) PlainButton(stringResource(R.string.plans_form_edit), actions.onEditPlan)
        if (page.canCreate) PlainButton(stringResource(R.string.plans_copy), { actions.onOpen(PlanDialog.Copy()) })
        if (page.canManage) {
            if (page.plan.archived) {
                PlainButton(stringResource(R.string.plans_unarchive_cap), actions.onUnarchive, enabled = !busy)
            } else {
                PlainButton(stringResource(R.string.plans_archive), { actions.onOpen(PlanDialog.Archive) })
            }
        }
    }
}

@Composable
internal fun PlainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GotestButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        variant = GotestButtonVariant.Plain,
        size = GotestButtonSize.Small,
        enabled = enabled,
    )
}

/** Why the plan cannot be changed, when it cannot (web Show notices). */
@Composable
internal fun PlanNotes(
    page: PlanDetailPage,
    family: Boolean = false,
) {
    val plan = page.plan
    if (plan.archived) {
        NoticeBox(
            text =
                stringResource(
                    if (page.canManage) R.string.plans_archived_note_manage else R.string.plans_archived_note,
                ),
            tone = NoticeTone.Info,
        )
    }
    if (!page.canManage) {
        val creator = plan.createdBy ?: stringResource(R.string.plans_creator_default)
        NoticeBox(
            text =
                stringResource(
                    if (page.canCreate) R.string.plans_read_only_copy else R.string.plans_read_only,
                    creator,
                ),
            tone = NoticeTone.Info,
        )
    }
    if (page.editable && !page.canCreate) {
        NoticeBox(
            text = stringResource(if (family) R.string.family_plan_no_new_task else R.string.plans_no_new_task),
        )
    }
}

/** State, week, days per week, exam, and the average done, with "Ke minggu ini". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanHead(
    page: PlanDetailPage,
    onGoCurrent: () -> Unit,
) {
    val plan = page.plan
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            PlanStateChip(plan.state)
            GotestChip(text = weekText(plan), tone = GotestChipTone.White)
            GotestChip(
                text = stringResource(R.string.plans_days_per_week, plan.daysPerWeek),
                tone = GotestChipTone.White,
            )
            plan.examTarget?.let { GotestChip(text = it, tone = GotestChipTone.White) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text =
                    plan.completionAverage?.let { stringResource(R.string.plans_completion, it) }
                        ?: stringResource(R.string.plans_nothing_due),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = GotestTheme.colors.textPrimary,
            )
            if (page.weeks.any { it.isCurrent }) {
                GotestButton(
                    text = stringResource(R.string.plans_go_current),
                    onClick = onGoCurrent,
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Small,
                )
            }
        }
    }
}

/** Rencana utama per child who receives the plan (K-RB6). */
@Composable
internal fun Recipients(
    page: PlanDetailPage,
    words: PortalWords,
    busy: Boolean,
    actions: PlanDetailActions,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        PortalSectionHeader(
            title = stringResource(R.string.plan_primary),
            text = stringResource(R.string.plans_primary_text, words.student),
        )
        page.recipients.forEach { child ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = child.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GotestTheme.colors.textPrimary,
                )
                if (child.isPrimary) {
                    GotestChip(text = stringResource(R.string.plan_primary), tone = GotestChipTone.Green)
                } else {
                    PlainButton(
                        text = stringResource(R.string.insight_make_primary),
                        onClick = { actions.onMakePrimary(child.userId) },
                        enabled = !busy,
                    )
                }
            }
        }
    }
}

/** "Tambahkan Latihan Gotest ke minggu ini?" (7.14). */
@Composable
internal fun SuggestionCard(
    suggestion: GotestSuggestion,
    busy: Boolean,
    onAdd: (GotestSuggestion) -> Unit,
) {
    GotestCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = GotestTheme.colors.bgBrandSoft,
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        Text(
            text = suggestion.text,
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        Body(
            stringResource(
                R.string.plans_suggestion_body,
                suggestion.topicName,
                suggestion.task.targetQuestions ?: PlanTask.DEFAULT_PRACTICE_QUESTIONS,
                suggestion.task.dueOn
                    ?.let(::dayDate)
                    .orEmpty(),
            ),
        )
        GotestButton(
            text = stringResource(if (busy) R.string.insight_suggestion_adding else R.string.plans_suggestion_add),
            onClick = { onAdd(suggestion) },
            size = GotestButtonSize.Small,
            enabled = !busy,
        )
    }
}

/** The dialogs of a plan's page; each sends with [PlanDetailActions.onSubmit]. */
@Composable
private fun PlanDialogs(
    state: PortalPageState<PlanDetailPage, PlanDialog>,
    page: PlanDetailPage,
    spec: PlanSpec,
    actions: PlanDetailActions,
) {
    val close = { actions.onOpen(null) }
    when (val dialog = state.dialog) {
        is PlanDialog.EditPlan -> {
            PlanFormSheet(
                draft = dialog.draft,
                choices =
                    PlanFormChoices(
                        page.students,
                        page.classes,
                        page.categories,
                        page.plan,
                        spec.words,
                        spec.teacher,
                    ),
                state = state,
                onChange = { actions.onUpdate(dialog.copy(draft = it)) },
                onSubmit = actions.onSubmit,
                onDismiss = close,
            )
        }

        is PlanDialog.TaskForm -> {
            TaskFormSheet(dialog, page, state, actions, family = spec.family)
        }

        is PlanDialog.Archive -> {
            ArchiveConfirm(page.plan, spec.words, null, actions.onSubmit, close)
        }

        else -> {
            PlanSmallDialogs(dialog, state, page, spec, actions)
        }
    }
}
