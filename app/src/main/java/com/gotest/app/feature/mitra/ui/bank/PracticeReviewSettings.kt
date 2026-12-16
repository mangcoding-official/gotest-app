package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.feature.mitra.domain.BuilderDraft
import com.gotest.app.feature.mitra.domain.PracticeTimer
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import com.gotest.app.feature.mitra.ui.plans.PlanPills
import com.gotest.app.feature.mitra.ui.plans.SelectOption

/**
 * Pengaturan lain of Tinjau Latihan: the note for the child, the time, and whether it may be done again. Closed, since
 * none of them has to be filled in; it opens by itself when the server refuses one.
 */
@Composable
internal fun ReviewSettings(
    draft: BuilderDraft,
    errors: Map<String, String>,
    onEdit: ((BuilderDraft) -> BuilderDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    val retry =
        stringResource(if (draft.allowRetry) R.string.family_practice_retry_yes else R.string.family_practice_retry_no)
    FoldCard(
        title = stringResource(R.string.family_practice_other),
        modifier = modifier,
        summary = "${reviewTime(draft)} · $retry",
        hasError = SETTING_FIELDS.any { it in errors },
    ) {
        GotestTextField(
            value = draft.description,
            onValueChange = { text -> onEdit { it.copy(description = text.take(REVIEW_TEXT_MAX)) } },
            label = stringResource(R.string.build_description, stringResource(R.string.portal_word_student_family)),
            supportingText = errors["description"],
            isError = errors["description"] != null,
        )
        PlanPills(
            label = stringResource(R.string.build_timer),
            options =
                listOf(
                    SelectOption(PracticeTimer.NONE, stringResource(R.string.build_timer_none)),
                    SelectOption(PracticeTimer.PACKAGE, stringResource(R.string.build_timer_package)),
                    SelectOption(PracticeTimer.PER_QUESTION, stringResource(R.string.build_timer_question)),
                ),
            selected = draft.timerMode,
            onSelect = { mode -> onEdit { it.copy(timerMode = mode) } },
            error = errors["timer_mode"],
        )
        if (draft.timerMode == PracticeTimer.PACKAGE) {
            TimeField(
                value = draft.durationMinutes,
                label = stringResource(R.string.build_minutes),
                hint = stringResource(R.string.build_minutes_hint),
                error = errors["duration_minutes"],
            ) { typed -> onEdit { it.copy(durationMinutes = typed) } }
        }
        if (draft.timerMode == PracticeTimer.PER_QUESTION) {
            TimeField(
                value = draft.perQuestionSeconds,
                label = stringResource(R.string.build_seconds),
                hint = stringResource(R.string.build_seconds_hint),
                error = errors["per_question_seconds"],
            ) { typed -> onEdit { it.copy(perQuestionSeconds = typed) } }
        }
        PlanCheckRow(
            label = stringResource(R.string.build_retry, stringResource(R.string.portal_word_student_family_cap)),
            checked = draft.allowRetry,
            onToggle = { onEdit { it.copy(allowRetry = !it.allowRetry) } },
        )
    }
}

@Composable
private fun TimeField(
    value: String,
    label: String,
    hint: String,
    error: String?,
    onChange: (String) -> Unit,
) {
    GotestTextField(
        value = value,
        onValueChange = { typed -> onChange(typed.filter(Char::isDigit).take(DIGITS)) },
        label = label,
        supportingText = error ?: hint,
        isError = error != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

private val SETTING_FIELDS =
    listOf("description", "timer_mode", "duration_minutes", "per_question_seconds", "allow_retry")
private const val DIGITS = 3
