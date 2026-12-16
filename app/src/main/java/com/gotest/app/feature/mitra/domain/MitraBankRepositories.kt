package com.gotest.app.feature.mitra.domain

import kotlinx.serialization.json.JsonObject

/**
 * The questions of the Bank Soal Mitra (T-059): the list, the editor, copies, archive, delete, Perbaiki Kunci, bulk
 * actions, pictures, the question picker, and "Ambil dari Ujian" / "Ambil dari Bank Soal". A closed bank is 404; after
 * the plan has ended the pages say `readOnly` and every change is refused 422 on `plan` (D4a).
 */
interface MitraBankRepository {
    suspend fun bank(
        code: String,
        query: Map<String, String>,
    ): Result<BankPage>

    /**
     * One question ([id]), or Tulis Soal with null; with [packageId] and [section] from the package builder,
     * `returnTo` names the draft the new question goes into.
     */
    suspend fun editor(
        code: String,
        id: Long?,
        packageId: Long? = null,
        section: Int? = null,
    ): Result<BankEditorPage>

    /** The editor's fields ([QuestionDraft.body]) with `partnerTopicId`, `stimulusId`, and `paket`/`bagian`. */
    suspend fun create(
        code: String,
        body: JsonObject,
    ): Result<CreatedReply>

    suspend fun update(
        code: String,
        id: Long,
        body: JsonObject,
    ): Result<ActionReply>

    suspend fun delete(
        code: String,
        id: Long,
    ): Result<ActionReply>

    suspend fun copy(
        code: String,
        id: Long,
    ): Result<CreatedReply>

    /** Arsipkan, or Pulihkan when [archived] is false. */
    suspend fun archive(
        code: String,
        id: Long,
        archived: Boolean,
    ): Result<ActionReply>

    /** `answerKey` and `note`; `message` says how many scores were counted again. */
    suspend fun fixKey(
        code: String,
        id: Long,
        body: JsonObject,
    ): Result<ActionReply>

    /** `ids`, `action` (`topik`/`arsip`), `partnerTopicId`. */
    suspend fun bulk(
        code: String,
        body: JsonObject,
    ): Result<ActionReply>

    suspend fun uploadImage(
        code: String,
        upload: RosterUpload,
    ): Result<MediaReply>

    /** The question picker: the list filters, or `ids=1,2` for chosen rows. */
    suspend fun pick(
        code: String,
        query: Map<String, String>,
    ): Result<Paged<PickRow>>

    /** Ambil dari Ujian: the papers, and with [paperId] its questions. */
    suspend fun fromExam(
        code: String,
        paperId: Long?,
    ): Result<FromExamPage>

    /** `assessmentId`, `questionIds`: the new bank questions. */
    suspend fun copyFromExam(
        code: String,
        body: JsonObject,
    ): Result<IdsReply>

    /** Ambil dari Bank Soal into a paper or quiz (`questionIds`). */
    suspend fun copyToExam(
        code: String,
        paperId: Long,
        questionIds: List<Long>,
    ): Result<ActionReply>
}

/** Kategori & Topik, Naratif, and what an Ujian paper or quiz may take from the bank and the AI. */
interface MitraBankLibraryRepository {
    suspend fun topics(code: String): Result<TopicsPage>

    /** Buat topik baru: the path is found or made. */
    suspend fun createTopic(
        code: String,
        category: String,
        subject: String,
        topic: String,
    ): Result<TopicReply>

    /** [level] is `kategori`, `mapel`, or `topik`. */
    suspend fun renameTopic(
        code: String,
        level: String,
        id: Long,
        name: String,
    ): Result<ActionReply>

    suspend fun deleteTopic(
        code: String,
        level: String,
        id: Long,
    ): Result<ActionReply>

    suspend fun mergeTopic(
        code: String,
        id: Long,
        target: Long,
    ): Result<ActionReply>

    suspend fun copyGotestTopics(
        code: String,
        categoryId: Long,
    ): Result<ActionReply>

    suspend fun passages(
        code: String,
        query: Map<String, String>,
    ): Result<PassagesPage>

    suspend fun passageChoices(
        code: String,
        query: Map<String, String>,
    ): Result<PassageChoices>

