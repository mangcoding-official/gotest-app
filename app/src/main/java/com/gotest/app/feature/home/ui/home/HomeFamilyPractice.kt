package com.gotest.app.feature.home.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.home.domain.DashboardStats
import com.gotest.app.feature.ruang.domain.RuangPractice
import com.gotest.app.feature.ruang.ui.components.formatGrade
import com.gotest.app.feature.ruang.ui.components.isToDo

/**
 * "Latihan dari keluarga" on a child's Dashboard (T-061 L10): the open Latihan of each keluarga the child is in,
 * read from its Ruang (`GET /ruang/{code}`), so the child sees what the parent gave without looking for it. The card
 * is also the only way into the ruang keluarga from Beranda (T-071 K22), so each state names its [spaces].
 */
@Immutable
sealed interface FamilyPracticeLoad {
    val spaces: List<FamilyPracticeSpace>

    data class Loading(
        override val spaces: List<FamilyPracticeSpace>,
    ) : FamilyPracticeLoad

    data class Failed(
        override val spaces: List<FamilyPracticeSpace>,
    ) : FamilyPracticeLoad

    data class Loaded(
        override val spaces: List<FamilyPracticeSpace>,
    ) : FamilyPracticeLoad
}

@Immutable
data class FamilyPracticeSpace(
    val code: String,
    val name: String,
    val practice: List<RuangPractice> = emptyList(),
    /** The child's work in this keluarga (DEC-193); null from an older server. */
    val stats: DashboardStats? = null,
    /** This keluarga could not be read while another one was. */
    val failed: Boolean = false,
)

/** Where the card leads: the runner, the result with its pembahasan, and the ruang keluarga. */
@Immutable
internal data class FamilyPracticeActions(
    val onContinue: (attemptId: Long, name: String) -> Unit,
    val onReview: (attemptId: Long, name: String) -> Unit,
    /** Kerjakan and Latihan Lagi: a new attempt at once. */
    val onStart: (code: String, item: RuangPractice) -> Unit,
    val onOpenRuang: (code: String) -> Unit,
    val onRetry: () -> Unit,
)

/** How many Latihan of each part the card lists; the rest are in the ruang keluarga. */
private const val TO_DO_MAX = 3
private const val DONE_MAX = 2

@Composable
internal fun HomeFamilyPracticeCard(
    load: FamilyPracticeLoad,
    actions: FamilyPracticeActions,
    modifier: Modifier = Modifier,
    /** False when the numbers of Beranda already come from this keluarga (T-071 K24). */
    showQuestionsDone: Boolean = true,
) {
    val several = load.spaces.size > 1
    GotestCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.home_family_practice_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = GotestTheme.colors.textPrimary,
        )
        when (load) {
            is FamilyPracticeLoad.Loading -> GotestSkeletonCardList(cardCount = 2)
            is FamilyPracticeLoad.Failed -> LoadFailed(actions.onRetry)
            is FamilyPracticeLoad.Loaded -> Unit
        }
        load.spaces.forEach { space ->
            if (load is FamilyPracticeLoad.Loaded) {
                SpaceContent(space, named = several, showQuestionsDone = showQuestionsDone, actions = actions)
            }
            GotestButton(
                text =
                    if (several) {
                        stringResource(R.string.child_space_open_named, space.name)
                    } else {
                        stringResource(R.string.child_space_open)
                    },
                onClick = { actions.onOpenRuang(space.code) },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
                trailingIcon = GotestIcons.Linear.ArrowRight,
            )
        }
    }
}

@Composable
private fun ColumnScope.LoadFailed(onRetry: () -> Unit) {
    FamilyText(stringResource(R.string.home_family_practice_failed))
    GotestButton(
        text = stringResource(R.string.state_error_retry),
        onClick = onRetry,
        variant = GotestButtonVariant.Plain,
        size = GotestButtonSize.Medium,
    )
}

