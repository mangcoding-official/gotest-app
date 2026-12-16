package com.gotest.app.feature.mitra.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBackButton
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTopAppBar
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.scoreText
import com.gotest.app.feature.ruang.ui.components.serverWindow

/** One attempt of a child as its row in Riwayat knows it. */
@Immutable
data class FamilyAttempt(
    val studentName: String,
    val title: String,
    val submittedAt: String?,
    val correct: Int,
    val total: Int,
    val score: Double,
)

/**
 * Hasil Latihan of one attempt (T-071 D2), opened from Riwayat. The answers per question and the wrong questions are
 * examples ([ContohStatis]) until the server sends them. [onGiveSimilar] is null for a child who left the family.
 */
@Composable
fun FamilyAttemptScreen(
    attempt: FamilyAttempt,
    onBack: () -> Unit,
    onGiveSimilar: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    Scaffold(
        modifier = modifier,
        topBar = {
            GotestTopAppBar(
                title = stringResource(R.string.family_attempt_title, attempt.studentName),
                navigationIcon = { GotestBackButton(onClick = onBack) },
            )
        },
        bottomBar = {
            onGiveSimilar?.let { give ->
                FamilyBottomBar(
                    primary = FamilyAction(stringResource(R.string.family_attempt_give_similar), give),
                    secondary = FamilyAction(stringResource(R.string.family_attempt_back), onBack),
                )
            }
        },
        containerColor = GotestTheme.colors.bgSubtle,
        contentWindowInsets = WindowInsets.navigationBars,
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            ResultCard(attempt)
            val answers = ContohStatis.answers(attempt.correct, attempt.total)
            if (answers.isNotEmpty()) AnswersCard(answers)
            val wrong = ContohStatis.wrongAnswers(attempt.correct, attempt.total)
            if (wrong.isNotEmpty()) WrongCard(wrong, attempt.studentName)
        }
    }
}

@Composable
private fun ResultCard(attempt: FamilyAttempt) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        PortalSectionHeader(attempt.title)
        Row(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = scoreText(attempt.score),
                style = MaterialTheme.typography.headlineMedium,
                color = GotestTheme.colors.textPrimary,
            )
            val time = attempt.submittedAt?.takeIf { wibDay(it) != null }?.let(::serverWindow)
            Body(
                text =
                    listOfNotNull(
                        stringResource(R.string.family_progress_fraction, attempt.correct, attempt.total),
                        time,
                    ).joinToString(" · "),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** A numbered cell per question, green or red. STATIS T-071: menunggu BE. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnswersCard(answers: List<Boolean>) {
    val spacing = GotestTheme.spacing
    val correct = answers.count { it }
    GotestCard(modifier = Modifier.fillMaxWidth()) {
        PortalSectionHeader(
            title = stringResource(R.string.family_attempt_answers),
            text = stringResource(R.string.family_attempt_answers_count, correct, answers.size - correct),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            answers.forEachIndexed { index, right -> AnswerCell(number = index + 1, right = right) }
        }
    }
}

@Composable
private fun AnswerCell(
    number: Int,
    right: Boolean,
) {
    val colors = GotestTheme.colors
    val description =
        stringResource(
            if (right) R.string.family_attempt_answer_correct else R.string.family_attempt_answer_wrong,
            number,
        )
    Box(
        modifier =
            Modifier
                .size(GotestTheme.sizes.iconButton)
                .background(
                    color = if (right) colors.illustrationGreenSoft else colors.illustrationRedSoft,
                    shape = MaterialTheme.shapes.small,
                ).clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = if (right) colors.illustrationGreenDark else colors.illustrationRedDark,
        )
    }
}

/** The questions to go over together. STATIS T-071: menunggu BE; "Lihat soal" does nothing yet. */
@Composable
private fun WrongCard(
    wrong: List<WrongAnswer>,
    studentName: String,
) {
    val spacing = GotestTheme.spacing
    GotestCard(modifier = Modifier.fillMaxWidth()) {
        PortalSectionHeader(stringResource(R.string.family_attempt_wrong))
        wrong.forEach { question ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Text(
                        text = stringResource(R.string.family_attempt_wrong_title, question.number, question.topic),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GotestTheme.colors.textPrimary,
                    )
                    Body(
                        stringResource(
                            R.string.family_attempt_wrong_answer,
                            studentName,
                            question.answer,
                            question.key,
                        ),
                    )
                }
                GotestButton(
                    text = stringResource(R.string.family_attempt_see_question),
                    onClick = {},
                    variant = GotestButtonVariant.Plain,
                    size = GotestButtonSize.Small,
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 800)
@Composable
private fun FamilyAttemptScreenPreview() {
    GotestTheme {
        FamilyAttemptScreen(
            attempt =
                FamilyAttempt(
                    studentName = "Raka",
                    title = "Latihan Matematika",
                    submittedAt = "2026-12-10T03:33:00+00:00",
                    correct = 1,
                    total = 10,
                    score = 10.0,
                ),
            onBack = {},
            onGiveSimilar = {},
        )
    }
}
