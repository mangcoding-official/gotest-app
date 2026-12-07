package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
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
import com.gotest.app.feature.mitra.domain.ExtendBody
import com.gotest.app.feature.mitra.domain.MitraExamSchedulesRepository
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.ReorderBody
import com.gotest.app.feature.mitra.domain.ScheduleAction
import com.gotest.app.feature.mitra.domain.ScheduleRef
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** Ujian papers over [MitraExamApi] (T-058 A4-4a). */
@Singleton
class ApiMitraExamsRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraExamsRepository {
        private val api = retrofit.create(MitraExamApi::class.java)

        override suspend fun exams(code: String): Result<ExamsPage> = apiCall(json) { api.exams(code) }

        override suspend fun createPaper(
            code: String,
            body: ExamPaperBody,
        ): Result<CreatedReply> = apiCall(json) { api.create(code, body) }

        override suspend fun paper(
            code: String,
            paperId: Long,
            scheduling: Boolean,
        ): Result<ExamEditorPage> = apiCall(json) { api.paper(code, paperId, if (scheduling) 1 else null) }

        override suspend fun updatePaper(
            code: String,
            paperId: Long,
            body: ExamPaperBody,
        ): Result<ActionReply> = apiCall(json) { api.update(code, paperId, body) }

        override suspend fun deletePaper(
            code: String,
            paperId: Long,
        ): Result<ActionReply> = apiCall(json) { api.delete(code, paperId) }

        override suspend fun copyPaper(
            code: String,
            paperId: Long,
        ): Result<CreatedReply> = apiCall(json) { api.copy(code, paperId) }

        override suspend fun preview(
            code: String,
            paperId: Long,
        ): Result<QuizPreviewPage> = apiCall(json) { api.preview(code, paperId) }

        override suspend fun reorder(
            code: String,
            paperId: Long,
            body: ReorderBody,
        ): Result<ActionReply> = apiCall(json) { api.reorder(code, paperId, body) }
    }

/** Ujian schedules over [MitraExamScheduleApi] (T-058 A4-4a). */
@Singleton
class ApiMitraExamSchedulesRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraExamSchedulesRepository {
        private val api = retrofit.create(MitraExamScheduleApi::class.java)

        override suspend fun createSchedule(
            code: String,
            paperId: Long,
            body: ExamScheduleBody,
        ): Result<CreatedReply> = apiCall(json) { api.create(code, paperId, body) }

        override suspend fun updateSchedule(
            code: String,
            target: ScheduleRef,
            body: ExamScheduleBody,
        ): Result<ActionReply> = apiCall(json) { api.update(code, target.paperId, target.scheduleId, body) }

        override suspend fun scheduleAction(
            code: String,
            target: ScheduleRef,
            action: ScheduleAction,
        ): Result<ActionReply> =
            apiCall(json) {
                if (action == ScheduleAction.Delete) {
                    api.delete(code, target.paperId, target.scheduleId)
                } else {
                    api.action(code, target.paperId, target.scheduleId, action.path)
                }
            }

        override suspend fun extend(
            code: String,
            target: ScheduleRef,
            closesAt: String,
        ): Result<ActionReply> =
            apiCall(json) { api.extend(code, target.paperId, target.scheduleId, ExtendBody(closesAt)) }

        override suspend fun recap(
            code: String,
            target: ScheduleRef,
        ): Result<ExamRecapPage> = apiCall(json) { api.recap(code, target.paperId, target.scheduleId) }

        override suspend fun exportRecap(
            code: String,
            target: ScheduleRef,
        ): Result<PortalFile> =
            apiCall(json) {
                val name = "rekap-ujian-${target.scheduleId}.csv"
                portalFile(api.export(code, target.paperId, target.scheduleId), name, MIME_CSV)
            }

        override suspend fun attempt(
            code: String,
            target: ScheduleRef,
            attemptId: Long,
        ): Result<ExamAttemptPage> = apiCall(json) { api.attempt(code, target.paperId, target.scheduleId, attemptId) }

        override suspend fun attemptAction(
            code: String,
            target: ScheduleRef,
            attemptId: Long,
            action: AttemptAction,
        ): Result<ActionReply> =
            apiCall(json) { api.attemptAction(code, target.paperId, target.scheduleId, attemptId, action.path) }

        override suspend fun correct(
            code: String,
            target: ScheduleRef,
            attemptId: Long,
            itemId: Long,
            body: CorrectionBody,
        ): Result<ActionReply> =
            apiCall(json) { api.correct(code, target.paperId, target.scheduleId, attemptId, itemId, body) }
    }
