package com.gotest.app.feature.mitra.ui.gate

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.GateDetails
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GateOwned

/** "Anda sudah mengelola …" with Buka portal, for each Mitra this account runs (K8). */
@Composable
internal fun GateOwnedList(
    owned: List<GateOwned>,
    onOpen: (code: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (owned.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        owned.forEach { mitra ->
            GotestCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = GotestTheme.colors.bgSubtle,
                contentPadding = PaddingValues(GotestTheme.spacing.sm),
                verticalSpacing = GotestTheme.spacing.xs,
            ) {
                Text(
                    text = stringResource(R.string.gate_owned, mitra.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GotestTheme.colors.textPrimary,
                )
                GotestButton(
                    text = stringResource(R.string.gate_owned_open),
                    onClick = { onOpen(mitra.code) },
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Medium,
                )
            }
        }
    }
}

/** The Mitra's name and, for a sekolah, bimbel, or guru, its NPSN or NIB. */
@Composable
internal fun GateDetailsFields(
    uiState: GateDetailsUiState,
    details: GateDetails,
    words: GateWords?,
    onEvent: (GateDetailsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val errors = uiState.problem.fields
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        GotestTextField(
            value = uiState.name,
            onValueChange = { onEvent(GateDetailsEvent.NameChanged(it.take(NAME_MAX))) },
            label = words?.let { stringResource(it.nameLabel) },
            placeholder = words?.let { stringResource(it.placeholder) },
            // A keluarga's name is what the children see when they sign in (T-061 L3).
            supportingText =
                errors["name"] ?: stringResource(R.string.gate_details_family_hint).takeIf {
                    details.type == GateKind.FAMILY
                },
            isError = errors["name"] != null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        val registry = details.registry
        if (registry != null) {
            val error = errors[registry.field]
            GotestTextField(
                value = uiState.registry,
                onValueChange = { typed ->
                    onEvent(GateDetailsEvent.RegistryChanged(typed.filter(Char::isDigit).take(registry.digits)))
                },
                label =
                    if (registry.required) {
                        registry.label
                    } else {
                        stringResource(R.string.gate_registry_optional, registry.label)
                    },
                placeholder = stringResource(R.string.gate_registry_digits, registry.digits),
                supportingText = error,
                isError = error != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
        }
    }
}

/**
 * The plan of the masa coba, without a price: one plan is "Paket Anda" and is given by itself (Ardy, 8 Desember
 * 2026); several are cards to choose from; none says where to ask for one.
 */
@Composable
internal fun GatePlans(
    uiState: GateDetailsUiState,
    details: GateDetails,
    onPick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val plans = details.plans
    val single = plans.singleOrNull()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        when {
            single != null -> {
                GotestCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = GotestTheme.colors.bgSubtle,
                    contentPadding = PaddingValues(GotestTheme.spacing.sm),
                    verticalSpacing = GotestTheme.spacing.xxs,
                ) {
                    GateText(stringResource(R.string.gate_plan_yours))
                    Text(text = single.name, style = MaterialTheme.typography.titleSmall)
                    GateText(planSize(details.type, single))
                    details.trialDays?.let { GateText(stringResource(R.string.gate_plan_single_trial, it)) }
                }
            }

            plans.isNotEmpty() -> {
                Text(text = stringResource(R.string.gate_plan_pick), style = MaterialTheme.typography.labelLarge)
                plans.forEach { plan ->
                    GateChoiceCard(
                        title = plan.name,
                        hint = planSize(details.type, plan),
                        selected = uiState.planId == plan.id,
                        onSelect = { onPick(plan.id) },
                    )
                }
                uiState.problem.fields["plan_id"]?.let { Text(it, color = GotestTheme.colors.statusDanger) }
                details.trialDays?.let { GateText(stringResource(R.string.gate_plan_pick_trial, it)) }
            }

            else -> {
                GateNote(stringResource(noPlanText(details)))
            }
        }
    }
}

/** Where to ask for a plan when none can be tried; a keluarga is not called a Mitra (T-071 D8). */
@StringRes
private fun noPlanText(details: GateDetails): Int {
    val family = details.type == GateKind.FAMILY
    return when {
        family && details.trialUsed -> R.string.gate_family_plan_none_used
        family -> R.string.gate_family_plan_none
        details.trialUsed -> R.string.gate_plan_none_used
        else -> R.string.gate_plan_none
    }
}

private const val NAME_MAX = 255
