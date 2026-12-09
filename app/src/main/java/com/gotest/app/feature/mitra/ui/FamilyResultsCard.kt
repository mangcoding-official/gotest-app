package com.gotest.app.feature.mitra.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestSkeletonCardList
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.domain.ChildResult
import com.gotest.app.feature.mitra.domain.FamilyResults
import com.gotest.app.feature.ruang.data.parseServerTime
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import java.time.ZoneId
import java.time.format.DateTimeParseException
import kotlin.math.roundToLong

/**
 * "Hasil terbaru anak" at the top of a parent's Beranda (T-061 L6): one row per child with the last Latihan, its
 * score, and the day; a row opens that child's Perkembangan.
 */
@Composable
fun FamilyResultsCard(
    results: FamilyResults,
    onOpenChild: (Long) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GotestCard(modifier = modifier.fillMaxWidth()) {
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

            is FamilyResults.Loaded -> {
                results.children.forEachIndexed { index, child ->
                    if (index > 0) HorizontalDivider(color = GotestTheme.colors.borderSubtle)
                    ChildRow(child = child, onOpen = { onOpenChild(child.id) })
                }
            }
        }
    }
}

@Composable
private fun ChildRow(
    child: ChildResult,
    onOpen: () -> Unit,
) {
    val open = stringResource(R.string.family_results_open, child.name)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = open, role = Role.Button, onClick = onOpen)
                .padding(vertical = GotestTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xxs)) {
            Text(
                text = child.name,
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
            Text(
                text = child.latest?.let { resultLine(it) } ?: stringResource(R.string.family_results_none),
                style = MaterialTheme.typography.bodySmall,
                color = GotestTheme.colors.textSecondary,
            )
        }
        Icon(
            painter = painterResource(GotestIcons.Linear.ArrowRight),
            contentDescription = null,
            tint = GotestTheme.colors.iconMuted,
            modifier = Modifier.size(GotestTheme.sizes.iconSm),
        )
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
                        ChildResult(
                            1,
                            "Raka",
                            ProgressAttempt(
                                9,
                                "latihan",
                                "Latihan Matematika",
                                "2026-12-10T03:33:00+00:00",
                                score = 10.0,
                            ),
                        ),
                        ChildResult(2, "Nadia", null),
                    ),
                ),
            onOpenChild = {},
            onRetry = {},
        )
    }
}
