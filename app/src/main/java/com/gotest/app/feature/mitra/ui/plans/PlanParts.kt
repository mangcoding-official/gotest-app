package com.gotest.app.feature.mitra.ui.plans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PlanTargets
import com.gotest.app.feature.mitra.domain.StudyPlanRow
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.ruang.ui.tasks.planState
import com.gotest.app.feature.ruang.ui.tasks.shortDate

/** Who a plan is for, in words (web `targetsText`): classes first, then children by name (three at most). */
@Composable
fun targetsText(
    targets: PlanTargets,
    words: PortalWords,
): String {
    val parts = targets.classes.map { it.name }.toMutableList()
    val students = targets.students
    if (students.isNotEmpty()) {
        parts +=
            if (students.size <= NAMED_STUDENTS) {
                students.joinToString(", ") { it.name }
            } else {
                stringResource(R.string.plans_targets_count, students.size, words.student)
            }
    }
    return parts.joinToString(", ").ifEmpty { stringResource(R.string.plans_targets_none, words.student) }
}

private const val NAMED_STUDENTS = 3

/** Where a plan stands in time (web `weekText`): its current week, its start, or its length. */
@Composable
fun weekText(plan: StudyPlanRow): String =
    when {
        plan.state == StudyPlanRow.STATE_UPCOMING -> {
            stringResource(R.string.plans_starts, shortDate(plan.startsOn), plan.weekCount)
        }

        plan.state == StudyPlanRow.STATE_RUNNING && plan.currentWeek != null -> {
            stringResource(R.string.plan_week_of, plan.currentWeek, plan.weekCount)
        }

        else -> {
            stringResource(R.string.plan_weeks, plan.weekCount)
        }
    }

@Composable
fun PlanStateChip(
    state: String,
    modifier: Modifier = Modifier,
) {
    val (label, tone) = planState(state)
    GotestChip(text = stringResource(label), tone = tone, modifier = modifier)
}

/** A tick with its label and an optional line under it (the web's checkbox rows). */
@Composable
fun PlanCheckRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = GotestTheme.sizes.buttonMedium)
                .clickable(role = Role.Checkbox, onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = GotestTheme.colors.textPrimary)
            hint?.let { Body(it) }
        }
    }
}

/** One choice of a radio group: Hanya minggu ini or Minggu ini dan seterusnya. */
@Composable
fun PlanRadioRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = GotestTheme.sizes.buttonMedium)
                .clickable(role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = GotestTheme.colors.textPrimary)
    }
}

/** One choice of a select: a value, or a heading (a subject over its topics) that cannot be chosen. */
@Immutable
data class SelectOption(
    val key: String,
    val label: String,
    val heading: Boolean = false,
)

/** The web's select as a field that opens a menu; [placeholder] shows while nothing is chosen. */
@Composable
fun PlanSelectField(
    label: String,
    options: List<SelectOption>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
) {
    var open by remember { mutableStateOf(false) }
    val colors = GotestTheme.colors
    Box(modifier = modifier.fillMaxWidth()) {
        GotestTextField(
            value = options.firstOrNull { it.key == selected && !it.heading }?.label.orEmpty(),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            label = label,
            placeholder = placeholder,
            trailingContent = {
                Icon(
                    painter = painterResource(GotestIcons.Linear.ChevronDown),
                    contentDescription = null,
                    modifier = Modifier.size(GotestTheme.sizes.iconSm),
                    tint = GotestTheme.colors.iconDefault,
                )
            },
            supportingText = error,
            isError = error != null,
            readOnly = true,
        )
        Box(modifier = Modifier.matchParentSize().clickable(role = Role.DropdownList) { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label,
                            style =
                                if (option.heading) {
                                    MaterialTheme.typography.labelMedium
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                },
                            color = if (option.heading) colors.textSecondary else colors.textPrimary,
                        )
                    },
                    onClick = {
                        onSelect(option.key)
                        open = false
                    },
                    enabled = !option.heading,
                )
            }
        }
    }
}

/** Pills for a small set of choices (days per week, the type of a task), with a label and an error. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanPills(
    label: String,
    options: List<SelectOption>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    enabled: (String) -> Boolean = { true },
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = GotestTheme.colors.textPrimary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            options.forEach { option ->
                GotestFilterPill(
                    text = option.label,
                    selected = option.key == selected,
                    onClick = { if (enabled(option.key)) onSelect(option.key) },
                )
            }
        }
        error?.let { FieldError(it) }
    }
}
