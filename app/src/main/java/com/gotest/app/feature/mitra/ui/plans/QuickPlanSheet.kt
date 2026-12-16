package com.gotest.app.feature.mitra.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBottomSheet
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PlanTask
import com.gotest.app.feature.mitra.domain.PlansPage
import com.gotest.app.feature.mitra.domain.QuickGoal
import com.gotest.app.feature.mitra.domain.QuickPlanDraft
import com.gotest.app.feature.mitra.domain.QuickPlanResult
import com.gotest.app.feature.mitra.domain.examsFor
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.family.FamilyChildPicker
import com.gotest.app.feature.mitra.ui.family.FamilyDetail
import com.gotest.app.feature.mitra.ui.family.FamilySuccessScreen
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.DialogHeading
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalDateField
import com.gotest.app.feature.mitra.ui.people.wibDate
import com.gotest.app.feature.ruang.domain.MitraRef
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Everything "Mulai cepat" does; [onCustom] opens the full form ("Atur sendiri"), null where there is none. */
data class QuickPlanActions(
    val onDismiss: () -> Unit,
    val onRetryLoad: () -> Unit = {},
    val onChoose: (FamilyChild) -> Unit = {},
    val onEdit: (QuickPlanDraft) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onCustom: (() -> Unit)? = null,
)

/** The sheet's actions over its view model. */
fun quickPlanActions(
    quick: QuickPlanViewModel,
    onCustom: (() -> Unit)? = null,
): QuickPlanActions =
    QuickPlanActions(
        onDismiss = quick::close,
        onRetryLoad = quick::retryLoad,
        onChoose = quick::choose,
        onEdit = quick::edit,
        onSubmit = quick::submit,
        onCustom = onCustom,
    )

/**
 * "Buat rencana untuk Raka" (T-071 D7): who it is for, what they prepare for, an optional exam date, and the days per
 * week, with what will be made above the button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickPlanSheet(
    state: QuickPlanState,
    actions: QuickPlanActions,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    val page = state.page
    val ready = page != null && page.canCreate && state.children.isNotEmpty()
    GotestBottomSheet(onDismissRequest = actions.onDismiss, modifier = modifier) {
        Column(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.lg)
                    .padding(bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            DialogHeading(
                state.child?.let { stringResource(R.string.quick_plan_title_for, it.name) }
                    ?: stringResource(R.string.quick_plan_title),
            )
            when {
                state.loading -> Body(stringResource(R.string.discover_preview_loading))
                page == null -> LoadFailed(actions.onRetryLoad)
                !page.canCreate -> Body(stringResource(R.string.family_plans_cannot_create))
                state.children.isEmpty() -> Body(stringResource(R.string.quick_plan_no_children))
                else -> QuickPlanFields(page, state, actions)
            }
        }
        if (ready) {
            FamilyBottomBar(
                primary =
                    FamilyAction(
                        text =
                            stringResource(
                                if (state.busy) R.string.quick_plan_busy else R.string.family_plans_create,
                            ),
                        onClick = actions.onSubmit,
                        enabled = !state.busy && state.draft.complete,
                    ),
                secondary =
                    actions.onCustom?.let {
                        FamilyAction(stringResource(R.string.quick_plan_custom), it, enabled = !state.busy)
                    },
            )
        }
    }
}

@Composable
private fun LoadFailed(onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        Body(stringResource(R.string.state_error_message))
        GotestButton(
            text = stringResource(R.string.quick_plan_retry),
            onClick = onRetry,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
    }
}

@Composable
private fun ColumnScope.QuickPlanFields(
    page: PlansPage,
    state: QuickPlanState,
    actions: QuickPlanActions,
) {
    val draft = state.draft
    if (state.children.size > 1) {
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            FieldLabel(stringResource(R.string.quick_plan_for))
            FamilyChildPicker(state.children, draft.childId, actions.onChoose)
        }
    }
    state.errors[QuickPlanViewModel.FIELD_CHILD]?.let { FieldError(it) }
    GoalField(page.categories, state.child?.level, draft, actions.onEdit)
    state.errors[QuickPlanViewModel.FIELD_GOAL]?.let { FieldError(it) }
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        PortalDateField(
            label = stringResource(R.string.quick_plan_exam_date),
            value = draft.examDate,
            onValueChange = { actions.onEdit(draft.copy(examDate = it)) },
            error = state.errors[QuickPlanViewModel.FIELD_EXAM_DATE],
            clearable = true,
        )
        if (draft.examDate.isEmpty()) Body(stringResource(R.string.quick_plan_exam_date_hint))
    }
    PlanPills(
        label = stringResource(R.string.quick_plan_days),
        options =
            (QuickPlanDraft.MIN_DAYS..QuickPlanDraft.MAX_DAYS).map { SelectOption(it.toString(), it.toString()) },
        selected = draft.daysPerWeek.toString(),
        onSelect = { actions.onEdit(draft.copy(daysPerWeek = it.toInt())) },
        error = state.errors[QuickPlanViewModel.FIELD_DAYS],
    )
    if (draft.goal != null) QuickPlanSummary(draft)
    state.errors[QuickPlanState.FORM_ERROR]?.let { FieldError(it) }
    if (state.offline) FieldError(stringResource(R.string.quick_plan_offline))
}

@Composable
private fun FieldLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, color = GotestTheme.colors.textPrimary)
}

/**
 * The exams of the child's level, then "Ujian sekolah" and "Belajar rutin"; "Ujian lain" opens the rest, so a parent
 * does not read every exam Gotest has.
 */
