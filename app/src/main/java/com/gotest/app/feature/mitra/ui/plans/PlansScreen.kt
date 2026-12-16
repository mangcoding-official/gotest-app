package com.gotest.app.feature.mitra.ui.plans

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PlanDraft
import com.gotest.app.feature.mitra.domain.PlanTargets
import com.gotest.app.feature.mitra.domain.PlansPage
import com.gotest.app.feature.mitra.domain.StudyPlanRow
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalNote
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.wibDate
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.ui.tasks.planState

/** Everything the plan list does. */
data class PlansActions(
    val frame: PortalFrameActions,
    val onCreate: () -> Unit = {},
    val onOpen: (PlansDialog?) -> Unit = {},
    val onEditDraft: (PlanDraft) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onUnarchive: (StudyPlanRow) -> Unit = {},
    val onOpenPlan: (Long) -> Unit = {},
)

@Composable
fun PlansRoute(
    onBack: () -> Unit,
    onOpenPlan: (PortalEffect.OpenPlan) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlansViewModel = hiltViewModel(),
    quick: QuickPlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val quickState by quick.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenPlan = onOpenPlan)
    // Back from a plan: its figures and state again.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    val made = quickState.result
    LaunchedEffect(made?.planId) { if (made != null) viewModel.refresh() }
    if (made != null) {
        val openPlan = {
            quick.finish()
            onOpenPlan(PortalEffect.OpenPlan(made.planId))
        }
        BackHandler { quick.finish() }
        QuickPlanResultScreen(
            result = made,
            state = quickState,
            next = FamilyAction(stringResource(R.string.quick_plan_open), openPlan),
            onRetry = quick::retry,
            modifier = modifier,
            secondary = FamilyAction(stringResource(R.string.people_done), quick::finish),
        )
        return
    }
    PlansScreen(
        state = state,
        words = portalWords(viewModel.family, viewModel.pages),
        teacher = !viewModel.manager,
        actions =
            PlansActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onCreate = { if (viewModel.family) quick.open() else viewModel.openCreate() },
                onOpen = viewModel::open,
                onEditDraft = { draft -> viewModel.editDraft { draft } },
                onSubmit = viewModel::submit,
                onUnarchive = viewModel::unarchive,
                onOpenPlan = { id -> onOpenPlan(PortalEffect.OpenPlan(id)) },
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
    if (quickState.open) {
        val custom = {
            quick.close()
            viewModel.openCreate(quickState.draft.childId)
        }
        QuickPlanSheet(quickState, quickPlanActions(quick, custom))
    }
}

/**
 * The plans this member may open (web Mitra/Plans/Index), Buat Rencana, and each plan's actions. In a keluarga the
 * button is in the bar under the list and opens "Mulai cepat" (T-071 D7).
 */
@Composable
fun PlansScreen(
    state: PortalPageState<PlansPage, PlansDialog>,
    words: PortalWords,
    teacher: Boolean,
    actions: PlansActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_plans),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = stringResource(R.string.plans_subtitle, words.student),
        bottomBar = { page ->
            if (words.family && page.canCreate) {
                FamilyBottomBar(FamilyAction(stringResource(R.string.family_plans_create), actions.onCreate))
            }
        },
    ) { page ->
        if (!page.canCreate) {
            PortalNote(
                stringResource(if (words.family) R.string.family_plans_cannot_create else R.string.plans_cannot_create),
            )
        } else if (!words.family) {
            GotestButton(
                text = stringResource(R.string.plans_create),
                onClick = actions.onCreate,
                size = GotestButtonSize.Small,
            )
        }
        if (page.plans.isEmpty()) {
            Body(stringResource(R.string.plans_empty_title))
            Body(
                if (words.family) {
                    stringResource(R.string.family_plans_empty_text)
                } else {
                    stringResource(R.string.plans_empty_text, words.student)
                },
            )
        }
        page.plans.forEach { plan -> PlanRowCard(plan, words, actions) }
    }
    val page = state.page ?: return
    PlansDialogs(state, page, words, teacher, actions)
}

