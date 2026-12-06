package com.gotest.app.feature.mitra.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.people.wibDate
import com.gotest.app.feature.ruang.domain.PlanProgress
import com.gotest.app.feature.ruang.domain.PlanSuggestion
import com.gotest.app.feature.ruang.ui.tasks.HistoryList
import com.gotest.app.feature.ruang.ui.tasks.PlanProgressSummary
import com.gotest.app.feature.ruang.ui.tasks.TopicList
import com.gotest.app.feature.ruang.ui.tasks.dayDate
import com.gotest.app.feature.ruang.ui.tasks.planState
import com.gotest.app.feature.ruang.ui.tasks.weekRangeText

/** How the plan part words and draws itself: the Mitra's words, keluarga, and a write on its way. */
data class PlanPartSpec(
    val words: PortalWords,
    val family: Boolean,
    val busy: Boolean,
)

/**
 * Rencana Belajar of one student (web PlanSection): which plan is shown, its state, Jadikan rencana utama and Buka
 * rencana, the four figures, the one suggestion, the topics, and Riwayat minggu ini.
 */
@Composable
fun PlanPart(
    page: StudentProgressPage,
    progress: PlanProgress,
    spec: PlanPartSpec,
    actions: StudentProgressActions,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
        PlanHeading(page, progress, spec, actions)
        PlanProgressSummary(progress)
        progress.suggestion?.let { SuggestionCard(it, spec.busy, actions.onSuggestion) }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            PortalSectionHeader(
                title = stringResource(R.string.insight_topics),
                text = stringResource(R.string.insight_topics_note),
            )
            TopicList(progress.topics, emptyText = stringResource(R.string.insight_topics_empty))
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            PortalSectionHeader(
                title = stringResource(R.string.insight_history),
                text = weekRangeText(progress.week) ?: stringResource(R.string.insight_history_note),
            )
            val child = stringResource(R.string.insight_recorded, spec.words.student)
            val staff =
                stringResource(
                    R.string.insight_recorded,
                    stringResource(if (spec.family) R.string.insight_staff_parent else R.string.insight_staff_teacher),
                )
            HistoryList(
                history = progress.history,
                emptyText = stringResource(R.string.insight_history_empty),
                family = spec.family,
                recorded = { by -> if (by == RECORDED_CHILD) child else staff },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanHeading(
    page: StudentProgressPage,
    progress: PlanProgress,
    spec: PlanPartSpec,
    actions: StudentProgressActions,
) {
    val spacing = GotestTheme.spacing
    val chosen = page.chosenPlan ?: return
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        PortalSectionHeader(stringResource(R.string.insight_plan_title))
        if (page.plans.size > 1) {
            Body(stringResource(R.string.insight_plan_shown))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                page.plans.forEach { plan ->
                    GotestFilterPill(
                        text =
                            if (plan.isPrimary) {
                                stringResource(R.string.insight_plan_option_primary, plan.title)
                            } else {
                                plan.title
                            },
                        selected = plan.id == chosen.id,
                        onClick = { actions.onChoosePlan(plan.id) },
                    )
                }
            }
        } else {
            Text(
                text = chosen.title,
                style = MaterialTheme.typography.bodyMedium,
                color = GotestTheme.colors.textPrimary,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            val (state, tone) = planState(progress.plan.state)
            GotestChip(text = stringResource(state), tone = tone)
            GotestChip(
                text = stringResource(R.string.insight_exam_on, wibDate(progress.plan.examDate)),
                tone = GotestChipTone.White,
            )
            if (chosen.isPrimary) {
                GotestChip(
                    text = stringResource(R.string.insight_primary),
                    tone = GotestChipTone.Green,
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            if (page.canMakePrimary) {
                GotestButton(
                    text = stringResource(if (spec.busy) R.string.people_saving else R.string.insight_make_primary),
                    onClick = actions.onMakePrimary,
                    variant = GotestButtonVariant.Plain,
                    size = GotestButtonSize.Small,
                    enabled = !spec.busy,
                )
            }
            GotestButton(
                text = stringResource(R.string.insight_open_plan),
                onClick = { actions.onOpenWeb("rencana/${progress.plan.id}") },
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
            )
        }
        if (page.canMakePrimary) Body(stringResource(R.string.insight_primary_note, spec.words.student))
    }
}

/** The one suggestion for the topic that needs practice most (7.6). */
@Composable
private fun SuggestionCard(
    suggestion: PlanSuggestion,
    busy: Boolean,
    onAdd: () -> Unit,
) {
    GotestCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = GotestTheme.colors.bgBrandSoft,
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        Text(
            text = suggestion.text,
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        Body(
            if (suggestion.addsPractice) {
                stringResource(
                    R.string.insight_suggestion_gotest,
                    dayDate(suggestion.workOn),
                    dayDate(suggestion.dueOn),
                )
            } else {
                stringResource(R.string.insight_suggestion_form)
            },
        )
        GotestButton(
            text =
                stringResource(
                    when {
                        busy -> R.string.insight_suggestion_adding
                        suggestion.addsPractice -> R.string.insight_suggestion_add
                        else -> R.string.insight_suggestion_task
                    },
                ),
            onClick = onAdd,
            size = GotestButtonSize.Small,
            enabled = !busy,
        )
    }
}

private const val RECORDED_CHILD = "child"
