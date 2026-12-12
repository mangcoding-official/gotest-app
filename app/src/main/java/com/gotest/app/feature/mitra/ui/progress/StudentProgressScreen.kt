package com.gotest.app.feature.mitra.ui.progress

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.ui.space.MitraProgressView

/** What Perkembangan does besides its frame. */
data class StudentProgressActions(
    val frame: PortalFrameActions,
    val onChoosePlan: (Long) -> Unit = {},
    val onMakePrimary: () -> Unit = {},
    val onSuggestion: () -> Unit = {},
    /** Buka rencana: the plan of the app, by id. */
    val onOpenPlan: (Long) -> Unit = {},
)

@Composable
fun StudentProgressRoute(
    onBack: () -> Unit,
    onOpenPlan: (PortalEffect.OpenPlan) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StudentProgressViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenPlan = onOpenPlan)
    // Back from the plan: the progress again, as the web reloads it.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    StudentProgressScreen(
        state = state,
        words = portalWords(viewModel.family),
        family = viewModel.family,
        actions =
            StudentProgressActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onChoosePlan = viewModel::choosePlan,
                onMakePrimary = viewModel::makePrimary,
                onSuggestion = viewModel::addSuggestion,
                onOpenPlan = { id -> onOpenPlan(PortalEffect.OpenPlan(id)) },
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** Perkembangan in one column: the plan's progress first when there is one, then Try Out and Latihan (web order). */
@Composable
fun StudentProgressScreen(
    state: PortalPageState<StudentProgressPage, StudentProgressDialog>,
    words: PortalWords,
    family: Boolean,
    actions: StudentProgressActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = page?.student?.name ?: words.studentCap,
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = page?.let { studentDetails(it) },
    ) { loaded ->
        val progress = loaded.planProgress
        if (progress != null && loaded.plans.isNotEmpty()) {
            PlanPart(loaded, progress, PlanPartSpec(words, family, state.busy), actions)
            PortalSectionHeader(stringResource(R.string.insight_attempts_title))
        }
        if (loaded.progress.attempts.isEmpty()) {
            // A keluarga has no Try Out: the web's family text (Mitra/Students/Progress).
            Body(
                if (family) {
                    stringResource(R.string.insight_attempts_empty_family)
                } else {
                    stringResource(R.string.insight_attempts_empty, words.studentCap)
                },
            )
        } else {
            MitraProgressView(loaded.progress)
        }
    }
}

/** "email · XI IPA 1, XI IPA 2 · Sudah keluar dari Mitra" under the name (web `details`). */
@Composable
private fun studentDetails(page: StudentProgressPage): String {
    val student = page.student
    val former = stringResource(R.string.insight_former)
    return listOfNotNull(
        student.email?.ifEmpty { null },
        student.classes.takeIf { it.isNotEmpty() }?.joinToString(", "),
        former.takeIf { student.former },
    ).joinToString(" · ")
}
