package com.gotest.app.feature.mitra.ui.practice

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PracticeCategory
import com.gotest.app.feature.mitra.domain.PracticeDraft
import com.gotest.app.feature.mitra.domain.PracticeLevel
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.domain.PracticeTimer
import com.gotest.app.feature.mitra.domain.RuleDraft
import com.gotest.app.feature.mitra.domain.RuleStock
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.ClassPills
import com.gotest.app.feature.mitra.ui.content.GroupLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import com.gotest.app.feature.mitra.ui.plans.PlanRadioRow
import com.gotest.app.feature.mitra.ui.plans.PlanSelectField
import com.gotest.app.feature.mitra.ui.plans.SelectOption

/**
 * Buat Latihan "Ambil acak dari soal Gotest" (web CreatePracticeForm): name, a line for the students, the category,
 * the rules with what Gotest holds for each, the time, Boleh mengerjakan lagi, and the classes. A pengajar gives it to
 * at least one of their classes.
 */
@Composable
fun PracticeFormSheet(
    page: PracticePage,
    draft: PracticeDraft,
    state: PortalPageState<PracticePage, PracticeDialog>,
    words: PortalWords,
    teacher: Boolean,
    actions: PracticeActions,
    modifier: Modifier = Modifier,
) {
    val change = actions.onEditDraft
    val category = page.categories.firstOrNull { it.id == draft.categoryId }
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.practice_create),
                submitText = stringResource(R.string.practice_form_submit),
                busyText = stringResource(R.string.people_saving),
                submitEnabled = !teacher || draft.classIds.isNotEmpty(),
            ),
        busy = state.busy,
        onSubmit = actions.onSubmit,
        onDismiss = actions.onDismiss,
        modifier = modifier,
        formError = state.error(PortalPageState.FORM_ERROR),
    ) {
        GotestTextField(
            value = draft.name,
            onValueChange = { change(draft.copy(name = it)) },
            label = stringResource(R.string.practice_form_name),
            supportingText = state.error("name"),
            isError = state.error("name") != null,
        )
        GotestTextField(
            value = draft.description,
            onValueChange = { change(draft.copy(description = it.take(MAX_DESCRIPTION))) },
            label = stringResource(R.string.practice_form_description, words.student),
            supportingText = state.error("description"),
            isError = state.error("description") != null,
        )
        PlanSelectField(
            label =
                stringResource(
                    if (words.family) R.string.practice_form_category_family else R.string.practice_form_category,
                ),
            options = page.categories.map { SelectOption(it.id.toString(), it.name) },
            selected = draft.categoryId?.toString(),
            onSelect = { key -> key.toLongOrNull()?.let { change(draft.withCategory(it)) } },
            error = state.error("category_id"),
        )
        GroupLabel(stringResource(R.string.practice_form_rules, draft.total), error = state.error("rules"))
        if (draft.source != null && draft.copyCategoryGone) Body(stringResource(R.string.practice_form_category_gone))
        Body(
            if (words.family) {
                stringResource(R.string.practice_form_rules_hint_family)
            } else {
                stringResource(R.string.practice_form_rules_hint, words.studentCap)
            },
        )
        draft.rules.forEachIndexed { index, rule ->
            RuleCard(index, rule, draft, category, state, onChange = change, family = words.family)
        }
        GotestButton(
            text =
                stringResource(
                    if (words.family) R.string.practice_form_add_rule_family else R.string.practice_form_add_rule,
                ),
            onClick = { change(draft.addRule()) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
            enabled = draft.rules.size < PracticeDraft.MAX_RULES,
        )
        TimerFields(draft, state, words, change)
        PlanCheckRow(
            label = stringResource(R.string.practice_form_retry, words.studentCap),
            checked = draft.allowRetry,
            onToggle = { change(draft.copy(allowRetry = !draft.allowRetry)) },
        )
        TargetFields(page, draft, words, teacher, state.error("class_ids"), change)
    }
}

private const val MAX_DESCRIPTION = 255

