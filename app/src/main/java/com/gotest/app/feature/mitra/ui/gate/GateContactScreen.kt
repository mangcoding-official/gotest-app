package com.gotest.app.feature.mitra.ui.gate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.auth.ui.components.AuthFormCard

@Composable
fun GateContactRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GateContactViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    GateContactScreen(
        uiState = uiState,
        onChange = viewModel::onChange,
        onSubmit = viewModel::submit,
        onChat = { number -> uriHandler.openUri("https://wa.me/$number") },
        onDone = onDone,
        onBack = onBack,
        modifier = modifier,
    )
}

/** Hubungi tim Gotest (web Mitra/Onboarding/Contact): sekolah, bimbel, or guru ask the team to set one up. */
@Composable
fun GateContactScreen(
    uiState: GateContactUiState,
    onChange: (ContactField, String) -> Unit,
    onSubmit: () -> Unit,
    onChat: (number: String) -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sent = uiState.sent
    AuthFormCard(
        title = stringResource(R.string.gate_contact_title),
        subtitle = stringResource(R.string.gate_contact_subtitle),
        onBack = if (sent != null) onDone else onBack,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
            if (sent != null) {
                GateNote(sent)
            } else {
                ContactFields(uiState = uiState, onChange = onChange)
                GateFormMessage(uiState.problem)
                GotestButton(
                    text =
                        stringResource(
                            if (uiState.isSubmitting) R.string.auth_processing else R.string.gate_contact_send,
                        ),
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.isSubmitting,
                )
            }
            uiState.teamWhatsapp?.let { number ->
                GotestButton(
                    text = stringResource(R.string.gate_contact_chat),
                    onClick = { onChat(number) },
                    modifier = Modifier.fillMaxWidth(),
                    variant = GotestButtonVariant.Plain,
                )
            }
            if (sent != null) {
                GotestButton(
                    text = stringResource(R.string.gate_contact_done),
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth(),
                    variant = GotestButtonVariant.Text,
                )
            }
        }
    }
}

@Composable
private fun ContactFields(
    uiState: GateContactUiState,
    onChange: (ContactField, String) -> Unit,
) {
    val registry = uiState.registry
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        ContactInput(uiState, ContactField.Organization, stringResource(R.string.gate_contact_organization), onChange)
        if (registry != null) {
            ContactInput(
                uiState = uiState,
                field = ContactField.Registry,
                label = stringResource(R.string.gate_registry_optional, registry.label),
                onChange = { field, value -> onChange(field, value.filter(Char::isDigit).take(registry.digits)) },
                placeholder = stringResource(R.string.gate_registry_digits, registry.digits),
                keyboardType = KeyboardType.Number,
            )
        }
        ContactInput(uiState, ContactField.Contact, stringResource(R.string.gate_contact_name), onChange)
        ContactInput(
            uiState = uiState,
            field = ContactField.WhatsApp,
            label = stringResource(R.string.gate_contact_whatsapp),
            onChange = { field, value -> onChange(field, value.take(WHATSAPP_MAX)) },
            placeholder = stringResource(R.string.gate_contact_whatsapp_placeholder),
            keyboardType = KeyboardType.Phone,
        )
        ContactInput(
            uiState = uiState,
            field = ContactField.Email,
            label = stringResource(R.string.gate_contact_email),
            onChange = onChange,
            keyboardType = KeyboardType.Email,
        )
        ContactInput(
            uiState = uiState,
            field = ContactField.Students,
            label = stringResource(R.string.gate_contact_students),
            onChange = { field, value -> onChange(field, value.filter(Char::isDigit).take(STUDENTS_MAX)) },
            keyboardType = KeyboardType.Number,
        )
        ContactInput(
            uiState = uiState,
            field = ContactField.Message,
            label = stringResource(R.string.gate_contact_message),
            onChange = { field, value -> onChange(field, value.take(MESSAGE_MAX)) },
            singleLine = false,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun ContactInput(
    uiState: GateContactUiState,
    field: ContactField,
    label: String,
    onChange: (ContactField, String) -> Unit,
    placeholder: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
) {
    val error = uiState.error(field)
    GotestTextField(
        value = uiState.value(field),
        onValueChange = { onChange(field, it) },
        label = label,
        placeholder = placeholder,
        supportingText = error,
        isError = error != null,
        singleLine = singleLine,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
            ),
    )
}

private const val WHATSAPP_MAX = 30
private const val STUDENTS_MAX = 6
private const val MESSAGE_MAX = 1000

@Preview(showBackground = true, widthDp = 440, heightDp = 1200)
@Composable
private fun GateContactScreenPreview() {
    GotestTheme {
        GateContactScreen(
            uiState =
                GateContactUiState(
                    type = "sekolah",
                    teamWhatsapp = "6281234567890",
                    problem = GateProblem(fields = mapOf("whatsapp" to "Isi nomor WhatsApp.")),
                ),
            onChange = { _, _ -> },
            onSubmit = {},
            onChat = {},
            onDone = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 956)
@Composable
private fun GateContactSentPreview() {
    GotestTheme {
        GateContactScreen(
            uiState =
                GateContactUiState(
                    type = "sekolah",
                    teamWhatsapp = "6281234567890",
                    sent = "Terima kasih. Tim Gotest akan menghubungi Anda lewat WhatsApp.",
                ),
            onChange = { _, _ -> },
            onSubmit = {},
            onChat = {},
            onDone = {},
            onBack = {},
        )
    }
}
