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
import com.gotest.app.core.designsystem.component.GotestErrorView
import com.gotest.app.core.designsystem.component.GotestLoadingView
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.ObserveAsEvents
import com.gotest.app.feature.auth.ui.components.AuthFormCard
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GateSteps

@Composable
fun GateTypesRoute(
    onEffect: (GateTypesEffect) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GateTypesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.effects, onEvent = onEffect)
    GateTypesScreen(
        uiState = uiState,
        onPick = viewModel::pick,
        onNext = viewModel::proceed,
        onRetry = viewModel::load,
        onBack = onBack,
        modifier = modifier,
    )
}

/** Gerbang Mitra, langkah Jenis (web Mitra/Onboarding/Start). A kind set to the team goes to Hubungi tim Gotest. */
@Composable
fun GateTypesScreen(
    uiState: GateTypesUiState,
    onPick: (String) -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Jenis counts for the institutions only; a keluarga's steps start at Akun (T-061).
    val total = GateSteps.of(INSTITUTION_STEPS, guest = true).total
    AuthFormCard(
        title = stringResource(R.string.gate_types_title),
        subtitle = stringResource(R.string.gate_step, 1, total),
        onBack = onBack,
        modifier = modifier,
    ) {
        when {
            uiState.isLoading -> GotestLoadingView()
            uiState.failed -> GotestErrorView(onRetry = onRetry)
            else -> GateKinds(uiState = uiState, onPick = onPick, onNext = onNext)
        }
    }
}

/**
 * The Jenis choices as the "Lembaga & Orang Tua" tab of Daftar (T-061, design 10 December): the same view model and
 * effects as the Jenis page, without its own frame; Daftar shows "Daftarkan Mitra" and the question as its heading.
 */
@Composable
fun GateTypesPanel(
    onEffect: (GateTypesEffect) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GateTypesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.effects, onEvent = onEffect)
    Column(modifier = modifier) {
        when {
            uiState.isLoading -> {
                GotestLoadingView()
            }

            uiState.failed -> {
                GotestErrorView(onRetry = viewModel::load)
            }

            else -> {
                GateKinds(
                    uiState = uiState,
                    onPick = viewModel::pick,
                    onNext = viewModel::proceed,
                    question = false,
                )
            }
        }
    }
}

@Composable
private fun GateKinds(
    uiState: GateTypesUiState,
    onPick: (String) -> Unit,
    onNext: () -> Unit,
    question: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        if (question) GateText(stringResource(R.string.gate_types_question))
        uiState.kinds.forEach { kind ->
            val words = GateWords.of(kind.value)
            GateChoiceCard(
                title = words?.let { stringResource(it.choice) } ?: kind.label,
                hint = words?.let { stringResource(it.hint) },
                badge = if (kind.viaTeam) stringResource(R.string.gate_kind_team_badge) else null,
                selected = uiState.picked == kind.value,
                onSelect = { onPick(kind.value) },
            )
        }
        GotestButton(
            text = stringResource(R.string.gate_next),
            onClick = onNext,
            modifier = Modifier.fillMaxWidth(),
            enabled = uiState.kinds.any { it.value == uiState.picked },
        )
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 956)
@Composable
private fun GateTypesScreenPreview() {
    GotestTheme {
        GateTypesScreen(
            uiState =
                GateTypesUiState(
                    isLoading = false,
                    kinds =
                        listOf(
                            GateKind(GateKind.FAMILY, "Keluarga", GateKind.MODE_SELF),
                            GateKind("guru", "Guru les / Tutor"),
                            GateKind("sekolah", "Sekolah"),
                            GateKind("bimbel", "Bimbel"),
                        ),
                    picked = GateKind.FAMILY,
                ),
            onPick = {},
            onNext = {},
            onRetry = {},
            onBack = {},
        )
    }
}

/** Any kind other than keluarga: the Jenis step counts for it. */
private const val INSTITUTION_STEPS = "guru"
