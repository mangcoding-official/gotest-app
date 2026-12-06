package com.gotest.app.feature.mitra.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestDivider
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlanTask
import com.gotest.app.feature.mitra.domain.PlanWeek
import com.gotest.app.feature.mitra.domain.RecordDraft
import com.gotest.app.feature.mitra.domain.TaskChild
import com.gotest.app.feature.mitra.domain.scoreText
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.PortalItemActions
import com.gotest.app.feature.ruang.ui.tasks.dayDate
import com.gotest.app.feature.ruang.ui.tasks.resultText
import com.gotest.app.feature.ruang.ui.tasks.shortDate
import com.gotest.app.feature.ruang.ui.tasks.taskStatus
import com.gotest.app.feature.ruang.ui.tasks.taskTypeLabel

/** One week (web Show `<li>` per week): its dates, Minggu ini, Tambah tugas, and its tasks. */
@Composable
fun WeekCard(
    week: PlanWeek,
    page: PlanDetailPage,
    spec: PlanSpec,
    actions: PlanDetailActions,
    modifier: Modifier = Modifier,
) {
    val colors = GotestTheme.colors
    GotestCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = if (week.isCurrent) colors.bgBrandSoft else colors.bgApp,
        verticalSpacing = GotestTheme.spacing.sm,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
                    Text(
                        text = stringResource(R.string.plan_week, week.number),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                    if (week.isCurrent) {
                        GotestChip(text = stringResource(R.string.plan_week_current), tone = GotestChipTone.Violet)
                    }
                }
                Body(stringResource(R.string.plan_week_range, shortDate(week.startsOn), shortDate(week.endsOn)))
            }
            if (page.canAdd) PlainButton(stringResource(R.string.plans_add_task), { actions.onTaskForm(week, null) })
        }
        if (week.tasks.isEmpty()) Body(stringResource(R.string.plan_week_empty))
        week.tasks.forEach { task -> TaskCard(task, week, page, spec, actions) }
    }
}

/** One task (web TaskRow): type, title, details, its quiz, Ubah and Hapus, and the status per child. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskCard(
    task: PlanTask,
    week: PlanWeek,
    page: PlanDetailPage,
    spec: PlanSpec,
    actions: PlanDetailActions,
) {
    var open by rememberSaveable(task.id) { mutableStateOf(false) }
    val colors = GotestTheme.colors
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            GotestChip(text = stringResource(taskTypeLabel(task.type)), tone = GotestChipTone.Grey)
            if (task.repeat) {
                GotestChip(
                    text = stringResource(R.string.plans_task_repeat_badge),
                    tone = GotestChipTone.Blue,
                )
            }
        }
        Text(text = task.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
        val pack = task.pack
        if (pack != null && pack.picked && pack.name != null) {
            val label = pack.source?.label.orEmpty()
            Body(if (label.isEmpty()) pack.name else "$label · ${pack.name}")
        }
        Body(taskDetails(task))
        Body(stringResource(R.string.plans_task_dates, dayDate(task.workOn), dayDate(task.dueOn)))
        task.quiz?.let { quiz ->
            Body(
                when {
                    quiz.questionCount == 0 -> stringResource(R.string.plans_quiz_none, spec.words.studentCap)
                    quiz.locked -> stringResource(R.string.plans_quiz_count_locked, quiz.questionCount)
                    else -> stringResource(R.string.plans_quiz_count, quiz.questionCount)
                },
            )
        }
        PortalItemActions(taskActions(task, week, page, actions))
        GotestButton(
            text =
                stringResource(
                    if (open) R.string.plans_task_status_hide else R.string.plans_task_status_show,
                    task.doneCount,
                    task.assigneeCount,
                    spec.words.student,
                ),
            onClick = { open = !open },
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
        if (open) TaskChildren(task, spec, actions)
    }
}

/** "Trigonometri · Penalaran Matematika · 10 soal · nilai minimal 70" (web `details`). */
@Composable
private fun taskDetails(task: PlanTask): String {
    val topic = task.topicName?.let { name -> task.subjectText?.let { "$name · $it" } ?: name }
    val questions = task.questions?.takeIf { task.type != PlanTask.TYPE_QUIZ && it > 0 }
    return listOfNotNull(
        topic,
        questions?.let { stringResource(R.string.task_questions, it) },
        stringResource(R.string.task_min_score, scoreText(task.minScore)),
    ).joinToString(" · ")
}

@Composable
private fun taskActions(
    task: PlanTask,
    week: PlanWeek,
    page: PlanDetailPage,
    actions: PlanDetailActions,
): List<CardAction> {
    val quiz =
        task.quiz?.let {
            val label =
                when {
                    !page.editable || it.locked -> R.string.plans_quiz_view
                    it.questionCount > 0 -> R.string.plans_quiz_edit
                    else -> R.string.plans_quiz_write
                }
            CardAction(stringResource(label), { actions.onOpenQuiz(task.id) })
        }
    if (!page.editable) return listOfNotNull(quiz)
    return listOfNotNull(
        quiz,
        CardAction(stringResource(R.string.plans_task_edit), { actions.onTaskForm(week, task) }),
        CardAction(stringResource(R.string.plans_task_delete), { actions.onOpen(PlanDialog.DeleteTask(task)) }, true),
    )
}

/** The status of each child who receives the task or has a result on it (7.1), with Catat nilai. */
@Composable
private fun TaskChildren(
    task: PlanTask,
    spec: PlanSpec,
    actions: PlanDetailActions,
) {
    if (task.children.isEmpty()) {
        Body(stringResource(R.string.plans_task_no_children, spec.words.student))
        return
    }
    task.children.forEach { child ->
        GotestDivider()
        ChildRow(task, child, spec, actions)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChildRow(
    task: PlanTask,
    child: TaskChild,
    spec: PlanSpec,
    actions: PlanDetailActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            Text(text = child.name, style = MaterialTheme.typography.bodyMedium, color = GotestTheme.colors.textPrimary)
            val (status, tone) = taskStatus(child.status)
            GotestChip(text = stringResource(status), tone = tone)
            if (child.belowTarget) {
                GotestChip(
                    text = stringResource(R.string.task_below_target),
                    tone = GotestChipTone.Yellow,
                )
            }
        }
        val staff = stringResource(if (spec.family) R.string.insight_staff_parent else R.string.insight_staff_teacher)
        val recorded =
            when (child.recordedBy) {
                RECORDED_CHILD -> stringResource(R.string.insight_recorded, spec.words.student)
                null -> null
                else -> stringResource(R.string.insight_recorded, staff)
            }
        val line =
            listOfNotNull(
                resultText(child.status, child.score, child.scoreLabel),
                recorded,
                child.note,
                stringResource(R.string.plans_no_longer).takeUnless { child.receives },
            )
        if (child.status == STATUS_DONE || child.note != null) Body(line.joinToString(" · "))
        if (child.canRecord) {
            val record =
                CardAction(
                    stringResource(if (child.recordedBy != null) R.string.task_record_edit else R.string.plans_record),
                    { actions.onOpen(PlanDialog.Record(task, child, RecordDraft.of(task, child))) },
                )
            val unrecord =
                CardAction(
                    stringResource(R.string.record_remove),
                    { actions.onOpen(PlanDialog.Unrecord(task, child)) },
                    true,
                ).takeIf { child.recordedBy != null }
            PortalItemActions(listOfNotNull(record, unrecord))
        }
    }
}

private const val RECORDED_CHILD = "child"
private const val STATUS_DONE = "done"
