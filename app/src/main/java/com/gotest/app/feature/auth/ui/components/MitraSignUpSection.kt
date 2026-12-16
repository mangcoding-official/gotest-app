package com.gotest.app.feature.auth.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GateSteps

/** The ways into the Mitra gate from Masuk and Daftar, and Batal while a guest is in it. */
@Immutable
data class MitraGateActions(
    /** "Daftar sebagai orang tua": the gate with the keluarga kind. */
    val onParent: () -> Unit = {},
    /** "Untuk sekolah, bimbel, atau guru": the gate's Jenis step. */
    val onInstitution: () -> Unit = {},
    /** Batal on the step ribbon. */
    val onCancel: () -> Unit = {},
)

/**
 * The gate a guest is in on Masuk and Daftar (web OnboardingRibbon): [type] and [label] of the kind; a blank
 * label is the keluarga's.
 */
@Immutable
data class MitraGateRibbon(
    val type: String,
    val label: String = "",
) {
    val steps: GateSteps get() = GateSteps.of(type, guest = true)

    /** "Daftar sebagai orang tua": Daftar and Masuk speak to a parent. */
    val family: Boolean get() = type == GateKind.FAMILY

    companion object {
        /** The ribbon of a destination's `gateType` and `gateLabel`, or null outside the gate. */
        fun of(
            type: String?,
            label: String,
        ): MitraGateRibbon? = type?.let { MitraGateRibbon(it, label) }

        val Parent = MitraGateRibbon(GateKind.FAMILY)
    }
}

/**
 * Title and subtitle of Daftar: the email code step's, a parent's or an owner's account inside the gate (review R-5),
 * or the student's outside it.
 */
internal fun MitraGateRibbon?.registerHeading(codeStep: Boolean): Pair<Int, Int> =
    when {
        codeStep -> codeHeading(family = this?.family == true)
        this == null -> R.string.register_title to R.string.register_subtitle
        family -> R.string.register_parent_title to R.string.register_parent_subtitle
        else -> R.string.register_owner_title to R.string.register_owner_subtitle
    }

/** "Cek email kamu", or "Cek email Anda" for a parent. */
private fun codeHeading(family: Boolean): Pair<Int, Int> =
    if (family) {
        R.string.register_parent_code_title to R.string.register_parent_code_subtitle
    } else {
        R.string.register_code_title to R.string.register_code_subtitle
    }

/** An app [message] of Daftar for a parent ([family]), who reads "Anda" (T-071 D8); the other messages name nobody. */
@StringRes
internal fun parentMessage(
    @StringRes message: Int,
    family: Boolean,
): Int = if (family && message == R.string.auth_error_offline) R.string.parent_offline else message

/** Title and subtitle of Masuk inside the gate (review R-5); null outside it. */
internal fun MitraGateRibbon?.loginHeading(): Pair<Int, Int>? =
    when {
        this == null -> null
        family -> R.string.login_parent_title to R.string.login_parent_subtitle
        else -> R.string.login_owner_title to R.string.login_owner_subtitle
    }

/** "Mendaftarkan Mitra?" under the Masuk and Daftar forms; left out inside the gate, as on the web. */
@Composable
fun MitraSignUpSection(
    actions: MitraGateActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        Text(
            text = stringResource(R.string.auth_mitra_sign_up_title),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            color = GotestTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        GotestButton(
            text = stringResource(R.string.auth_mitra_sign_up_parent),
            onClick = actions.onParent,
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
        )
        GotestButton(
            text = stringResource(R.string.auth_mitra_sign_up_institution),
            onClick = actions.onInstitution,
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
        )
    }
}

/**
 * "Daftar keluarga · Langkah 1 dari 3" (or "Daftar Mitra Sekolah · Langkah 2 dari 3") with Batal, on Masuk and Daftar
 * while a guest is in the gate.
 */
@Composable
fun MitraGateRibbonBar(
    ribbon: MitraGateRibbon,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val steps = ribbon.steps
    if (ribbon.family) {
        // A keluarga's steps as circles on a line, with Batal (design 10 December).
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GateStepper(current = steps.account ?: 1, total = steps.total, modifier = Modifier.weight(1f))
            GotestButton(
                text = stringResource(R.string.gate_ribbon_cancel),
                onClick = onCancel,
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Medium,
            )
        }
        return
    }
    GotestCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = GotestTheme.colors.bgSubtle,
        contentPadding = PaddingValues(horizontal = GotestTheme.spacing.sm),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.gate_ribbon, ribbon.label, steps.account ?: 1, steps.total),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = GotestTheme.colors.textPrimary,
            )
            GotestButton(
                text = stringResource(R.string.gate_ribbon_cancel),
                onClick = onCancel,
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Medium,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MitraSignUpSectionPreview() {
    GotestTheme {
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
            MitraGateRibbonBar(ribbon = MitraGateRibbon.Parent, onCancel = {})
            MitraSignUpSection(actions = MitraGateActions())
        }
    }
}
