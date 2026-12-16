package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.AiDraft
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.ticked
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/**
 * Buat dengan AI of a keluarga (T-071 D5): a request written like a message, then the questions with a tick each and
 * "Jadikan Latihan", which saves the ticked ones and opens Tinjau.
 */
@Composable
internal fun FamilyAiScreen(
    state: PortalPageState<AiWorkPage, Unit>,
    view: AiView,
    children: List<FamilyChild>,
    actions: AiActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val generation = view.work.generation
    var picking by rememberSaveable { mutableStateOf(false) }
    var toggled by rememberSaveable(generation?.id) { mutableStateOf(emptyList<Long>()) }
    val chosen =
        generation
            ?.ticked(toggled.toSet())
            .orEmpty()
            .map { it.id }
            .toSet()
    PortalPageFrame(
        title = stringResource(R.string.bank_ai),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier.imePadding(),
        topActions = { AiHistoryButton(state.page, view, actions) },
        bottomBar = { page -> FamilyAiBar(page, view, state.busy, chosen, actions) },
    ) { page ->
        when {
            view.work.editing != null -> {
                AiEditForm(view, state.busy, actions)
            }

            view.run.running -> {
                AiProgress(view.run, stringResource(retryNote(view.settings.form.sourceFor(page.ai))), actions.onCancel)
            }

            generation == null -> {
                FamilyAiRequest(page, view, children, actions)
            }

            else -> {
                FamilyAiResult(
                    generation = generation,
                    picks = FamilyAiPicks(chosen) { id -> toggled = if (id in toggled) toggled - id else toggled + id },
                    page = page,
                    view = view,
                    busy = state.busy,
                    actions = actions,
                    onPickTopic = { picking = true },
                )
            }
        }
    }
    state.page?.takeIf { picking }?.let { page -> AiTopicSheet(page, view, actions) { picking = false } }
}

/** The ticked drafts, and what a tap on a tick does. */
private data class FamilyAiPicks(
    val ids: Set<Long>,
    val onToggle: (Long) -> Unit,
)

/** The field to ask with while nothing was made, then "Jadikan Latihan"; nothing while it runs or one is changed. */
@Composable
private fun FamilyAiBar(
    page: AiWorkPage,
    view: AiView,
    busy: Boolean,
    ticked: Set<Long>,
    actions: AiActions,
) {
    if (view.run.running || view.work.editing != null) return
    if (view.work.generation == null) {
        FamilyAiComposer(page, view, busy, actions)
        return
    }
    val count = view.saved + ticked.size
    val ready = !busy && view.run.revising == null
    FamilyBottomBar(
        primary =
            FamilyAction(
                text =
                    when {
                        busy && view.run.revising == null -> stringResource(R.string.editor_saving)
                        count > 0 -> stringResource(R.string.family_make_practice_n, count)
                        else -> stringResource(R.string.family_make_practice)
                    },
                onClick = { actions.onMakePractice(ticked) },
                enabled = ready && count > 0,
            ),
        summary = stringResource(R.string.family_ai_check_first),
        secondary = FamilyAction(stringResource(R.string.family_ai_change), actions.onAgain, enabled = ready),
    )
}

/** What was made: how far it is with Lanjutkan, the topic, every draft with its tick, and "Buat ulang". */
@Composable
private fun FamilyAiResult(
    generation: AiGeneration,
    picks: FamilyAiPicks,
    page: AiWorkPage,
    view: AiView,
    busy: Boolean,
    actions: AiActions,
    onPickTopic: () -> Unit,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        Text(
            text = generation.progress,
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        generation.message?.let { Body(it) }
        ContinueButton(generation, view.work.error != null, busy, actions)
    }
    view.work.error?.let { FieldError(it) }
    val drafts = generation.items
    if (drafts.isEmpty()) {
        Body(stringResource(if (view.saved > 0) R.string.family_ai_all_saved else R.string.family_ai_none))
    }
    drafts.forEachIndexed { index, draft -> FamilyDraftCard(draft, index + 1, picks, busy, actions) }
    FamilyRevise(drafts.map { it.id }.filter { it !in picks.ids }, view, busy, actions)
    if (drafts.isNotEmpty()) {
        val topics = view.maker.with(page.topics)
        val topic = topics.firstOrNull { it.id == view.settings.topicId }?.label
        FoldCard(
            title = stringResource(R.string.family_write_topic),
            summary = topic ?: stringResource(R.string.bank_no_topic),
        ) {
            TopicFieldRow(topics = topics, value = view.settings.topicId, onOpen = onPickTopic)
        }
    }
}

/** "Buat ulang" of the drafts without a tick, or how that goes with Batal. */
@Composable
private fun FamilyRevise(
    unticked: List<Long>,
    view: AiView,
    busy: Boolean,
    actions: AiActions,
) {
    val line = view.run.revising
    if (line != null) {
        NoticeBox(text = line, tone = NoticeTone.Info)
        GotestButton(
            text = stringResource(R.string.people_cancel),
            onClick = actions.onCancel,
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
    } else if (unticked.isNotEmpty()) {
        AiButton(stringResource(R.string.family_ai_redo_unticked, unticked.size), !busy) {
            actions.onRevise(unticked, true)
        }
    }
}

/** One draft: its tick, what the check says, the question with key and pembahasan, and what can be done with it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FamilyDraftCard(
    draft: AiDraft,
    number: Int,
    picks: FamilyAiPicks,
    busy: Boolean,
    actions: AiActions,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        PlanCheckRow(
            label = stringResource(R.string.family_question_n, number),
            checked = draft.id in picks.ids,
            onToggle = { if (!busy) picks.onToggle(draft.id) },
        )
        if (draft.labelText.isNotBlank()) GotestChip(text = draft.labelText, tone = labelTone(draft))
        AiDraftQuestion(draft)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
            AiButton(stringResource(R.string.ai_edit_first), !busy) { actions.onEdit(draft) }
            AiButton(stringResource(R.string.ai_redo), !busy) { actions.onRevise(listOf(draft.id), true) }
            GotestButton(
                text = stringResource(R.string.ai_discard),
                onClick = { actions.onDiscard(draft) },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
                enabled = !busy,
                contentColor = GotestTheme.colors.statusDanger,
            )
        }
    }
}
