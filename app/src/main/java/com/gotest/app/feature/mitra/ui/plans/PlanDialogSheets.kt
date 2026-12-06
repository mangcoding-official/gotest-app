package com.gotest.app.feature.mitra.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestSegmentedControl
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.RecordDraft
import com.gotest.app.feature.mitra.domain.RecordMode
import com.gotest.app.feature.mitra.domain.TaskDraft
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalDateField
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.wibDate
import com.gotest.app.feature.ruang.ui.components.NoticeBox

/** The smaller dialogs of a plan: new dates, Salin, Hapus tugas, Catat tugas, Hapus catatan. */
@Composable
fun PlanSmallDialogs(
    dialog: PlanDialog?,
    state: PortalPageState<PlanDetailPage, PlanDialog>,
    page: PlanDetailPage,
    spec: PlanSpec,
    actions: PlanDetailActions,
) {
    val close = { actions.onOpen(null) }
    when (dialog) {
        is PlanDialog.ConfirmDates -> {
            PortalConfirm(
                title = stringResource(R.string.plans_dates_title),
                message = stringResource(R.string.plans_dates_text, dialog.count),
                confirmText = stringResource(R.string.people_save),
                onConfirm = actions.onSubmit,
                onDismiss = { actions.onUpdate(PlanDialog.EditPlan(dialog.draft)) },
            )
        }

        is PlanDialog.Copy -> {
            CopySheet(dialog, state, page, spec, actions)
        }

        is PlanDialog.DeleteTask -> {
            DeleteTaskSheet(dialog, state, spec, actions)
        }

        is PlanDialog.Record -> {
            RecordSheet(dialog, state, actions)
        }

        is PlanDialog.Unrecord -> {
            PortalConfirm(
                title = stringResource(R.string.plans_unrecord_title),
                message = stringResource(R.string.plans_unrecord_text, dialog.task.title, dialog.child.name),
                confirmText = stringResource(R.string.plans_unrecord_confirm),
                onConfirm = actions.onSubmit,
                onDismiss = close,
                danger = true,
            )
        }

        else -> {
            Unit
        }
    }
}

/** Salin ke anak lain (web CopyModal): the same dates and tasks without results, an exam date from the profile. */
@Composable
private fun CopySheet(
    dialog: PlanDialog.Copy,
    state: PortalPageState<PlanDetailPage, PlanDialog>,
    page: PlanDetailPage,
    spec: PlanSpec,
    actions: PlanDetailActions,
) {
    val draft = dialog.draft
    val fallback = draft.fallbackDate(page.students, page.plan)
    val examDate = draft.examDate.ifEmpty { fallback }
    val skipped = draft.skipped(page.tasks, examDate)
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.plans_copy_title, spec.words.student),
                submitText = stringResource(R.string.plans_copy_submit),
                busyText = stringResource(R.string.people_saving),
                description = stringResource(R.string.plans_copy_text),
                submitEnabled = draft.studentIds.isNotEmpty(),
            ),
        busy = state.busy,
        onSubmit = actions.onSubmit,
        onDismiss = { actions.onOpen(null) },
        formError = state.error(PortalPageState.FORM_ERROR),
    ) {
        if (page.students.isEmpty()) Body(stringResource(R.string.plans_copy_none, spec.words.student))
        page.students.forEach { student ->
            PlanCheckRow(
                label =
                    student.examDate?.let { stringResource(R.string.plans_copy_exam, student.name, wibDate(it)) }
                        ?: student.name,
                checked = student.userId in draft.studentIds,
                onToggle = { actions.onUpdate(dialog.copy(draft = draft.toggle(student.userId))) },
            )
        }
        state.error("student_ids")?.let { FieldError(it) }
        PortalDateField(
            label = stringResource(R.string.plans_form_exam_date),
            value = draft.examDate,
            onValueChange = { actions.onUpdate(dialog.copy(draft = draft.copy(examDate = it))) },
            error = state.error("exam_date"),
            clearable = true,
        )
        Body(stringResource(R.string.plans_copy_date_hint, wibDate(fallback)))
        if (skipped > 0) NoticeBox(text = stringResource(R.string.plans_copy_skipped, skipped, wibDate(examDate)))
    }
}

