package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.feature.mitra.domain.GroupDraft
import com.gotest.app.feature.mitra.domain.KeyDraft
import com.gotest.app.feature.mitra.domain.asObject
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.ExamContent
import com.gotest.app.feature.ruang.domain.ExamItemType
import com.gotest.app.feature.ruang.ui.work.ExamAnswerArea

/** Everything the passage and key forms do. */
data class PartEditorActions<D>(
    val frame: PortalFrameActions,
    val onChange: (D) -> Unit = {},
    val onPick: (ImageTarget) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onOpenWeb: () -> Unit = {},
)

@Composable
fun GroupEditorRoute(
    navigation: PaperEditorNavigation,
    modifier: Modifier = Modifier,
    viewModel: GroupEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onClose = {
        navigation.onDone(null)
    }, onOpenWeb = navigation.onOpenWeb)
    ImageErrorEffect(editor.imageError, snackbar, viewModel::clearImageError)
    val pick = rememberImagePicker { target, uri -> viewModel.upload(uri, target) }
    GroupEditorScreen(
        state = state,
        editor = editor,
        isNew = viewModel.isNew,
        actions =
            PartEditorActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onChange = viewModel::edit,
                onPick = pick,
                onSubmit = viewModel::submit,
                onOpenWeb = viewModel::openWeb,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** Tambah Naratif or Ubah Naratif (web ExamGroupForm): a title, the text, and a picture several questions share. */
@Composable
fun GroupEditorScreen(
    state: PortalPageState<PaperSource, EditorConfirm>,
    editor: EditorState<GroupDraft>,
    isNew: Boolean,
    actions: PartEditorActions<GroupDraft>,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(if (isNew) R.string.editor_add_group else R.string.editor_edit_group),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = state.page?.title,
    ) {
        val draft = editor.draft
        EditorNotice(editor, actions.onOpenWeb)
        if (draft != null) {
            EditorSection(title = stringResource(R.string.editor_passage)) {
                GotestTextField(
                    value = draft.title,
                    onValueChange = { actions.onChange(draft.copy(title = it.take(TITLE_MAX))) },
                    label = stringResource(R.string.editor_group_title),
                    placeholder = stringResource(R.string.editor_group_title_placeholder),
                    supportingText = state.error("title"),
                    isError = state.error("title") != null,
                )
                RichTextField(
                    field = draft.passage,
                    onChange = { actions.onChange(draft.copy(passage = it)) },
                    spec = RichFieldSpec(placeholder = stringResource(R.string.editor_passage_placeholder)),
                    onPickImage = { at -> actions.onPick(ImageTarget.Inline(PASSAGE, at)) },
                    uploading = editor.uploading is ImageTarget.Inline,
                )
                Body(stringResource(R.string.editor_formula_hint))
                EditorImageField(
                    image =
                        ImageSlot(
                            draft.mediaPath,
                            draft.mediaUrl,
                            stringResource(R.string.editor_passage_picture),
                            editor.uploading == ImageTarget.Passage,
                        ),
                    actions =
                        ImageSlotActions(
                            onPick = { actions.onPick(ImageTarget.Passage) },
                            onRemove = { actions.onChange(draft.copy(mediaPath = null, mediaUrl = null)) },
                        ),
                )
                state.errors.under("passage", "mediaPath").forEach { FieldError(it) }
            }
            EditorButtons(
                submitText = stringResource(if (isNew) R.string.editor_add_group else R.string.editor_save_group),
                state = state,
                errors = state.errors.elsewhere(listOf("title", "passage", "mediaPath")),
                uploading = editor.uploading != null,
                actions = EditorButtonActions(actions.frame.onBack, actions.onSubmit),
            )
        }
    }
}

