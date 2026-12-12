package com.gotest.app.feature.aikey.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.aikey.domain.AiKeyRow
import com.gotest.app.feature.aikey.domain.AiKeyUsage
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.wibDate
import com.gotest.app.feature.mitra.ui.settings.SettingsCard
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** One saved key: its name and last characters, its state, when it was tested, and what can be done with it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiKeyItem(
    key: AiKeyRow,
    balance: AiKeyBalanceState?,
    testing: Boolean,
    busy: Boolean,
    actions: AiKeyActions,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = "${key.label} ${key.masked}",
            style = MaterialTheme.typography.bodyMedium,
            color = GotestTheme.colors.textPrimary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            if (key.primary) GotestChip(text = stringResource(R.string.aikey_primary), tone = GotestChipTone.Violet)
            if (key.active) {
                GotestChip(text = stringResource(R.string.aikey_active), tone = GotestChipTone.Green)
            } else {
                GotestChip(text = stringResource(R.string.aikey_inactive), tone = GotestChipTone.Grey)
            }
            if (!key.allowed) GotestChip(text = stringResource(R.string.aikey_not_allowed), tone = GotestChipTone.Red)
        }
        Body(
            key.testedAt?.let { stringResource(R.string.aikey_tested, wibDate(it)) }
                ?: stringResource(R.string.aikey_not_tested),
        )
        balance?.let { AiKeyBalanceLine(it) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            KeyAction(
                text = stringResource(if (testing) R.string.aikey_testing else R.string.aikey_retest),
                enabled = !busy,
                onClick = { actions.onTest(key.id) },
            )
            if (key.hasBalance) {
                KeyAction(
                    text = stringResource(R.string.aikey_balance),
                    enabled = balance != AiKeyBalanceState.Loading,
                    onClick = { actions.onBalance(key.id) },
                )
            }
            KeyAction(
                text = stringResource(R.string.aikey_delete),
                enabled = !busy,
                onClick = { actions.onAskDelete(key) },
            )
        }
    }
}

@Composable
private fun KeyAction(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    GotestButton(
        text = text,
        onClick = onClick,
        variant = GotestButtonVariant.Text,
        size = GotestButtonSize.Small,
        enabled = enabled,
    )
}

@Composable
private fun AiKeyBalanceLine(state: AiKeyBalanceState) {
    when (state) {
        AiKeyBalanceState.Loading -> {
            Body(stringResource(R.string.aikey_balance_checking))
        }

        is AiKeyBalanceState.Shown -> {
            val remaining = state.balance.remaining
            Body(
                if (remaining == null) {
                    stringResource(R.string.aikey_balance_unknown)
                } else {
                    stringResource(R.string.aikey_balance_left, dollars(remaining))
                },
            )
        }

        is AiKeyBalanceState.Failed -> {
            FieldError(state.message ?: stringResource(R.string.aikey_balance_failed))
        }
    }
}

/** The Mitra's last 30 days: questions made and requests. */
@Composable
internal fun AiKeyUsageCard(
    usage: AiKeyUsage,
    modifier: Modifier = Modifier,
) {
    SettingsCard(stringResource(R.string.aikey_usage), modifier) {
        Body(stringResource(R.string.aikey_usage_produced, GotestFormat.number(usage.produced)))
        Body(stringResource(R.string.aikey_usage_requests, GotestFormat.number(usage.generations)))
    }
}

/** "US$16,50": providers bill keys in US dollars. */
internal fun dollars(value: Double): String =
    NumberFormat
        .getCurrencyInstance(Locale.forLanguageTag("id-ID"))
        .apply { currency = Currency.getInstance("USD") }
        .format(value)