/** One rule: subtes, topik, level with what Gotest holds, and how many questions; a copy keeps its names (S3). */
@Composable
private fun RuleCard(
    index: Int,
    rule: RuleDraft,
    draft: PracticeDraft,
    category: PracticeCategory?,
    state: PortalPageState<PracticePage, PracticeDialog>,
    onChange: (PracticeDraft) -> Unit,
    family: Boolean = false,
) {
    val stock = RuleStock.of(rule, category)
    val edit = { change: (RuleDraft) -> RuleDraft -> onChange(draft.withRule(index, change)) }
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        Text(
            text =
                stringResource(
                    if (family) R.string.practice_form_rule_family else R.string.practice_form_rule,
                    index + 1,
                ),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textPrimary,
        )
        SubjectAndTopic(rule, draft, category, stock, edit, family)
        LevelAndCount(rule, stock, edit)
        val error =
            state.error("rules.$index.subject_id")
                ?: state.error("rules.$index.question_count")
                ?: state.error("rules.$index.topic_id")
        RuleNote(error, stock.shortBy(rule.count))
        GotestButton(
            text = stringResource(R.string.practice_form_remove),
            onClick = { onChange(draft.removeRule(index)) },
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
            enabled = draft.rules.size > 1,
            contentColor = GotestTheme.colors.statusDanger,
        )
    }
}

/** Subtes with what each holds, then Topik once a subtes is chosen; a gone one of a copy shows without questions. */
@Composable
private fun SubjectAndTopic(
    rule: RuleDraft,
    draft: PracticeDraft,
    category: PracticeCategory?,
    stock: RuleStock,
    edit: ((RuleDraft) -> RuleDraft) -> Unit,
    family: Boolean = false,
) {
    val resources = LocalResources.current
    val copied = draft.source?.rules.orEmpty()
    val goneSubject =
        copied.firstOrNull { it.subjectId == rule.subjectId }?.subjectName
            ?: stringResource(R.string.practice_form_subject_gone)
    val goneTopic =
        copied.firstOrNull { it.topicId == rule.topicId }?.topicName
            ?: stringResource(R.string.practice_form_topic_gone)
    val gone = { id: Long?, name: String ->
        SelectOption(id.toString(), resources.getString(R.string.practice_form_gone_option, name))
    }
    val subjects =
        listOfNotNull(gone(rule.subjectId, goneSubject).takeIf { stock.subjectGone }) +
            category?.subjects.orEmpty().map {
                val label = resources.getString(R.string.practice_form_subject_option, it.name, it.available)
                SelectOption(it.id.toString(), label)
            }
    PlanSelectField(
        label = stringResource(if (family) R.string.practice_form_subject_family else R.string.practice_form_subject),
        options = subjects,
        selected = rule.subjectId?.toString(),
        onSelect = { key -> key.toLongOrNull()?.let { id -> edit { it.copy(subjectId = id, topicId = null) } } },
        placeholder =
            stringResource(
                if (family) R.string.practice_form_subject_pick_family else R.string.practice_form_subject_pick,
            ),
    )
    if (rule.subjectId == null) return
    val subject = category?.subjects?.firstOrNull { it.id == rule.subjectId }
    val topics =
        listOf(SelectOption("", stringResource(R.string.practice_form_topic_all))) +
            listOfNotNull(gone(rule.topicId, goneTopic).takeIf { stock.topicGone }) +
            subject?.topics.orEmpty().filter { it.available > 0 || it.id == rule.topicId }.map {
                val held = countLabel(resources, it.available)
                SelectOption(it.id.toString(), resources.getString(R.string.practice_form_option_count, it.name, held))
            }
    PlanSelectField(
        label = stringResource(R.string.practice_form_topic),
        options = topics,
        selected = rule.topicId?.toString() ?: "",
        onSelect = { key -> edit { it.copy(topicId = key.toLongOrNull()) } },
    )
}

/** "12 soal", or "tidak ada soal" (web `count`). */
private fun countLabel(
    resources: android.content.res.Resources,
    value: Int,
): String =
    if (value > 0) {
        resources.getString(R.string.content_questions, value)
    } else {
        resources.getString(R.string.practice_form_no_questions)
    }