/** Hapus tugas (web DeleteTaskModal): a weekly task asks for this week only or this week and the following ones. */
@Composable
private fun DeleteTaskSheet(
    dialog: PlanDialog.DeleteTask,
    state: PortalPageState<PlanDetailPage, PlanDialog>,
    spec: PlanSpec,
    actions: PlanDetailActions,
) {
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.plans_delete_task_title),
                submitText = stringResource(R.string.plans_delete_task_confirm),
                busyText = stringResource(R.string.plans_deleting),
                description = stringResource(R.string.plans_delete_task_text, dialog.task.title, spec.words.student),
            ),
        busy = state.busy,
        onSubmit = actions.onSubmit,
        onDismiss = { actions.onOpen(null) },
        formError =
            state.error(PortalPageState.FORM_ERROR)
                ?: state.error(PlansViewModel.FIELD_PLAN)
                ?: state.error(PlanDetailViewModel.FIELD_SCOPE),
    ) {
        if (dialog.task.repeat) {
            Body(stringResource(R.string.plans_delete_task_scope))
            ScopeChoices(dialog.scope) { actions.onUpdate(dialog.copy(scope = it)) }
        }
    }
}

/** Hanya minggu ini, or Minggu ini dan seterusnya. */
@Composable
internal fun ScopeChoices(
    scope: String,
    onSelect: (String) -> Unit,
) {
    PlanRadioRow(
        label = stringResource(R.string.plans_scope_this),
        selected = scope == TaskDraft.SCOPE_THIS,
        onSelect = { onSelect(TaskDraft.SCOPE_THIS) },
    )
    PlanRadioRow(
        label = stringResource(R.string.plans_scope_following),
        selected = scope == TaskDraft.SCOPE_FOLLOWING,
        onSelect = { onSelect(TaskDraft.SCOPE_FOLLOWING) },
    )
}

/** Catat Tugas (web RecordModal): a score 0–100, "x dari y", or done without a score (K-RB10 = A). */
@Composable
private fun RecordSheet(
    dialog: PlanDialog.Record,
    state: PortalPageState<PlanDetailPage, PlanDialog>,
    actions: PlanDetailActions,
) {
    val draft = dialog.draft
    val change = { next: RecordDraft -> actions.onUpdate(dialog.copy(draft = next)) }
    val modes = RecordDraft.modes(dialog.task)
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title =
                    stringResource(
                        if (dialog.child.recordedBy !=
                            null
                        ) {
                            R.string.plans_record_title_edit
                        } else {
                            R.string.plans_record_title
                        },
                    ),
                submitText = stringResource(R.string.people_save),
                busyText = stringResource(R.string.people_saving),
                description = stringResource(R.string.plans_record_line, dialog.task.title, dialog.child.name),
            ),
        busy = state.busy,
        onSubmit = actions.onSubmit,
        onDismiss = { actions.onOpen(null) },
        formError =
            state.error(PortalPageState.FORM_ERROR) ?: state.error(PlansViewModel.FIELD_PLAN) ?: state.error("task"),
    ) {
        GotestSegmentedControl(
            options = modes.map { stringResource(modeLabel(it)) },
            selectedIndex = modes.indexOf(draft.mode).coerceAtLeast(0),
            onSelect = { change(draft.copy(mode = modes[it])) },
        )
        when (draft.mode) {
            RecordMode.Score -> {
                GotestTextField(
                    value = draft.score,
                    onValueChange = { change(draft.copy(score = it)) },
                    label = stringResource(R.string.plans_record_score),
                    placeholder = stringResource(R.string.plans_record_score_placeholder),
                    supportingText = state.error("score"),
                    isError = state.error("score") != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }

            RecordMode.Count -> {
                CountFields(draft, change)
                (state.error("correct") ?: state.error("total") ?: state.error("score"))?.let { FieldError(it) }
            }

            RecordMode.None -> {
                Body(stringResource(R.string.plans_record_none_text))
                state.error("score")?.let { FieldError(it) }
            }
        }
        GotestTextField(
            value = draft.note,
            onValueChange = { change(draft.copy(note = it.take(NOTE_MAX))) },
            label = stringResource(R.string.record_note),
            supportingText = state.error("note"),
            isError = state.error("note") != null,
        )
    }
}

@Composable
private fun CountFields(
    draft: RecordDraft,
    change: (RecordDraft) -> Unit,
) {
    val number = KeyboardOptions(keyboardType = KeyboardType.Number)
    Row(
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GotestTextField(
            value = draft.correct,
            onValueChange = { change(draft.copy(correct = it.filter(Char::isDigit))) },
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.record_correct_label),
            keyboardOptions = number,
        )
        GotestTextField(
            value = draft.total,
            onValueChange = { change(draft.copy(total = it.filter(Char::isDigit))) },
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.record_total_label),
            keyboardOptions = number,
        )
    }
}

private fun modeLabel(mode: RecordMode): Int =
    when (mode) {
        RecordMode.Score -> R.string.record_mode_score
        RecordMode.Count -> R.string.record_mode_count
        RecordMode.None -> R.string.plans_record_none
    }

private const val NOTE_MAX = 200
