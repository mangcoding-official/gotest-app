package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestDivider
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.component.GotestIconButton
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.AiForm
import com.gotest.app.feature.mitra.domain.AiSource
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.creditText
import com.gotest.app.feature.mitra.ui.family.FamilyTarget
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.plans.PlanPills
import com.gotest.app.feature.mitra.ui.plans.SelectOption

/** Nothing can be asked for: no key and no Kredit Gotest here, or no credit left. */
private fun AiWorkPage.heldBack(view: AiView): Boolean =
    ai.closed || view.settings.form.outOfCredit(ai, view.settings.pools)

/**
 * The request of a keluarga (T-071 D5): who it is for, how many and which form as small choices, examples to tap, and
 * Pengaturan lanjutan with the way of waiting, closed. The request itself is typed in [FamilyAiComposer].
 */
@Composable
internal fun ColumnScope.FamilyAiRequest(
    page: AiWorkPage,
    view: AiView,
    children: List<FamilyChild>,
    actions: AiActions,
) {
    if (page.heldBack(view)) {
        FamilyAiOtherWays(page, view, actions)
        return
    }
    val form = view.settings.form
    val edit = { next: AiForm -> actions.onSettings { it.copy(form = next) } }
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.lg) {
        FamilyTarget(children)
        val max = maxOf(1, minOf(page.ai.maxPerRequest, page.remainingSlots))
        PlanPills(
            label = stringResource(R.string.family_ai_count),
            options =
                AiForm.countChoices(max, form.countValue).map { count ->
                    SelectOption(count.toString(), stringResource(R.string.content_questions, count))
                },
            selected = form.countValue.toString(),
            onSelect = { edit(form.copy(count = it)) },
        )
        PlanPills(
            label = stringResource(R.string.ai_type),
            options = page.ai.typeChoices().map { SelectOption(it.first, it.second) },
            selected = form.type,
            onSelect = { edit(form.copy(type = it)) },
        )
    }
    FamilyAiExamples { example -> edit(form.copy(topic = example)) }
    FoldCard(
        title = stringResource(R.string.ai_advanced),
        summary = stringResource(if (form.inBackground) R.string.ai_wait_background else R.string.ai_wait_here),
    ) {
        AiAdvancedFields(page, view, actions)
        AiRunModeChoice(form, edit)
    }
    FamilyAiCredit(page, view, actions)
    if (page.ai.remainingToday < form.countValue) {
        Body(stringResource(R.string.ai_today, page.ai.remainingToday))
    }
    Body(stringResource(R.string.family_ai_intro))
    AiRequestNotices(page, view, actions)
}

/** "Contoh permintaan": a tap puts one in the field, to send as it is or change. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FamilyAiExamples(onPick: (String) -> Unit) {
    val examples =
        listOf(
            stringResource(R.string.family_ai_example_one),
            stringResource(R.string.family_ai_example_two),
            stringResource(R.string.family_ai_example_three),
        )
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        Text(
            text = stringResource(R.string.family_ai_examples),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textPrimary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
        ) {
            examples.forEach { GotestFilterPill(text = it, selected = false, onClick = { onPick(it) }) }
        }
    }
}

/** The credit that pays and about what the request takes (no price, API-K12), and "Pakai kunci sendiri". */
@Composable
private fun FamilyAiCredit(
    page: AiWorkPage,
    view: AiView,
    actions: AiActions,
) {
    val form = view.settings.form
    val pool = form.pool(page.ai, view.settings.pools)
    Column {
        if (form.sourceFor(page.ai) == AiSource.Credit && pool != null) {
            Body(stringResource(R.string.family_ai_credit, creditText(pool.balance)))
            AiCostLine(page.ai, form)
        }
        if (view.manager) AiOwnKeyButton(actions.onOpenAiKeys)
    }
}

/**
 * "Kredit AI habis", or no AI here yet: the ways to give a Latihan without it, and one's own key. No way to buy credit
 * and no price (API-K12 = A).
 */
@Composable
private fun FamilyAiOtherWays(
    page: AiWorkPage,
    view: AiView,
    actions: AiActions,
) {
    GotestCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(if (page.ai.closed) R.string.family_ai_closed else R.string.family_ai_out),
            style = MaterialTheme.typography.titleMedium,
            color = GotestTheme.colors.textPrimary,
        )
        Body(stringResource(R.string.family_ai_other_ways))
        GotestButton(
            text = stringResource(R.string.family_practice_way_gotest),
            onClick = actions.onGiveGotest,
            modifier = Modifier.fillMaxWidth(),
            size = GotestButtonSize.Medium,
        )
        GotestButton(
            text = stringResource(R.string.family_practice_way_write),
            onClick = actions.onWrite,
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
        )
    }
    if (view.manager) AiOwnKeyButton(actions.onOpenAiKeys)
}

/** The field to ask with, at the bottom like a message, and its send button; off while nothing can be asked for. */
@Composable
internal fun FamilyAiComposer(
    page: AiWorkPage,
    view: AiView,
    busy: Boolean,
    actions: AiActions,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    val form = view.settings.form
    val open = !page.heldBack(view)
    val waits = busy || page.runningInBackground != null
    Column(modifier = modifier.fillMaxWidth().background(GotestTheme.colors.bgApp)) {
        GotestDivider()
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            if (open && !waits) familyBlockReason(page, view)?.let { FieldError(it) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                GotestTextField(
                    value = form.topic,
                    onValueChange = { typed ->
                        actions.onSettings { it.copy(form = form.copy(topic = typed.take(TOPIC_MAX))) }
                    },
                    modifier = Modifier.weight(1f),
                    placeholder = stringResource(R.string.ai_ask),
                    enabled = open,
                    singleLine = false,
                )
                GotestIconButton(
                    icon = GotestIcons.Bold.Send,
                    contentDescription = stringResource(R.string.ai_generate),
                    onClick = { actions.onGenerate(null) },
                    enabled = open && !waits && form.ready(page.ai, view.settings.pools),
                )
            }
        }
    }
}

/** Why the request cannot be sent though there is AI here: the credit covers fewer questions, or only a key is left. */
@Composable
private fun familyBlockReason(
    page: AiWorkPage,
    view: AiView,
): String? {
    val form = view.settings.form
    val pools = view.settings.pools
    val enough = form.pool(page.ai, pools)?.let { form.enoughFor(page.ai, it) } ?: 0L
    return when {
        !form.short(page.ai, pools) -> null
        enough > 0 -> stringResource(R.string.ai_short_some, enough)
        page.ai.keys.isNotEmpty() -> stringResource(R.string.family_ai_use_key)
        else -> stringResource(R.string.ai_short)
    }
}
