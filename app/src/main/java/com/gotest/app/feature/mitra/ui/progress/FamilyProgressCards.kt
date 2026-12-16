package com.gotest.app.feature.mitra.ui.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestDivider
import com.gotest.app.core.designsystem.component.GotestProgressBar
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.scoreText
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import com.gotest.app.feature.ruang.domain.ProgressSubject

/** Jawaban benar, Latihan selesai, and Terakhir belajar side by side. */
@Composable
internal fun ProgressNumbers(
    numbers: FamilyProgressNumbers,
    modifier: Modifier = Modifier,
) {
    val none = stringResource(R.string.progress_none)
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
    ) {
        NumberTile(
            value = numbers.correctPercent?.let { stringResource(R.string.progress_percent, it) } ?: none,
            label = stringResource(R.string.family_progress_correct),
        )
        NumberTile(
            value = GotestFormat.number(numbers.finished),
            label = stringResource(R.string.family_progress_finished),
        )
        NumberTile(
            value = numbers.lastStudied?.let { GotestFormat.shortDate(it) } ?: none,
            label = stringResource(R.string.family_progress_last),
        )
    }
}

@Composable
private fun RowScope.NumberTile(
    value: String,
    label: String,
) {
    GotestCard(
        modifier = Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {},
        contentPadding = PaddingValues(GotestTheme.spacing.md),
        verticalSpacing = GotestTheme.spacing.xxs,
    ) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = GotestTheme.colors.textPrimary)
        Body(label)
    }
}

/** The share of correct answers per subject, with "Perlu latihan" on those under the pass mark. */
@Composable
internal fun SubjectsCard(
    subjects: List<ProgressSubject>,
    modifier: Modifier = Modifier,
) {
    GotestCard(modifier = modifier.fillMaxWidth()) {
        PortalSectionHeader(stringResource(R.string.family_progress_subjects))
        subjects.forEach { SubjectRow(it) }
    }
}

@Composable
private fun SubjectRow(subject: ProgressSubject) {
    val spacing = GotestTheme.spacing
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = subject.name,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GotestTheme.colors.textPrimary,
                )
                if (subject.needsPractice) {
                    GotestChip(
                        text = stringResource(R.string.family_progress_needs_practice),
                        tone = GotestChipTone.Yellow,
                    )
                }
            }
            Text(
                text = stringResource(R.string.progress_percent, subject.percent),
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
        }
        GotestProgressBar(
            progress = subject.percent / FULL_PERCENT,
            color = if (subject.needsPractice) GotestTheme.colors.bgYellow else GotestTheme.colors.bgBrand,
            trackColor = GotestTheme.colors.bgSubtle,
        )
    }
}

/** Latihan waiting for the child. STATIS T-071: menunggu BE; "Ingatkan" does nothing yet. */
@Composable
internal fun UnfinishedCard(
    practices: List<UnfinishedPractice>,
    modifier: Modifier = Modifier,
) {
    GotestCard(modifier = modifier.fillMaxWidth()) {
        PortalSectionHeader(stringResource(R.string.family_progress_unfinished, practices.size))
        practices.forEach { practice ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        stringResource(R.string.family_progress_unfinished_line, practice.title, practice.questions),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GotestTheme.colors.textPrimary,
                )
                GotestButton(
                    text = stringResource(R.string.family_progress_remind),
                    onClick = {},
                    variant = GotestButtonVariant.Plain,
                    size = GotestButtonSize.Small,
                )
            }
        }
    }
}

/** Every attempt, newest first; a row opens Hasil Latihan. */
@Composable
internal fun HistoryCard(
    attempts: List<ProgressAttempt>,
    onOpen: (ProgressAttempt) -> Unit,
    modifier: Modifier = Modifier,
) {
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        PortalSectionHeader(stringResource(R.string.family_progress_history))
        attempts.asReversed().forEachIndexed { index, attempt ->
            if (index > 0) GotestDivider()
            HistoryRow(attempt, onOpen = { onOpen(attempt) })
        }
    }
}

@Composable
private fun HistoryRow(
    attempt: ProgressAttempt,
    onOpen: () -> Unit,
) {
    val spacing = GotestTheme.spacing
    val details =
        listOfNotNull(
            wibDay(attempt.submittedAt)?.let { GotestFormat.shortDate(it) },
            stringResource(R.string.family_progress_fraction, attempt.correct, attempt.total),
            stringResource(R.string.family_progress_score, scoreText(attempt.score)),
        )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onOpen)
                .heightIn(min = GotestTheme.sizes.minTouchTarget)
                .padding(vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(
                text = attempt.title,
                style = MaterialTheme.typography.bodyMedium,
                color = GotestTheme.colors.textPrimary,
            )
            Body(details.joinToString(" · "))
        }
        Icon(
            painter = painterResource(GotestIcons.Linear.ArrowRight),
            contentDescription = null,
            modifier = Modifier.size(GotestTheme.sizes.iconMd),
            tint = GotestTheme.colors.iconMuted,
        )
    }
}

private const val FULL_PERCENT = 100f
