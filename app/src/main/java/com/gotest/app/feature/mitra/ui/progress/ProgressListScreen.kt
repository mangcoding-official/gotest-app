package com.gotest.app.feature.mitra.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestProgressBar
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ClassSummary
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.domain.ProgressStudentRow
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.mitra.ui.resultLine
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import com.gotest.app.feature.ruang.ui.tasks.topicColor
import com.gotest.app.feature.ruang.ui.tasks.weekStatus

@Composable
fun ProgressListRoute(
    onBack: () -> Unit,
    onOpenStudent: (userId: Long, planId: Long?) -> Unit,
    onOpenOnlyChild: (userId: Long, planId: Long?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProgressListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latest by viewModel.latest.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    // Back from a child's Perkembangan: the list again, as the web reloads it.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    // A keluarga with one child goes on to that child's Perkembangan (T-071 D1); the list never shows meanwhile.
    val only = state.page?.takeIf { viewModel.family }?.let { onlyChild(it.students) }
    val openOnlyChild by rememberUpdatedState(onOpenOnlyChild)
    LaunchedEffect(only?.userId) {
        only?.let { openOnlyChild(it.userId, it.primaryPlan?.id) }
    }
    ProgressListScreen(
        state = if (only == null) state else PortalPageState(),
        words = portalWords(viewModel.family, viewModel.pages),
        teacherOfClasses = !viewModel.manager && !viewModel.family,
        actions = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
        onOpenStudent = onOpenStudent,
        snackbar = snackbar,
        modifier = modifier,
        latest = latest,
    )
}

/**
 * Progres in one column (web Mitra/Progress/Index): the average per class, then every active child with their main
 * plan's figures, then those who left. [teacherOfClasses] words the empty page for a pengajar's classes.
 */
@Composable
fun ProgressListScreen(
    state: PortalPageState<ProgressListPage, ProgressListDialog>,
    words: PortalWords,
    teacherOfClasses: Boolean,
    actions: PortalFrameActions,
    onOpenStudent: (userId: Long, planId: Long?) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    /** A parent's last result per child (T-061 P-22); null outside a keluarga or until read. */
    latest: Map<Long, ProgressAttempt?>? = null,
) {
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_progress, words.studentCap),
        state = state,
        actions = actions,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = stringResource(R.string.insight_list_subtitle, words.student),
    ) { page ->
        // No average per class in a Mitra without Kelas (`pages.classes`, a keluarga).
        if (page.classSummaries.isNotEmpty() && words.pages.classes) ClassSummaries(page.classSummaries, words)
        val open: (ProgressStudentRow) -> Unit = { row -> onOpenStudent(row.userId, row.primaryPlan?.id) }
        if (page.students.isEmpty()) {
            PortalItemCard(
                title =
                    stringResource(
                        if (teacherOfClasses) R.string.insight_list_empty_class else R.string.insight_list_empty_mitra,
                        words.student,
                    ),
                lines = listOf(stringResource(R.string.insight_list_empty_text, words.student)),
            )
        }
        page.students.filterNot { it.former }.forEach { StudentRow(it, onOpen = { open(it) }, latest = latest) }
        val former = page.students.filter { it.former }
        if (former.isNotEmpty()) {
            PortalSectionHeader(
                title = stringResource(R.string.insight_former),
                text = stringResource(R.string.insight_former_note),
            )
            former.forEach { StudentRow(it, onOpen = { open(it) }, latest = latest) }
        }
    }
}

@Composable
private fun ClassSummaries(
    classes: List<ClassSummary>,
    words: PortalWords,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        PortalSectionHeader(
            title = stringResource(R.string.insight_classes_title),
            text = stringResource(R.string.insight_classes_note, words.student),
        )
        classes.forEach { item ->
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = GotestTheme.colors.textPrimary,
                )
                Text(
                    text =
                        item.averageCompletion?.let { stringResource(R.string.progress_percent, it) }
                            ?: stringResource(R.string.progress_none),
                    style = MaterialTheme.typography.headlineSmall,
                    color = GotestTheme.colors.textPrimary,
                )
                Body(
                    when {
                        item.averageCompletion != null -> {
                            stringResource(R.string.insight_class_average, item.studentCount, words.student)
                        }

                        item.studentCount == 0 -> {
                            stringResource(R.string.insight_class_empty, words.student)
                        }

                        else -> {
                            stringResource(R.string.insight_class_nothing_due)
                        }
                    },
                )
            }
        }
    }
}