@Composable
private fun ColumnScope.SpaceContent(
    space: FamilyPracticeSpace,
    named: Boolean,
    showQuestionsDone: Boolean,
    actions: FamilyPracticeActions,
) {
    if (named) {
        Text(
            text = space.name,
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
    }
    space.stats?.takeIf { showQuestionsDone }?.let {
        FamilyText(stringResource(R.string.home_space_questions_done, GotestFormat.number(it.questionsDone)))
    }
    when {
        space.failed -> LoadFailed(actions.onRetry)
        space.practice.isEmpty() -> FamilyText(stringResource(R.string.home_family_practice_empty))
        else -> PracticeParts(space, actions)
    }
}

/** "Belum dikerjakan" first, then "Sudah selesai" (T-071 K23). */
@Composable
private fun ColumnScope.PracticeParts(
    space: FamilyPracticeSpace,
    actions: FamilyPracticeActions,
) {
    val (toDo, done) = space.practice.partition { it.isToDo }
    if (toDo.isNotEmpty()) {
        PartTitle(stringResource(R.string.child_practice_todo, toDo.size))
        toDo.take(TO_DO_MAX).forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = GotestTheme.colors.borderSubtle)
            ToDoRow(
                item = item,
                onAction = {
                    val attempt = item.continueAttemptId
                    if (attempt != null) actions.onContinue(attempt, item.name) else actions.onStart(space.code, item)
                },
            )
        }
    }
    if (done.isNotEmpty()) {
        PartTitle(stringResource(R.string.child_practice_done, done.size))
        done.take(DONE_MAX).forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = GotestTheme.colors.borderSubtle)
            DoneRow(
                item = item,
                onReview = { attempt -> actions.onReview(attempt, item.name) },
                onAgain = { actions.onStart(space.code, item) },
            )
        }
    }
}

@Composable
private fun ToDoRow(
    item: RuangPractice,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PracticeText(
            name = item.name,
            line = stringResource(R.string.home_family_practice_count, item.questionCount),
            modifier = Modifier.weight(1f),
        )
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

/** A finished Latihan: its Nilai, the pembahasan, and another try while the parent allows one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DoneRow(
    item: RuangPractice,
    onReview: (attemptId: Long) -> Unit,
    onAgain: () -> Unit,
) {
    val spacing = GotestTheme.spacing
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        PracticeText(
            name = item.name,
            line =
                item.lastScore?.let {
                    stringResource(R.string.child_practice_score_count, formatGrade(it), item.questionCount)
                } ?: stringResource(R.string.home_family_practice_count, item.questionCount),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            item.lastAttemptId?.let { attempt ->
                GotestButton(
                    text = stringResource(R.string.practice_review),
                    onClick = { onReview(attempt) },
                    variant = GotestButtonVariant.Plain,
                    size = GotestButtonSize.Small,
                )
            }
            if (item.canStart) {
                GotestButton(
                    text = stringResource(R.string.practice_again),
                    onClick = onAgain,
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Small,
                )
            }
        }
    }
}

@Composable
private fun PracticeText(
    name: String,
    line: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xxs)) {
        Text(text = name, style = MaterialTheme.typography.titleSmall, color = GotestTheme.colors.textPrimary)
        FamilyText(line)
    }
}

@Composable
private fun PartTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        color = GotestTheme.colors.textSecondary,
    )
}

@Composable
private fun FamilyText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = GotestTheme.colors.textSecondary)
}

private val previewActions =
    FamilyPracticeActions(
        onContinue = { _, _ -> },
        onReview = { _, _ -> },
        onStart = { _, _ -> },
        onOpenRuang = {},
        onRetry = {},
    )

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
                                RuangPractice(id = 1, name = "Latihan Pecahan", questionCount = 10, canStart = true),
                                RuangPractice(
                                    id = 2,
                                    name = "Latihan Bacaan",
                                    questionCount = 5,
                                    continueAttemptId = 7,
                                ),
                                RuangPractice(
                                    id = 3,
                                    name = "Latihan Matematika",
                                    questionCount = 10,
                                    canStart = true,
                                    finishedCount = 1,
                                    lastAttemptId = 6,
                                    lastScore = 10.0,
                                ),
                            ),
                        ),
                    ),
                ),
            actions = previewActions,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeFamilyPracticeCardFailedPreview() {
    GotestTheme {
        HomeFamilyPracticeCard(
            load = FamilyPracticeLoad.Failed(listOf(FamilyPracticeSpace("PEXH9T", "Keluarga Pratama"))),
            actions = previewActions,
        )
    }
}
