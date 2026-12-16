package com.gotest.app.feature.mitra.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBackButton
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTopAppBar
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.scoreText
import com.gotest.app.feature.ruang.ui.components.serverWindow
import kotlin.math.roundToInt

/** One attempt of a child as its row in Riwayat knows it. */
@Immutable
data class FamilyAttempt(
    val studentName: String,
    val title: String,
    val submittedAt: String?,
    val correct: Int,
    val total: Int,
    val score: Double,
    /** Null, as the rest, when the server did not send it. */
    val wrong: Int? = null,
    val empty: Int? = null,
    val durationSeconds: Long? = null,
    val subjectName: String? = null,
    val topicName: String? = null,
)

/**
 * Hasil Latihan of one attempt (T-071 D2), opened from Riwayat: the counts, the time, the subject and the topic. A
 * parent never sees the answers or keys per question (aturan 11.15). [onGiveSimilar] is null for a child who left the
 * family.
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
            DetailsCard(attempt)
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

/** What the server knows of the attempt, a line each; nothing when it sent none of it. */
@Composable
private fun DetailsCard(attempt: FamilyAttempt) {
    val rows =
        listOfNotNull(
            attempt.wrong?.let { stringResource(R.string.family_attempt_wrong_count) to it.toString() },
            attempt.empty?.let { stringResource(R.string.family_attempt_empty_count) to it.toString() },
            attempt.durationSeconds
                ?.takeIf { it > 0 }
                ?.let { stringResource(R.string.family_attempt_duration) to durationLabel(it) },
            attempt.subjectName?.let { stringResource(R.string.family_attempt_subject) to it },
            attempt.topicName?.let { stringResource(R.string.family_attempt_topic) to it },
        )
    if (rows.isEmpty()) return
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        rows.forEach { (label, value) ->
            Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
                Body(label)
                Text(
                    text = value,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GotestTheme.colors.textPrimary,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

/** "kurang dari 1 menit", "12 menit", or "1 jam 5 menit". */
@Composable
private fun durationLabel(seconds: Long): String {
    val minutes = (seconds.toDouble() / SECONDS_PER_MINUTE).roundToInt()
    if (minutes < 1) return stringResource(R.string.family_attempt_under_minute)
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return listOfNotNull(
        stringResource(R.string.family_attempt_hours, hours).takeIf { hours > 0 },
        stringResource(R.string.family_attempt_minutes, rest).takeIf { rest > 0 },
    ).joinToString(" ")
}

private const val SECONDS_PER_MINUTE = 60
private const val MINUTES_PER_HOUR = 60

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
                    wrong = 8,
                    empty = 1,
                    durationSeconds = 725,
                    subjectName = "Matematika",
                    topicName = "Pecahan",
                ),
            onBack = {},
            onGiveSimilar = {},
        )
    }
}
