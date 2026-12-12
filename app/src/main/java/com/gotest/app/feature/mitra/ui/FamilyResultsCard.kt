package com.gotest.app.feature.mitra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestSkeletonCardList
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.domain.ChildLastAttempt
import com.gotest.app.feature.mitra.domain.ChildPlan
import com.gotest.app.feature.mitra.domain.ChildTopic
import com.gotest.app.feature.mitra.domain.ChildTopicRef
import com.gotest.app.feature.mitra.domain.FamilyChildRow
import com.gotest.app.feature.mitra.domain.FamilyResults
import com.gotest.app.feature.ruang.data.parseServerTime
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import java.time.ZoneId
import java.time.format.DateTimeParseException
import kotlin.math.roundToLong

/**
 * "Hasil terbaru anak" at the top of a parent's Beranda (T-061 L6, T-108): one card per child ([FamilyChildCard]);
 * Lihat perkembangan and the card's next step open portal pages by path.
 */
@Composable
fun FamilyResultsCard(
    results: FamilyResults,
    practiceOpen: Boolean,
    onOpenPage: (path: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        Text(
            text = stringResource(R.string.family_results_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = GotestTheme.colors.textPrimary,
        )
        when (results) {
            FamilyResults.Loading -> {
                GotestSkeletonCardList(cardCount = 2)
            }

            FamilyResults.Failed -> {
                GotestCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.family_results_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = GotestTheme.colors.textSecondary,
                    )
                    GotestButton(
                        text = stringResource(R.string.state_error_retry),
                        onClick = onRetry,
                        variant = GotestButtonVariant.Plain,
                        size = GotestButtonSize.Medium,
                    )
                }
            }

            is FamilyResults.Loaded -> {
                results.children.forEach { child ->
                    FamilyChildCard(child = child, practiceOpen = practiceOpen, onOpenPage = onOpenPage)
                }
            }
        }
    }
}

/** "Latihan Matematika · Nilai 10 · 10 Des", also on Progres Anak. */
@Composable
internal fun resultLine(attempt: ProgressAttempt): String =
    stringResource(R.string.family_results_line, attempt.title, scoreText(attempt.score), dayOf(attempt.submittedAt))

/** "10", or "72,5" for a score with a fraction. */
internal fun scoreText(score: Double): String =
    if (score == score.roundToLong().toDouble()) {
        score.roundToLong().toString()
    } else {
        String.format(java.util.Locale.forLanguageTag("id"), "%.1f", score)
    }

/** "10 Des" in Jakarta time, or "" when the server sent no time. */
private fun dayOf(value: String?): String =
    value
        ?.let {
            try {
                GotestFormat.shortDate(parseServerTime(it).atZone(ZoneId.of("Asia/Jakarta")).toLocalDate())
            } catch (_: DateTimeParseException) {
                ""
            }
        }.orEmpty()

@Preview(showBackground = true)
@Composable
private fun FamilyResultsCardPreview() {
    GotestTheme {
        FamilyResultsCard(
            results =
                FamilyResults.Loaded(
                    listOf(
                        FamilyChildRow(
                            userId = 1,
                            name = "Raka",
                            educationLevelLabel = "SMA",
                            lastAttempt =
                                ChildLastAttempt("Latihan Matematika", 80.0, correct = 8, wrong = 1, empty = 1),
                            plan =
                                ChildPlan(
                                    id = 31,
                                    title = "Persiapan UTBK",
                                    examTarget = "UTBK 2027",
                                    examDate = "2027-04-20",
                                    daysLeft = 129,
                                    percentDone = 42.0,
                                    weekStatus = "on_track",
                                    weekDone = 2,
                                    weekCounted = 3,
                                    topics = listOf(ChildTopic("mat.peluang", "Peluang", "red")),
                                    suggestionTopic = ChildTopicRef("mat.peluang", "Peluang"),
                                ),
                            activeDays7 = 4,
                            lastActiveAt = "2026-12-10T03:33:00+00:00",
                        ),
                        FamilyChildRow(userId = 2, name = "Nadia", activeDays7 = 0),
                    ),
                ),
            practiceOpen = true,
            onOpenPage = {},
            onRetry = {},
        )
    }
}
