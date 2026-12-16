package com.gotest.app.feature.mitra.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlanTask
import com.gotest.app.feature.mitra.domain.TaskDraft
import com.gotest.app.feature.mitra.domain.TaskFormRules
import com.gotest.app.feature.mitra.domain.TopicChoice
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalDateField
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.ruang.ui.tasks.shortDate
import com.gotest.app.feature.ruang.ui.tasks.taskTypeLabel
import java.text.NumberFormat
import java.util.Locale

/** What the task form needs besides its dialog: the page's topics and the state of the write. */
private class TaskFormContext(
    val dialog: PlanDialog.TaskForm,
    val page: PlanDetailPage,
    val state: PortalPageState<PlanDetailPage, PlanDialog>,
    val rules: TaskFormRules,
    val family: Boolean,
    val change: (TaskDraft) -> Unit,
) {
    val draft: TaskDraft get() = dialog.draft

    fun error(field: String): String? = state.error(field)
}

/**
 * Tambah Tugas and Ubah Tugas (web TaskFormModal, 6.5, 7.9, 7.14): title, topic, type (or the Latihan given as it is),
 * the numbers, day and due date, and "ulangi setiap minggu" or, for a weekly task, which weeks the change is for.
 */
@Composable
fun TaskFormSheet(
    dialog: PlanDialog.TaskForm,
    page: PlanDetailPage,
    state: PortalPageState<PlanDetailPage, PlanDialog>,
    actions: PlanDetailActions,
    family: Boolean = false,
) {
    val context =
        TaskFormContext(dialog, page, state, TaskFormRules.of(dialog.draft, page, dialog.task), family) { draft ->
            actions.onUpdate(dialog.copy(draft = draft))
        }
    val editing = dialog.task != null
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(if (editing) R.string.plans_task_edit_title else R.string.plans_task_add_title),
                submitText = stringResource(if (editing) R.string.people_save else R.string.plans_task_add_title),
                busyText = stringResource(R.string.people_saving),
                description =
                    dialog.week?.takeIf { !editing }?.let {
                        stringResource(
                            R.string.plans_task_week,
                            it.number,
                            shortDate(it.startsOn),
                            shortDate(it.endsOn),
                        )
                    },
                submitEnabled = dialog.draft.title.isNotBlank() && dialog.draft.type.isNotEmpty(),
            ),
        busy = state.busy,
        onSubmit = actions.onSubmit,
        onDismiss = { actions.onOpen(null) },
        formError = state.error(PortalPageState.FORM_ERROR) ?: state.error(PlansViewModel.FIELD_PLAN),
    ) {
        GotestTextField(
            value = context.draft.title,
            onValueChange = { context.change(context.draft.copy(title = it.take(TaskDraft.TITLE_MAX))) },
            label = stringResource(R.string.plans_task_title),
            placeholder = stringResource(R.string.plans_task_title_placeholder),
            supportingText = context.error("title"),
            isError = context.error("title") != null,
        )
        TopicFields(context)
        if (context.draft.chosenPackage != null) PackageBox(context) else TypeFields(context)
        NumberFields(context)
        DateFields(context)
        RepeatFields(context)
    }
}

@Composable
private fun TopicFields(context: TaskFormContext) {
    val draft = context.draft
    val official = context.page.topicOptions.official
    val options =
        buildList {
            add(SelectOption(KEY_NONE, stringResource(R.string.plans_task_topic_none)))
            official.groupBy { it.subjectName }.forEach { (subject, topics) ->
                add(SelectOption("s:$subject", subject, heading = true))
                topics.forEach { add(SelectOption("t:${it.id}", it.name)) }
            }
            add(SelectOption(KEY_TYPED, stringResource(R.string.plans_task_topic_typed)))
        }
    val selected =
        when (val topic = draft.topic) {
            TopicChoice.None -> KEY_NONE
            TopicChoice.Typed -> KEY_TYPED
            is TopicChoice.Official -> "t:${topic.id}"
        }
    PlanSelectField(
        label = stringResource(R.string.plans_task_topic),
        options = options,
        selected = selected,
        onSelect = { key ->
            val choice =
                when {
                    key == KEY_TYPED -> TopicChoice.Typed
                    key.startsWith("t:") -> TopicChoice.Official(key.removePrefix("t:").toLong())
                    else -> TopicChoice.None
                }
            context.change(draft.chooseTopic(choice, official))
        },
        error = context.error("topic_id"),
    )
    if (draft.topic == TopicChoice.Typed) {
        GotestTextField(
            value = draft.topicText,
            onValueChange = { context.change(draft.copy(topicText = it.take(TOPIC_MAX), forcedFallback = false)) },
            label = stringResource(R.string.plans_task_topic_name),
            placeholder = stringResource(R.string.plans_task_topic_name_placeholder),
            supportingText = context.error("topic_text"),
            isError = context.error("topic_text") != null,
        )
    }
    GotestTextField(
        value = draft.subjectText,
        onValueChange = { context.change(draft.copy(subjectText = it.take(SUBJECT_MAX))) },
        label = stringResource(R.string.plans_task_subject),
        supportingText = context.error("subject_text"),
        isError = context.error("subject_text") != null,
        enabled = draft.topic !is TopicChoice.Official,
    )
}

