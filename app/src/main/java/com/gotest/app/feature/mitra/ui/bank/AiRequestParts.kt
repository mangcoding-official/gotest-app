package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.AiForm
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiOptions
import com.gotest.app.feature.mitra.domain.AiPool
import com.gotest.app.feature.mitra.domain.AiSource
import com.gotest.app.feature.mitra.domain.creditText
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.plans.PlanRadioRow
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/**
 * The credit before anything is filled in (T-063 B2): the balance that pays, about how many questions it makes, and
 * when it is out, who can add more. No price and no link to where credit is bought (API-K12 = A).
 */
@Composable
internal fun AiCreditCard(
    options: AiOptions,
    settings: AiSettings,
) {
    val form = settings.form
    val pool = form.pool(options, settings.pools) ?: return
    val enough = form.enoughFor(options, pool)
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        Text(
            text = stringResource(R.string.ai_balance, pool.label, creditText(pool.balance)),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        if (enough != null && enough > 0) Body(stringResource(R.string.ai_enough_for, enough))
    }
    if (enough == 0L) NoticeBox(text = stringResource(outOfCredit(pool)), tone = NoticeTone.Danger)
}

/** "Pakai kunci sendiri" next to the credit: the Mitra's Kunci AI, for a pengelola. */
@Composable
internal fun AiOwnKeyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GotestButton(
        text = stringResource(R.string.aikey_use_own),
        onClick = onClick,
        modifier = modifier,
        variant = GotestButtonVariant.Text,
        size = GotestButtonSize.Small,
    )
}

/** Why Buat soal cannot be pressed yet, said right above it (T-063 B2, peta A-10); null when it can. */
@Composable
internal fun aiBlockReason(
    options: AiOptions,
    settings: AiSettings,
): String? {
    val form = settings.form
    val pool = form.pool(options, settings.pools)
    val enough = pool?.let { form.enoughFor(options, it) } ?: 0L
    return when {
        form.topic.isBlank() -> stringResource(R.string.ai_need_topic)
        !form.short(options, settings.pools) -> null
        enough > 0 -> stringResource(R.string.ai_short_some, enough)
        pool != null -> stringResource(outOfCredit(pool))
        else -> stringResource(R.string.ai_short)
    }
}

/** "Memakai sekitar 1 kredit." under Buat soal, for Kredit Gotest only. */
@Composable
internal fun AiCostLine(
    options: AiOptions,
    form: AiForm,
) {
    val cost = form.estimate(options)
    if (form.sourceFor(options) == AiSource.Credit && cost > 0) {
        Body(stringResource(R.string.ai_cost_about, creditText(cost)))
    }
}

/** Pengaturan lanjutan: opens and closes the less used fields (model, style, difficulty, note, check). */
@Composable
internal fun AiAdvancedToggle(
    open: Boolean,
    onToggle: () -> Unit,
) {
    GotestButton(
        text = stringResource(R.string.ai_advanced),
        onClick = onToggle,
        variant = GotestButtonVariant.Text,
        size = GotestButtonSize.Small,
        trailingIcon = if (open) GotestIcons.Linear.ArrowUp else GotestIcons.Linear.ArrowDown,
    )
}

/** Cara menunggu: told when done (in the background) or wait on this screen, each with what it means. */
@Composable
internal fun AiRunModeChoice(
    form: AiForm,
    edit: (AiForm) -> Unit,
) {
    Text(
        text = stringResource(R.string.ai_run_mode),
        style = MaterialTheme.typography.labelLarge,
        color = GotestTheme.colors.textPrimary,
    )
    PlanRadioRow(
        label = stringResource(R.string.ai_wait_background),
        selected = form.inBackground,
        onSelect = { edit(form.copy(runMode = AiGeneration.MODE_BACKGROUND)) },
    )
    if (form.inBackground) Body(stringResource(R.string.ai_run_background_note))
    PlanRadioRow(
        label = stringResource(R.string.ai_wait_here),
        selected = !form.inBackground,
        onSelect = { edit(form.copy(runMode = AiGeneration.MODE_QUICK)) },
    )
    if (!form.inBackground) Body(stringResource(R.string.ai_run_quick_note))
}

/** About how many questions the balance makes with the chosen model; null when the model has no price per question. */
internal fun AiForm.enoughFor(
    options: AiOptions,
    pool: AiPool,
): Long? {
    val per = creditModelOf(options)?.perQuestion ?: 0L
    return if (per > 0) pool.balance / per else null
}

private fun outOfCredit(pool: AiPool): Int = if (pool.type == POOL_MITRA) R.string.ai_out_mitra else R.string.ai_out_own

private const val POOL_MITRA = "mitra"
