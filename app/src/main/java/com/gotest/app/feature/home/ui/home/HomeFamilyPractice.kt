package com.gotest.app.feature.home.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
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
import com.gotest.app.feature.ruang.domain.RuangPractice

/**
 * "Latihan dari keluarga" on a child's Dashboard (T-061 L10): the open Latihan of each keluarga the child is in,
 * read from its Ruang (`GET /ruang/{code}`), so the child sees what the parent gave without looking for it.
 */
@Immutable
sealed interface FamilyPracticeLoad {
    data object Loading : FamilyPracticeLoad

    data object Failed : FamilyPracticeLoad

    data class Loaded(
        val spaces: List<FamilyPracticeSpace>,
    ) : FamilyPracticeLoad
}

@Immutable
data class FamilyPracticeSpace(
    val code: String,
    val name: String,
    val practice: List<RuangPractice>,
    /** The child's "{n} soal dikerjakan" in this keluarga (DEC-193); null from an older server. */
    val questionsDone: Int? = null,
)

/** Up to three Latihan on the card; "Lihat semua" opens the Ruang keluarga. */
internal const val FAMILY_PRACTICE_MAX = 3

@Composable
internal fun HomeFamilyPracticeCard(
    load: FamilyPracticeLoad,
    onContinue: (attemptId: Long, name: String) -> Unit,
    onOpenRuang: (code: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GotestCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.home_family_practice_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = GotestTheme.colors.textPrimary,
        )
        when (load) {
            FamilyPracticeLoad.Loading -> {
                GotestSkeletonCardList(cardCount = 2)
            }

            FamilyPracticeLoad.Failed -> {
                FamilyText(stringResource(R.string.home_family_practice_failed))
                GotestButton(
                    text = stringResource(R.string.state_error_retry),
                    onClick = onRetry,
                    variant = GotestButtonVariant.Plain,
                    size = GotestButtonSize.Medium,
                )
            }

            is FamilyPracticeLoad.Loaded -> {
                FamilySpaces(load.spaces, onContinue, onOpenRuang)
            }
        }
    }
}

@Composable
private fun FamilySpaces(
    spaces: List<FamilyPracticeSpace>,
    onContinue: (Long, String) -> Unit,
    onOpenRuang: (String) -> Unit,
) {
    spaces.forEach { space ->
        space.questionsDone?.let { done ->
            val text = stringResource(R.string.home_space_questions_done, GotestFormat.number(done))
            FamilyText(if (spaces.size > 1) "${space.name}: $text" else text)
        }
    }
    if (spaces.all { it.practice.isEmpty() }) {
        FamilyText(stringResource(R.string.home_family_practice_empty))
        return
    }
    spaces.filter { it.practice.isNotEmpty() }.forEach { space ->
        space.practice.take(FAMILY_PRACTICE_MAX).forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = GotestTheme.colors.borderSubtle)
            PracticeRow(
                item = item,
                onAction = {
                    val attempt = item.continueAttemptId
                    if (attempt != null) onContinue(attempt, item.name) else onOpenRuang(space.code)
                },
            )
        }
        if (space.practice.size > FAMILY_PRACTICE_MAX || spaces.size > 1) {
            GotestButton(
                text = stringResource(R.string.home_family_practice_all, space.name),
                onClick = { onOpenRuang(space.code) },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        }
    }
}

@Composable
private fun PracticeRow(
    item: RuangPractice,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xxs)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
            FamilyText(stringResource(R.string.home_family_practice_count, item.questionCount))
        }
        GotestButton(
            text =
                stringResource(
                    if (item.continueAttemptId != null) {
                        R.string.home_family_practice_continue
                    } else {
                        R.string.home_family_practice_start
                    },
                ),
            onClick = onAction,
            size = GotestButtonSize.Small,
        )
    }
}

@Composable
private fun FamilyText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = GotestTheme.colors.textSecondary)
}

@Preview(showBackground = true)
@Composable
private fun HomeFamilyPracticeCardPreview() {
    GotestTheme {
        HomeFamilyPracticeCard(
            load =
                FamilyPracticeLoad.Loaded(
                    listOf(
                        FamilyPracticeSpace(
                            "PEXH9T",
                            "Keluarga Pratama",
                            listOf(
                                RuangPractice(id = 1, name = "Latihan Matematika", questionCount = 10),
                                RuangPractice(
                                    id = 2,
                                    name = "Latihan Bacaan",
                                    questionCount = 5,
                                    continueAttemptId = 7,
                                ),
                            ),
                        ),
                    ),
                ),
            onContinue = { _, _ -> },
            onOpenRuang = {},
            onRetry = {},
        )
    }
}
