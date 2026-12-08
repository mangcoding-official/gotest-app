package com.gotest.app.feature.mitra.ui.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PickStudent
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Choose students (web StudentPicker): every one is chosen by default, a class pill picks or drops all its students at
 * once (DEC-089), and Semua picks or drops everyone. [emptyText] shows when there is no one to pick.
 */
@Composable
fun StudentPicker(
    students: List<PickStudent>,
    classes: List<NamedOption>,
    selected: Set<Long>,
    onChange: (Set<Long>) -> Unit,
    words: PortalWords,
    emptyText: String,
    modifier: Modifier = Modifier,
) {
    if (students.isEmpty()) {
        Body(emptyText, modifier = modifier)
        return
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        val members = classes.associate { item -> item.id to students.filter { item.id in it.classIds }.map { it.id } }
        // No class pills in a Mitra without Kelas (`pages.classes`, a keluarga).
        if (classes.isNotEmpty() && words.pages.classes) {
            val full = members.filterValues { it.isNotEmpty() && selected.containsAll(it) }.keys
            val labels =
                classes.associate { item ->
                    item.id to stringResource(R.string.content_class_count, item.name, members[item.id].orEmpty().size)
                }
            ClassPills(
                classes = classes,
                selected = full,
                onToggle = { id ->
                    val ids = members[id].orEmpty().toSet()
                    onChange(if (ids.isNotEmpty() && selected.containsAll(ids)) selected - ids else selected + ids)
                },
                label = { labels[it.id] ?: it.name },
            )
        }
        GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.none) {
            val ids = students.map { it.id }.toSet()
            val chosen = selected.count { it in ids }
            val all = ids.isNotEmpty() && chosen == ids.size
            PlanCheckRow(
                label = stringResource(R.string.picker_all, words.student, chosen, students.size),
                checked = all,
                onToggle = { onChange(if (all) emptySet() else ids) },
            )
            students.forEach { student ->
                PlanCheckRow(
                    label = student.name,
                    checked = student.id in selected,
                    onToggle = { onChange(selected.toggled(student.id)) },
                    hint = student.email.ifEmpty { null },
                )
            }
        }
    }
}

/**
 * A moment typed in WIB as `Y-m-d H:i` (the web's datetime-local, sent as is): the calendar first, then the clock.
 * Empty until picked; [enabled] false shows it without letting it change.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalDateTimeField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    enabled: Boolean = true,
) {
    var step by remember { mutableStateOf(PickStep.Idle) }
    var date by remember { mutableStateOf<LocalDate?>(null) }
    val current = parseMoment(value)
    GotestTextField(
        value = current?.let { GotestFormat.longDate(it.toLocalDate()) + ", " + GotestFormat.time(it) }.orEmpty(),
        onValueChange = {},
        modifier = modifier.fillMaxWidth(),
        label = label,
        leadingIcon = GotestIcons.Linear.Calendar,
        trailingContent = {
            GotestButton(
                text = stringResource(R.string.session_form_pick_time),
                onClick = { step = PickStep.Date },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
                enabled = enabled,
            )
        },
        supportingText = error,
        isError = error != null,
        enabled = enabled,
        readOnly = true,
    )
    when (step) {
        PickStep.Idle -> {
            Unit
        }

        PickStep.Date -> {
            val initial = current?.toLocalDate() ?: LocalDate.now()
            val state =
                rememberDatePickerState(
                    initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                )
            DatePickerDialog(
                onDismissRequest = { step = PickStep.Idle },
                confirmButton = {
                    DialogButton(stringResource(R.string.people_pick_date)) {
                        date = state.selectedDateMillis?.let(::utcDate)
                        step = if (date == null) PickStep.Idle else PickStep.Time
                    }
                },
                dismissButton = { DialogButton(stringResource(R.string.people_cancel)) { step = PickStep.Idle } },
            ) {
                DatePicker(state = state)
            }
        }

        PickStep.Time -> {
            val initial = current?.toLocalTime() ?: DEFAULT_TIME
            val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
            AlertDialog(
                onDismissRequest = { step = PickStep.Idle },
                confirmButton = {
                    DialogButton(stringResource(R.string.people_pick_date)) {
                        date?.let { day -> onValueChange(day.atTime(state.hour, state.minute).format(MOMENT)) }
                        step = PickStep.Idle
                    }
                },
                dismissButton = { DialogButton(stringResource(R.string.people_cancel)) { step = PickStep.Idle } },
                title = { Body(stringResource(R.string.session_form_time_title)) },
                text = { TimePicker(state = state) },
            )
        }
    }
}

@Composable
private fun DialogButton(
    text: String,
    onClick: () -> Unit,
) {
    GotestButton(text = text, onClick = onClick, variant = GotestButtonVariant.Text, size = GotestButtonSize.Small)
}

private enum class PickStep { Idle, Date, Time }

private fun utcDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** The set with [id] added, or without it when it is in. */
fun Set<Long>.toggled(id: Long): Set<Long> = if (id in this) this - id else this + id

private val MOMENT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val DEFAULT_TIME: LocalTime = LocalTime.of(8, 0)

/** `Y-m-d H:i` back to a moment, or null for an empty or unreadable one. */
internal fun parseMoment(value: String): LocalDateTime? =
    try {
        if (value.isBlank()) null else LocalDateTime.parse(value, MOMENT)
    } catch (_: DateTimeParseException) {
        null
    }