/** One child: name (opens Perkembangan), classes, main plan, its three figures, and the topics per colour. */
@Composable
private fun StudentRow(
    row: ProgressStudentRow,
    onOpen: () -> Unit,
    latest: Map<Long, ProgressAttempt?>? = null,
) {
    val spacing = GotestTheme.spacing
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = spacing.sm) {
        Text(
            text = row.name,
            modifier = Modifier.clickable(role = Role.Button, onClick = onOpen),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.iconBrand,
        )
        if (row.classes.isNotEmpty()) Body(row.classes.joinToString(", "))
        // A parent first sees the last result; the plan line moves under it (T-061 P-22).
        if (latest != null && row.userId in latest) {
            Text(
                text = latest[row.userId]?.let { resultLine(it) } ?: stringResource(R.string.family_results_none),
                style = MaterialTheme.typography.bodySmall,
                color = GotestTheme.colors.textPrimary,
            )
        }
        Text(
            text = row.primaryPlan?.title ?: stringResource(R.string.insight_no_plan),
            style = MaterialTheme.typography.bodySmall,
            color = if (latest != null) GotestTheme.colors.textSecondary else GotestTheme.colors.textPrimary,
        )
        if (row.primaryPlan != null) {
            Figures(row)
            TopicCountsLine(row)
        }
        GotestButton(
            text = stringResource(R.string.insight_open_progress),
            onClick = onOpen,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
    }
}

@Composable
private fun Figures(row: ProgressStudentRow) {
    val spacing = GotestTheme.spacing
    Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Body(stringResource(R.string.progress_completion))
            val percent = row.completionPercent
            if (percent == null) {
                Body(stringResource(R.string.progress_none))
            } else {
                FigureText(stringResource(R.string.progress_percent, percent))
                GotestProgressBar(
                    progress = percent / PERCENT,
                    color = GotestTheme.colors.bgBrand,
                    trackColor = GotestTheme.colors.bgSubtle,
                )
            }
        }
        Column(modifier = Modifier.weight(WEEK_WEIGHT), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Body(stringResource(R.string.insight_week))
            val status = row.weekStatus
            if (status == null) {
                Body(stringResource(R.string.progress_none))
            } else {
                val (label, tone) = weekStatus(status)
                val text = if (status == NOTHING_DUE) R.string.insight_week_nothing_due else label
                GotestChip(text = stringResource(text), tone = tone)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Body(stringResource(R.string.insight_active_days))
            FigureText(stringResource(R.string.insight_days, row.streakDays))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicCountsLine(row: ProgressStudentRow) {
    val shown = row.topicCounts.shown()
    if (shown.isEmpty()) {
        Body(stringResource(R.string.insight_topics_empty))
        return
    }
    val spacing = GotestTheme.spacing
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        shown.forEach { (color, count) ->
            val (label, _) = topicColor(color)
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(DOT.dp).background(dotColor(color), CircleShape))
                Body(stringResource(R.string.insight_topic_count, count, stringResource(label).lowercase()))
            }
        }
    }
}

@Composable
private fun dotColor(color: String) =
    when (color) {
        "red" -> GotestTheme.colors.statusDanger
        "yellow" -> GotestTheme.colors.statusWarning
        "green" -> GotestTheme.colors.statusSuccess
        else -> GotestTheme.colors.borderStrong
    }

@Composable
private fun FigureText(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, color = GotestTheme.colors.textPrimary)
}

private const val PERCENT = 100f
private const val WEEK_WEIGHT = 1.3f
private const val DOT = 8
private const val NOTHING_DUE = "nothing_due"
