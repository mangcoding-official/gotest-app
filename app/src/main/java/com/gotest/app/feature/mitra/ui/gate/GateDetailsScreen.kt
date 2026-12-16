package com.gotest.app.feature.mitra.ui.gate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestErrorView
import com.gotest.app.core.designsystem.component.GotestLoadingView
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.ObserveAsEvents
import com.gotest.app.feature.auth.ui.components.AuthFormCard
import com.gotest.app.feature.auth.ui.components.GateStepper
import com.gotest.app.feature.mitra.domain.GateDetails
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GateOwned
import com.gotest.app.feature.mitra.domain.GatePlan

/** Where Data dan paket leads: the Mitra made, a portal already run, Gotest, or Hubungi tim for a team kind. */
data class GateDetailsNavigation(
    val onCreated: (GateCreatedEffect) -> Unit,
    val onOpenPortal: (code: String) -> Unit,
    val onHome: () -> Unit,
    val onContactTeam: (type: String) -> Unit,
    val onBack: () -> Unit,
)

@Composable
fun GateDetailsRoute(
    navigation: GateDetailsNavigation,
    modifier: Modifier = Modifier,
    viewModel: GateDetailsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.effects, onEvent = navigation.onCreated)
    GateDetailsScreen(uiState = uiState, onEvent = viewModel::onEvent, navigation = navigation, modifier = modifier)
}

/** Gerbang Mitra, langkah Data dan paket (web Mitra/Onboarding/Details); no price is shown (DEC-185). */
@Composable
fun GateDetailsScreen(
    uiState: GateDetailsUiState,
    onEvent: (GateDetailsEvent) -> Unit,
    navigation: GateDetailsNavigation,
    modifier: Modifier = Modifier,
) {
    val words = GateWords.of(uiState.type)
    val steps = uiState.steps
    AuthFormCard(
        title = words?.let { stringResource(it.title) } ?: uiState.details?.typeLabel.orEmpty(),
        // A keluarga sees the step on the stepper below, so the subtitle says what this step is for.
        subtitle =
            if (uiState.type == GateKind.FAMILY) {
                stringResource(R.string.gate_details_family_subtitle)
            } else {
                stringResource(R.string.gate_step, steps.details, steps.total)
            },
        onBack = navigation.onBack,
        modifier = modifier,
        // The steps as circles on a line for a keluarga (design 10 December).
        pinned =
            if (uiState.type == GateKind.FAMILY) {
                { GateStepper(current = steps.details, total = steps.total) }
            } else {
                null
            },
    ) {
        val details = uiState.details
        val viaTeam = uiState.viaTeam
        when {
            uiState.isLoading -> {
                GotestLoadingView()
            }

            viaTeam != null -> {
                GateViaTeam(message = viaTeam, onContact = { navigation.onContactTeam(uiState.type) })
            }

            uiState.failed || details == null -> {
                GotestErrorView(onRetry = { onEvent(GateDetailsEvent.Retry) })
            }

            else -> {
                GateOwnedList(owned = details.owned, onOpen = navigation.onOpenPortal)
                GateDetailsBody(uiState, details, words, onEvent, navigation.onHome)
            }
        }
    }
}

@Composable
private fun GateDetailsBody(
    uiState: GateDetailsUiState,
    details: GateDetails,
    words: GateWords?,
    onEvent: (GateDetailsEvent) -> Unit,
    onHome: () -> Unit,
) {
    val refusal = details.refusal
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        if (refusal != null) {
            GateAlert(refusal.message)
            if (refusal.offersBack) {
                GotestButton(
                    text = stringResource(R.string.gate_back_to_gotest),
                    onClick = onHome,
                    modifier = Modifier.fillMaxWidth(),
                    variant = GotestButtonVariant.Plain,
                )
            }
        } else {
            GateDetailsFields(uiState = uiState, details = details, words = words, onEvent = onEvent)
            GatePlans(uiState = uiState, details = details, onPick = { onEvent(GateDetailsEvent.PlanPicked(it)) })
            GateFormMessage(uiState.problem, family = details.type == GateKind.FAMILY)
            GotestButton(
                text =
                    stringResource(
                        when {
                            uiState.isSubmitting -> R.string.auth_processing
                            details.type == GateKind.FAMILY -> R.string.gate_create_family
                            else -> R.string.gate_create
                        },
                    ),
                onClick = { onEvent(GateDetailsEvent.Submit) },
                modifier = Modifier.fillMaxWidth(),
                enabled = uiState.canSubmit,
            )
        }
    }
}

/** A kind registered through the team (422 `lewat_tim`): the server's sentence and Hubungi tim Gotest. */
@Composable
private fun GateViaTeam(
    message: String,
    onContact: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        GateNote(message)
        GotestButton(
            text = stringResource(R.string.gate_contact_title),
            onClick = onContact,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private val PreviewDetails =
    GateDetails(
        type = GateKind.FAMILY,
        typeLabel = "Mitra Keluarga",
        defaultName = "Keluarga Rina",
        owned = listOf(GateOwned("Keluarga Lama", "KLG")),
        plans = listOf(GatePlan(1, "Keluarga Kecil", 2, 2), GatePlan(2, "Keluarga Besar", 2, 10)),
        trialDays = 90,
    )

private val PreviewNavigation = GateDetailsNavigation({}, {}, {}, {}, {})

@Preview(showBackground = true, widthDp = 440, heightDp = 956)
@Composable
private fun GateDetailsScreenPreview() {
    GotestTheme {
        GateDetailsScreen(
            uiState =
                GateDetailsUiState(isLoading = false, guest = true, details = PreviewDetails, name = "Keluarga Rina"),
            onEvent = {},
            navigation = PreviewNavigation,
        )
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 956)
@Composable
private fun GateDetailsSinglePlanPreview() {
    GotestTheme {
        GateDetailsScreen(
            uiState =
                GateDetailsUiState(
                    isLoading = false,
                    details = PreviewDetails.copy(owned = emptyList(), plans = PreviewDetails.plans.take(1)),
                    name = "Keluarga Rina",
                    planId = 1,
                ),
            onEvent = {},
            navigation = PreviewNavigation,
        )
    }
}
