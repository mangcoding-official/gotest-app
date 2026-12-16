package com.gotest.app.feature.mitra.ui.progress

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.ProgressStudent
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.family.FamilyChildPicker
import com.gotest.app.feature.mitra.ui.family.childLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.MitraProgress
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import com.gotest.app.feature.ruang.domain.ProgressSubject

/** What a parent does on Perkembangan, besides the plan's own actions. */
data class FamilyProgressActions(
    val student: StudentProgressActions,
    val onChooseChild: (Long) -> Unit = {},
    /** Beri Latihan, for a subject by name or for any. */
    val onGivePractice: (subject: String?) -> Unit = {},
    val onOpenAttempt: (ProgressAttempt, ProgressStudent) -> Unit = { _, _ -> },
)

/**
 * Perkembangan of one child for a parent (T-071 D1): which child, three figures, the share of correct answers over
 * time and per subject, the plan when there is one, and Riwayat. The bar gives a Latihan for the weakest subject; a
 * child who left the family has no bar.
 */
@Composable
fun FamilyProgressScreen(
    state: PortalPageState<StudentProgressPage, StudentProgressDialog>,
    children: List<FamilyChild>,
    actions: FamilyProgressActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val student = state.page?.student
    // The pills name the child already; a child who left is not among them.
    val picker = children.size > 1 && student?.former != true
    PortalPageFrame(
        title = stringResource(R.string.family_progress_title),
        state = state,
        actions = actions.student.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = student?.takeUnless { picker }?.let { studentLabel(it, children) },
        bottomBar = { page -> if (!page.student.former) GiveBar(page.progress.subjects, actions.onGivePractice) },
    ) { page ->
        if (picker) {
            FamilyChildPicker(
                children = children,
                selectedId = page.student.id,
                onSelect = { actions.onChooseChild(it.userId) },
            )
        }
        FamilyProgressContent(page, state.busy, actions)
    }
}

@Composable
private fun studentLabel(
    student: ProgressStudent,
    children: List<FamilyChild>,
): String =
    if (student.former) {
        stringResource(R.string.family_progress_former, student.name)
    } else {
        children.firstOrNull { it.userId == student.id }?.let { childLabel(it) } ?: student.name
    }

@Composable
private fun ColumnScope.FamilyProgressContent(
    page: StudentProgressPage,
    busy: Boolean,
    actions: FamilyProgressActions,
) {
    val attempts = page.progress.attempts
    if (attempts.isEmpty()) {
        GotestCard(modifier = Modifier.fillMaxWidth()) {
            Body(stringResource(R.string.family_progress_empty, page.student.name))
        }
    } else {
        ProgressNumbers(familyProgressNumbers(attempts))
        TrendCard(attempts)
        if (page.progress.subjects.isNotEmpty()) SubjectsCard(page.progress.subjects)
    }
    val plan = page.planProgress
    if (plan != null && page.plans.isNotEmpty()) {
        PlanPart(page, plan, PlanPartSpec(portalWords(family = true), family = true, busy = busy), actions.student)
    }
    page.openPractice?.takeIf { it.isNotEmpty() && !page.student.former }?.let { UnfinishedCard(it) }
    if (attempts.isNotEmpty()) {
        HistoryCard(attempts = attempts, onOpen = { actions.onOpenAttempt(it, page.student) })
    }
}

@Composable
private fun GiveBar(
    subjects: List<ProgressSubject>,
    onGive: (subject: String?) -> Unit,
) {
    val weakest = weakestSubject(subjects)
    FamilyBottomBar(
        primary =
            FamilyAction(
                text =
                    weakest?.let { stringResource(R.string.family_progress_give_subject, it.name) }
                        ?: stringResource(R.string.family_progress_give),
                onClick = { onGive(weakest?.name) },
            ),
        summary = weakest?.let { stringResource(R.string.family_progress_weakest, it.name, it.percent) },
    )
}

@Preview(showBackground = true, widthDp = 440, heightDp = 1000)
@Composable
private fun FamilyProgressScreenPreview() {
    GotestTheme {
        FamilyProgressScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        StudentProgressPage(
                            organization = MitraRef("Keluarga Raka", "RAKA"),
                            student = ProgressStudent(1, "Raka"),
                            progress =
                                MitraProgress(
                                    attempts =
                                        listOf(
                                            previewAttempt(1, "2026-12-08T03:00:00+00:00", 4),
                                            previewAttempt(2, "2026-12-10T03:00:00+00:00", 6),
                                        ),
                                    subjects = listOf(ProgressSubject("Matematika", 10, 20, 50)),
                                ),
                        ),
                ),
            children = listOf(FamilyChild(1, "Raka", "sd"), FamilyChild(2, "Nisa", "smp")),
            actions = FamilyProgressActions(StudentProgressActions(PortalFrameActions({}, {}, {}))),
            snackbar = remember { SnackbarHostState() },
        )
    }
}

private fun previewAttempt(
    id: Long,
    at: String,
    correct: Int,
) = ProgressAttempt(
    id = id,
    kind = ProgressAttempt.KIND_PRACTICE,
    title = "Latihan Matematika",
    submittedAt = at,
    correct = correct,
    total = PREVIEW_TOTAL,
    percent = correct * PREVIEW_TOTAL,
    score = correct * PREVIEW_TOTAL.toDouble(),
)

private const val PREVIEW_TOTAL = 10