@Composable
private fun GoalField(
    exams: List<NamedOption>,
    level: String?,
    draft: QuickPlanDraft,
    onEdit: (QuickPlanDraft) -> Unit,
) {
    var all by rememberSaveable(level) { mutableStateOf(false) }
    val chosen = (draft.goal as? QuickGoal.Exam)?.category
    val usual = examsFor(level, exams)
    val shown = if (all) exams else exams.filter { it in usual || it == chosen }
    val goals: Map<String, QuickGoal> =
        shown.associate { it.id.toString() to QuickGoal.Exam(it) } +
            mapOf(KEY_SCHOOL to QuickGoal.School, KEY_ROUTINE to QuickGoal.Routine)
    val options =
        shown.map { SelectOption(it.id.toString(), it.name) } +
            SelectOption(KEY_SCHOOL, stringResource(R.string.quick_plan_goal_school)) +
            SelectOption(KEY_ROUTINE, stringResource(R.string.quick_plan_goal_routine))
    val more = SelectOption(KEY_MORE, stringResource(R.string.quick_plan_goal_more))
    PlanPills(
        label = stringResource(R.string.quick_plan_goal),
        options = if (shown.size < exams.size) options + more else options,
        selected = goals.entries.firstOrNull { it.value == draft.goal }?.key,
        onSelect = { key -> goals[key]?.let { onEdit(draft.copy(goal = it)) } ?: run { all = true } },
    )
}

private const val KEY_SCHOOL = "school"
private const val KEY_ROUTINE = "routine"
private const val KEY_MORE = "more"

/**
 * "Rencana yang akan dibuat". How many topics have enough questions is known only once the plan exists, so it says
 * where the questions come from and the result page says what really went in.
 */
@Composable
private fun QuickPlanSummary(draft: QuickPlanDraft) {
    GotestCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = GotestTheme.colors.bgBrandSoft,
        showBorder = false,
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        FieldLabel(stringResource(R.string.quick_plan_summary))
        val exam = draft.goal as? QuickGoal.Exam
        val days = draft.days()
        if (exam == null || days.isEmpty()) {
            Body(stringResource(R.string.quick_plan_summary_empty))
        } else {
            Text(
                text =
                    stringResource(
                        R.string.quick_plan_summary_weekly,
                        days.size,
                        dayNames(days),
                        PlanTask.DEFAULT_PRACTICE_QUESTIONS,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = GotestTheme.colors.textPrimary,
            )
            Body(stringResource(R.string.quick_plan_summary_source, exam.category.name))
        }
    }
}

/** "Sen, Rab, Jum". */
private fun dayNames(days: List<LocalDate>): String =
    days
        .sortedBy { it.dayOfWeek }
        .joinToString(", ") { it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("id-ID")) }

/**
 * After "Buat rencana": what really went into the plan. While practices are missing the main button tries those again
 * and [next] is the quieter one.
 */
@Composable
fun QuickPlanResultScreen(
    result: QuickPlanResult,
    state: QuickPlanState,
    next: FamilyAction,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    secondary: FamilyAction? = null,
) {
    val retry =
        FamilyAction(
            text = stringResource(if (state.busy) R.string.people_saving else R.string.quick_plan_retry),
            onClick = onRetry,
            enabled = !state.busy,
        )
    FamilySuccessScreen(
        title =
            state.child?.let { stringResource(R.string.quick_plan_done_for, it.name) }
                ?: stringResource(R.string.quick_plan_done),
        message = resultMessage(result),
        details = resultDetails(result, state.draft),
        primary = if (result.incomplete) retry else next,
        modifier = modifier,
        secondary = if (result.incomplete) next.copy(enabled = !state.busy) else secondary,
    )
}

@Composable
private fun resultMessage(result: QuickPlanResult): String =
    when {
        !result.topicsRead -> stringResource(R.string.quick_plan_missing_unknown)
        result.missing.isNotEmpty() -> stringResource(R.string.quick_plan_missing, result.missing.size)
        result.tasks.isNotEmpty() -> stringResource(R.string.quick_plan_added, result.tasks.size)
        result.examName != null -> stringResource(R.string.quick_plan_few_questions, result.examName)
        else -> stringResource(R.string.quick_plan_added_none)
    }

@Composable
private fun resultDetails(
    result: QuickPlanResult,
    draft: QuickPlanDraft,
): List<FamilyDetail> {
    val added = result.added
    val plan = FamilyDetail(stringResource(R.string.quick_plan_detail_plan), result.title)
    val exam =
        draft.examDate
            .takeIf { it.isNotEmpty() }
            ?.let { FamilyDetail(stringResource(R.string.quick_plan_detail_exam), wibDate(it)) }
    if (added.isEmpty()) return listOfNotNull(plan, exam)
    val days = dayNames(added.map { LocalDate.parse(it.workOn) })
    return listOfNotNull(
        plan,
        FamilyDetail(stringResource(R.string.quick_plan_detail_days), days),
        FamilyDetail(
            stringResource(R.string.quick_plan_detail_content),
            added.map { it.title }.distinct().joinToString(", "),
        ),
        exam,
    )
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun QuickPlanFieldsPreview() {
    val exam = NamedOption(1, "TKA SD")
    GotestTheme {
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
            QuickPlanFields(
                page = PlansPage(MitraRef("Keluarga Pratama", "KELUARGA"), canCreate = true, categories = listOf(exam)),
                state =
                    QuickPlanState(
                        draft = QuickPlanDraft("2026-12-16", childId = 1, goal = QuickGoal.Exam(exam)),
                        children = listOf(FamilyChild(1, "Raka", "sd"), FamilyChild(2, "Nisa", "smp")),
                    ),
                actions = QuickPlanActions(onDismiss = {}),
            )
        }
    }
}
