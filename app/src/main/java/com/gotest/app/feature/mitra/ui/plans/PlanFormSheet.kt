package com.gotest.app.feature.mitra.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PlanDraft
import com.gotest.app.feature.mitra.domain.PlanStudentOption
import com.gotest.app.feature.mitra.domain.StudyPlanRow
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalDateField
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalPageState

/** What the plan form offers: the children, classes, and exams of the page, and the plan being changed. */
@Immutable
data class PlanFormChoices(
    val students: List<PlanStudentOption>,
    val classes: List<NamedOption>,
    val categories: List<NamedOption>,
    /** Null for Buat Rencana. */
    val plan: StudyPlanRow?,
    val words: PortalWords,
    val teacher: Boolean,
)

/**
 * Buat Rencana and Ubah Rencana (web PlanFormModal): title, the classes and children it is for, exam, category, dates,
 * days per week, and whether recorded scores count.
 */
@Composable
fun PlanFormSheet(
    draft: PlanDraft,
    choices: PlanFormChoices,
    state: PortalPageState<*, *>,
    onChange: (PlanDraft) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val creating = choices.plan == null
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(if (creating) R.string.plans_create else R.string.plans_form_edit),
                submitText = stringResource(if (creating) R.string.plans_create else R.string.people_save),
                busyText = stringResource(R.string.people_saving),
                submitEnabled = draft.title.isNotBlank() && draft.examDate.isNotEmpty(),
            ),
        busy = state.busy,
        onSubmit = onSubmit,
        onDismiss = onDismiss,
        formError = state.error(PortalPageState.FORM_ERROR) ?: state.error(PlansViewModel.FIELD_PLAN),
    ) {
        GotestTextField(
            value = draft.title,
            onValueChange = { onChange(draft.copy(title = it.take(TITLE_MAX))) },
            label = stringResource(R.string.plans_form_title),
            placeholder = stringResource(R.string.plans_form_title_placeholder),
            supportingText = state.error("title"),
            isError = state.error("title") != null,
        )
        TargetsField(draft, choices, state, onChange)
        GotestTextField(
            value = draft.examTarget,
            onValueChange = { onChange(draft.copy(examTarget = it.take(EXAM_TARGET_MAX))) },
            label = stringResource(R.string.plans_form_exam_target),
            placeholder = stringResource(R.string.plans_form_exam_target_placeholder),
            supportingText = state.error("exam_target"),
            isError = state.error("exam_target") != null,
        )
        PlanSelectField(
            label = stringResource(R.string.plans_form_category),
            options =
                listOf(SelectOption("", stringResource(R.string.plans_form_category_none))) +
                    choices.categories.map { SelectOption(it.id.toString(), it.name) },
            selected = draft.categoryId?.toString() ?: "",
            onSelect = { onChange(draft.copy(categoryId = it.toLongOrNull())) },
            error = state.error("category_id"),
        )
        Body(stringResource(R.string.plans_form_category_hint))
        DatesFields(draft, state, onChange)
        PlanCheckRow(
            label = stringResource(R.string.plans_form_count),
            checked = draft.countManualScores,
            onToggle = { onChange(draft.copy(countManualScores = !draft.countManualScores)) },
            hint = stringResource(R.string.plans_form_count_hint),
        )
    }
}

/** "Untuk": classes as pills, then the children to tick, with the profile's exam filled in for a new plan. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TargetsField(
    draft: PlanDraft,
    choices: PlanFormChoices,
    state: PortalPageState<*, *>,
    onChange: (PlanDraft) -> Unit,
) {
    val words = choices.words
    // Targets the plan already has stay listed, also outside this member's classes (the server keeps them).
    val kept = choices.plan?.targets
    val students =
        choices.students.map { NamedOption(it.userId, it.name) } +
            kept?.students.orEmpty().filter { held -> choices.students.none { it.userId == held.id } }
    // In a Mitra without Kelas (`pages.classes`, a keluarga) plans are for children only.
    val classes =
        if (!words.pages.classes) {
            emptyList()
        } else {
            choices.classes + kept?.classes.orEmpty().filter { held -> choices.classes.none { it.id == held.id } }
        }
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        Text(
            text = stringResource(R.string.plans_form_for),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textPrimary,
        )
        if (classes.isNotEmpty()) {
            Body(stringResource(R.string.plans_form_classes))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            ) {
                classes.forEach { item ->
                    GotestFilterPill(
                        text = item.name,
                        selected = item.id in draft.classIds,
                        onClick = { onChange(draft.toggleClass(item.id)) },
                    )
                }
            }
        }
        if (students.isEmpty()) {
            Body(
                if (choices.teacher) {
                    stringResource(R.string.plans_form_no_students_teacher, words.student)
                } else {
                    stringResource(R.string.plans_form_no_students, words.student, words.studentCap)
                },
            )
        } else {
            if (classes.isNotEmpty()) Body(stringResource(R.string.plans_form_students, words.studentCap))
            students.forEach { item ->
                PlanCheckRow(
                    label = item.name,
                    checked = item.id in draft.studentIds,
                    onToggle = {
                        val profile = choices.students.firstOrNull { it.userId == item.id }
                        onChange(draft.toggleStudent(item.id, profile, choices.plan == null))
                    },
                )
            }
        }
        Body(
            if (classes.isNotEmpty()) {
                stringResource(R.string.plans_form_for_hint_classes, words.student, words.studentCap)
            } else {
                stringResource(R.string.plans_form_for_hint, words.student)
            },
        )
        (state.error("student_ids") ?: state.error("class_ids"))?.let { FieldError(it) }
    }
}

/** Dates, days per week, and how many weeks the plan has (7.8). */
@Composable
private fun DatesFields(
    draft: PlanDraft,
    state: PortalPageState<*, *>,
    onChange: (PlanDraft) -> Unit,
) {
    PortalDateField(
        label = stringResource(R.string.plans_form_starts),
        value = draft.startsOn,
        onValueChange = { onChange(draft.copy(startsOn = it)) },
        error = state.error("starts_on"),
    )
    PortalDateField(
        label = stringResource(R.string.plans_form_exam_date),
        value = draft.examDate,
        onValueChange = { onChange(draft.copy(examDate = it)) },
        error = state.error("exam_date"),
    )
    PlanPills(
        label = stringResource(R.string.plans_form_days),
        options =
            (1..DAYS_IN_WEEK).map {
                SelectOption(
                    it.toString(),
                    stringResource(R.string.plans_form_days_value, it),
                )
            },
        selected = draft.daysPerWeek.toString(),
        onSelect = { onChange(draft.copy(daysPerWeek = it.toInt())) },
        error = state.error("days_per_week"),
    )
    draft.weekCount()?.let { weeks ->
        if (weeks > PlanDraft.MAX_WEEKS) {
            FieldError(stringResource(R.string.plans_form_weeks_max, PlanDraft.MAX_WEEKS))
        } else {
            Body(stringResource(R.string.plans_form_weeks, weeks))
        }
    }
}

private const val TITLE_MAX = 120
private const val EXAM_TARGET_MAX = 60
private const val DAYS_IN_WEEK = 7
