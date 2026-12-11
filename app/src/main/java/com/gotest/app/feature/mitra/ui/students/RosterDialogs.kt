package com.gotest.app.feature.mitra.ui.students

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ChildLogin
import com.gotest.app.feature.mitra.domain.RosterPreview
import com.gotest.app.feature.mitra.domain.RosterRow
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.DialogHeading
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalCardDialog
import com.gotest.app.feature.mitra.ui.people.rememberPortalSharing

/** Periksa daftar (web RosterPreviewDialog): each row's status, the rows that do not fit, then Proses. */
@Composable
internal fun RosterPreviewDialog(
    preview: RosterPreview,
    page: StudentsPage,
    words: PortalWords,
    busy: Boolean,
    actions: StudentsActions,
) {
    val parts =
        listOfNotNull(
            preview.count(RosterRow.OK).takeIf { it > 0 }?.let { stringResource(R.string.roster_part_invites, it) },
            preview.count(RosterRow.CHILD).takeIf { it > 0 }?.let { stringResource(R.string.roster_part_children, it) },
            preview.count(RosterRow.MEMBER_TO_CLASS).takeIf { it > 0 }?.let {
                stringResource(R.string.roster_part_class, it, words.student)
            },
        ).joinToString(", ")
    val summary =
        if (parts.isNotEmpty()) {
            stringResource(R.string.roster_preview_summary, parts, preview.rows.size)
        } else {
            stringResource(R.string.roster_preview_none, preview.rows.size)
        }
    val left = preview.seatsLeft
    val labels = rosterLabels(words, family = !page.rosterClasses)
    PortalCardDialog(onDismiss = { actions.onOpen(null) }, closable = !busy) {
        DialogHeading(stringResource(R.string.roster_preview_title, words.student))
        Body(
            if (left != null &&
                preview.seatRows > left
            ) {
                stringResource(R.string.roster_preview_seats, summary, left)
            } else {
                summary
            },
        )
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .border(GotestTheme.sizes.strokeThin, GotestTheme.colors.borderSubtle, MaterialTheme.shapes.small),
        ) {
            preview.rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(color = GotestTheme.colors.borderSubtle)
                RosterRowLine(row = row, label = labels[row.status] ?: row.status, showClass = preview.showsClass)
            }
        }
        if (preview.seatsShort > 0) FieldError(stringResource(R.string.roster_short, preview.seatsShort, words.student))
        Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            GotestButton(
                text = stringResource(R.string.people_cancel),
                onClick = { actions.onOpen(null) },
                modifier = Modifier.weight(1f),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
                enabled = !busy,
            )
            GotestButton(
                text =
                    if (busy) {
                        stringResource(
                            R.string.roster_processing,
                        )
                    } else {
                        stringResource(R.string.roster_process, preview.acting)
                    },
                onClick = { actions.onRoster(RosterAction.Confirm(preview.token)) },
                modifier = Modifier.weight(1f),
                size = GotestButtonSize.Medium,
                enabled = !busy && preview.acting > 0,
            )
        }
    }
}

@Composable
private fun RosterRowLine(
    row: RosterRow,
    label: String,
    showClass: Boolean,
) {
    val colors = GotestTheme.colors
    Column(modifier = Modifier.padding(GotestTheme.spacing.sm)) {
        Text(
            text = stringResource(R.string.roster_row, row.row) + " · " + row.name.ifEmpty { "-" },
            style = MaterialTheme.typography.bodySmall,
            color = colors.textPrimary,
        )
        val detail = listOfNotNull(row.email.ifEmpty { "-" }, row.className.takeIf { showClass }).joinToString(" · ")
        Body(detail)
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color =
                when {
                    row.goes -> colors.statusSuccess
                    row.needsNothing -> colors.textSecondary
                    else -> colors.statusDanger
                },
        )
    }
}

/** The web's `rosterStatus`: the sentence of each row status. */
@Composable
private fun rosterLabels(
    words: PortalWords,
    family: Boolean,
): Map<String, String> =
    mapOf(
        RosterRow.OK to stringResource(R.string.roster_status_ok),
        RosterRow.CHILD to stringResource(R.string.roster_status_child),
        RosterRow.MEMBER_TO_CLASS to stringResource(R.string.roster_status_member_to_class, words.student),
        "in_class" to stringResource(R.string.roster_status_in_class),
        "member" to stringResource(R.string.roster_status_member, words.student),
        "staff" to stringResource(R.string.roster_status_staff, words.teacher),
        "invalid" to stringResource(R.string.roster_status_invalid),
        "duplicate" to stringResource(R.string.roster_status_duplicate),
        "duplicate_name" to stringResource(R.string.roster_status_duplicate_name),
        "class_missing" to stringResource(R.string.roster_status_class_missing),
        "no_email" to
            stringResource(
                if (family) R.string.roster_status_no_email_family else R.string.roster_status_no_email,
                words.student,
            ),
        "name_missing" to stringResource(R.string.roster_status_name_missing),
        "name_long" to stringResource(R.string.roster_status_name_long),
        "name_taken" to stringResource(R.string.roster_status_name_taken),
        "level" to stringResource(R.string.roster_status_level),
        "seats_full" to stringResource(R.string.roster_status_seats_full),
        "level_unknown" to stringResource(R.string.roster_status_level_unknown),
    )

