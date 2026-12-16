package com.gotest.app.feature.mitra.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.GuideContent
import com.gotest.app.feature.mitra.domain.PlanFeatureNames
import com.gotest.app.feature.mitra.domain.PlanOption
import com.gotest.app.feature.mitra.domain.SettingsPage
import com.gotest.app.feature.mitra.domain.StudentSeats
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.DialogHeading
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalCardDialog
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.wibDate

/** Paket: the running plan and its seats, Kursi tambahan and Premium siswa, Isi paket, Ajukan paket, the history. */
@Composable
internal fun PlanCard(
    page: SettingsPage,
    words: PortalWords,
    actions: SettingsActions,
) {
    SettingsCard(stringResource(R.string.settings_plan)) {
        if (words.family) Body(stringResource(R.string.settings_family_plan_text))
        val subscription = page.subscription
        if (subscription == null) {
            Body(
                if (page.history.isEmpty()) {
                    stringResource(R.string.settings_no_plan, words.student)
                } else {
                    stringResource(R.string.settings_plan_ended, page.organization.name)
                },
            )
        } else {
            PlanFigures(page, words)
            Extras(page, words, actions)
            page.features?.let { PlanFeatures(it, words) }
        }
        RequestPart(page, words, actions)
        if (page.history.size > 1) {
            SettingsHeading(stringResource(R.string.settings_history))
            page.history.forEach { item ->
                SettingsItem(
                    label =
                        stringResource(R.string.settings_range, wibDate(item.startsAt), wibDate(item.endsAt)),
                    value =
                        if (item.current) {
                            stringResource(R.string.settings_history_current, item.planName)
                        } else {
                            item.planName
                        },
                )
            }
        }
    }
}

/** Isi paket: what the running plan has, then what it has not. */
@Composable
private fun PlanFeatures(
    features: PlanFeatureNames,
    words: PortalWords,
) {
    val included = features.included.map { featureName(it, words) }
    val excluded = features.excluded.map { featureName(it, words) }
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        SettingsHeading(stringResource(R.string.settings_features))
        included.forEach { Body(stringResource(R.string.settings_feature_item, it)) }
        if (excluded.isNotEmpty()) {
            Body(stringResource(R.string.settings_features_excluded, excluded.joinToString(", ")))
        }
    }
}

@Composable
private fun featureName(
    name: String,
    words: PortalWords,
): String = familyFeature(name)?.takeIf { words.family }?.let { stringResource(it) } ?: name

@Composable
private fun PlanFigures(
    page: SettingsPage,
    words: PortalWords,
) {
    val subscription = page.subscription ?: return
    val seats = page.seats
    val teachers = page.teachers
    SettingsItem(
        stringResource(R.string.settings_plan),
        if (subscription.noEndDate) {
            stringResource(R.string.settings_plan_no_end, subscription.planName)
        } else {
            subscription.planName
        },
    )
    val trial = subscription.trialEndsAt
    when {
        trial != null -> {
            val until = stringResource(R.string.settings_trial_until, wibDate(trial))
            SettingsItem(stringResource(R.string.settings_valid), until)
        }

        !subscription.noEndDate -> {
            val range =
                stringResource(R.string.settings_range, wibDate(subscription.startsAt), wibDate(subscription.endsAt))
            SettingsItem(stringResource(R.string.settings_valid), range)
        }
    }
    SettingsItem(words.studentCap, seatsText(seats, words))
    val teacherCount =
        if (subscription.teacherLimit == 0 && teachers.used == 0) {
            stringResource(R.string.settings_teachers_none)
        } else {
            subscription.teacherLimit?.let { "${teachers.used} / $it" } ?: teachers.used.toString()
        }
    SettingsItem(
        words.teacherCap,
        if (teachers.pending > 0) {
            stringResource(R.string.settings_teachers_pending, teacherCount, teachers.pending)
        } else {
            teacherCount
        },
    )
}

/** "3 dari 5 kursi", or "tempat anak" in a keluarga; with the open invitations when there are any. */
@Composable
private fun seatsText(
    seats: StudentSeats,
    words: PortalWords,
): String {
    val limit = seats.limit
    return when {
        limit == null -> {
            stringResource(
                words.pick(R.string.settings_family_seats_unlimited, R.string.settings_seats_unlimited),
                seats.used,
                words.student,
            )
        }

        seats.pending > 0 -> {
            stringResource(
                words.pick(R.string.settings_family_seats_pending, R.string.settings_seats_pending),
                seats.used + seats.pending,
                limit,
                seats.used,
                words.student,
                seats.pending,
            )
        }

        else -> {
            stringResource(words.pick(R.string.settings_family_seats, R.string.settings_seats), seats.used, limit)
        }
    }
}

