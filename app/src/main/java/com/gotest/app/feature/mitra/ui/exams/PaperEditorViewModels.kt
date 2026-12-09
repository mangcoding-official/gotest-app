package com.gotest.app.feature.mitra.ui.exams

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.data.PortalUploads
import com.gotest.app.feature.mitra.domain.GroupDraft
import com.gotest.app.feature.mitra.domain.KeyDraft
import com.gotest.app.feature.mitra.domain.MediaReply
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.domain.RichField
import com.gotest.app.feature.mitra.domain.RichHtml
import com.gotest.app.feature.mitra.domain.field
import com.gotest.app.feature.mitra.domain.withField
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** A field with a picture put in it at [at]. */
private fun RichField.withImage(
    at: Int,
    media: MediaReply,
): RichField = with(doc.insertImage(at, RichHtml.imageTag(media.url)))

/** [this] question with an uploaded picture in [target]: in a field's text, the question's own, or an option's. */
fun QuestionDraft.placed(
    target: ImageTarget,
    media: MediaReply,
): QuestionDraft =
    when (target) {
        is ImageTarget.Inline -> {
            val field = field(target.field)
            if (field == null) this else withField(target.field, field.withImage(target.at, media))
        }

        ImageTarget.Question -> {
            copy(mediaPath = media.path, mediaUrl = media.url)
        }

        is ImageTarget.Option -> {
            copy(
                options =
                    options.map {
                        if (it.id ==
                            target.id
                        ) {
                            it.copy(mediaPath = media.path, mediaUrl = media.url)
                        } else {
                            it
                        }
                    },
            )
        }

        ImageTarget.Passage -> {
            this
        }
    }

/** [this] passage with an uploaded picture in its text or as its own picture. */
fun GroupDraft.placed(
    target: ImageTarget,
    media: MediaReply,
): GroupDraft =
    when (target) {
        is ImageTarget.Inline -> copy(passage = passage.withImage(target.at, media))
        ImageTarget.Passage -> copy(mediaPath = media.path, mediaUrl = media.url)
        else -> this
    }

/** Tambah Soal (no question id, in a passage when a group id is given) or Ubah Soal (web ExamQuestionForm). */
@HiltViewModel
class QuestionEditorViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        exams: MitraExamsRepository,
        tasks: MitraPlanTasksRepository,
        parts: MitraExamEditorRepository,
        uploads: PortalUploads,
    ) : PaperPartViewModel<QuestionDraft>(savedStateHandle, exams, tasks, parts, uploads) {
        private val questionId: Long = savedStateHandle[ARG_QUESTION] ?: 0L
        private val groupId: Long = savedStateHandle[ARG_GROUP] ?: 0L
        val isNew: Boolean get() = questionId == 0L

        init {
            start()
        }

        override fun draftOf(source: PaperSource): QuestionDraft? =
            if (isNew) {
                QuestionDraft.new(groupId.takeIf { id -> source.groups.any { it.id == id } }, source.quiz)
            } else {
                source.questions.firstOrNull { it.id == questionId }?.let { QuestionDraft.of(it, source.quiz) }
            }

        override fun exists(source: PaperSource): Boolean = isNew || source.questions.any { it.id == questionId }

        /** Tambah Soal or Simpan Soal. */
        fun submit() {
            val draft = draft ?: return
            val body = draft.body()
            val id = draft.id
            save {
                if (id == null) {
                    parts.addQuestion(code, paperId, body)
                } else {
                    parts.updateQuestion(code, paperId, id, body)
                }
            }
        }

        override fun place(
            draft: QuestionDraft,
            target: ImageTarget,
            media: MediaReply,
        ): QuestionDraft = draft.placed(target, media)
    }

/** Tambah Naratif (no group id) or Ubah Naratif (web ExamGroupForm). */
@HiltViewModel
class GroupEditorViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        exams: MitraExamsRepository,
        tasks: MitraPlanTasksRepository,
        parts: MitraExamEditorRepository,
        uploads: PortalUploads,
    ) : PaperPartViewModel<GroupDraft>(savedStateHandle, exams, tasks, parts, uploads) {
        private val groupId: Long = savedStateHandle[ARG_GROUP] ?: 0L
        val isNew: Boolean get() = groupId == 0L

        init {
            start()
        }

        override fun draftOf(source: PaperSource): GroupDraft? =
            if (isNew) GroupDraft() else source.groups.firstOrNull { it.id == groupId }?.let { GroupDraft.of(it) }

        override fun exists(source: PaperSource): Boolean = isNew || source.groups.any { it.id == groupId }

        /** Tambah Naratif or Simpan Naratif. */
        fun submit() {
            val draft = draft ?: return
            val body = draft.body()
            val id = draft.id
            save { if (id == null) parts.addGroup(code, paperId, body) else parts.updateGroup(code, paperId, id, body) }
        }

        override fun place(
            draft: GroupDraft,
            target: ImageTarget,
            media: MediaReply,
        ): GroupDraft = draft.placed(target, media)
    }

/**
 * Perbaiki kunci of one question of a worked paper or quiz (web ExamKeyForm): the key is picked, then "Simpan kunci
 * baru soal N?" warns that every collected attempt is scored again.
 */
@HiltViewModel
class KeyEditorViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        exams: MitraExamsRepository,
        tasks: MitraPlanTasksRepository,
        parts: MitraExamEditorRepository,
        uploads: PortalUploads,
    ) : PaperPartViewModel<KeyDraft>(savedStateHandle, exams, tasks, parts, uploads) {
        private val questionId: Long = savedStateHandle[ARG_QUESTION] ?: 0L
        val number: Int = savedStateHandle[ARG_NUMBER] ?: 0

        init {
            start()
        }

        override fun draftOf(source: PaperSource): KeyDraft? =
            source.questions.firstOrNull { it.id == questionId }?.let { KeyDraft.of(it, number) }

        override fun exists(source: PaperSource): Boolean = source.questions.any { it.id == questionId }

        /** Simpan Kunci: the confirmation, once the key changed. */
        fun ask() {
            if (draft?.changed == true) open(EditorConfirm.SaveKey)
        }

        fun confirm() {
            val draft = draft ?: return
            val body = draft.body()
            save { parts.fixKey(code, paperId, draft.question.id, body) }
        }
    }