/** What Proses did (web RosterResultDialog); the PIN file must be taken before Selesai. */
@Composable
internal fun RosterResultDialog(
    dialog: StudentsDialog.RosterDone,
    words: PortalWords,
    busy: Boolean,
    actions: StudentsActions,
) {
    val result = dialog.result
    val mustTakePins = result.childLoginUrl != null && !dialog.pinsTaken
    val done =
        listOfNotNull(
            result.created.takeIf { it > 0 }?.let { stringResource(R.string.roster_result_created, it) },
            result.children.takeIf { it > 0 }?.let { stringResource(R.string.roster_result_children, it) },
            result.toClass.takeIf { it > 0 }?.let { stringResource(R.string.roster_result_class, it, words.student) },
        ).joinToString(", ")
    PortalCardDialog(onDismiss = { actions.onOpen(null) }, closable = false) {
        DialogHeading(done.ifEmpty { stringResource(R.string.roster_result_none) })
        if (result.created > 0) Body(stringResource(R.string.roster_result_links, words.student))
        if (result.children > 0) Body(stringResource(R.string.roster_result_pins))
        if (result.childError) FieldError(stringResource(R.string.roster_result_child_error))
        if (result.skipped > 0) {
            Body(stringResource(R.string.roster_result_skipped, result.skipped))
            result.skippedReasons.forEach { Body(stringResource(R.string.roster_result_reason, it.reason, it.count)) }
        }
        if (result.created > 0) {
            GotestButton(
                text = stringResource(R.string.roster_result_download_links),
                onClick = { actions.onRoster(RosterAction.DownloadLinks(dialog.token)) },
                modifier = Modifier.fillMaxWidth(),
                size = GotestButtonSize.Medium,
                enabled = !busy,
            )
        }
        if (mustTakePins) PinsPart(dialog, busy, actions)
        GotestButton(
            text = stringResource(R.string.people_done),
            onClick = { actions.onOpen(null) },
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Medium,
            enabled = !mustTakePins && !busy,
        )
    }
}

/** How a child signs in, shown once after Tambah anak or Atur ulang PIN (web ChildLoginDialog). */
@Composable
internal fun ChildLoginDialog(
    login: ChildLogin,
    onDismiss: () -> Unit,
) {
    val sharing = rememberPortalSharing()
    var copied by remember(login) { mutableStateOf(false) }
    PortalCardDialog(onDismiss = onDismiss, closable = false) {
        DialogHeading(stringResource(R.string.child_login_title, login.name))
        Body(stringResource(R.string.child_login_text))
        // The child uses the app: its steps first, the web address as the last line (T-061 L5).
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
            Body(stringResource(R.string.child_login_step_open))
            Body(stringResource(R.string.child_login_step_code, login.familyCode))
            Body(stringResource(R.string.child_login_step_pin, login.name))
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .border(GotestTheme.sizes.strokeThin, GotestTheme.colors.borderSubtle, MaterialTheme.shapes.small),
        ) {
            LoginLine(stringResource(R.string.child_login_code), login.familyCode)
            HorizontalDivider(color = GotestTheme.colors.borderSubtle)
            LoginLine(stringResource(R.string.people_name), login.name)
            HorizontalDivider(color = GotestTheme.colors.borderSubtle)
            LoginLine(stringResource(R.string.child_login_pin), login.pin, pin = true)
        }
        Text(
            text = stringResource(R.string.child_login_web, login.loginUrl),
            style = MaterialTheme.typography.labelSmall,
            color = GotestTheme.colors.textSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            GotestButton(
                text = stringResource(if (copied) R.string.people_copied else R.string.people_copy),
                onClick = {
                    sharing.copySecret(login.message())
                    copied = true
                },
                modifier = Modifier.weight(1f),
                size = GotestButtonSize.Medium,
            )
            GotestButton(
                text = stringResource(R.string.people_share),
                onClick = { sharing.share(login.message()) },
                modifier = Modifier.weight(1f),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
            )
        }
        GotestButton(
            text = stringResource(R.string.people_done),
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Medium,
        )
    }
}

@Composable
private fun LoginLine(
    label: String,
    value: String,
    pin: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(GotestTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = GotestTheme.colors.textSecondary)
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = if (pin) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodySmall,
            fontFamily = if (pin) FontFamily.Monospace else null,
            color = GotestTheme.colors.textPrimary,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}

/** Unduh PIN Akun Anak; after a failed save, Simpan ulang and Bagikan with the file kept in memory. */
@Composable
private fun PinsPart(
    dialog: StudentsDialog.RosterDone,
    busy: Boolean,
    actions: StudentsActions,
) {
    val label = if (dialog.pinsHeld) R.string.roster_result_save_pins_again else R.string.roster_result_download_pins
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        GotestButton(
            text = stringResource(label),
            onClick = { actions.onRoster(RosterAction.DownloadPins(dialog.token)) },
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
            enabled = !busy,
        )
        if (dialog.pinsHeld) {
            GotestButton(
                text = stringResource(R.string.people_share),
                onClick = { actions.onRoster(RosterAction.SharePins) },
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
                enabled = !busy,
            )
            FieldError(stringResource(R.string.roster_result_pins_not_saved))
        } else {
            Body(stringResource(R.string.roster_result_take_pins))
        }
    }
}
