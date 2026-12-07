package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.richtext.RichText
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.asObject
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.ruang.domain.ExamAnswer
import com.gotest.app.feature.ruang.domain.ExamContent
import com.gotest.app.feature.ruang.ui.work.ExamAnswerArea
import com.gotest.app.feature.ruang.ui.work.ExamImage
import kotlinx.serialization.json.JsonElement

/** Badges in a row that wraps. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(
    chips: List<CardChip>,
    modifier: Modifier = Modifier,
) {
    if (chips.isEmpty()) return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
    ) {
        chips.forEach { GotestChip(text = it.text, tone = it.tone) }
    }
}

/** One question as a student sees it, read only: "Soal N", the prompt with its formulas and image, and its options. */
@Composable
fun ExamQuestionBody(
    question: QuestionShown,
    modifier: Modifier = Modifier,
) {
    val content =
        remember(question.type, question.content) { ExamContent.of(question.type, question.content.asObject()) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        Text(
            text = stringResource(R.string.work_question, question.number),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        val prompt = question.prompt.orEmpty()
        if (prompt.isBlank()) {
            Body(stringResource(R.string.plans_quiz_image))
        } else {
            RichText(content = prompt, isHtml = true, style = MaterialTheme.typography.bodyMedium)
        }
        question.mediaUrl?.let {
            ExamImage(url = it, description = stringResource(R.string.work_question_image, question.number))
        }
        ExamAnswerArea(content = content, answer = question.answer, onAnswer = null)
    }
}

/** What [ExamQuestionBody] shows: the number as seen, the type, prompt, image, content, and a given answer. */
data class QuestionShown(
    val number: Int,
    val type: String,
    val prompt: String?,
    val mediaUrl: String?,
    val content: JsonElement?,
    val answer: ExamAnswer? = null,
)

/** A reading passage (Naratif) with its title and image, as above its questions in the student's paper. */
@Composable
fun PassageCard(
    title: String?,
    passage: String?,
    mediaUrl: String?,
    modifier: Modifier = Modifier,
) {
    val colors = GotestTheme.colors
    GotestCard(modifier = modifier.fillMaxWidth(), containerColor = colors.bgBlueSoft, showBorder = false) {
        title?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, style = MaterialTheme.typography.labelLarge, color = colors.bgBlueDark)
        }
        passage?.takeIf { it.isNotBlank() }?.let {
            RichText(content = it, isHtml = true, style = MaterialTheme.typography.bodySmall)
        }
        mediaUrl?.let { ExamImage(url = it, description = stringResource(R.string.work_passage_image)) }
    }
}
