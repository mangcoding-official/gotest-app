package com.gotest.app.feature.mitra.ui.people

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBottomSheet
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestDialog
import com.gotest.app.core.designsystem.component.GotestIconBadgeColors
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme

/** A confirmation with the web's sentence (web ConfirmDialog); [danger] for Keluarkan, Arsipkan, and the like. */
@Composable
fun PortalConfirm(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
) {
    val colors = GotestTheme.colors
    GotestDialog(
        title = title,
        message = message,
        confirmText = confirmText,
        onConfirm = onConfirm,
        onDismissRequest = onDismiss,
        modifier = modifier,
        icon = if (danger) GotestIcons.Linear.Trash else GotestIcons.Linear.InfoCircle,
        iconColors =
            if (danger) {
                GotestIconBadgeColors(colors.statusDangerSoft, colors.statusDanger)
            } else {
                GotestIconBadgeColors(colors.bgBrandSoft, colors.iconBrand)
            },
        dismissText = stringResource(R.string.people_cancel),
    )
}

/** What a form sheet says and does: its title, the line under it, and its button. */
data class PortalFormSpec(
    val title: String,
    val submitText: String,
    val busyText: String,
    val description: String? = null,
    val submitEnabled: Boolean = true,
)

/**
 * A form of the portal as a bottom sheet (the web's modal): title, fields, then Batal and the submit button. The
 * [formError] is a refusal that names no field of the form, shown above the buttons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalFormSheet(
    spec: PortalFormSpec,
    busy: Boolean,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    formError: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = GotestTheme.spacing
    GotestBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, modifier = modifier) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .imePadding()
                    .padding(horizontal = spacing.lg)
                    .padding(bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            DialogHeading(spec.title)
            spec.description?.let { Body(it) }
            content()
            formError?.let { FieldError(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                GotestButton(
                    text = stringResource(R.string.people_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    variant = GotestButtonVariant.Plain,
                    size = GotestButtonSize.Medium,
                    enabled = !busy,
                )
                GotestButton(
                    text = if (busy) spec.busyText else spec.submitText,
                    onClick = onSubmit,
                    modifier = Modifier.weight(1f),
                    size = GotestButtonSize.Medium,
                    enabled = !busy && spec.submitEnabled,
                )
            }
        }
    }
}

/**
 * A centred card for what is shown once or must be read (a PIN, a link, a roster result). [closable] false keeps it
 * open on a tap outside or Back, so only its own buttons close it (web ModalShell).
 */
@Composable
fun PortalCardDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    closable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = closable, dismissOnClickOutside = closable),
    ) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = GotestTheme.colors.bgApp,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(GotestTheme.spacing.xl),
                verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md),
                content = content,
            )
        }
    }
}

/** A link to copy or send (web LinkCopyDialog), with Bagikan for the phone's share sheet. */
@Composable
fun PortalLinkDialog(
    title: String,
    description: String,
    url: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sharing = rememberPortalSharing()
    var copied by remember(url) { mutableStateOf(false) }
    val spacing = GotestTheme.spacing
    PortalCardDialog(onDismiss = onDismiss, modifier = modifier) {
        DialogHeading(title)
        Body(description)
        Text(
            text = url,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .border(GotestTheme.sizes.strokeThin, GotestTheme.colors.borderSubtle, MaterialTheme.shapes.small)
                    .padding(spacing.md),
            style = MaterialTheme.typography.bodySmall,
            color = GotestTheme.colors.textPrimary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            GotestButton(
                text = stringResource(if (copied) R.string.people_copied else R.string.people_copy),
                onClick = {
                    sharing.copy(url)
                    copied = true
                },
                modifier = Modifier.weight(1f),
                size = GotestButtonSize.Medium,
            )
            GotestButton(
                text = stringResource(R.string.people_share),
                onClick = { sharing.share(url) },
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
fun DialogHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        color = GotestTheme.colors.textPrimary,
    )
}

@Composable
fun Body(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = GotestTheme.colors.textSecondary,
    )
}

@Composable
fun FieldError(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = GotestTheme.colors.statusDanger,
    )
}