/** What was bought on gotest.id, as counts; the app sells nothing (API-K12 = A), so no Tambah or Beli button. */
@Composable
private fun Extras(
    page: SettingsPage,
    words: PortalWords,
    actions: SettingsActions,
) {
    val panel = page.seatPanel ?: return
    if (panel.extraSeats > 0) {
        SettingsHeading(stringResource(words.pick(R.string.settings_family_extra_title, R.string.settings_extra_title)))
        val seats = words.pick(R.string.settings_family_extra_seats, R.string.settings_extra_seats)
        Body(stringResource(seats, panel.extraSeats))
    }
    val premium = panel.premium?.takeIf { it.seats > 0 } ?: return
    SettingsHeading(stringResource(words.pick(R.string.settings_family_premium_title, R.string.settings_premium_title)))
    val used = words.pick(R.string.settings_family_premium_used, R.string.settings_premium_used)
    Body(stringResource(used, premium.used, premium.seats))
    if (premium.left > 0) {
        val unused = words.pick(R.string.settings_family_premium_unused, R.string.settings_premium_unused)
        Body(stringResource(unused, premium.left))
        GotestButton(
            text = stringResource(words.pick(R.string.settings_family_premium_pick, R.string.settings_premium_pick)),
            onClick = actions.onOpenStudents,
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
    }
}

@Composable
private fun RequestPart(
    page: SettingsPage,
    words: PortalWords,
    actions: SettingsActions,
) {
    val request = page.planRequest
    when {
        request.pending -> {
            Body(stringResource(R.string.settings_request_pending))
            GotestButton(
                text = stringResource(R.string.settings_help),
                onClick = actions.onOpenHelp,
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        }

        request.options.isEmpty() -> {
            Body(stringResource(words.pick(R.string.settings_family_request_none, R.string.settings_request_none)))
        }

        else -> {
            GotestButton(
                text = stringResource(R.string.settings_request),
                onClick = { actions.onOpen(SettingsDialog.RequestPlan) },
                size = GotestButtonSize.Medium,
            )
        }
    }
}

/** Ajukan paket (K2): one plan for the team to activate, and a note; no price in the app (API-K12 = A). */
@Composable
internal fun PlanRequestSheet(
    page: SettingsPage,
    words: PortalWords,
    state: PortalPageState<SettingsPage, SettingsDialog>,
    actions: SettingsActions,
) {
    var planId by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.settings_request),
                submitText = stringResource(R.string.request_send),
                busyText = stringResource(R.string.request_sending),
                submitEnabled = planId != null,
            ),
        busy = state.busy,
        onSubmit = { planId?.let { actions.onRequestPlan(it, note) } },
        onDismiss = { actions.onOpen(null) },
        formError = state.error(PortalPageState.FORM_ERROR),
    ) {
        page.planRequest.options.forEach { option ->
            PlanChoice(option, words, selected = option.id == planId, onSelect = { planId = option.id })
        }
        state.error("plan_id")?.let { FieldError(it) }
        GotestTextField(
            value = note,
            onValueChange = { note = it.take(NOTE_LIMIT) },
            label = stringResource(R.string.request_note),
            supportingText = state.error("note"),
            isError = state.error("note") != null,
            singleLine = false,
        )
    }
}

@Composable
private fun PlanChoice(
    option: PlanOption,
    words: PortalWords,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val colors = GotestTheme.colors
    val seats =
        option.seatLimit?.let { stringResource(R.string.request_seats, GuideContent.seatLimit(it), words.student) }
            ?: stringResource(R.string.request_seats_unlimited, words.student)
    val teachers =
        when (option.teacherLimit) {
            0 -> null
            null -> stringResource(R.string.request_seats_unlimited, words.teacher)
            else -> stringResource(R.string.request_teachers, option.teacherLimit, words.teacher)
        }
    GotestCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        containerColor = if (selected) colors.bgBrandSoft else colors.bgApp,
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(text = option.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Body(
                    listOfNotNull(seats, teachers, stringResource(R.string.request_months, option.durationMonths))
                        .joinToString(" · "),
                )
                if (option.premiumMembers) Body(stringResource(R.string.request_premium))
            }
        }
    }
}

@Composable
internal fun PlanRequestSent(actions: SettingsActions) {
    PortalCardDialog(onDismiss = { actions.onOpen(null) }) {
        DialogHeading(stringResource(R.string.request_sent_title))
        Body(stringResource(R.string.request_sent_text))
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
            GotestButton(
                text = stringResource(R.string.request_close),
                onClick = { actions.onOpen(null) },
                modifier = Modifier.fillMaxWidth(),
                size = GotestButtonSize.Medium,
            )
            GotestButton(
                text = stringResource(R.string.settings_help),
                onClick = {
                    actions.onOpen(null)
                    actions.onOpenHelp()
                },
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Medium,
            )
        }
    }
}

private const val NOTE_LIMIT = 500
