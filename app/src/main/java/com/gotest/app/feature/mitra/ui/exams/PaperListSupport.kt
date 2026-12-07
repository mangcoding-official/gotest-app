package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.ui.people.PortalConfirm

/** Which editor of a paper or quiz opens. */
sealed interface PaperEditorTarget {
    /** Tambah Soal ([id] null, in the passage [groupId] when given) or Ubah Soal. */
    data class Question(
        val id: Long? = null,
        val groupId: Long? = null,
    ) : PaperEditorTarget

    /** Tambah Naratif ([id] null) or Ubah Naratif. */
    data class Group(
        val id: Long? = null,
    ) : PaperEditorTarget

    /** Perbaiki kunci of the question shown as soal [number]. */
    data class Key(
        val questionId: Long,
        val number: Int,
    ) : PaperEditorTarget
}

/** What a paper's or quiz's list does: its editors open as screens, Hapus asks first, a formula opens the web. */
data class PaperListWiring(
    val onOpenEditor: (PaperEditorTarget) -> Unit,
    val onAsk: (PaperRemoval) -> Unit,
    val onOpenWeb: () -> Unit,
    val onMove: (Int, Int) -> Unit,
    val onMoveInGroup: (Int, Int, Int) -> Unit,
) {
    fun actions(): PaperListActions =
        PaperListActions(
            onAddQuestion = { groupId -> onOpenEditor(PaperEditorTarget.Question(groupId = groupId)) },
            onAddGroup = { onOpenEditor(PaperEditorTarget.Group()) },
            onEditQuestion = { id -> onOpenEditor(PaperEditorTarget.Question(id = id)) },
            onEditGroup = { id -> onOpenEditor(PaperEditorTarget.Group(id)) },
            onRemove = onAsk,
            onFixKey = { id, number -> onOpenEditor(PaperEditorTarget.Key(id, number)) },
            onMove = onMove,
            onMoveInGroup = onMoveInGroup,
            onOpenWeb = onOpenWeb,
        )
}

/** Hapus Soal or Hapus Naratif on the server. */
suspend fun removeFrom(
    parts: MitraExamEditorRepository,
    code: String,
    paperId: Long,
    removal: PaperRemoval,
): Result<ActionReply> =
    when (removal) {
        is PaperRemoval.Question -> parts.deleteQuestion(code, paperId, removal.id)
        is PaperRemoval.Group -> parts.deleteGroup(code, paperId, removal.id)
    }

/** "Hapus soal ini?" or "Hapus naratif ini?" with the web's sentences. */
@Composable
fun RemoveConfirm(
    removal: PaperRemoval,
    quiz: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val question = removal is PaperRemoval.Question
    PortalConfirm(
        title =
            stringResource(
                if (question) R.string.editor_delete_question_title else R.string.editor_delete_group_title,
            ),
        message =
            stringResource(
                when {
                    !question -> R.string.editor_delete_group_text
                    quiz -> R.string.editor_delete_question_quiz
                    else -> R.string.editor_delete_question_exam
                },
            ),
        confirmText =
            stringResource(
                if (question) R.string.editor_delete_question_confirm else R.string.editor_delete_group_confirm,
            ),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
        danger = true,
    )
}

/** A sentence an editor left for this page (Perbaiki kunci's), shown once in [snackbar]. */
@Composable
fun NoticeEffect(
    notice: String?,
    snackbar: SnackbarHostState,
    onClear: () -> Unit,
) {
    val clear by rememberUpdatedState(onClear)
    LaunchedEffect(notice) {
        if (notice != null) {
            clear()
            snackbar.showSnackbar(notice)
        }
    }
}

/** One paper holds at most 200 questions (web `MAX_QUESTIONS`). */
internal const val MAX_QUESTIONS = 200