/** One plan (web Index row): title, state, who it is for, exam and week, the figure, and its actions. */
@Composable
private fun PlanRowCard(
    plan: StudyPlanRow,
    words: PortalWords,
    actions: PlansActions,
) {
    val examTarget = plan.examTarget?.let { stringResource(R.string.plan_exam_target, it) }.orEmpty()
    val figure =
        plan.completionAverage?.let { stringResource(R.string.plans_completion, it) }
            ?: stringResource(R.string.plans_nothing_due)
    val (state, tone) = planState(plan.state)
    PortalItemCard(
        title = plan.title,
        onOpen = { actions.onOpenPlan(plan.id) },
        lines =
            listOf(
                stringResource(R.string.plans_for, targetsText(plan.targets, words)),
                stringResource(R.string.plan_exam_line, examTarget, wibDate(plan.examDate), weekText(plan)),
                plan.createdBy?.let { stringResource(R.string.plans_created_by, figure, it) } ?: figure,
            ),
        chips = listOf(CardChip(stringResource(state), tone)),
        actions = planActions(plan, actions),
    )
}

@Composable
private fun planActions(
    plan: StudyPlanRow,
    actions: PlansActions,
): List<CardAction> {
    val open =
        CardAction(
            label =
                stringResource(
                    if (plan.canManage && !plan.archived) R.string.plans_manage_tasks else R.string.plans_view,
                ),
            onClick = { actions.onOpenPlan(plan.id) },
        )
    if (!plan.canManage) return listOf(open)
    val archive =
        if (plan.archived) {
            CardAction(stringResource(R.string.plans_unarchive), { actions.onUnarchive(plan) })
        } else {
            CardAction(stringResource(R.string.plans_archive), { actions.onOpen(PlansDialog.Archive(plan)) })
        }
    val delete =
        CardAction(stringResource(R.string.plans_delete), { actions.onOpen(PlansDialog.Delete(plan)) }, danger = true)
    return listOf(open, archive, delete)
}

@Composable
private fun PlansDialogs(
    state: PortalPageState<PlansPage, PlansDialog>,
    page: PlansPage,
    words: PortalWords,
    teacher: Boolean,
    actions: PlansActions,
) {
    val close = { actions.onOpen(null) }
    when (val dialog = state.dialog) {
        is PlansDialog.Create -> {
            PlanFormSheet(
                draft = dialog.draft,
                choices = PlanFormChoices(page.students, page.classes, page.categories, null, words, teacher),
                state = state,
                onChange = actions.onEditDraft,
                onSubmit = actions.onSubmit,
                onDismiss = close,
            )
        }

        is PlansDialog.Archive -> {
            ArchiveConfirm(dialog.plan, words, null, actions.onSubmit, close)
        }

        is PlansDialog.Delete -> {
            val refusal = state.error(PlansViewModel.FIELD_PLAN)
            if (refusal != null && !dialog.plan.archived) {
                // A plan already worked on cannot be deleted: archive it instead (6.5).
                ArchiveConfirm(dialog.plan, words, refusal, { actions.onOpen(PlansDialog.Archive(dialog.plan)) }, close)
            } else {
                PortalConfirm(
                    title = stringResource(R.string.plans_delete_title),
                    message =
                        state.error(PortalPageState.FORM_ERROR)
                            ?: refusal
                            ?: stringResource(R.string.plans_delete_text, dialog.plan.title, words.student),
                    confirmText = stringResource(R.string.plans_delete_confirm),
                    onConfirm = actions.onSubmit,
                    onDismiss = close,
                    danger = true,
                )
            }
        }

        null -> {
            Unit
        }
    }
}

/** "Arsipkan rencana ini?" with the web's sentence, or with the refusal that led here from Hapus. */
@Composable
internal fun ArchiveConfirm(
    plan: StudyPlanRow,
    words: PortalWords,
    message: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PortalConfirm(
        title = stringResource(R.string.plans_archive_title),
        message = message ?: stringResource(R.string.plans_archive_text, plan.title, words.student),
        confirmText = stringResource(R.string.plans_archive),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Preview(showBackground = true)
@Composable
private fun PlansScreenPreview() {
    GotestTheme {
        PlansScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        PlansPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            canCreate = true,
                            plans =
                                listOf(
                                    StudyPlanRow(
                                        id = 31,
                                        title = "Persiapan PTS",
                                        examDate = "2027-01-15",
                                        startsOn = "2026-11-30",
                                        weekCount = 7,
                                        currentWeek = 2,
                                        state = StudyPlanRow.STATE_RUNNING,
                                        targets = PlanTargets(),
                                        canManage = true,
                                        completionAverage = 60,
                                    ),
                                ),
                        ),
                ),
            words = portalWords(family = false),
            teacher = false,
            actions = PlansActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
