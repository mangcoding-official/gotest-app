package com.gotest.app.feature.mitra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestProgressBar
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.domain.ChildPlan
import com.gotest.app.feature.mitra.domain.FamilyChildRow
import com.gotest.app.feature.ruang.ui.components.formatGrade
import com.gotest.app.feature.ruang.ui.tasks.topicColor
import com.gotest.app.feature.ruang.ui.tasks.weekStatus

/**
 * One child on a keluarga's Beranda (web FamilyChildCard, T-108 / DEC-194): the target and this week with a plan,
 * activity and subjects without one, or a first-Latihan nudge for a child who never practiced; then Lihat perkembangan
 * and the next step.
 */
@Composable
fun FamilyChildCard(
    child: FamilyChildRow,
    practiceOpen: Boolean,
    onOpenPage: (path: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val plan = child.plan
    GotestCard(modifier = modifier.fillMaxWidth()) {
        ChildHeader(child)
        when {
            plan != null -> PlanBody(child, plan)
            child.practiced -> NoPlanBody(child)
            else -> Secondary(stringResource(R.string.family_child_not_started, child.name))
        }
        HorizontalDivider(color = GotestTheme.colors.borderSubtle)
        GotestButton(
            text = stringResource(R.string.family_results_open, child.name),
            onClick = { onOpenPage(progressPath(child.userId)) },
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
        )
        childAction(child, practiceOpen)?.let { action ->
            GotestButton(
                text = action.label.resolve(),
                onClick = { onOpenPage(action.path) },
                modifier = Modifier.fillMaxWidth(),
                size = GotestButtonSize.Medium,
            )
        }
    }
}

@Composable
private fun ChildHeader(child: FamilyChildRow) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xxs)) {
        val level = child.educationLevelLabel
        Text(
            text = if (level != null) stringResource(R.string.family_child_level, child.name, level) else child.name,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = GotestTheme.colors.textPrimary,
        )
        val seen = child.lastSeenAt?.let(::lastActive)
        Text(
            text =
                if (seen != null) {
                    stringResource(R.string.family_child_last_active, seen.resolve())
                } else {
                    stringResource(R.string.family_child_never)
                },
            style = MaterialTheme.typography.labelSmall,
            color = GotestTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun PlanBody(
    child: FamilyChildRow,
    plan: ChildPlan,
) = Parts {
    Part(stringResource(R.string.family_child_target)) {
        Figure(targetText(plan).resolve())
        Secondary(stringResource(R.string.family_child_plan_line, plan.title, daysLeftText(plan.daysLeft).resolve()))
        val (label, tone) = weekStatus(plan.weekStatus)
        GotestChip(text = stringResource(label), tone = tone)
        plan.percentDone?.let { percent ->
            Secondary(stringResource(R.string.family_child_plan_done, formatGrade(percent)))
            GotestProgressBar(
                progress = (percent / PERCENT).toFloat(),
                modifier = Modifier.fillMaxWidth(),
                color = GotestTheme.colors.statusSuccess,
                trackColor = GotestTheme.colors.bgSubtle,
            )
        }
    }
    WeekPart(child, weekTasksText(plan))
    Part(stringResource(R.string.family_child_topics)) {
        if (plan.topics.isEmpty()) {
            Secondary(stringResource(R.string.family_child_topics_empty))
        } else {
            Chips(
                plan.topics.map { topic ->
                    val (label, tone) = topicColor(topic.color)
                    stringResource(R.string.family_child_topic, topic.name, stringResource(label)) to tone
                },
            )
        }
    }
}

@Composable
private fun NoPlanBody(child: FamilyChildRow) =
    Parts {
        Part(stringResource(R.string.family_child_target)) {
            Figure(stringResource(R.string.family_child_no_target))
            Secondary(stringResource(R.string.family_child_no_target_text, child.name))
        }
        WeekPart(child, null)
        Part(stringResource(R.string.family_child_subjects)) {
            if (child.subjects.isEmpty()) {
                Secondary(stringResource(R.string.family_child_subjects_empty))
            } else {
                Chips(
                    child.subjects.map { subject ->
                        val tone = topicColor(subjectColor(subject.percent)).second
                        stringResource(R.string.family_child_subject, subject.name, formatGrade(subject.percent)) to
                            tone
                    },
                )
            }
        }
    }

/** "Minggu ini": active days, this week's tasks with a plan, and the last attempt. */
@Composable
private fun WeekPart(
    child: FamilyChildRow,
    tasks: ChildText?,
) {
    val counts = child.lastAttempt?.let { attempt -> attempt.counts()?.let { attempt.practiceName to it } }
    // A server before T-108 sends none of these: the part is left out rather than showing "Aktif 0 dari 7 hari".
    if (child.activeDays7 == null && tasks == null && counts == null) return
    Part(stringResource(R.string.family_child_week)) {
        child.activeDays7?.let { Figure(stringResource(R.string.family_child_active_days, it)) }
        tasks?.let { Secondary(it.resolve()) }
        counts?.let { (name, c) ->
            Secondary(stringResource(R.string.family_child_last_attempt, name, c.correct, c.wrong, c.empty))
        }
    }
}

@Composable
private fun Parts(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md),
    ) {
        content()
    }
}

@Composable
private fun Part(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = GotestTheme.colors.textSecondary)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(chips: List<Pair<String, GotestChipTone>>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
    ) {
        chips.forEach { (text, tone) -> GotestChip(text = text, tone = tone) }
    }
}

@Composable
private fun Figure(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, color = GotestTheme.colors.textPrimary)
}

@Composable
private fun Secondary(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = GotestTheme.colors.textSecondary)
}

@Composable
internal fun ChildText.resolve(): String =
    when (args.size) {
        0 -> stringResource(id)
        1 -> stringResource(id, args[0])
        else -> stringResource(id, args[0], args[1])
    }

@Composable
private fun LastActive.resolve(): String =
    when (this) {
        LastActive.Today -> stringResource(R.string.family_child_today)
        LastActive.Yesterday -> stringResource(R.string.family_child_yesterday)
        is LastActive.DaysAgo -> stringResource(R.string.family_child_days_ago, days)
        is LastActive.On -> GotestFormat.mediumDate(date)
    }

private const val PERCENT = 100.0