/** The level, with what each holds, and the number of questions. */
@Composable
private fun LevelAndCount(
    rule: RuleDraft,
    stock: RuleStock,
    edit: ((RuleDraft) -> RuleDraft) -> Unit,
) {
    val resources = LocalResources.current
    val labels =
        mapOf(
            PracticeLevel.EASY to R.string.practice_level_easy,
            PracticeLevel.MEDIUM to R.string.practice_level_medium,
            PracticeLevel.HARD to R.string.practice_level_hard,
        )
    val levels =
        listOf(SelectOption("", stringResource(R.string.practice_form_level_all))) +
            PracticeLevel.ALL.map { level ->
                val label = resources.getString(labels.getValue(level))
                val held = stock.levels?.let { countLabel(resources, it[level] ?: 0) }
                val text = held?.let { resources.getString(R.string.practice_form_option_count, label, it) }
                SelectOption(level, text ?: label)
            }
    PlanSelectField(
        label = stringResource(R.string.practice_form_level),
        options = levels,
        selected = rule.difficulty,
        onSelect = { key -> edit { it.copy(difficulty = key) } },
    )
    GotestTextField(
        value = rule.count,
        onValueChange = { text -> edit { it.copy(count = digits(text)) } },
        label = stringResource(R.string.practice_form_count),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

/** At most three digits, as the number fields take (1 to 600). */
private fun digits(text: String): String = text.filter(Char::isDigit).take(MAX_DIGITS)

private const val MAX_DIGITS = 3

/** The server's refusal of a rule, else whether Gotest holds enough questions for it. */
@Composable
private fun RuleNote(
    error: String?,
    short: Int?,
) {
    when {
        error != null -> {
            FieldError(error)
        }

        short != null -> {
            Text(
                text =
                    if (short == 0) {
                        stringResource(R.string.practice_form_short_none)
                    } else {
                        stringResource(R.string.practice_form_short, short)
                    },
                style = MaterialTheme.typography.labelLarge,
                color = GotestTheme.colors.textPrimary,
            )
        }

        else -> {
            Unit
        }
    }
}

/** Waktu mengerjakan: none, one limit for the package, or a limit per question, with the web's lines. */
@Composable
private fun TimerFields(
    draft: PracticeDraft,
    state: PortalPageState<PracticePage, PracticeDialog>,
    words: PortalWords,
    change: (PracticeDraft) -> Unit,
) {
    GroupLabel(stringResource(R.string.practice_form_timer), error = state.error("timer_mode"))
    listOf(
        PracticeTimer.NONE to R.string.practice_timer_none,
        PracticeTimer.PACKAGE to R.string.practice_timer_package,
        PracticeTimer.PER_QUESTION to R.string.practice_timer_per_question,
    ).forEach { (mode, label) ->
        PlanRadioRow(
            label = stringResource(label),
            selected = draft.timerMode == mode,
            onSelect = { change(draft.copy(timerMode = mode)) },
        )
    }
    Body(
        when (draft.timerMode) {
            PracticeTimer.PACKAGE -> stringResource(R.string.practice_timer_package_hint)
            PracticeTimer.PER_QUESTION -> stringResource(R.string.practice_timer_per_question_hint, words.student)
            else -> stringResource(R.string.practice_timer_none_hint, words.studentCap)
        },
    )
    if (draft.timerMode == PracticeTimer.PACKAGE) {
        GotestTextField(
            value = draft.durationMinutes,
            onValueChange = { text -> change(draft.copy(durationMinutes = digits(text))) },
            label = stringResource(R.string.practice_form_minutes),
            supportingText = state.error("duration_minutes") ?: stringResource(R.string.practice_form_minutes_hint),
            isError = state.error("duration_minutes") != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
    if (draft.timerMode == PracticeTimer.PER_QUESTION) {
        GotestTextField(
            value = draft.perQuestionSeconds,
            onValueChange = { text -> change(draft.copy(perQuestionSeconds = digits(text))) },
            label = stringResource(R.string.practice_form_seconds),
            supportingText = state.error("per_question_seconds") ?: stringResource(R.string.practice_form_seconds_hint),
            isError = state.error("per_question_seconds") != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}

/** Untuk: the classes it is given to; none = every student (the pengelola only). */
@Composable
private fun TargetFields(
    page: PracticePage,
    draft: PracticeDraft,
    words: PortalWords,
    teacher: Boolean,
    error: String?,
    change: (PracticeDraft) -> Unit,
) {
    GroupLabel(stringResource(R.string.practice_form_for), error = error)
    // In a Mitra without Kelas (`pages.classes`, a keluarga) every Latihan is for every child.
    if (!words.pages.classes) {
        Body(stringResource(R.string.content_all_students, words.student))
        return
    }
    if (page.classes.isEmpty()) {
        Body(
            if (teacher) {
                stringResource(R.string.practice_form_no_classes_teacher)
            } else {
                stringResource(R.string.practice_form_no_classes, words.student)
            },
        )
        return
    }
    ClassPills(classes = page.classes, selected = draft.classIds, onToggle = { change(draft.toggleClass(it)) })
    Body(classesHint(draft.classIds.isNotEmpty(), teacher, words))
}

/** Who gets the Latihan with the classes ticked (web hint under Untuk). */
@Composable
fun classesHint(
    chosen: Boolean,
    teacher: Boolean,
    words: PortalWords,
): String =
    when {
        chosen -> stringResource(R.string.practice_classes_chosen, words.student)
        teacher -> stringResource(R.string.practice_classes_pick)
        else -> stringResource(R.string.practice_classes_all, words.student)
    }
