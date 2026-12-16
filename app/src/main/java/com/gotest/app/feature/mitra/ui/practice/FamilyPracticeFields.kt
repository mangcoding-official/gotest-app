package com.gotest.app.feature.mitra.ui.practice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PracticeCategory
import com.gotest.app.feature.mitra.domain.PracticeDraft
import com.gotest.app.feature.mitra.domain.PracticeLevel
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.domain.RuleDraft
import com.gotest.app.feature.mitra.domain.RuleStock
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import com.gotest.app.feature.mitra.ui.plans.PlanSelectField
import com.gotest.app.feature.mitra.ui.plans.SelectOption

/*
 * The fields of "Latihan dari soal Gotest" of a keluarga (T-071 D3): one pelajaran with its topik, number of questions
 * and level, and Pengaturan lain.
 */

/** One pelajaran of the Latihan; "Bagian 1" and Hapus show once there are several. */
@Composable
internal fun FamilyRuleCard(
    index: Int,
    rule: RuleDraft,
    draft: PracticeDraft,
    category: PracticeCategory?,
    errors: Map<String, String>,
    onChange: (PracticeDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stock = RuleStock.of(rule, category)
    val edit = { change: (RuleDraft) -> RuleDraft -> onChange(draft.withRule(index) { change(it).fitted(category) }) }
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.lg) {
        if (draft.rules.size > 1) {
            RuleHeading(index, onRemove = { onChange(draft.removeRule(index)) })
        }
        SubjectPills(rule, category, onPick = { id -> edit { it.copy(subjectId = id, topicId = null) } })
        if (stock.subjectGone) FieldError(stringResource(R.string.family_practice_subject_gone))
        if (rule.subjectId != null && !stock.subjectGone) {
            TopicField(rule, category, stock, onPick = { id -> edit { it.copy(topicId = id) } })
        }
        CountPills(rule, stock, onPick = { count -> edit { it.copy(count = count) } })
        LevelPills(rule, stock, onPick = { level -> edit { it.copy(difficulty = level) } })
        RULE_FIELDS.firstNotNullOfOrNull { errors["rules.$index.$it"] }?.let { FieldError(it) }
    }
}

private val RULE_FIELDS = listOf("subject_id", "topic_id", "question_count", "difficulty_level")

@Composable
private fun RuleHeading(
    index: Int,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.practice_form_rule_family, index + 1),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        GotestButton(
            text = stringResource(R.string.practice_form_remove),
            onClick = onRemove,
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
            contentColor = GotestTheme.colors.statusDanger,
        )
    }
}

/** The first six pelajaran, with the chosen one always among them; "+ lainnya" shows the rest. */
@Composable
private fun SubjectPills(
    rule: RuleDraft,
    category: PracticeCategory?,
    onPick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var all by rememberSaveable(category?.id) { mutableStateOf(false) }
    val subjects = category?.subjects.orEmpty()
    val shown =
        if (all) {
            subjects
        } else {
            subjects.filterIndexed { at, subject -> at < FIRST_SUBJECTS || subject.id == rule.subjectId }
        }
    val choices = shown.map { Choice(it.name, it.id == rule.subjectId, onClick = { onPick(it.id) }) }
    val moreLabel = stringResource(R.string.family_practice_more_subjects)
    val more = Choice(moreLabel, selected = false, onClick = { all = true })
    ChoicePills(
        label = stringResource(R.string.practice_form_subject_family),
        choices = if (shown.size < subjects.size) choices + more else choices,
        modifier = modifier,
    )
}

private const val FIRST_SUBJECTS = 6