/** The three types (the Gotest one only when it can be made), the fallback, and a Latihan of the Bank Soal Mitra. */
@Composable
private fun TypeFields(context: TaskFormContext) {
    val draft = context.draft
    val rules = context.rules
    val editing = context.dialog.task
    val types = PlanTask.TYPES.filter { it != PlanTask.TYPE_PRACTICE || rules.showGotest }
    PlanPills(
        label = stringResource(R.string.plans_task_type),
        options = types.map { SelectOption(it, stringResource(taskTypeLabel(it))) },
        selected = draft.type,
        onSelect = { context.change(draft.copy(type = it)) },
        enabled = { !rules.typeLocked || editing?.type == it },
    )
    if (draft.type.isNotEmpty() && !rules.showFallback) Body(stringResource(typeHint(draft.type)))
    if (rules.showFallback) {
        val flash = context.dialog.flash
        GotestCard(modifier = Modifier.fillMaxWidth(), containerColor = GotestTheme.colors.bgSubtle) {
            Text(
                text = flash?.takeIf { draft.forcedFallback }?.message ?: context.page.gotestFallback.message,
                style = MaterialTheme.typography.bodyMedium,
                color = GotestTheme.colors.textPrimary,
            )
            PlanPills(
                label = stringResource(R.string.plans_task_type),
                options =
                    (flash?.choices ?: context.page.gotestFallback.choices).map {
                        SelectOption(
                            it.type,
                            it.label,
                        )
                    },
                selected = draft.type,
                onSelect = { context.change(draft.copy(type = it)) },
                enabled = { !rules.typeLocked || editing?.type == it },
            )
        }
    }
    if (!rules.typeLocked) PracticePick(context)
    if (rules.typeLocked) Body(stringResource(R.string.plans_task_type_locked))
    context.error("type")?.let { FieldError(it) }
}

/** A Latihan the Mitra already has, given as it is. */
@Composable
private fun PracticePick(context: TaskFormContext) {
    val practices = context.page.mitraPractices
    if (practices.isNotEmpty()) {
        PlanSelectField(
            label =
                stringResource(
                    if (context.family) R.string.family_plan_task_practice_pick else R.string.plans_task_practice_pick,
                ),
            options = practices.map { SelectOption(it.id.toString(), practiceLabel(it.name, it.questionCount)) },
            selected = null,
            placeholder = stringResource(R.string.plans_task_practice_none),
            onSelect = { key ->
                practices.firstOrNull { it.id.toString() == key }?.let {
                    context.change(
                        context.draft.choosePractice(it),
                    )
                }
            },
        )
        Body(stringResource(R.string.plans_task_practice_hint))
    }
}

@Composable
private fun practiceLabel(
    name: String,
    count: Int,
): String = stringResource(R.string.plans_task_practice_option, name, count)