    /** `title`, `passage` (HTML), `mediaPath`. */
    suspend fun createPassage(
        code: String,
        body: JsonObject,
    ): Result<PassageReply>

    suspend fun updatePassage(
        code: String,
        id: Long,
        body: JsonObject,
    ): Result<ActionReply>

    suspend fun archivePassage(
        code: String,
        id: Long,
        archived: Boolean,
    ): Result<ActionReply>

    suspend fun deletePassage(
        code: String,
        id: Long,
    ): Result<ActionReply>

    /** Buat dengan AI and Ambil dari Bank Soal of a paper or quiz. */
    suspend fun sources(
        code: String,
        paperId: Long,
    ): Result<ExamSources>
}

/** Buat dengan AI of the Bank Soal ([AiTarget.Bank]) or of a paper or quiz ([AiTarget.Paper]). */
interface MitraAiRepository {
    /** 403 `ai_unavailable` when the AI is not open for this person. */
    suspend fun bankPage(code: String): Result<AiPage>

    /** The first group of drafts (`step: true`). */
    suspend fun start(
        code: String,
        target: AiTarget,
        body: JsonObject,
    ): Result<AiGeneration>

    /** A generation opened again. */
    suspend fun generation(
        code: String,
        target: AiTarget,
        id: Long,
    ): Result<AiGeneration>

    /** The next group: `credential_id` (a key) and `step`. */
    suspend fun proceed(
        code: String,
        target: AiTarget,
        id: Long,
        body: JsonObject,
    ): Result<AiGeneration>

    /** Perbaiki or Buat ulang: `item_ids`, `mode`, `credential_id`. */
    suspend fun revise(
        code: String,
        target: AiTarget,
        id: Long,
        body: JsonObject,
    ): Result<AiGeneration>

    /** A draft saved to its target, as it came or changed; [AiItemRef.toBank] saves a paper's draft to the bank. */
    suspend fun save(
        code: String,
        target: AiTarget,
        draft: AiItemRef,
        body: JsonObject,
    ): Result<CreatedReply>

    suspend fun discard(
        code: String,
        target: AiTarget,
        draft: AiItemRef,
    ): Result<ActionReply>

    /** `only_passed`, `partnerTopicId`; a paper's drafts go to the bank with `tujuan=bank`. */
    suspend fun saveMany(
        code: String,
        target: AiTarget,
        id: Long,
        body: JsonObject,
    ): Result<AiSavedReply>
}

/** One draft of a generation, and whether a paper's draft goes to the Bank Soal instead. */
data class AiItemRef(
    val generationId: Long,
    val itemId: Long,
    val toBank: Boolean = false,
)

/** Susun paket, Komunitas, and Statistik pembuat. */
interface MitraPackagesRepository {
    /** A new package: [tryout], and [questionIds] chosen in the Bank Soal. */
    suspend fun builder(
        code: String,
        tryout: Boolean,
        questionIds: List<Long>,
    ): Result<BuilderPage>

    /** A draft to go on with; [atQuestions] opens at the Soal step. */
    suspend fun edit(
        code: String,
        id: Long,
        atQuestions: Boolean,
    ): Result<BuilderPage>

    suspend fun create(
        code: String,
        body: PackageBody,
    ): Result<CreatedReply>

    suspend fun update(
        code: String,
        id: Long,
        body: PackageBody,
    ): Result<CreatedReply>

    suspend fun delete(
        code: String,
        id: Long,
    ): Result<ActionReply>

    suspend fun publish(
        code: String,
        id: Long,
        body: PublishBody?,
    ): Result<PublishReply>

    suspend fun copy(
        code: String,
        id: Long,
    ): Result<CreatedReply>

    suspend fun addQuestions(
        code: String,
        id: Long,
        body: AddQuestionsBody,
    ): Result<ActionReply>

    suspend fun communityCheck(
        code: String,
        id: Long,
    ): Result<CommunityCheck>

    suspend fun share(
        code: String,
        id: Long,
        body: CommunityBody,
    ): Result<ActionReply>

    suspend fun withdraw(
        code: String,
        id: Long,
    ): Result<ActionReply>

    suspend fun stats(
        code: String,
        id: Long,
    ): Result<CreatorStats>
}
