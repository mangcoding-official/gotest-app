package com.gotest.app.feature.aikey.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestPasswordField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.aikey.domain.AiKeyCard
import com.gotest.app.feature.aikey.domain.AiKeyRow
import com.gotest.app.feature.aikey.domain.AiKeyScope
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanRadioRow
import com.gotest.app.feature.mitra.ui.settings.SettingsCard
import com.gotest.app.feature.mitra.ui.settings.SettingsHeading

/** Everything Kunci AI does. */
data class AiKeyActions(
    val frame: PortalFrameActions,
    val onChooseProvider: (String) -> Unit = {},
    val onEditSecret: (String) -> Unit = {},
    val onSave: () -> Unit = {},
    val onTest: (Long) -> Unit = {},
    val onBalance: (Long) -> Unit = {},
    val onAskDelete: (AiKeyRow) -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/** What Kunci AI shows besides the card: the form being filled in and the balances asked for. */
data class AiKeyView(
    val scope: AiKeyScope,
    val form: AiKeyForm,
    val balances: Map<Long, AiKeyBalanceState>,
)

@Composable
fun AiKeyRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiKeyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val balances by viewModel.balances.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    AiKeyScreen(
        state = state,
        view = AiKeyView(viewModel.scope, form, balances),
        actions =
            AiKeyActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onChooseProvider = viewModel::chooseProvider,
                onEditSecret = viewModel::editSecret,
                onSave = viewModel::save,
                onTest = viewModel::test,
                onBalance = viewModel::checkBalance,
                onAskDelete = { viewModel.open(AiKeyDialog.Delete(it)) },
                onConfirmDelete = viewModel::confirmDelete,
                onDismiss = { viewModel.open(null) },
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** Kunci AI: the short guide, the Mitra's use, the saved keys, then Tambah kunci. */
@Composable
fun AiKeyScreen(
    state: PortalPageState<AiKeyCard, AiKeyDialog>,
    view: AiKeyView,
    actions: AiKeyActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val subtitle = if (view.scope is AiKeyScope.Mitra) R.string.aikey_subtitle_mitra else R.string.aikey_subtitle_self
    PortalPageFrame(
        title = stringResource(R.string.aikey_title),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = stringResource(subtitle),
    ) { card ->
        if (!card.available) {
            Body(stringResource(R.string.aikey_unavailable))
            return@PortalPageFrame
        }
        if (card.guide.isNotBlank()) Body(card.guide)
        card.usage?.let { AiKeyUsageCard(it) }
        SavedKeysCard(card, state, view, actions)
        AddKeyCard(card, state, view.form, actions)
    }
    val dialog = state.dialog
    if (dialog is AiKeyDialog.Delete) {
        PortalConfirm(
            title = stringResource(R.string.aikey_delete_title),
            message = stringResource(R.string.aikey_delete_message, dialog.key.label, dialog.key.masked),
            confirmText = stringResource(R.string.aikey_delete),
            onConfirm = actions.onConfirmDelete,
            onDismiss = actions.onDismiss,
            danger = true,
        )
    }
}

@Composable
private fun SavedKeysCard(
    card: AiKeyCard,
    state: PortalPageState<AiKeyCard, AiKeyDialog>,
    view: AiKeyView,
    actions: AiKeyActions,
) {
    SettingsCard(stringResource(R.string.aikey_saved)) {
        if (card.keys.isEmpty()) Body(stringResource(R.string.aikey_empty))
        card.keys.forEach { key ->
            AiKeyItem(
                key = key,
                balance = view.balances[key.id],
                testing = state.busy && view.form.testing == key.id,
                busy = state.busy,
                actions = actions,
            )
        }
    }
}

/** Tambah kunci: the provider with how to get a key, the key (hidden by default), and Simpan. */
@Composable
private fun AddKeyCard(
    card: AiKeyCard,
    state: PortalPageState<AiKeyCard, AiKeyDialog>,
    form: AiKeyForm,
    actions: AiKeyActions,
) {
    val chosen = form.providerOf(card)
    SettingsCard(stringResource(R.string.aikey_add)) {
        SettingsHeading(stringResource(R.string.aikey_provider))
        Column {
            card.providers.forEach { provider ->
                PlanRadioRow(
                    label = provider.label,
                    selected = provider.code == chosen,
                    onSelect = { actions.onChooseProvider(provider.code) },
                )
            }
        }
        card.providers
            .firstOrNull { it.code == chosen }
            ?.guide
            ?.takeIf { it.isNotBlank() }
            ?.let { Body(it) }
        state.error("provider")?.let { FieldError(it) }
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
            val secretError = state.error("secret") ?: state.error(PortalPageState.FORM_ERROR)
            GotestPasswordField(
                value = form.secret,
                onValueChange = actions.onEditSecret,
                label = stringResource(R.string.aikey_secret),
                placeholder = stringResource(R.string.aikey_secret_placeholder),
                isError = secretError != null,
            )
            secretError?.let { FieldError(it) }
        }
        if (form.saving) Body(stringResource(R.string.aikey_saving))
        GotestButton(
            text = stringResource(R.string.aikey_save),
            onClick = actions.onSave,
            size = GotestButtonSize.Medium,
            enabled = !state.busy && chosen != null && form.secret.isNotBlank(),
        )
    }
}
