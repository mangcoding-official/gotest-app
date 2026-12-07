package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AttemptAction
import com.gotest.app.feature.mitra.domain.CorrectionBody
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.ExamAttemptPage
import com.gotest.app.feature.mitra.domain.ExamEditorPage
import com.gotest.app.feature.mitra.domain.ExamPaperBody
import com.gotest.app.feature.mitra.domain.ExamRecapPage
import com.gotest.app.feature.mitra.domain.ExamScheduleBody
import com.gotest.app.feature.mitra.domain.ExamsPage
import com.gotest.app.feature.mitra.domain.MediaReply
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.domain.MitraExamSchedulesRepository
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.ReorderBody
import com.gotest.app.feature.mitra.domain.RosterUpload
import com.gotest.app.feature.mitra.domain.ScheduleAction
import com.gotest.app.feature.mitra.domain.ScheduleRef
import kotlinx.serialization.json.JsonObject
import java.io.IOException

/** The editor routes of a paper, recording what is sent; every answer may be set. */
class EditorDouble : MitraExamEditorRepository {
    val sent = mutableListOf<Pair<String, JsonObject?>>()
    var reply: Result<ActionReply> = Result.success(ActionReply(null))
    var created: Result<CreatedReply> = Result.success(CreatedReply(null, 99))
    var media: Result<MediaReply> = Result.success(MediaReply("/storage/ujian/1/x.png", "ujian/1/x.png"))
    val uploads = mutableListOf<RosterUpload>()

    override suspend fun addQuestion(
        code: String,
        paperId: Long,
        body: JsonObject,
    ): Result<CreatedReply> {
        sent += "addQuestion $paperId" to body
        return created
    }

    override suspend fun updateQuestion(
        code: String,
        paperId: Long,
        questionId: Long,
        body: JsonObject,
    ): Result<ActionReply> {
        sent += "updateQuestion $paperId $questionId" to body
        return reply
    }

    override suspend fun deleteQuestion(
        code: String,
        paperId: Long,
        questionId: Long,
    ): Result<ActionReply> {
        sent += "deleteQuestion $paperId $questionId" to null
        return reply
    }

    override suspend fun fixKey(
        code: String,
        paperId: Long,
        questionId: Long,
        body: JsonObject,
    ): Result<ActionReply> {
        sent += "fixKey $paperId $questionId" to body
        return reply
    }

    override suspend fun addGroup(
        code: String,
        paperId: Long,
        body: JsonObject,
    ): Result<CreatedReply> {
        sent += "addGroup $paperId" to body
        return created
    }

    override suspend fun updateGroup(
        code: String,
        paperId: Long,
        groupId: Long,
        body: JsonObject,
    ): Result<ActionReply> {
        sent += "updateGroup $paperId $groupId" to body
        return reply
    }

    override suspend fun deleteGroup(
        code: String,
        paperId: Long,
        groupId: Long,
    ): Result<ActionReply> {
        sent += "deleteGroup $paperId $groupId" to null
        return reply
    }

    override suspend fun uploadImage(
        code: String,
        paperId: Long,
        upload: RosterUpload,
    ): Result<MediaReply> {
        uploads += upload
        return media
    }
}

/** Ujian papers answering [page] and counting its loads; everything else unused here. */
class PaperExamsDouble(
    var page: Result<ExamEditorPage>,
) : MitraExamsRepository {
    var loads = 0
    val reordered = mutableListOf<Pair<Long, ReorderBody>>()

    override suspend fun exams(code: String): Result<ExamsPage> = Result.failure(IOException())

    override suspend fun createPaper(
        code: String,
        body: ExamPaperBody,
    ): Result<CreatedReply> = Result.failure(IOException())

    override suspend fun paper(
        code: String,
        paperId: Long,
        scheduling: Boolean,
    ): Result<ExamEditorPage> {
        loads++
        return page
    }

    override suspend fun updatePaper(
        code: String,
        paperId: Long,
        body: ExamPaperBody,
    ): Result<ActionReply> = Result.failure(IOException())

    override suspend fun deletePaper(
        code: String,
        paperId: Long,
    ): Result<ActionReply> = Result.failure(IOException())

    override suspend fun copyPaper(
        code: String,
        paperId: Long,
    ): Result<CreatedReply> = Result.failure(IOException())

    override suspend fun preview(
        code: String,
        paperId: Long,
    ): Result<QuizPreviewPage> = Result.failure(IOException())

    override suspend fun reorder(
        code: String,
        paperId: Long,
        body: ReorderBody,
    ): Result<ActionReply> {
        reordered += paperId to body
        return Result.success(ActionReply(null))
    }
}

/** Schedules are not used by the editors. */
object NoSchedules : MitraExamSchedulesRepository {
    override suspend fun createSchedule(
        code: String,
        paperId: Long,
        body: ExamScheduleBody,
    ): Result<CreatedReply> = Result.failure(IOException())

    override suspend fun updateSchedule(
        code: String,
        target: ScheduleRef,
        body: ExamScheduleBody,
    ): Result<ActionReply> = Result.failure(IOException())

    override suspend fun scheduleAction(
        code: String,
        target: ScheduleRef,
        action: ScheduleAction,
    ): Result<ActionReply> = Result.failure(IOException())

    override suspend fun extend(
        code: String,
        target: ScheduleRef,
        closesAt: String,
    ): Result<ActionReply> = Result.failure(IOException())

    override suspend fun recap(
        code: String,
        target: ScheduleRef,
    ): Result<ExamRecapPage> = Result.failure(IOException())

    override suspend fun exportRecap(
        code: String,
        target: ScheduleRef,
    ): Result<PortalFile> = Result.failure(IOException())

    override suspend fun attempt(
        code: String,
        target: ScheduleRef,
        attemptId: Long,
    ): Result<ExamAttemptPage> = Result.failure(IOException())

    override suspend fun attemptAction(
        code: String,
        target: ScheduleRef,
        attemptId: Long,
        action: AttemptAction,
    ): Result<ActionReply> = Result.failure(IOException())

    override suspend fun correct(
        code: String,
        target: ScheduleRef,
        attemptId: Long,
        itemId: Long,
        body: CorrectionBody,
    ): Result<ActionReply> = Result.failure(IOException())
}
