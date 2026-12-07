package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.richtext.RichText
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.AttemptAction
import com.gotest.app.feature.mitra.domain.ExamAttemptStatus
import com.gotest.app.feature.mitra.domain.ExamRecapPage
import com.gotest.app.feature.mitra.domain.ExamScheduleState
import com.gotest.app.feature.mitra.domain.ExamSubmitReason
import com.gotest.app.feature.mitra.domain.RecapQuestion
import com.gotest.app.feature.mitra.domain.RecapStudent
import com.gotest.app.feature.mitra.domain.asObject
import com.gotest.app.feature.mitra.domain.strings
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.ruang.domain.ExamContent
import com.gotest.app.feature.ruang.domain.ExamItemType
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/** The students the schedule is for: name (Perkembangan), class, grade, status, times, and what may be done. */
@Composable
fun RecapStudents(
    recap: ExamRecapPage,
    words: PortalWords,
    actions: RecapActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        PortalSectionHeader(title = stringResource(R.string.exam_recap_students, words.studentCap, recap.students.size))
        if (recap.students.isEmpty()) Body(stringResource(R.string.exam_recap_no_students, words.student))
        recap.students.forEach { student -> StudentCard(student, recap.schedule.state, words, actions) }
    }
}

@Composable
private fun StudentCard(
    student: RecapStudent,
    state: String,
    words: PortalWords,
    actions: RecapActions,
) {
    val reason = submitReasonLabel(student.submitReason, words)
    val grade = stringResource(R.string.exam_recap_grade) + " " + examNumber(student.grade, 1)
    val lines =
        listOfNotNull(
            student.className,
            grade,
            reason,
            timeLine(student).takeIf { student.attemptId != null },
            stringResource(R.string.exam_recap_counts, student.violations, student.deviceSwitches)
                .takeIf { student.attemptId != null },
        )
    PortalItemCard(
        title = student.name,
        onOpen = { actions.onOpenProgress(student.userId) },
        lines = lines,
        chips = listOf(attemptStatusChip(student.status)),
        actions = studentActions(student, state, actions),
    )
}

/** Mulai, then Kumpul once handed in, or Aktif while still working. */
@Composable
private fun timeLine(student: RecapStudent): String {
    val parts = mutableListOf(stringResource(R.string.exam_recap_started, shortWib(student.startedAt)))
    if (student.status == ExamAttemptStatus.SUBMITTED && student.submittedAt != null) {
        parts += stringResource(R.string.exam_recap_handed, shortWib(student.submittedAt))
    }
    if (student.status == ExamAttemptStatus.IN_PROGRESS && student.lastActivityAt != null) {
        parts += stringResource(R.string.exam_recap_active, shortWib(student.lastActivityAt))
    }
    return parts.joinToString(" · ")
}

/** Lihat jawaban; Kumpulkan while working; Buka kembali while running, after a violation or a teacher's Kumpulkan. */
@Composable
private fun studentActions(
    student: RecapStudent,
    state: String,
    actions: RecapActions,
): List<CardAction> {
    val attemptId = student.attemptId ?: return emptyList()
    val ask = { action: AttemptAction -> actions.onAsk(RecapConfirm.Attempt(student, action)) }
    val reopenable =
        student.status == ExamAttemptStatus.SUBMITTED &&
            state == ExamScheduleState.RUNNING &&
            (student.submitReason == ExamSubmitReason.VIOLATION || student.submitReason == ExamSubmitReason.TEACHER)
    return listOfNotNull(
        CardAction(stringResource(R.string.exam_recap_answers), { actions.onOpenAnswers(attemptId) }),
        CardAction(stringResource(R.string.exam_recap_submit), { ask(AttemptAction.Submit) })
            .takeIf { student.status == ExamAttemptStatus.IN_PROGRESS },
        CardAction(stringResource(R.string.exam_recap_reopen), { ask(AttemptAction.Reopen) }).takeIf { reopenable },
    )
}

/** Per soal: how each question went, from the answers handed in. */
@Composable
fun RecapQuestions(
    recap: ExamRecapPage,
    words: PortalWords,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        PortalSectionHeader(
            title = stringResource(R.string.exam_recap_per_question),
            text = stringResource(R.string.exam_recap_per_question_hint),
        )
        if (recap.questions.isEmpty()) Body(stringResource(R.string.exam_preview_empty))
        recap.questions.forEach { question -> QuestionStats(question, words) }
    }
}

@Composable
private fun QuestionStats(
    question: RecapQuestion,
    words: PortalWords,
) {
    val type = questionTypeLabel(question.type)
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        Text(
            text = stringResource(R.string.work_question, question.number),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        Body(stringResource(R.string.plans_quiz_meta, type, examNumber(question.points)))
        PercentRight(question.percentCorrect)
        Body(markCounts(question))
        Breakdown(question, words)
    }
}

