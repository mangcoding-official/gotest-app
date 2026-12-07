package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.richtext.RichText
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PreviewBlock
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

@Composable
fun ExamPreviewRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExamPreviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    ExamPreviewScreen(
        state = state,
        frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * Pratinjau of a paper (web Mitra/Exams/Preview): the paper as a student works it, with the same question views as the
 * student's Ujian, in a random order; answers are only tried here and nothing is saved.
 */
@Composable
fun ExamPreviewScreen(
    state: PortalPageState<QuizPreviewPage, ExamPreviewDialog>,
    frame: PortalFrameActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = state.page?.assessment?.title ?: stringResource(R.string.exam_preview_subtitle),
        state = state,
        actions = frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = stringResource(R.string.exam_preview_subtitle),
    ) { preview ->
        NoticeBox(text = stringResource(R.string.exam_preview_note), tone = NoticeTone.Info)
        preview.assessment.instructions?.takeIf { it.isNotBlank() }?.let {
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
                Text(
                    text = stringResource(R.string.plans_preview_instructions),
                    style = MaterialTheme.typography.titleSmall,
                    color = GotestTheme.colors.textPrimary,
                )
                RichText(content = it, isHtml = true, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (preview.items.isEmpty()) Body(stringResource(R.string.exam_preview_empty))
        val items = preview.items.associateBy { it.id }
        preview.blocks.forEach { block -> PreviewBlock(block, items) }
    }
}
