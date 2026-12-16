package com.gotest.app.feature.mitra.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.examDateUnset
import com.gotest.app.feature.mitra.domain.weekInFocus
import com.gotest.app.feature.mitra.domain.weeklyPractices
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.people.wibDate

/**
 * One plan of a keluarga (T-071 D7): what the child gets every week, this week's tasks, what can still be filled in,
 * then the plan's other actions and weeks.
 */
@Composable
internal fun ColumnScope.FamilyPlanContent(
    page: PlanDetailPage,
    busy: Boolean,
    spec: PlanSpec,
    actions: PlanDetailActions,
) {
    val focus = page.weekInFocus()
    val others = page.weeks.filter { it.number != focus?.number }
    FamilyPlanHead(page)
    PlanNotes(page, family = true)
    if (page.canAdd) page.gotestSuggestions.forEach { SuggestionCard(it, busy, actions.onSuggestion) }
    focus?.let { WeekCard(it, page, spec, actions) }
    if (page.editable && page.plan.examDateUnset()) CompleteLater(page, actions.onEditPlan)
    // With one main plan for every child there is nothing to choose.
    if (!page.plan.archived && page.recipients.any { !it.isPrimary }) Recipients(page, spec.words, busy, actions)
    PlanActionsRow(page, busy, actions)
    if (focus != null && others.isNotEmpty()) PortalSectionHeader(stringResource(R.string.family_plan_other_weeks))
    others.forEach { WeekCard(it, page, spec, actions) }
}

/** "Tambah tugas" to the week in focus, the one main action of the page. */
@Composable
internal fun FamilyPlanBar(
    page: PlanDetailPage,
    actions: PlanDetailActions,
    modifier: Modifier = Modifier,
) {
    if (!page.canAdd) return
    FamilyBottomBar(
        primary =
            FamilyAction(
                text = stringResource(R.string.plans_add_task),
                onClick = { actions.onTaskForm(page.weekInFocus(), null) },
            ),
        modifier = modifier,
    )
}

/** "3 Latihan per minggu", the week it is in, and the average done. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FamilyPlanHead(page: PlanDetailPage) {
    val plan = page.plan
    val practices = page.weeklyPractices()
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        Text(
            text =
                if (practices > 0) {
                    stringResource(R.string.family_plan_weekly, practices)
                } else {
                    stringResource(R.string.family_plan_weekly_none)
                },
            style = MaterialTheme.typography.titleMedium,
            color = GotestTheme.colors.textPrimary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            PlanStateChip(plan.state)
            GotestChip(text = weekText(plan), tone = GotestChipTone.White)
            plan.examTarget?.let { GotestChip(text = it, tone = GotestChipTone.White) }
        }
        Body(
            plan.completionAverage?.let { stringResource(R.string.plans_completion, it) }
                ?: stringResource(R.string.plans_nothing_due),
        )
    }
}

/** "Lengkapi nanti": the exam date, while it is still the server's 30 days. */
@Composable
private fun CompleteLater(
    page: PlanDetailPage,
    onEdit: () -> Unit,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        PortalSectionHeader(
            title = stringResource(R.string.family_plan_later),
            text = stringResource(R.string.family_plan_later_exam, wibDate(page.plan.examDate)),
        )
        PlainButton(stringResource(R.string.family_plan_later_set), onEdit)
    }
}
