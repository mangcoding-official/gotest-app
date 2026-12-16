package com.gotest.app.feature.mitra.ui.bank

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.ObserveAsEvents
import com.gotest.app.feature.mitra.domain.BankEditorPage
import com.gotest.app.feature.mitra.domain.KeyDraft
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.exams.AnswerSections
import com.gotest.app.feature.mitra.ui.exams.DraftField
import com.gotest.app.feature.mitra.ui.exams.EditorButtonActions
import com.gotest.app.feature.mitra.ui.exams.EditorButtons
import com.gotest.app.feature.mitra.ui.exams.EditorSection
import com.gotest.app.feature.mitra.ui.exams.EditorState
import com.gotest.app.feature.mitra.ui.exams.ImageErrorEffect
import com.gotest.app.feature.mitra.ui.exams.ImageTarget
import com.gotest.app.feature.mitra.ui.exams.KeyForm
import com.gotest.app.feature.mitra.ui.exams.PartEditorActions
import com.gotest.app.feature.mitra.ui.exams.PromptSection
import com.gotest.app.feature.mitra.ui.exams.QuestionForm
import com.gotest.app.feature.mitra.ui.exams.elsewhere
import com.gotest.app.feature.mitra.ui.exams.questionTypeLabel
import com.gotest.app.feature.mitra.ui.exams.rememberImagePicker
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/** Where the question editor leads. */
data class BankQuestionNavigation(
    val onBack: () -> Unit,
    /** A copy opens in place of this question. */
    val onOpenQuestion: (Long) -> Unit,
    val onPickPassage: () -> Unit,
    val onOpenWeb: (path: String) -> Unit,
    val onOpenSettings: () -> Unit,
    /** Tinjau Latihan with the questions written here (a keluarga, T-071 D4). */
    val onReview: (List<Long>) -> Unit = {},
)

