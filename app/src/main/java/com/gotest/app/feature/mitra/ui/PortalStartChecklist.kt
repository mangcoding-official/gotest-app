package com.gotest.app.feature.mitra.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestProgressBar
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PracticeStepText
import com.gotest.app.feature.mitra.domain.StartChecklist
import com.gotest.app.feature.mitra.domain.StartGuide
import com.gotest.app.feature.mitra.domain.StartStep
import com.gotest.app.feature.mitra.domain.StartStepKey

/** "Mulai dari sini" (web StartChecklist): the steps, or the one button that shows them again. */
@Composable
fun PortalStartChecklist(
    checklist: StartChecklist,
    words: PortalWords,
    hidden: Boolean,
    onHiddenChange: (Boolean) -> Unit,
    onOpenPage: (path: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = checklist.steps.size
    if (hidden) {
        GotestButton(
            text = stringResource(R.string.portal_start_show, checklist.doneCount, total),
            onClick = { onHiddenChange(false) },
            modifier = modifier,
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
        return
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        GotestCard(modifier = Modifier.fillMaxWidth()) {
            ChecklistHeader(done = checklist.doneCount, total = total, onHide = { onHiddenChange(true) })
            GotestProgressBar(
                progress = checklist.doneCount.toFloat() / total,
                modifier = Modifier.fillMaxWidth(),
                color = GotestTheme.colors.statusSuccess,
            )
            checklist.steps.forEachIndexed { index, step ->
                if (index > 0) HorizontalDivider(color = GotestTheme.colors.borderSubtle)
                StepRow(
                    number = index + 1,
                    step = step,
                    words = words,
                    isNext = step == checklist.next,
                    onOpenPage = onOpenPage,
                )
            }
        }
        checklist.guide?.let { guide -> GuideLink(guide = guide, onOpenPage = onOpenPage) }
    }
}

@Composable
private fun ChecklistHeader(
    done: Int,
    total: Int,
    onHide: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.portal_start_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = GotestTheme.colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.portal_start_progress, done, total),
                style = MaterialTheme.typography.bodySmall,
                color = GotestTheme.colors.textSecondary,
            )
        }
        GotestButton(
            text = stringResource(R.string.portal_start_hide),
            onClick = onHide,
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
    }
}