/** The Latihan the task gives as it is, with "Pilih jenis tugas lain" or "Pakai topik saja". */
@Composable
private fun PackageBox(context: TaskFormContext) {
    val pack = context.draft.chosenPackage ?: return
    GotestCard(modifier = Modifier.fillMaxWidth(), containerColor = GotestTheme.colors.bgSubtle) {
        Text(
            text = stringResource(R.string.plans_task_package),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textPrimary,
        )
        val label = pack.source?.label.orEmpty()
        Text(
            text = if (label.isEmpty()) pack.name else "$label · ${pack.name}",
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        val asWhat = stringResource(if (pack.own) R.string.plans_task_package_own else R.string.task_type_practice)
        Body(stringResource(R.string.plans_task_package_line, pack.questionCount, asWhat))
        if (!context.rules.typeLocked) {
            GotestButton(
                text =
                    stringResource(
                        if (pack.own) R.string.plans_task_package_other else R.string.plans_task_package_topic,
                    ),
                onClick = { context.change(context.draft.copy(chosenPackage = null, type = "")) },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        }
        if (pack.planLocked) Body(stringResource(R.string.plans_package_locked))
        (context.error("package_id") ?: context.error("type"))?.let { FieldError(it) }
    }
}

/** The number of questions (not for a quiz or a package) and the minimum score. */
@Composable
private fun NumberFields(context: TaskFormContext) {
    val draft = context.draft
    val number = KeyboardOptions(keyboardType = KeyboardType.Number)
    when {
        draft.chosenPackage != null -> {
            Unit
        }

        draft.type == PlanTask.TYPE_QUIZ -> {
            Body(stringResource(R.string.plans_task_quiz_count))
        }

        else -> {
            val practice = draft.type == PlanTask.TYPE_PRACTICE
            GotestTextField(
                value = draft.targetQuestions,
                onValueChange = { context.change(draft.copy(targetQuestions = it.filter(Char::isDigit))) },
                label = stringResource(if (practice) R.string.plans_task_questions else R.string.plans_task_target),
                placeholder = PlanTask.DEFAULT_PRACTICE_QUESTIONS.toString().takeIf { practice },
                supportingText =
                    context.error("target_questions")
                        ?: stockText(context.rules.gotestStock).takeIf { practice && draft.officialId != null },
                isError = context.error("target_questions") != null,
                keyboardOptions = number,
            )
        }
    }
    GotestTextField(
        value = draft.minScore,
        onValueChange = {
            context.change(
                draft.copy(
                    minScore =
                        it.filter { c ->
                            c.isDigit() || c == ',' || c == '.'
                        },
                ),
            )
        },
        label = stringResource(R.string.plans_task_min),
        supportingText = context.error("min_score"),
        isError = context.error("min_score") != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@Composable
private fun stockText(stock: Int): String =
    stringResource(
        R.string.plans_task_stock,
        NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID")).format(stock),
    )

@Composable
private fun DateFields(context: TaskFormContext) {
    val draft = context.draft
    PortalDateField(
        label = stringResource(R.string.plans_task_work),
        value = draft.workOn,
        onValueChange = { context.change(draft.copy(workOn = it)) },
        error = context.error("work_on"),
    )
    PortalDateField(
        label = stringResource(R.string.plans_task_due),
        value = draft.dueOn,
        onValueChange = { context.change(draft.copy(dueOn = it)) },
        error = context.error("due_on"),
        clearable = true,
    )
    Body(stringResource(R.string.plans_task_due_hint))
}

/** "Ulangi setiap minggu", or for a weekly task Hanya minggu ini / Minggu ini dan seterusnya. */
@Composable
private fun RepeatFields(context: TaskFormContext) {
    val draft = context.draft
    when {
        context.dialog.task?.repeat == true -> {
            Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
                Text(
                    text = stringResource(R.string.plans_task_scope),
                    style = MaterialTheme.typography.labelLarge,
                    color = GotestTheme.colors.textPrimary,
                )
                ScopeChoices(draft.scope) { context.change(draft.copy(scope = it)) }
                if (draft.scope == TaskDraft.SCOPE_FOLLOWING) {
                    PlanCheckRow(
                        label = stringResource(R.string.plans_task_keep_repeat),
                        checked = draft.repeatWeekly,
                        onToggle = { context.change(draft.copy(repeatWeekly = !draft.repeatWeekly)) },
                        hint = stringResource(R.string.plans_task_keep_repeat_hint),
                    )
                }
                Body(stringResource(R.string.plans_task_scope_hint))
                context.error(PlanDetailViewModel.FIELD_SCOPE)?.let { FieldError(it) }
            }
        }

        draft.chosenPackage != null -> {
            context.error("repeat_weekly")?.let { FieldError(it) }
        }

        else -> {
            PlanCheckRow(
                label = stringResource(R.string.plans_task_repeat),
                checked = draft.repeatWeekly,
                onToggle = { context.change(draft.copy(repeatWeekly = !draft.repeatWeekly)) },
                hint = stringResource(R.string.plans_task_repeat_hint),
            )
        }
    }
}

private fun typeHint(type: String): Int =
    when (type) {
        PlanTask.TYPE_QUIZ -> R.string.plans_hint_quiz
        PlanTask.TYPE_PRACTICE -> R.string.plans_hint_practice
        else -> R.string.plans_hint_external
    }

private const val KEY_NONE = "none"
private const val KEY_TYPED = "typed"
private const val TOPIC_MAX = 100
private const val SUBJECT_MAX = 60