/** Everything the editor does. */
data class BankQuestionActions(
    val frame: PortalFrameActions,
    val onChange: (QuestionDraft) -> Unit = {},
    val onExtras: ((BankQuestionExtras) -> BankQuestionExtras) -> Unit = {},
    val onPick: (ImageTarget) -> Unit = {},
    val onSubmit: (AfterSave) -> Unit = {},
    val onCopy: () -> Unit = {},
    val onRestore: () -> Unit = {},
    val onFix: (Boolean) -> Unit = {},
    val onEditKey: (KeyDraft) -> Unit = {},
    val onAskKey: () -> Unit = {},
    val onDialog: (BankQuestionDialog?) -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onCreateTopic: (TopicFields) -> Unit = {},
    val onPickPassage: () -> Unit = {},
    val onOpenWeb: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

/** What the editor shows besides the page: the form, the rows above it, and the topic being made. */
data class BankQuestionView(
    val editor: EditorState<QuestionDraft>,
    val extras: BankQuestionExtras,
    val maker: TopicMakerState,
    val writable: Boolean,
    val isNew: Boolean,
    val manager: Boolean,
    val words: PortalWords,
    /** How many questions were saved here since the page opened (a keluarga). */
    val written: Int = 0,
)

@Composable
fun BankQuestionRoute(
    navigation: BankQuestionNavigation,
    pickedPassage: PassageChoice?,
    onPassageClear: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BankQuestionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val extras by viewModel.extras.collectAsStateWithLifecycle()
    val maker by viewModel.topicMaker.state.collectAsStateWithLifecycle()
    val written by viewModel.written.ids.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    ObserveAsEvents(viewModel.written.review, navigation.onReview)
    PortalEffectsHandler(
        viewModel.effects,
        snackbar,
        onClose = navigation.onBack,
        onOpenWeb = navigation.onOpenWeb,
        onOpenItem = navigation.onOpenQuestion,
    )
    val clear by rememberUpdatedState(onPassageClear)
    LaunchedEffect(pickedPassage) {
        if (pickedPassage != null) {
            viewModel.editExtras { it.copy(passage = pickedPassage) }
            clear()
        }
    }
    ImageErrorEffect(editor.imageError, snackbar, viewModel::clearImageError)
    val pick = rememberImagePicker { target, uri -> viewModel.upload(uri, target) }
    BankQuestionScreen(
        state = state,
        view =
            BankQuestionView(
                editor,
                extras,
                maker,
                viewModel.writable,
                viewModel.isNew,
                viewModel.manager,
                portalWords(viewModel.family),
                written.size,
            ),
        actions =
            BankQuestionActions(
                frame = PortalFrameActions(viewModel::back, viewModel::retry, viewModel::pullRefresh),
                onChange = viewModel::edit,
                onExtras = viewModel::editExtras,
                onPick = pick,
                onSubmit = viewModel::submit,
                onCopy = viewModel::copy,
                onRestore = viewModel::restore,
                onFix = viewModel::fix,
                onEditKey = viewModel::editKey,
                onAskKey = viewModel::askKey,
                onDialog = viewModel::open,
                onConfirm = viewModel::confirm,
                onCreateTopic = { fields ->
                    viewModel.topicMaker.make(fields) { topic -> viewModel.editExtras { it.copy(topicId = topic.id) } }
                },
                onPickPassage = navigation.onPickPassage,
                onOpenWeb = viewModel::openWeb,
                onOpenSettings = navigation.onOpenSettings,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * Tulis Soal, Ubah Soal, or Soal (web Mitra/Bank/Edit): the Ujian form with Topik and Naratif above it, or the question
 * read only with Buat Salinan and Perbaiki Kunci.
 */
@Composable
fun BankQuestionScreen(
    state: PortalPageState<BankEditorPage, BankQuestionDialog>,
    view: BankQuestionView,
    actions: BankQuestionActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val family = view.words.family
    val scroll = rememberScrollState()
    // "Soal berikutnya": the empty form is read from its first field.
    LaunchedEffect(view.written) { if (family && view.written > 0) scroll.animateScrollTo(0) }
    PortalPageFrame(
        title = stringResource(view.titleRes()),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = if (family) modifier.imePadding() else modifier,
        scrollState = scroll,
        bottomBar = { page -> if (family && view.writable) FamilyQuestionBar(page, state, view, actions) },
        topActions = {
            state.page?.let {
                MoreMenu(
                    questionMenu(it, actions),
                    stringResource(R.string.bank_question_menu),
                )
            }
        },
    ) { page ->
        if (page.readOnly) BankReadOnlyNotice(view.manager, actions.onOpenSettings)
        val fixing = view.extras.fixing
        when {
            fixing != null && page.meta?.canFixKey == true -> {
                KeyForm(
                    fixing,
                    state,
                    PartEditorActions(
                        frame = actions.frame.copy(onBack = { actions.onFix(false) }),
                        onChange = actions.onEditKey,
                        onSubmit = actions.onAskKey,
                    ),
                )
            }

            !view.writable && page.question != null -> {
                BankQuestionRead(page, view, actions)
            }

            else -> {
                BankQuestionForm(page, state, view, actions)
            }
        }
    }
    BankQuestionDialogs(state, view, actions)
}

@StringRes
private fun BankQuestionView.titleRes(): Int =
    when {
        isNew -> R.string.bank_write
        writable -> R.string.editor_edit_question
        else -> R.string.bank_question
    }

/** Buat Salinan, Arsipkan or Pulihkan, and Hapus of a saved question (web "Aksi soal"). */
@Composable
private fun questionMenu(
    page: BankEditorPage,
    actions: BankQuestionActions,
): List<CardAction> {
    val meta = page.meta
    if (meta == null || page.question == null || page.readOnly) return emptyList()
    return listOfNotNull(
        CardAction(stringResource(R.string.content_copy), actions.onCopy),
        CardAction(stringResource(R.string.bank_archive), { actions.onDialog(BankQuestionDialog.Archive) })
            .takeIf { meta.canEdit && !meta.archived },
        CardAction(stringResource(R.string.bank_restore), actions.onRestore).takeIf { meta.canEdit && meta.archived },
        CardAction(
            stringResource(R.string.editor_delete),
            { actions.onDialog(BankQuestionDialog.Delete) },
            danger = true,
        ).takeIf { meta.canEdit && meta.deletable },
    )
}

/** The form (web ExamQuestionForm with `bank`): Topik and Naratif, the type, the question, its answers, pembahasan. */
@Composable
private fun BankQuestionForm(
    page: BankEditorPage,
    state: PortalPageState<BankEditorPage, BankQuestionDialog>,
    view: BankQuestionView,
    actions: BankQuestionActions,
) {
    val editor = view.editor
    if (editor.unsupported) {
        NoticeBox(text = stringResource(R.string.editor_unsupported), tone = NoticeTone.Info)
        GotestButton(
            text = stringResource(R.string.editor_formula_web),
            onClick = actions.onOpenWeb,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
        )
        return
    }
    val draft = editor.draft ?: return
    val form = QuestionForm(draft, state.errors, editor.uploading, view.words, actions.onChange, actions.onPick)
    if (view.words.family) {
        FamilyQuestionFields(page, form, view, actions)
    } else {
        PortalQuestionFields(page, form, state, view, actions)
    }
}

/** The form outside a keluarga, as on the web, with its buttons at the end. */
@Composable
private fun PortalQuestionFields(
    page: BankEditorPage,
    form: QuestionForm,
    state: PortalPageState<BankEditorPage, BankQuestionDialog>,
    view: BankQuestionView,
    actions: BankQuestionActions,
) {
    val uploading = view.editor.uploading != null
    BankHeader(page, view, state.errors, actions)
    BankTypeSection(form, view.isNew)
    PromptSection(form)
    AnswerSections(form)
    EditorSection(title = stringResource(R.string.bank_explanation)) {
        DraftField(form, "explanation", stringResource(R.string.editor_explanation_placeholder))
    }
    if (view.isNew) {
        GotestButton(
            text = stringResource(R.string.bank_save_again),
            onClick = { actions.onSubmit(AfterSave.Again) },
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
            enabled = !state.busy && !uploading,
        )
    }
    EditorButtons(
        submitText = stringResource(R.string.people_save),
        state = state,
        errors = state.errors.elsewhere(FORM_FIELDS),
        uploading = uploading,
        actions = EditorButtonActions(actions.frame.onBack) { actions.onSubmit(AfterSave.Close) },
    )
}

/** Topik and Naratif above the form (web `header`). */
@Composable
private fun BankHeader(
    page: BankEditorPage,
    view: BankQuestionView,
    errors: Map<String, String>,
    actions: BankQuestionActions,
) {
    val passage = view.extras.passage
    EditorSection(title = stringResource(R.string.bank_question_place)) {
        TopicFieldRow(
            topics = view.maker.with(page.topics),
            value = view.extras.topicId,
            onOpen = { actions.onDialog(BankQuestionDialog.Topic) },
            hint = stringResource(R.string.bank_topic_hint),
            error = errors["partnerTopicId"],
        )
        Text(
            text = stringResource(R.string.bank_passage),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textPrimary,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = passage?.let { passageLabel(it) } ?: stringResource(R.string.bank_passage_none),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = if (passage == null) GotestTheme.colors.textSecondary else GotestTheme.colors.textPrimary,
            )
            GotestButton(
                text =
                    stringResource(
                        if (passage ==
                            null
                        ) {
                            R.string.bank_passage_pick
                        } else {
                            R.string.bank_passage_change
                        },
                    ),
                onClick = actions.onPickPassage,
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
            )
        }
        if (passage != null) {
            GotestButton(
                text = stringResource(R.string.bank_passage_release),
                onClick = { actions.onExtras { it.copy(passage = null) } },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
                contentColor = GotestTheme.colors.statusDanger,
            )
        }
        errors["stimulusId"]?.let { FieldError(it) }
    }
}

/** "Gotest · Bacaan Tata Surya" for a Gotest narrative, else its name. */
@Composable
private fun passageLabel(passage: PassageChoice): String =
    if (passage.gotest) stringResource(R.string.bank_passage_gotest, passageName(passage)) else passageName(passage)

@Composable
private fun BankTypeSection(
    form: QuestionForm,
    isNew: Boolean,
) {
    EditorSection(title = stringResource(R.string.editor_type)) { QuestionTypeChoice(form, isNew) }
}

/** Tipe soal: the five types for a new question; a saved question keeps its type. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuestionTypeChoice(
    form: QuestionForm,
    isNew: Boolean,
) {
    val draft = form.draft
    if (isNew) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            QuestionDraft.TYPES.forEach { type ->
                GotestFilterPill(
                    questionTypeLabel(type),
                    draft.type == type,
                    { form.onChange(draft.copy(type = type)) },
                )
            }
        }
    } else {
        Text(
            text = questionTypeLabel(draft.type),
            style = MaterialTheme.typography.bodyMedium,
            color = GotestTheme.colors.textPrimary,
        )
    }
}

/** The fields the form shows its messages under; any other message shows above the buttons (web `elsewhere`). */
private val FORM_FIELDS =
    listOf("prompt", "mediaPath", "content", "answerKey", "explanation", "partnerTopicId", "stimulusId")
