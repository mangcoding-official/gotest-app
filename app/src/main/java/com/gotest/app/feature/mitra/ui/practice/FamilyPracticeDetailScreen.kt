package com.gotest.app.feature.mitra.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PracticeDetailPage
import com.gotest.app.feature.mitra.domain.PracticeStudent
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.StatTile
import com.gotest.app.feature.mitra.ui.content.scoreText
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.people.wibDate
import com.gotest.app.feature.mitra.ui.sessions.communityLine
import com.gotest.app.feature.mitra.ui.sessions.copyPath
import com.gotest.app.feature.ruang.ui.components.NoticeBox

/**
 * One Latihan of a keluarga (T-071 D3): how the children did first, then what is in it; "Beri lagi" under it, and
 * Hentikan Latihan for who may manage it.
 */
@Composable
fun FamilyPracticeDetailScreen(
    state: PortalPageState<PracticeDetailPage, PracticeDetailDialog>,
    words: PortalWords,
    teacher: Boolean,
    actions: PracticeDetailActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val practice = state.page?.practice
    PortalPageFrame(
        title = practice?.name ?: stringResource(R.string.portal_nav_practice),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = practice?.let { kindText(it) },
        bottomBar = { page ->
            giveAgain(page, actions)?.let {
                FamilyBottomBar(FamilyAction(stringResource(R.string.family_practice_again), it))
            }
        },
    ) { page ->
        val detail = page.practice
        Body(factsText(detail, archivedText = stringResource(R.string.family_practice_stopped)))
        if (detail.stockShort) {
            val again = detail.built == null && page.canCreate
            val next =
                stringResource(if (again) R.string.family_practice_stock_again else R.string.family_practice_stock_new)
            NoticeBox(text = stringResource(R.string.practice_stock_text, words.student, next))
        }
        FamilyResults(page, words, actions.onOpenProgress)
        QuestionsCard(detail, words, teacher)
        FamilyTargetsCard(words)
        FamilyDetailButtons(page, actions)
    }
    if (practice != null && state.dialog == PracticeDetailDialog.Archive) {
        PortalConfirm(
            title = stringResource(R.string.family_practice_stop_title, practice.name),
            message = stringResource(R.string.family_practice_stop_text),
            confirmText = stringResource(R.string.family_practice_stop),
            onConfirm = actions.onArchive,
            onDismiss = { actions.onOpen(null) },
            danger = true,
        )
    }
}

/** Beri lagi: the form filled in, or the builder for a Latihan from the Bank Soal; null when neither may be used. */
private fun giveAgain(
    page: PracticeDetailPage,
    actions: PracticeDetailActions,
): (() -> Unit)? {
    val detail = page.practice
    val built = detail.built
    return when {
        built == null && page.canCreate -> actions.onCopy
        built?.canCopy == true -> ({ actions.onOpenWeb(copyPath(detail.id)) })
        else -> null
    }
}

/** Hasil anak: a card per child who finished it, which opens Perkembangan; the totals once there are several. */
@Composable
private fun FamilyResults(
    page: PracticeDetailPage,
    words: PortalWords,
    onOpenProgress: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        PortalSectionHeader(title = stringResource(R.string.practice_results, words.student))
        if (page.students.isEmpty()) Body(stringResource(R.string.practice_results_empty, words.student))
        page.students.forEach { child -> ChildResultCard(child, onOpen = { onOpenProgress(child.userId) }) }
        if (page.students.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                val tile = Modifier.weight(1f)
                StatTile(stringResource(R.string.practice_stat_attempts), "${page.summary.attempts}", tile)
                StatTile(stringResource(R.string.practice_stat_average), scoreText(page.summary.averageScore), tile)
            }
        }
    }
}

@Composable
private fun ChildResultCard(
    child: PracticeStudent,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GotestCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onOpen,
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        Text(
            text = child.name,
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.iconBrand,
        )
        Body(
            stringResource(
                R.string.practice_student_line,
                child.attempts,
                scoreText(child.lastScore),
                scoreText(child.bestScore),
            ),
        )
        child.lastSubmittedAt?.let { Body(stringResource(R.string.practice_student_last, wibDate(it))) }
    }
}

/** What else can be done with it: Ubah Soal, Statistik, the community, and Hentikan Latihan. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FamilyDetailButtons(
    page: PracticeDetailPage,
    actions: PracticeDetailActions,
    modifier: Modifier = Modifier,
) {
    val detail = page.practice
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        detail.built
            ?.community
            ?.let { communityLine(it) }
            ?.let { Body(it) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            EditQuestionsButton(detail, actions)
            StatsAndCommunityButtons(detail, actions)
            if (detail.editable) ArchiveButton(stringResource(R.string.family_practice_stop), actions)
        }
    }
}