@Composable
private fun StepRow(
    number: Int,
    step: StartStep,
    words: PortalWords,
    isNext: Boolean,
    onOpenPage: (String) -> Unit,
) {
    val spacing = GotestTheme.spacing
    val title = stepTitle(step, words)
    Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
        StepMark(number = number, done = step.done)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            val status =
                stringResource(if (step.done) R.string.portal_start_done_cd else R.string.portal_start_open_cd, title)
            Text(
                text = title,
                modifier = Modifier.clearAndSetSemantics { contentDescription = status },
                style = MaterialTheme.typography.titleSmall,
                color = if (step.done) GotestTheme.colors.textSecondary else GotestTheme.colors.textPrimary,
            )
            if (step.done) {
                Text(
                    text = stringResource(R.string.portal_start_done, stepDoneText(step, words)),
                    style = MaterialTheme.typography.bodySmall,
                    color = GotestTheme.colors.statusSuccess,
                )
            } else {
                Text(
                    text = stepText(step, words),
                    style = MaterialTheme.typography.bodySmall,
                    color = GotestTheme.colors.textSecondary,
                )
                step.webPath?.let { path ->
                    GotestButton(
                        text =
                            if (step.practiceText == PracticeStepText.Family) {
                                stringResource(R.string.portal_step_practice_action_family)
                            } else {
                                stepAction(step.key)
                            },
                        onClick = { onOpenPage(path) },
                        variant = if (isNext) GotestButtonVariant.Filled else GotestButtonVariant.Plain,
                        size = GotestButtonSize.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepMark(
    number: Int,
    done: Boolean,
) {
    val colors = GotestTheme.colors
    val shape = GotestTheme.shapes.full
    val markModifier =
        Modifier
            .size(GotestTheme.sizes.iconLg)
            .clearAndSetSemantics { }
    if (done) {
        Icon(
            painter = painterResource(GotestIcons.Bold.TickCircle),
            contentDescription = null,
            modifier = markModifier,
            tint = colors.statusSuccess,
        )
    } else {
        Box(
            modifier = markModifier.border(GotestTheme.sizes.strokeThin, colors.borderStrong, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = number.toString(), style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        }
    }
}

@Composable
private fun GuideLink(
    guide: StartGuide,
    onOpenPage: (String) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = GotestTheme.spacing.xs)) {
        Text(
            text = stringResource(R.string.portal_guide_lead),
            style = MaterialTheme.typography.bodySmall,
            color = GotestTheme.colors.textSecondary,
        )
        val label =
            stringResource(
                when (guide) {
                    StartGuide.Bank -> R.string.portal_guide_bank
                    StartGuide.Practice -> R.string.portal_guide_practice
                },
            )
        GotestButton(
            text = stringResource(R.string.portal_guide_open, label),
            onClick = { onOpenPage("panduan#${guide.anchor}") },
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
    }
}

@Composable
private fun stepTitle(
    step: StartStep,
    words: PortalWords,
): String =
    when (step.key) {
        StartStepKey.Classes -> {
            stringResource(R.string.portal_step_classes_title)
        }

        StartStepKey.Questions -> {
            stringResource(R.string.portal_step_questions_title)
        }

        StartStepKey.Practice -> {
            val title =
                if (step.forOwnClass) R.string.portal_step_practice_title_class else R.string.portal_step_practice_title
            stringResource(title)
        }

        StartStepKey.Children -> {
            stringResource(R.string.portal_step_children_title)
        }

        StartStepKey.Students -> {
            stringResource(R.string.portal_step_students_title, words.student)
        }

        StartStepKey.Results -> {
            stringResource(R.string.portal_step_results_title)
        }
    }

@Composable
private fun stepText(
    step: StartStep,
    words: PortalWords,
): String =
    when (step.key) {
        StartStepKey.Classes -> stringResource(R.string.portal_step_classes_text, words.studentCap)
        StartStepKey.Questions -> stringResource(R.string.portal_step_questions_text)
        StartStepKey.Practice -> practiceText(step, words)
        StartStepKey.Children -> stringResource(R.string.portal_step_children_text)
        StartStepKey.Students -> stringResource(R.string.portal_step_students_text)
        StartStepKey.Results -> stringResource(R.string.portal_step_results_text)
    }

@Composable
private fun practiceText(
    step: StartStep,
    words: PortalWords,
): String {
    val source =
        stringResource(
            if (step.fromBank) R.string.portal_step_practice_from_bank else R.string.portal_step_practice_from_topics,
        )
    return when (step.practiceText) {
        PracticeStepText.Waiting -> stringResource(R.string.portal_step_practice_waiting)
        PracticeStepText.ManagerSchool -> stringResource(R.string.portal_step_practice_school, source, words.student)
        PracticeStepText.Family -> stringResource(R.string.portal_step_practice_family, source, words.student)
        PracticeStepText.Teacher, null -> stringResource(R.string.portal_step_practice_teacher, source)
    }
}

@Composable
private fun stepDoneText(
    step: StartStep,
    words: PortalWords,
): String =
    when (step.key) {
        StartStepKey.Classes -> stringResource(R.string.portal_step_classes_done, step.count)
        StartStepKey.Questions -> stringResource(R.string.portal_step_questions_done, step.count)
        StartStepKey.Practice -> stringResource(R.string.portal_step_practice_done, step.count)
        StartStepKey.Children -> stringResource(R.string.portal_step_children_done, step.count)
        StartStepKey.Students -> stringResource(R.string.portal_step_students_done, step.count, words.student)
        StartStepKey.Results -> stringResource(R.string.portal_step_results_done, step.count)
    }

@Composable
private fun stepAction(key: StartStepKey): String =
    stringResource(
        when (key) {
            StartStepKey.Classes -> R.string.portal_step_classes_action

            StartStepKey.Questions -> R.string.portal_step_questions_action

            StartStepKey.Practice -> R.string.portal_step_practice_action

            StartStepKey.Children -> R.string.portal_step_children_action

            StartStepKey.Students -> R.string.portal_step_students_action

            // No button: the results show in the card above the checklist.
            StartStepKey.Results -> R.string.portal_step_results_title
        },
    )
