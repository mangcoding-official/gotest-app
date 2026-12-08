package com.gotest.app.feature.home.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GateProgress

/**
 * A Mitra gate left half-way on this phone (the app was closed, or the email check did not go through): after signing
 * in, Beranda offers the Data dan paket step again, or Batal to forget it.
 */
@Composable
internal fun HomeGateCard(
    gate: GateProgress,
    onContinue: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    val family = gate.type == GateKind.FAMILY
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = spacing.md) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(
                text = stringResource(R.string.home_gate_label),
                style = MaterialTheme.typography.labelSmall,
                color = GotestTheme.colors.textBrandDark,
            )
            Text(
                text =
                    when {
                        family -> stringResource(R.string.home_gate_family_title)
                        gate.label.isBlank() -> stringResource(R.string.home_gate_other_title)
                        else -> stringResource(R.string.home_gate_title, gate.label)
                    },
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
            Text(
                text = stringResource(if (family) R.string.home_gate_family_text else R.string.home_gate_text),
                style = MaterialTheme.typography.bodySmall,
                color = GotestTheme.colors.textSecondary,
            )
        }
        GotestButton(
            text = stringResource(R.string.home_gate_continue),
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth(),
        )
        GotestButton(
            text = stringResource(R.string.home_gate_cancel),
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
        )
    }
}

@Preview(showBackground = true, widthDp = 440)
@Composable
private fun HomeGateCardPreview() {
    GotestTheme {
        HomeGateCard(gate = GateProgress(GateKind.FAMILY, guest = true), onContinue = {}, onCancel = {})
    }
}
