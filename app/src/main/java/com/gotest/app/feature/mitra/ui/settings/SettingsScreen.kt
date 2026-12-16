package com.gotest.app.feature.mitra.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PartnerRegistry
import com.gotest.app.feature.mitra.domain.SettingsPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords

/** Where Pengaturan leads: back, Siswa for Premium siswa, and Bantuan. */
data class SettingsNavigation(
    val onBack: () -> Unit,
    val onOpenStudents: () -> Unit,
    val onOpenHelp: () -> Unit,
    val onOpenAiKeys: () -> Unit = {},
)

/** Everything Pengaturan can do. */
data class SettingsActions(
    val frame: PortalFrameActions,
    val onOpen: (SettingsDialog?) -> Unit = {},
    val onRegistryEdited: () -> Unit = {},
    val onSaveRegistry: (String) -> Unit = {},
    val onRequestPlan: (planId: Long, note: String) -> Unit = { _, _ -> },
    val onOpenStudents: () -> Unit = {},
    val onOpenHelp: () -> Unit = {},
    val onOpenAiKeys: () -> Unit = {},
)

@Composable
fun SettingsRoute(
    navigation: SettingsNavigation,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val registrySaved by viewModel.registrySaved.collectAsStateWithLifecycle()
    val aiKeysOpen by viewModel.aiKeysOpen.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    SettingsScreen(
        state = state,
        words = portalWords(viewModel.family),
        registrySaved = registrySaved,
        aiKeysOpen = aiKeysOpen,
        actions =
            SettingsActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onOpen = viewModel::open,
                onRegistryEdited = viewModel::registryEdited,
                onSaveRegistry = viewModel::saveRegistry,
                onRequestPlan = viewModel::requestPlan,
                onOpenStudents = navigation.onOpenStudents,
                onOpenHelp = navigation.onOpenHelp,
                onOpenAiKeys = navigation.onOpenAiKeys,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * Pengaturan in one column: Profil Mitra, then Paket (the web's two cards). A keluarga reads "Keluarga", "Paket", and
 * "Kunci AI", each with one sentence (T-071 D11).
 */
@Composable
fun SettingsScreen(
    state: PortalPageState<SettingsPage, SettingsDialog>,
    words: PortalWords,
    registrySaved: Boolean,
    aiKeysOpen: Boolean,
    actions: SettingsActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_settings),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = stringResource(words.pick(R.string.settings_family_subtitle, R.string.settings_subtitle)),
    ) { page ->
        ProfileCard(page, words, state, registrySaved, actions)
        PlanCard(page, words, actions)
        if (aiKeysOpen) AiKeysCard(words, actions.onOpenAiKeys)
    }
    val page = state.page ?: return
    when (state.dialog) {
        SettingsDialog.RequestPlan -> {
            PlanRequestSheet(page, words, state, actions)
        }

        SettingsDialog.RequestSent -> {
            PlanRequestSent(actions)
        }

        null -> {}
    }
}

@Composable
private fun ProfileCard(
    page: SettingsPage,
    words: PortalWords,
    state: PortalPageState<SettingsPage, SettingsDialog>,
    registrySaved: Boolean,
    actions: SettingsActions,
) {
    SettingsCard(stringResource(words.pick(R.string.settings_family_profile, R.string.settings_profile))) {
        if (words.family) Body(stringResource(R.string.settings_family_profile_text))
        SettingsItem(stringResource(R.string.settings_name), page.organization.name)
        SettingsItem(stringResource(R.string.settings_code), page.organization.code)
        SettingsItem(stringResource(R.string.settings_type), page.typeLabel)
        page.registry?.let { registry ->
            RegistryForm(registry, state.busy, state.error(registry.field), registrySaved, actions)
        }
        SettingsHeading(stringResource(words.pick(R.string.settings_family_managers, R.string.settings_managers)))
        page.managers.forEach { manager ->
            Column {
                Text(
                    text = manager.name.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GotestTheme.colors.textPrimary,
                )
                manager.email?.let { Body(it) }
            }
        }
    }
}

/** NPSN or NIB: digits only, as many as the kind of Mitra has; Simpan once it changed (web RegistryForm). */
@Composable
private fun RegistryForm(
    registry: PartnerRegistry,
    busy: Boolean,
    error: String?,
    saved: Boolean,
    actions: SettingsActions,
) {
    var value by rememberSaveable(registry.value) { mutableStateOf(registry.value.orEmpty()) }
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GotestTextField(
                value = value,
                onValueChange = { typed ->
                    value = typed.filter(Char::isDigit).take(registry.digits)
                    actions.onRegistryEdited()
                },
                modifier = Modifier.weight(1f),
                label =
                    if (registry.required) {
                        registry.label
                    } else {
                        stringResource(R.string.settings_registry_optional, registry.label)
                    },
                placeholder = stringResource(R.string.settings_registry_digits, registry.digits),
                isError = error != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            )
            GotestButton(
                text = stringResource(R.string.people_save),
                onClick = { actions.onSaveRegistry(value) },
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
                enabled = !busy && value != registry.value.orEmpty(),
            )
        }
        error?.let { FieldError(it) }
        if (saved) Body(stringResource(R.string.settings_registry_saved))
    }
}

/** Kunci AI of the Mitra: the keys its pengelola save for Buat dengan AI. */
@Composable
private fun AiKeysCard(
    words: PortalWords,
    onOpen: () -> Unit,
) {
    SettingsCard(stringResource(R.string.aikey_title)) {
        Body(stringResource(words.pick(R.string.settings_family_ai_text, R.string.aikey_subtitle_mitra)))
        GotestButton(
            text = stringResource(R.string.aikey_open),
            onClick = onOpen,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
        )
    }
}

@Composable
internal fun SettingsCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = GotestTheme.colors.textPrimary)
        content()
    }
}

/** One labelled value of a card (the web's `dt` and `dd`). */
@Composable
internal fun SettingsItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Body(label)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = GotestTheme.colors.textPrimary)
    }
}

@Composable
internal fun SettingsHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge,
        color = GotestTheme.colors.textSecondary,
    )
}
