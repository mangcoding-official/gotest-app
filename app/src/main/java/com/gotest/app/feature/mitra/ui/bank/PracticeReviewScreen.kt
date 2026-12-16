package com.gotest.app.feature.mitra.ui.bank

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestIconButton
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.BuilderDraft
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.PracticeTimer
import com.gotest.app.feature.mitra.domain.passageUnits
import com.gotest.app.feature.mitra.domain.plainText
import com.gotest.app.feature.mitra.ui.exams.questionTypeLabel
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.family.FamilyDetail
import com.gotest.app.feature.mitra.ui.family.FamilySuccessScreen
import com.gotest.app.feature.mitra.ui.family.FamilyTarget
import com.gotest.app.feature.mitra.ui.family.giveLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.rememberPortalSharing
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/** Everything Tinjau Latihan does. */
internal data class PracticeReviewActions(
    val frame: PortalFrameActions,
    val onEdit: ((BuilderDraft) -> BuilderDraft) -> Unit = {},
    val onGive: () -> Unit = {},
)

/** [onDone] leaves Tinjau and the page the questions were written or made on. */
@Composable
fun PracticeReviewRoute(
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PracticeReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val review by viewModel.review.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    val draft = review.draft
    if (review.sent && draft != null) {
        PracticeReviewSent(draft, state.page?.children.orEmpty(), onDone, modifier)
    } else {
        PracticeReviewScreen(
            state = state,
            review = review,
            actions =
                PracticeReviewActions(
                    frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                    onEdit = viewModel::edit,
                    onGive = viewModel::give,
                ),
            snackbar = snackbar,
            modifier = modifier,
        )
    }
}

/**
 * Tinjau Latihan (T-071 D4): the name, who gets it, the questions with their order, and Pengaturan lain closed; the bar
 * gives it, or tries again when the questions are saved but the Latihan did not get through.
 */
@Composable
internal fun PracticeReviewScreen(
    state: PortalPageState<PracticeReviewPage, Unit>,
    review: PracticeReview,
    actions: PracticeReviewActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(R.string.family_review_title),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier.imePadding(),
        bottomBar = { page -> ReviewGiveBar(review, page.children, state.busy, actions.onGive) },
    ) { page ->
        val draft = review.draft ?: return@PortalPageFrame
        GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.lg) {
            GotestTextField(
                value = draft.name,
                onValueChange = { name -> actions.onEdit { it.copy(name = name.take(REVIEW_TEXT_MAX)) } },
                label = stringResource(R.string.family_review_name),
                supportingText = state.error("name"),
                isError = state.error("name") != null,
            )
            FamilyTarget(page.children)
        }
        Text(
            text = stringResource(R.string.content_questions, draft.total),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        ReviewQuestions(draft, actions.onEdit)
        NoticeBox(text = stringResource(R.string.family_review_private), tone = NoticeTone.Info)
        ReviewSettings(draft, state.errors, actions.onEdit)
    }
}

/** "Berikan ke Raka"; after a failure what is safe, why, and "Coba lagi". */
@Composable
private fun ReviewGiveBar(
    review: PracticeReview,
    children: List<FamilyChild>,
    busy: Boolean,
    onGive: () -> Unit,
) {
    val give =
        when {
            busy -> stringResource(R.string.family_review_giving)
            review.failed -> stringResource(R.string.ai_try_again)
            else -> giveLabel(children)
        }
    FamilyBottomBar(
        primary = FamilyAction(give, onGive, enabled = !busy && (review.draft?.total ?: 0) > 0),
        summary =
            listOfNotNull(stringResource(R.string.family_review_failed), review.reason)
                .joinToString(" ")
                .takeIf { review.failed },
    )
}

/** The questions in order; those of one bacaan move and leave together. */
@Composable
private fun ReviewQuestions(
    draft: BuilderDraft,
    onEdit: ((BuilderDraft) -> BuilderDraft) -> Unit,
) {
    val units =
        passageUnits(
            draft.sections
                .firstOrNull()
                ?.questions
                .orEmpty(),
        )
    if (units.isEmpty()) Body(stringResource(R.string.family_review_empty))
    var first = 1
    units.forEachIndexed { index, unit ->
        ReviewUnit(
            unit = unit,
            first = first,
            place = index to units.size,
            onMove = { delta -> onEdit { it.section(0) { part -> part.move(index, delta) } } },
            onRemove = { onEdit { it.section(0) { part -> part.without(unit.map { row -> row.id }.toSet()) } } },
        )
        first += unit.size
    }
}

