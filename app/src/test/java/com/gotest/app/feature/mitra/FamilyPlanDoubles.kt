package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CopyBody
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.DiscoverExamMemory
import com.gotest.app.feature.mitra.domain.FamilyChildren
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.MitraPlansRepository
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.PlanBody
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlansPage
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.domain.QuizPage
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.RecordBody
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.domain.SuggestionReply
import com.gotest.app.feature.mitra.domain.TaskBody
import java.io.IOException

/** Doubles of "Mulai cepat" and of Temukan Soal in a keluarga (T-071): a reply per call, offline otherwise. */
private fun <T> offline(): Result<T> = Result.failure(IOException())

/** Keeps the last exam in memory. */
class ExamMemoryDouble(
    var saved: Long? = null,
) : DiscoverExamMemory {
    override fun exam(code: String): Long? = saved

    override fun remember(
        code: String,
        examId: Long?,
    ) {
        saved = examId
    }
}

/** The Anak page cannot be read: the pages go on without the level of the children. */
fun noChildren() = FamilyChildren(StudentsDouble(offline()))

class QuickPlansDouble(
    var list: Result<PlansPage>,
    var detail: Result<PlanDetailPage>,
) : MitraPlansRepository {
    var create: Result<CreatedReply> = Result.success(CreatedReply("Rencana dibuat.", 44))
    val created = mutableListOf<PlanBody>()

    override suspend fun plans(code: String) = list

    override suspend fun createPlan(
        code: String,
        body: PlanBody,
    ): Result<CreatedReply> {
        created += body
        return create
    }

    override suspend fun plan(
        code: String,
        planId: Long,
    ) = detail

    override suspend fun updatePlan(
        code: String,
        planId: Long,
        body: PlanBody,
    ): Result<ActionReply> = offline()

    override suspend fun deletePlan(
        code: String,
        planId: Long,
    ): Result<ActionReply> = offline()

    override suspend fun copyPlan(
        code: String,
        planId: Long,
        body: CopyBody,
    ): Result<CreatedReply> = offline()

    override suspend fun archivePlan(
        code: String,
        planId: Long,
    ): Result<ActionReply> = offline()

    override suspend fun unarchivePlan(
        code: String,
        planId: Long,
    ): Result<ActionReply> = offline()
}

class QuickTasksDouble : MitraPlanTasksRepository {
    /** The answer to a task; every call counts in [sent]. */
    var answer: (TaskBody) -> Result<CreatedReply> = { Result.success(CreatedReply("Tugas ditambahkan.", 601)) }
    val sent = mutableListOf<TaskBody>()

    override suspend fun addTask(
        code: String,
        planId: Long,
        body: TaskBody,
    ): Result<CreatedReply> {
        sent += body
        return answer(body)
    }

    override suspend fun updateTask(
        code: String,
        planId: Long,
        taskId: Long,
        body: TaskBody,
    ): Result<ActionReply> = offline()

    override suspend fun deleteTask(
        code: String,
        planId: Long,
        taskId: Long,
        scope: String?,
    ): Result<ActionReply> = offline()

    override suspend fun record(
        code: String,
        planId: Long,
        taskId: Long,
        studentId: Long,
        body: RecordBody,
    ): Result<ActionReply> = offline()

    override suspend fun unrecord(
        code: String,
        planId: Long,
        taskId: Long,
        studentId: Long,
    ): Result<ActionReply> = offline()

    override suspend fun quiz(
        code: String,
        planId: Long,
        taskId: Long,
    ): Result<QuizPage> = offline()

    override suspend fun quizPreview(
        code: String,
        planId: Long,
        taskId: Long,
    ): Result<QuizPreviewPage> = offline()

    override suspend fun quizFollowing(
        code: String,
        planId: Long,
        taskId: Long,
    ): Result<ActionReply> = offline()
}

/** No results of the child can be read: the topics keep the server's order. */
class NoProgress : MitraProgressRepository {
    override suspend fun studentProgress(
        code: String,
        studentId: Long,
        planId: Long?,
    ): Result<StudentProgressPage> = offline()

    override suspend fun progressList(code: String): Result<ProgressListPage> = offline()

    override suspend fun setPrimaryPlan(
        code: String,
        studentId: Long,
        planId: Long,
    ): Result<ActionReply> = offline()

    override suspend fun suggest(
        code: String,
        studentId: Long,
        topicKey: String,
        planId: Long,
    ): Result<SuggestionReply> = offline()
}
