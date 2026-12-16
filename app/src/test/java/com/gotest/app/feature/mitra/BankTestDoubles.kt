package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AddQuestionsBody
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiItemRef
import com.gotest.app.feature.mitra.domain.AiPage
import com.gotest.app.feature.mitra.domain.AiSavedReply
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.BankEditorPage
import com.gotest.app.feature.mitra.domain.BankPage
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.CommunityBody
import com.gotest.app.feature.mitra.domain.CommunityCheck
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.CreatorStats
import com.gotest.app.feature.mitra.domain.ExamSources
import com.gotest.app.feature.mitra.domain.FromExamPage
import com.gotest.app.feature.mitra.domain.IdsReply
import com.gotest.app.feature.mitra.domain.MediaReply
import com.gotest.app.feature.mitra.domain.MitraAiRepository
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.MitraPackagesRepository
import com.gotest.app.feature.mitra.domain.PackageBody
import com.gotest.app.feature.mitra.domain.Paged
import com.gotest.app.feature.mitra.domain.PassageChoices
import com.gotest.app.feature.mitra.domain.PassageReply
import com.gotest.app.feature.mitra.domain.PassagesPage
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.PublishBody
import com.gotest.app.feature.mitra.domain.PublishReply
import com.gotest.app.feature.mitra.domain.RosterUpload
import com.gotest.app.feature.mitra.domain.TopicReply
import com.gotest.app.feature.mitra.domain.TopicsPage
import kotlinx.serialization.json.JsonObject
import java.io.IOException

/** Doubles of the Bank Soal, AI, and builder repositories (T-059): a reply per call, offline otherwise. */
private fun <T> offline(): Result<T> = Result.failure(IOException())

class BankDouble(
    var page: Result<BankPage> = offline(),
    var editorPage: Result<BankEditorPage> = offline(),
) : MitraBankRepository {
    var loads = 0
    var queries = mutableListOf<Map<String, String>>()
    var created = mutableListOf<JsonObject>()
    var create: Result<CreatedReply> = offline()
    var update: Result<ActionReply> = offline()
    var archive: Result<ActionReply> = offline()
    var bulks = mutableListOf<JsonObject>()
    var bulk: Result<ActionReply> = offline()
    var keyFix: Result<ActionReply> = offline()
    var pickRows: Result<Paged<PickRow>> = offline()
    val picks = mutableListOf<Map<String, String>>()

    override suspend fun bank(
        code: String,
        query: Map<String, String>,
    ): Result<BankPage> {
        loads++
        queries += query
        return page
    }

    override suspend fun editor(
        code: String,
        id: Long?,
        packageId: Long?,
        section: Int?,
    ): Result<BankEditorPage> = editorPage

    override suspend fun create(
        code: String,
        body: JsonObject,
    ): Result<CreatedReply> {
        created += body
        return create
    }

    override suspend fun update(
        code: String,
        id: Long,
        body: JsonObject,
    ): Result<ActionReply> = update

    override suspend fun delete(
        code: String,
        id: Long,
    ): Result<ActionReply> = offline()

    override suspend fun copy(
        code: String,
        id: Long,
    ): Result<CreatedReply> = offline()

    override suspend fun archive(
        code: String,
        id: Long,
        archived: Boolean,
    ): Result<ActionReply> = archive

    override suspend fun fixKey(
        code: String,
        id: Long,
        body: JsonObject,
    ): Result<ActionReply> = keyFix

    override suspend fun bulk(
        code: String,
        body: JsonObject,
    ): Result<ActionReply> {
        bulks += body
        return bulk
    }

    override suspend fun uploadImage(
        code: String,
        upload: RosterUpload,
    ): Result<MediaReply> = offline()

    override suspend fun pick(
        code: String,
        query: Map<String, String>,
    ): Result<Paged<PickRow>> {
        picks += query
        return pickRows
    }

    override suspend fun fromExam(
        code: String,
        paperId: Long?,
    ): Result<FromExamPage> = offline()

    override suspend fun copyFromExam(
        code: String,
        body: JsonObject,
    ): Result<IdsReply> = offline()

    override suspend fun copyToExam(
        code: String,
        paperId: Long,
        questionIds: List<Long>,
    ): Result<ActionReply> = offline()
}

class LibraryDouble(
    var sources: Result<ExamSources> = offline(),
) : MitraBankLibraryRepository {
    override suspend fun topics(code: String): Result<TopicsPage> = offline()

    override suspend fun createTopic(
        code: String,
        category: String,
        subject: String,
        topic: String,
    ): Result<TopicReply> = offline()

    override suspend fun renameTopic(
        code: String,
        level: String,
        id: Long,
        name: String,
    ): Result<ActionReply> = offline()

    override suspend fun deleteTopic(
        code: String,
        level: String,
        id: Long,
    ): Result<ActionReply> = offline()

    override suspend fun mergeTopic(
        code: String,
        id: Long,
        target: Long,
    ): Result<ActionReply> = offline()

    override suspend fun copyGotestTopics(
        code: String,
        categoryId: Long,
    ): Result<ActionReply> = offline()

    override suspend fun passages(
        code: String,
        query: Map<String, String>,
    ): Result<PassagesPage> = offline()

    override suspend fun passageChoices(
        code: String,
        query: Map<String, String>,
    ): Result<PassageChoices> = offline()

    override suspend fun createPassage(
        code: String,
        body: JsonObject,
    ): Result<PassageReply> = offline()

    override suspend fun updatePassage(
        code: String,
        id: Long,
        body: JsonObject,
    ): Result<ActionReply> = offline()

    override suspend fun archivePassage(
        code: String,
        id: Long,
        archived: Boolean,
    ): Result<ActionReply> = offline()

    override suspend fun deletePassage(
        code: String,
        id: Long,
    ): Result<ActionReply> = offline()

    override suspend fun sources(
        code: String,
        paperId: Long,
    ): Result<ExamSources> = sources
}