@Composable
fun KeyEditorRoute(
    navigation: PaperEditorNavigation,
    modifier: Modifier = Modifier,
    viewModel: KeyEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val words = portalWords(viewModel.family)
    val saved = stringResource(R.string.editor_key_saved, viewModel.number, words.student)
    PortalEffectsHandler(viewModel.effects, snackbar, onClose = {
        navigation.onDone(saved)
    }, onOpenWeb = navigation.onOpenWeb)
    KeyEditorScreen(
        state = state,
        editor = editor,
        words = words,
        number = viewModel.number,
        actions =
            PartEditorActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onChange = viewModel::edit,
                onSubmit = viewModel::ask,
                onConfirm = viewModel::confirm,
                onDismiss = { viewModel.open(null) },
                onOpenWeb = viewModel::openWeb,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * Perbaiki kunci (web ExamKeyForm): the question as a student sees it with its key picked, or Isian singkat's
 * accepted answers, a note, and "Simpan kunci baru soal N?" that scores every collected attempt again.
 */
@Composable
fun KeyEditorScreen(
    state: PortalPageState<PaperSource, EditorConfirm>,
    editor: EditorState<KeyDraft>,
    words: PortalWords,
    number: Int,
    actions: PartEditorActions<KeyDraft>,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(R.string.editor_fix_key_title, number),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = state.page?.title,
    ) {
        val draft = editor.draft
        EditorNotice(editor, actions.onOpenWeb)
        if (draft != null) KeyForm(draft, state, actions)
    }
    val draft = editor.draft
    if (draft != null && state.dialog == EditorConfirm.SaveKey) {
        val quiz = state.page?.quiz == true
        PortalConfirm(
            title = stringResource(R.string.editor_key_confirm_title, number),
            message =
                stringResource(
                    if (quiz) R.string.editor_key_confirm_quiz else R.string.editor_key_confirm_exam,
                    words.student,
                ),
            confirmText = stringResource(R.string.editor_key_save),
            onConfirm = actions.onConfirm,
            onDismiss = actions.onDismiss,
        )
    }
}

@Composable
private fun KeyForm(
    draft: KeyDraft,
    state: PortalPageState<PaperSource, EditorConfirm>,
    actions: PartEditorActions<KeyDraft>,
) {
    val question = draft.question
    val short = question.type == ExamItemType.SHORT
    Body(
        stringResource(
            when (question.type) {
                ExamItemType.SHORT -> R.string.editor_key_short
                ExamItemType.MULTIPLE -> R.string.editor_key_multiple
                else -> R.string.editor_key_other
            },
        ),
    )
    val content = remember(question) { ExamContent.of(question.type, question.content.asObject()) }
    GotestCard(modifier = Modifier.fillMaxWidth()) {
        ExamQuestionBody(QuestionShown(draft.number, question.type, question.prompt, question.mediaUrl, null))
        if (short) {
            val hint =
                stringResource(
                    if (draft.numeric) R.string.editor_answer_number_hint else R.string.editor_answer_text_hint,
                )
            Body(stringResource(R.string.editor_key_accepted_hint, hint))
            AcceptedFields(draft.accepted, draft.numeric, { actions.onChange(draft.copy(accepted = it)) })
        } else {
            ExamAnswerArea(
                content = content,
                answer = draft.answer,
                onAnswer = { actions.onChange(draft.copy(answer = it)) },
            )
        }
    }
    GotestTextField(
        value = draft.note,
        onValueChange = { actions.onChange(draft.copy(note = it.take(NOTE_MAX))) },
        label = stringResource(R.string.editor_key_note),
        placeholder = stringResource(R.string.editor_key_note_placeholder),
        supportingText = state.error("note"),
        isError = state.error("note") != null,
        singleLine = false,
    )
    EditorButtons(
        submitText = stringResource(R.string.editor_key_save),
        state = state,
        errors =
            state.errors
                .filterKeys { it != "note" }
                .values
                .distinct(),
        actions = EditorButtonActions(actions.frame.onBack, actions.onSubmit),
        enabled = draft.changed,
    )
}

private const val PASSAGE = "passage"
private const val TITLE_MAX = 255
private const val NOTE_MAX = 500