@Composable
private fun PercentRight(value: Double?) {
    if (value == null) {
        Body(stringResource(R.string.exam_recap_no_answers_yet))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        Text(
            text = stringResource(R.string.exam_recap_percent, examNumber(value, 1)),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textPrimary,
        )
        LinearProgressIndicator(
            progress = { (value / PERCENT).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = GotestTheme.colors.statusSuccess,
            trackColor = GotestTheme.colors.bgSubtle,
        )
    }
}

/** Benar, Sebagian (for types counted per part), Salah, Kosong. */
@Composable
private fun markCounts(question: RecapQuestion): String =
    if (question.type == ExamItemType.SINGLE || question.type == ExamItemType.SHORT) {
        stringResource(R.string.exam_recap_marks, question.correct, question.wrong, question.empty)
    } else {
        stringResource(
            R.string.exam_recap_marks_partial,
            question.correct,
            question.partial,
            question.wrong,
            question.empty,
        )
    }

/** Picks per option with the key, percent right per statement or pair, or the most typed answers. */
@Composable
private fun Breakdown(
    question: RecapQuestion,
    words: PortalWords,
) {
    val distribution = question.distribution.asObject()
    val key = question.answerKey.asObject()
    when (val content = ExamContent.of(question.type, question.content.asObject())) {
        is ExamContent.Choice -> {
            val counts = distribution["options"].asObject()
            val keys = key.strings("correct").toSet()
            content.options.forEachIndexed { index, option ->
                val count = (counts[option.id] as? JsonPrimitive)?.intOrNull ?: 0
                val text = option.text.ifBlank { stringResource(R.string.exam_recap_option_image) }
                val figure = stringResource(R.string.exam_recap_option_count, count, words.student)
                val isKey = option.id in keys
                val keyLine = stringResource(R.string.exam_answers_key).takeIf { isKey }
                PartRow(Part("${'A' + index}", text, figure, keyLine, isKey))
            }
        }

        is ExamContent.TrueFalse -> {
            val percents = distribution["statements"].asObject()
            val answers = key["answers"].asObject()
            content.statements.forEachIndexed { index, statement ->
                val label = (answers[statement.id] as? JsonPrimitive)?.intOrNull?.let(content.labels::getOrNull)
                val text = statement.text.ifBlank { stringResource(R.string.exam_recap_statement, index + 1) }
                val percent = (percents[statement.id] as? JsonPrimitive)?.doubleOrNull
                val keyLine = label?.let { stringResource(R.string.exam_recap_key_of, it) }
                PartRow(Part("${index + 1}", text, percentText(percent), keyLine))
            }
        }

        is ExamContent.Matching -> {
            val percents = distribution["pairs"].asObject()
            val pairs = key["pairs"].asObject()
            content.left.forEachIndexed { index, row ->
                val right = content.right.firstOrNull { it.id == (pairs[row.id] as? JsonPrimitive)?.content }
                val text = row.text.ifBlank { stringResource(R.string.exam_recap_pair, index + 1) }
                val percent = (percents[row.id] as? JsonPrimitive)?.doubleOrNull
                val keyLine = right?.let { stringResource(R.string.exam_recap_pair_of, it.text) }
                PartRow(Part("${index + 1}", text, percentText(percent), keyLine))
            }
        }

        is ExamContent.ShortAnswer -> {
            TopAnswers(question)
        }
    }
}

@Composable
private fun percentText(percent: Double?): String =
    percent?.let { stringResource(R.string.exam_recap_percent, examNumber(it, 1)) } ?: "-"

/** One option, statement, or pair: its mark, text, figure, the key line under it, and whether it is the key. */
private data class Part(
    val mark: String,
    val text: String,
    val figure: String,
    val keyLine: String?,
    val highlight: Boolean = false,
)

@Composable
private fun PartRow(part: Part) {
    val colors = GotestTheme.colors
    GotestCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (part.highlight) colors.statusSuccessSoft else colors.bgApp,
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            Text(text = part.mark, style = MaterialTheme.typography.labelLarge, color = colors.iconBrand)
            Column(modifier = Modifier.weight(1f)) {
                RichText(content = part.text, isHtml = true, style = MaterialTheme.typography.bodySmall)
                part.keyLine?.let { Body(it) }
            }
            Text(text = part.figure, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
        }
    }
}

/** The most typed answers of an isian singkat, those counted right marked. */
@Composable
private fun TopAnswers(question: RecapQuestion) {
    if (question.topAnswers.isEmpty()) {
        Body(stringResource(R.string.exam_recap_no_answers))
        return
    }
    val chips =
        question.topAnswers.map { answer ->
            val text = stringResource(R.string.exam_recap_top_answer, answer.text, answer.count)
            if (answer.accepted) {
                CardChip(stringResource(R.string.exam_recap_accepted, text), GotestChipTone.Green)
            } else {
                CardChip(text, GotestChipTone.Grey)
            }
        }
    ChipRow(chips)
}

private const val PERCENT = 100.0