class AiDouble(
    var page: Result<AiPage> = offline(),
) : MitraAiRepository {
    val starts = mutableListOf<JsonObject>()
    var start: Result<AiGeneration> = offline()
    val proceeds = mutableListOf<JsonObject>()
    var proceed: Result<AiGeneration> = offline()

    /** Answers of `lanjut` used first, one per request; then [proceed]. */
    val proceedQueue = ArrayDeque<Result<AiGeneration>>()

    /** Answers of `GET …/ai/{id}`, one per request; offline when empty. */
    val statuses = ArrayDeque<Result<AiGeneration>>()
    var statusReads = 0
    val saves = mutableListOf<Pair<AiItemRef, JsonObject>>()
    var save: Result<CreatedReply> = offline()
    val bulkSaves = mutableListOf<JsonObject>()
    var saveMany: Result<AiSavedReply> = offline()

    override suspend fun bankPage(code: String): Result<AiPage> = page

    override suspend fun start(
        code: String,
        target: AiTarget,
        body: JsonObject,
    ): Result<AiGeneration> {
        starts += body
        return start
    }

    override suspend fun generation(
        code: String,
        target: AiTarget,
        id: Long,
    ): Result<AiGeneration> {
        statusReads++
        return statuses.removeFirstOrNull() ?: offline()
    }

    override suspend fun proceed(
        code: String,
        target: AiTarget,
        id: Long,
        body: JsonObject,
    ): Result<AiGeneration> {
        proceeds += body
        return proceedQueue.removeFirstOrNull() ?: proceed
    }

    override suspend fun revise(
        code: String,
        target: AiTarget,
        id: Long,
        body: JsonObject,
    ): Result<AiGeneration> = offline()

    override suspend fun save(
        code: String,
        target: AiTarget,
        draft: AiItemRef,
        body: JsonObject,
    ): Result<CreatedReply> {
        saves += draft to body
        return save
    }

    override suspend fun discard(
        code: String,
        target: AiTarget,
        draft: AiItemRef,
    ): Result<ActionReply> = offline()

    override suspend fun saveMany(
        code: String,
        target: AiTarget,
        id: Long,
        body: JsonObject,
    ): Result<AiSavedReply> {
        bulkSaves += body
        return saveMany
    }
}

class PackagesDouble(
    var page: Result<BuilderPage> = offline(),
) : MitraPackagesRepository {
    val bodies = mutableListOf<PackageBody>()
    var create: Result<CreatedReply> = offline()
    var update: Result<CreatedReply> = offline()
    val publishes = mutableListOf<PublishBody?>()
    var publish: Result<PublishReply> = offline()
    val added = mutableListOf<AddQuestionsBody>()
    var add: Result<ActionReply> = offline()

    override suspend fun builder(
        code: String,
        tryout: Boolean,
        questionIds: List<Long>,
    ): Result<BuilderPage> = page

    override suspend fun edit(
        code: String,
        id: Long,
        atQuestions: Boolean,
    ): Result<BuilderPage> = page

    override suspend fun create(
        code: String,
        body: PackageBody,
    ): Result<CreatedReply> {
        bodies += body
        return create
    }

    override suspend fun update(
        code: String,
        id: Long,
        body: PackageBody,
    ): Result<CreatedReply> {
        bodies += body
        return update
    }

    override suspend fun delete(
        code: String,
        id: Long,
    ): Result<ActionReply> = offline()

    override suspend fun publish(
        code: String,
        id: Long,
        body: PublishBody?,
    ): Result<PublishReply> {
        publishes += body
        return publish
    }

    override suspend fun copy(
        code: String,
        id: Long,
    ): Result<CreatedReply> = offline()

    override suspend fun addQuestions(
        code: String,
        id: Long,
        body: AddQuestionsBody,
    ): Result<ActionReply> {
        added += body
        return add
    }

    override suspend fun communityCheck(
        code: String,
        id: Long,
    ): Result<CommunityCheck> = offline()

    override suspend fun share(
        code: String,
        id: Long,
        body: CommunityBody,
    ): Result<ActionReply> = offline()

    override suspend fun withdraw(
        code: String,
        id: Long,
    ): Result<ActionReply> = offline()

    override suspend fun stats(
        code: String,
        id: Long,
    ): Result<CreatorStats> = offline()
}