/** Topik with what each holds; one of Beri lagi that Gotest no longer has shows empty and says so. */
@Composable
private fun TopicField(
    rule: RuleDraft,
    category: PracticeCategory?,
    stock: RuleStock,
    onPick: (Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val subject = category?.subjects?.firstOrNull { it.id == rule.subjectId }
    val topics =
        subject?.topics.orEmpty().filter { it.available > 0 }.map {
            val held = resources.getString(R.string.content_questions, it.available)
            SelectOption(it.id.toString(), resources.getString(R.string.practice_form_option_count, it.name, held))
        }
    PlanSelectField(
        label = stringResource(R.string.practice_form_topic),
        options = listOf(SelectOption("", stringResource(R.string.practice_form_topic_all))) + topics,
        selected = rule.topicId?.toString().orEmpty(),
        onSelect = { key -> onPick(key.toLongOrNull()) },
        modifier = modifier,
        error = stringResource(R.string.family_practice_topic_gone).takeIf { stock.topicGone },
    )
}

/** 5, 10, 20, or 30 questions, and the number in use when it is another; above what Gotest has none can be chosen. */
@Composable
private fun CountPills(
    rule: RuleDraft,
    stock: RuleStock,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = rule.count.trim().toIntOrNull()
    val counts = (RuleDraft.COUNTS + listOfNotNull(current)).distinct().sorted()
    val held = stock.stock
    val note =
        when {
            held == null || stock.subjectGone || stock.topicGone -> null
            held == 0 -> stringResource(R.string.family_practice_none_available)
            held < counts.last() -> stringResource(R.string.family_practice_available, held)
            else -> null
        }
    ChoicePills(
        label = stringResource(R.string.practice_form_count),
        choices =
            counts.map { count ->
                Choice("$count", count == current, held == null || count <= held, onClick = { onPick("$count") })
            },
        modifier = modifier,
        note = note,
    )
}

/** Campur, or one level; a level without questions for this pelajaran cannot be chosen. */
@Composable
private fun LevelPills(
    rule: RuleDraft,
    stock: RuleStock,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val choices =
        (listOf("") + PracticeLevel.ALL).map { level ->
            val held = if (level.isEmpty()) null else stock.levels?.let { it[level] ?: 0 }
            Choice(levelText(level), level == rule.difficulty, held != 0, onClick = { onPick(level) })
        }
    ChoicePills(label = stringResource(R.string.family_practice_level), choices = choices, modifier = modifier)
}

private data class Choice(
    val label: String,
    val selected: Boolean,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoicePills(
    label: String,
    choices: List<Choice>,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    val spacing = GotestTheme.spacing
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = GotestTheme.colors.textPrimary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            choices.forEach { choice ->
                val closed = Modifier.alpha(DISABLED_ALPHA).semantics { disabled() }
                GotestFilterPill(
                    text = choice.label,
                    selected = choice.selected,
                    onClick = { if (choice.enabled) choice.onClick() },
                    modifier = if (choice.enabled) Modifier else closed,
                )
            }
        }
        note?.let { Body(it) }
    }
}

private const val DISABLED_ALPHA = 0.4f

/**
 * Pengaturan lain, closed with its choices in one line: the name, a line for the child, Jenjang, the time, and Boleh
 * diulang. A refusal of one of them opens it.
 */
@Composable
internal fun FamilyOtherSettings(
    page: PracticePage,
    draft: PracticeDraft,
    category: PracticeCategory?,
    state: PortalPageState<PracticePage, PracticeDialog>,
    words: PortalWords,
    onChange: (PracticeDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.errors) { if (state.errors.keys.any { it in OTHER_FIELDS }) open = true }
    GotestCard(modifier = modifier.fillMaxWidth()) {
        OtherHeading(open, onToggle = { open = !open })
        if (!open) {
            val retry = if (draft.allowRetry) R.string.family_practice_retry_yes else R.string.family_practice_retry_no
            val name = draft.shownName(category).ifBlank { null }
            Body(listOfNotNull(name, timeText(draft), stringResource(retry)).joinToString(" · "))
        } else {
            OtherFields(page, draft, category, state, words, onChange)
        }
    }
}

@Composable
private fun ColumnScope.OtherFields(
    page: PracticePage,
    draft: PracticeDraft,
    category: PracticeCategory?,
    state: PortalPageState<PracticePage, PracticeDialog>,
    words: PortalWords,
    onChange: (PracticeDraft) -> Unit,
) {
    GotestTextField(
        value = draft.shownName(category),
        onValueChange = { onChange(draft.copy(name = it, ownName = true)) },
        label = stringResource(R.string.practice_form_name),
        supportingText = state.error("name"),
        isError = state.error("name") != null,
    )
    GotestTextField(
        value = draft.description,
        onValueChange = { onChange(draft.copy(description = it.take(MAX_DESCRIPTION))) },
        label = stringResource(R.string.practice_form_description, words.student),
        supportingText = state.error("description"),
        isError = state.error("description") != null,
    )
    PlanSelectField(
        label = stringResource(R.string.practice_form_category_family),
        options = page.categories.map { SelectOption(it.id.toString(), it.name) },
        selected = draft.categoryId?.toString(),
        onSelect = { key -> key.toLongOrNull()?.let { onChange(draft.withCategory(it)) } },
        error = state.error("category_id"),
    )
    TimerFields(draft, state, words, onChange)
    PlanCheckRow(
        label = stringResource(R.string.practice_form_retry, words.studentCap),
        checked = draft.allowRetry,
        onToggle = { onChange(draft.copy(allowRetry = !draft.allowRetry)) },
    )
}

private val OTHER_FIELDS =
    setOf(
        "name",
        "description",
        "category_id",
        "timer_mode",
        "duration_minutes",
        "per_question_seconds",
        "allow_retry",
    )

@Composable
private fun OtherHeading(
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = GotestTheme.sizes.minTouchTarget)
                .clickable(role = Role.Button, onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.family_practice_other),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        Icon(
            painter = painterResource(GotestIcons.Linear.ChevronDown),
            contentDescription = null,
            modifier = Modifier.size(GotestTheme.sizes.iconMd).rotate(if (open) HALF_TURN else 0f),
            tint = GotestTheme.colors.iconDefault,
        )
    }
}

private const val HALF_TURN = 180f
