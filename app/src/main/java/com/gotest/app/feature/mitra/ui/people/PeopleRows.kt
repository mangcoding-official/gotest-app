package com.gotest.app.feature.mitra.ui.people

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.model.EducationLevel
import com.gotest.app.feature.account.domain.apiCode
import com.gotest.app.feature.auth.ui.components.labelRes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** One action under a person or a code: a text button, red for Keluarkan or Hapus data. */
@Immutable
data class CardAction(
    val label: String,
    val onClick: () -> Unit,
    val danger: Boolean = false,
    val enabled: Boolean = true,
)

/** A badge on a card: Akun anak, Premium, Bergabung, Diundang. */
@Immutable
data class CardChip(
    val text: String,
    val tone: GotestChipTone,
)

/**
 * One person, invitation, or code as a card (a row of the web's table on a phone): the name, opened when [onOpen] is
 * given, its lines, badges, and actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PortalItemCard(
    title: String,
    modifier: Modifier = Modifier,
    lines: List<String> = emptyList(),
    chips: List<CardChip> = emptyList(),
    actions: List<CardAction> = emptyList(),
    onOpen: (() -> Unit)? = null,
) {
    val spacing = GotestTheme.spacing
    val colors = GotestTheme.colors
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = spacing.xs) {
        Text(
            text = title,
            modifier = if (onOpen != null) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier,
            style = MaterialTheme.typography.titleSmall,
            color = if (onOpen != null) colors.iconBrand else colors.textPrimary,
        )
        lines.forEach { line -> Body(line) }
        if (chips.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                chips.forEach { GotestChip(text = it.text, tone = it.tone) }
            }
        }
        if (actions.isNotEmpty()) PortalItemActions(actions)
    }
}

/** The text buttons under a card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PortalItemActions(
    actions: List<CardAction>,
    modifier: Modifier = Modifier,
) {
    val colors = GotestTheme.colors
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        actions.forEach { action ->
            GotestButton(
                text = action.label,
                onClick = action.onClick,
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
                enabled = action.enabled,
                contentColor = if (action.danger) colors.statusDanger else null,
            )
        }
    }
}

/** A heading over a part of a page, with its line and one button. */
@Composable
fun PortalSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    action: CardAction? = null,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
            text?.let { Body(it) }
        }
        action?.let {
            GotestButton(
                text = it.label,
                onClick = it.onClick,
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
                enabled = it.enabled,
            )
        }
    }
}

/** A date as `Y-m-d`, picked from the calendar; [clearable] for an optional date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalDateField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    clearable: Boolean = false,
) {
    var picking by remember { mutableStateOf(false) }
    GotestTextField(
        value = if (value.isEmpty()) "" else wibDate(value),
        onValueChange = {},
        modifier = modifier.fillMaxWidth(),
        label = label,
        leadingIcon = GotestIcons.Linear.Calendar,
        trailingContent = {
            GotestButton(
                text =
                    stringResource(
                        if (clearable &&
                            value.isNotEmpty()
                        ) {
                            R.string.people_date_clear
                        } else {
                            R.string.people_pick_date
                        },
                    ),
                onClick = { if (clearable && value.isNotEmpty()) onValueChange("") else picking = true },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        },
        supportingText = error,
        isError = error != null,
        readOnly = true,
    )
    if (picking) {
        val initial = value.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) } ?: LocalDate.now()
        val state =
            rememberDatePickerState(
                initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                GotestButton(
                    text = stringResource(R.string.people_pick_date),
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            onValueChange(
                                Instant
                                    .ofEpochMilli(millis)
                                    .atZone(ZoneOffset.UTC)
                                    .toLocalDate()
                                    .toString(),
                            )
                        }
                        picking = false
                    },
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Small,
                )
            },
            dismissButton = {
                GotestButton(
                    text = stringResource(R.string.people_cancel),
                    onClick = { picking = false },
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Small,
                )
            },
        ) {
            DatePicker(state = state)
        }
    }
}

/** The education levels as pills, in the web's order; [selected] and the result are API codes (`sd`, …, `umum`). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LevelPills(
    label: String,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = GotestTheme.colors.textPrimary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            EducationLevel.entries.forEach { level ->
                GotestFilterPill(
                    text = stringResource(level.labelRes),
                    selected = level.apiCode == selected,
                    onClick = { onSelect(level.apiCode) },
                )
            }
        }
        error?.let { FieldError(it) }
    }
}

/** The label of an API level code, or null for none or an unknown one. */
@Composable
fun levelLabel(code: String?): String? =
    EducationLevel.entries.firstOrNull { it.apiCode == code }?.let { stringResource(it.labelRes) }

/** The red or soft-yellow note above a list (a refusal, the seats). */
@Composable
fun PortalNote(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = GotestTheme.colors.textSecondary,
) {
    Text(text = text, modifier = modifier, style = MaterialTheme.typography.bodySmall, color = color)
}