@Composable
private fun ReviewUnit(
    unit: List<PickRow>,
    first: Int,
    place: Pair<Int, Int>,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (index, count) = place
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text =
                    if (unit.size > 1) {
                        stringResource(R.string.family_question_range, first, first + unit.size - 1)
                    } else {
                        stringResource(R.string.family_question_n, first)
                    },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = GotestTheme.colors.textSecondary,
            )
            GotestIconButton(
                icon = GotestIcons.Linear.ArrowUp,
                contentDescription = stringResource(R.string.exam_paper_up),
                onClick = { onMove(-1) },
                enabled = index > 0,
            )
            GotestIconButton(
                icon = GotestIcons.Linear.ArrowDown,
                contentDescription = stringResource(R.string.exam_paper_down),
                onClick = { onMove(1) },
                enabled = index < count - 1,
            )
            GotestIconButton(
                icon = GotestIcons.Linear.Trash,
                contentDescription = stringResource(R.string.build_remove),
                onClick = onRemove,
            )
        }
        unit.first().passage?.let { Body(stringResource(R.string.family_passage_line, familyPassageName(it))) }
        unit.forEach { row ->
            Text(
                text = plainText(row.prompt).ifEmpty { stringResource(R.string.bank_picture_question) },
                style = MaterialTheme.typography.bodyMedium,
                color = GotestTheme.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Body(listOfNotNull(questionTypeLabel(row.type), row.topicName).joinToString(" · "))
        }
    }
}

/** "Latihan terkirim ke Raka": Back and Selesai leave for good, so the Latihan is not given twice. */
@Composable
private fun PracticeReviewSent(
    draft: BuilderDraft,
    children: List<FamilyChild>,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDone)
    val sharing = rememberPortalSharing()
    val child = children.singleOrNull()?.name
    val message =
        child?.let { stringResource(R.string.family_practice_message_one, it, draft.name) }
            ?: stringResource(R.string.family_practice_message_all, draft.name)
    FamilySuccessScreen(
        title =
            child?.let { stringResource(R.string.family_practice_sent_one, it) }
                ?: stringResource(R.string.family_practice_sent_all),
        message =
            child?.let { stringResource(R.string.family_practice_sent_text_one, it) }
                ?: stringResource(R.string.family_practice_sent_text_all),
        details =
            listOf(
                FamilyDetail(stringResource(R.string.family_practice_sent_name), draft.name),
                FamilyDetail(
                    stringResource(R.string.family_practice_sent_content),
                    stringResource(R.string.content_questions, draft.total),
                ),
                FamilyDetail(stringResource(R.string.family_practice_sent_time), reviewTime(draft)),
            ),
        primary = FamilyAction(stringResource(R.string.family_practice_done), onDone),
        modifier = modifier,
        secondary = FamilyAction(stringResource(R.string.family_practice_share), { sharing.share(message) }),
    )
}

/** "Tanpa batas waktu", "30 menit", or "90 detik per soal"; the kind of limit while its number is empty. */
@Composable
internal fun reviewTime(draft: BuilderDraft): String {
    val minutes = draft.durationMinutes.toIntOrNull()
    val seconds = draft.perQuestionSeconds.toIntOrNull()
    return when (draft.timerMode) {
        PracticeTimer.PACKAGE -> {
            minutes?.let { stringResource(R.string.practice_timer_minutes, it) }
                ?: stringResource(R.string.build_timer_package)
        }

        PracticeTimer.PER_QUESTION -> {
            seconds?.let { stringResource(R.string.practice_timer_seconds, it) }
                ?: stringResource(R.string.build_timer_question)
        }

        else -> {
            stringResource(R.string.practice_timer_none)
        }
    }
}

/** The longest name and note the server takes. */
internal const val REVIEW_TEXT_MAX = 255
