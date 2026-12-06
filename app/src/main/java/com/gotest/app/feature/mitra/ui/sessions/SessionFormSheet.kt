package com.gotest.app.feature.mitra.ui.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.SessionDraft
import com.gotest.app.feature.mitra.domain.SessionPackage
import com.gotest.app.feature.mitra.domain.SessionsPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.GroupLabel
import com.gotest.app.feature.mitra.ui.content.PortalDateTimeField
import com.gotest.app.feature.mitra.ui.content.StudentPicker
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanSelectField
import com.gotest.app.feature.mitra.ui.plans.SelectOption

/**
 * Jadwalkan Try Out (web CreateSessionModal): its name, a package grouped as the web's select, the times in WIB, and
 * the participants; the button says how many students it schedules (M19).
 */
@Composable
fun SessionFormSheet(
    page: SessionsPage,
    draft: SessionDraft,
    state: PortalPageState<SessionsPage, SessionsDialog>,
    words: PortalWords,
    teacher: Boolean,
    actions: SessionsActions,
    modifier: Modifier = Modifier,
) {
    val count = draft.participants.size
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.sessions_schedule),
                submitText =
                    if (count > 0) {
                        stringResource(R.string.session_form_submit_count, count, words.student)
                    } else {
                        stringResource(R.string.session_form_submit)
                    },
                busyText = stringResource(R.string.session_form_busy),
                submitEnabled = count > 0,
            ),
        busy = state.busy,
        onSubmit = actions.onSubmit,
        onDismiss = actions.onDismiss,
        modifier = modifier,
        formError = state.error(PortalPageState.FORM_ERROR),
    ) {
        val change = actions.onEditDraft
        GotestTextField(
            value = draft.title,
            onValueChange = { change(draft.copy(title = it)) },
            label = stringResource(R.string.session_form_name),
            placeholder = stringResource(R.string.session_form_name_placeholder),
            supportingText = state.error("title"),
            isError = state.error("title") != null,
        )
        PlanSelectField(
            label = stringResource(R.string.session_form_package),
            options = packageOptions(page.packages),
            selected = draft.packageId?.toString(),
            onSelect = { key -> key.toLongOrNull()?.let { change(draft.copy(packageId = it)) } },
            placeholder = stringResource(R.string.session_form_package_placeholder),
            error = state.error("package_id"),
        )
        PortalDateTimeField(
            label = stringResource(R.string.session_form_start),
            value = draft.startTime,
            onValueChange = { change(draft.copy(startTime = it)) },
            error = state.error("start_time"),
        )
        PortalDateTimeField(
            label = stringResource(R.string.session_form_end),
            value = draft.endTime,
            onValueChange = { change(draft.copy(endTime = it)) },
            error = state.error("end_time"),
        )
        page.packages.firstOrNull { it.id == draft.packageId }?.let {
            Body(stringResource(R.string.session_form_min, it.durationMinutes))
        }
        GroupLabel(stringResource(R.string.session_form_participants))
        StudentPicker(
            students = page.students,
            classes = page.classes,
            selected = draft.participants,
            onChange = { change(draft.copy(participants = it)) },
            words = words,
            emptyText =
                if (teacher) {
                    stringResource(R.string.picker_empty_teacher, words.student)
                } else {
                    stringResource(R.string.picker_empty, words.student, words.studentCap)
                },
        )
        val participantsError = state.error("participants")
        if (participantsError != null) {
            FieldError(participantsError)
        } else {
            SessionReasons(state.error(SessionsViewModel.FIELD_SESSION))
        }
    }
}

/**
 * Why the server refused the Try Out: one reason as it is, several as a list under "Try Out belum bisa dijadwalkan:
 * N hal perlu dibereskan." (web ReasonList). [text] holds one reason a line.
 */
@Composable
fun SessionReasons(
    text: String?,
    modifier: Modifier = Modifier,
) {
    val reasons = text?.lines()?.filter { it.isNotBlank() }.orEmpty()
    if (reasons.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        if (reasons.size > 1) FieldError(stringResource(R.string.session_form_reasons, reasons.size))
        reasons.forEach { reason -> FieldError(if (reasons.size > 1) "• $reason" else reason) }
    }
}

/**
 * The packages as the web's select groups them: Mitra, Gotest, and Komunitas when the Mitra has its own Try Outs;
 * Gotest and Komunitas when there are community ones; otherwise one plain list.
 */
@Composable
private fun packageOptions(packages: List<SessionPackage>): List<SelectOption> {
    val resources = LocalResources.current
    val own = packages.filter { it.own }
    val community = packages.filter { it.community }
    val gotest = packages.filter { !it.own && !it.community }
    val option = { pack: SessionPackage ->
        val label = resources.getString(R.string.session_form_package_option, pack.name, pack.durationMinutes)
        SelectOption(pack.id.toString(), label)
    }
    val groups =
        listOf(
            R.string.session_form_group_own to own,
            R.string.session_form_group_gotest to gotest,
            R.string.session_form_group_community to community,
        ).filter { (label, rows) ->
            // With the Mitra's own Try Outs the Gotest group stays, as the web's optgroup does.
            rows.isNotEmpty() || (label == R.string.session_form_group_gotest && own.isNotEmpty())
        }
    return if (own.isEmpty() && community.isEmpty()) {
        packages.map(option)
    } else {
        groups.flatMap { (label, rows) ->
            listOf(SelectOption("group-$label", resources.getString(label), heading = true)) + rows.map(option)
        }
    }
}
