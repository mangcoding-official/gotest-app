package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.PortalUploads
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.ExamEditorPage
import com.gotest.app.feature.mitra.domain.ExamPaperInfo
import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.QuizGroup
import com.gotest.app.feature.mitra.domain.QuizPage
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.QuizTask
import com.gotest.app.feature.mitra.domain.RecordBody
import com.gotest.app.feature.mitra.domain.RichField
import com.gotest.app.feature.mitra.domain.RosterUpload
import com.gotest.app.feature.mitra.domain.TaskBody
import com.gotest.app.feature.mitra.domain.withField
import com.gotest.app.feature.mitra.ui.exams.EditorConfirm
import com.gotest.app.feature.mitra.ui.exams.ExamPaperDialog
import com.gotest.app.feature.mitra.ui.exams.ExamPaperViewModel
import com.gotest.app.feature.mitra.ui.exams.GroupEditorViewModel
import com.gotest.app.feature.mitra.ui.exams.ImageError
import com.gotest.app.feature.mitra.ui.exams.ImageTarget
import com.gotest.app.feature.mitra.ui.exams.KeyEditorViewModel
import com.gotest.app.feature.mitra.ui.exams.PaperPartViewModel
import com.gotest.app.feature.mitra.ui.exams.PaperRemoval
import com.gotest.app.feature.mitra.ui.exams.QuestionEditorViewModel
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.ruang.domain.ExamAnswer
import com.gotest.app.feature.ruang.domain.ExamItemType
import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** The editors of a paper and a quiz (T-058 A4-4b): a save closes and the paper loads again, a 422 stays. */
@OptIn(ExperimentalCoroutinesApi::class)
class PaperEditorViewModelsTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun idle() = dispatcher.scheduler.advanceUntilIdle()

    private fun handle(vararg args: Pair<String, Any?>) =
        SavedStateHandle(mapOf(PaperPartViewModel.ARG_CODE to "SMANUS", PaperPartViewModel.ARG_PAPER to 801L, *args))

    private fun questionEditor(
        exams: PaperExamsDouble,
        editor: EditorDouble,
        vararg args: Pair<String, Any?>,
        tasks: MitraPlanTasksRepository = QuizTasks(),
        uploads: PortalUploads = Pictures("foto.png"),
    ) = QuestionEditorViewModel(handle(*args), exams, tasks, editor, uploads)

    @Test
    fun tambahSoalSavesClosesAndThePaperLoadsAgainBehindIt() =
        runTest(dispatcher) {
            val exams = PaperExamsDouble(Result.success(PAGE))
            val editor = EditorDouble()
            val vm = questionEditor(exams, editor, PaperPartViewModel.ARG_GROUP to 41L)
            idle()
            val draft = checkNotNull(vm.editor.value.draft)
            assertEquals(41L, draft.groupId)
            vm.edit(draft.withField("prompt", checkNotNull(RichField.of("<p>Soal baru</p>"))))
            vm.submit()
            idle()
            val (route, body) = editor.sent.single()
            assertEquals("addQuestion 801", route)
            assertEquals("<p>Soal baru</p>", body?.get("prompt")?.jsonPrimitive?.content)
            assertEquals(PortalEffect.Closed, vm.effects.first())

            // Back on the paper, it loads again (the screen asks when it shows).
            val paper = ExamPaperViewModel(handle(), exams, NoSchedules, editor)
            idle()
            val loads = exams.loads
            paper.refresh()
            idle()
            assertEquals(loads + 1, exams.loads)
        }

    @Test
    fun a422KeepsTheFormWithEachMessageUnderItsField() =
        runTest(dispatcher) {
            val editor = EditorDouble()
            val errors =
                mapOf(
                    "content.options.0.text" to listOf("Isi setiap pilihan."),
                    "questions" to listOf("Satu naskah paling banyak 200 soal."),
                )
            editor.reply = Result.failure(ApiError(422, "Isi setiap pilihan.", "validation", errors))
            val vm =
                questionEditor(
                    PaperExamsDouble(Result.success(PAGE)),
                    editor,
                    PaperPartViewModel.ARG_QUESTION to 1L,
                )
            idle()
            val draft = checkNotNull(vm.editor.value.draft)
            vm.submit()
            idle()
            assertEquals("updateQuestion 801 1", editor.sent.single().first)
            val state = vm.state.value
            assertEquals("Isi setiap pilihan.", state.error("content.options.0.text"))
            assertEquals("Satu naskah paling banyak 200 soal.", state.error("questions"))
            assertEquals(false, state.busy)
            assertEquals(draft, vm.editor.value.draft)
        }

    @Test
    fun aQuestionWithAFormulaIsLeftToTheWebEditor() =
        runTest(dispatcher) {
            val vm =
                questionEditor(
                    PaperExamsDouble(Result.success(PAGE)),
                    EditorDouble(),
                    PaperPartViewModel.ARG_QUESTION to 2L,
                )
            idle()
            assertTrue(vm.editor.value.unsupported)
            assertNull(vm.editor.value.draft)
            vm.openWeb()
            assertEquals(PortalEffect.OpenWeb("ujian/801"), vm.effects.first())
        }

    @Test
    fun aPictureIsUploadedToThePaperAndPutAtTheCursor() =
        runTest(dispatcher) {
            val editor = EditorDouble()
            val vm =
                questionEditor(
                    PaperExamsDouble(Result.success(PAGE)),
                    editor,
                    PaperPartViewModel.ARG_QUESTION to 1L,
                )
            idle()
            vm.upload("content://foto", ImageTarget.Inline("prompt", 0))
            idle()
            assertEquals("image/png", editor.uploads.single().mime)
            val prompt = checkNotNull(vm.editor.value.draft).prompt.html
            assertEquals("<p><img src=\"/storage/ujian/1/x.png\">Peluang?</p>", prompt)

            val gif = questionEditor(PaperExamsDouble(Result.success(PAGE)), editor, uploads = Pictures("animasi.gif"))
            idle()
            gif.upload("content://animasi", ImageTarget.Question)
            idle()
            assertEquals(ImageError.Format, gif.editor.value.imageError)
            assertEquals(1, editor.uploads.size)
        }

    @Test
    fun nothingIsSavedWhileAPictureIsStillUploading() =
        runTest(dispatcher) {
            val editor = EditorDouble()
            val vm =
                questionEditor(
                    PaperExamsDouble(Result.success(PAGE)),
                    editor,
                    PaperPartViewModel.ARG_QUESTION to 1L,
                )
            idle()
            vm.upload("content://foto", ImageTarget.Inline("prompt", 0))
            vm.submit()
            idle()
            assertEquals(emptyList<Pair<String, JsonObject?>>(), editor.sent)
            assertNull(vm.editor.value.uploading)
            // Once it is in, the save carries it.
            vm.submit()
            idle()
            val prompt =
                editor.sent
                    .single()
                    .second
                    ?.get("prompt")
                    ?.jsonPrimitive
                    ?.content
            assertEquals("<p><img src=\"/storage/ujian/1/x.png\">Peluang?</p>", prompt)
        }

    @Test
    fun aQuestionOrPassageNoLongerOnThePaperSaysItIsGone() =
        runTest(dispatcher) {
            val exams = PaperExamsDouble(Result.success(PAGE))
            val question = questionEditor(exams, EditorDouble(), PaperPartViewModel.ARG_QUESTION to 99L)
            val group =
                GroupEditorViewModel(
                    handle(PaperPartViewModel.ARG_GROUP to 77L),
                    exams,
                    QuizTasks(),
                    EditorDouble(),
                    Pictures("x.png"),
                )
            val key =
                KeyEditorViewModel(
                    handle(PaperPartViewModel.ARG_QUESTION to 99L),
                    exams,
                    QuizTasks(),
                    EditorDouble(),
                    Pictures("x.png"),
                )
            idle()
            listOf(question.editor.value, group.editor.value, key.editor.value).forEach { state ->
                assertTrue(state.missing)
                assertFalse(state.unsupported)
                assertNull(state.draft)
            }
            val formula = questionEditor(exams, EditorDouble(), PaperPartViewModel.ARG_QUESTION to 2L)
            idle()
            assertTrue(formula.editor.value.unsupported)
            assertFalse(formula.editor.value.missing)
        }

    @Test
    fun wherePictureGoesIsKeptAsTextWhileThePickerIsOpen() {
        listOf(
            ImageTarget.Inline("options.a", 12),
            ImageTarget.Inline("prompt", 0),
            ImageTarget.Question,
            ImageTarget.Option("c"),
            ImageTarget.Passage,
        ).forEach { target -> assertEquals(target, ImageTarget.restore(ImageTarget.save(target))) }
        assertNull(ImageTarget.restore("lain"))
    }

    @Test
    fun aQuizIsWrittenThroughItsOwnPaperWithItsPembahasan() =
        runTest(dispatcher) {
            val editor = EditorDouble()
            val vm =
                questionEditor(
                    PaperExamsDouble(Result.failure(IOException())),
                    editor,
                    PaperPartViewModel.ARG_PLAN to 31L,
                    PaperPartViewModel.ARG_TASK to 503L,
                )
            idle()
            val draft = checkNotNull(vm.editor.value.draft)
            assertTrue(draft.quiz)
            vm.edit(draft.withField("prompt", checkNotNull(RichField.of("<p>Kuis</p>"))))
            vm.submit()
            idle()
            val (route, body) = editor.sent.single()
            assertEquals("addQuestion 900", route)
            assertEquals(JsonPrimitive(""), body?.get("explanation"))
            assertEquals("rencana/31/tugas/503/kuis", vm.webPath)
        }

    @Test
    fun perbaikiKunciAsksFirstThenScoresAgain() =
        runTest(dispatcher) {
            val editor = EditorDouble()
            val worked = PaperExamsDouble(Result.success(PAGE.copy(locked = true)))
            val vm =
                KeyEditorViewModel(
                    handle(PaperPartViewModel.ARG_QUESTION to 1L, PaperPartViewModel.ARG_NUMBER to 1),
                    worked,
                    QuizTasks(),
                    editor,
                    Pictures("x.png"),
                )
            idle()
            vm.ask()
            assertNull(vm.state.value.dialog)
            val draft = checkNotNull(vm.editor.value.draft)
            vm.edit(draft.copy(answer = ExamAnswer.Single("b"), note = "salah ketik"))
            vm.ask()
            assertEquals(EditorConfirm.SaveKey, vm.state.value.dialog)
            vm.confirm()
            idle()
            val (route, body) = editor.sent.single()
            assertEquals("fixKey 801 1", route)
            assertEquals(json("""{"answerKey":{"correct":"b"},"note":"salah ketik"}"""), body)
            assertEquals(PortalEffect.Closed, vm.effects.first())
        }

    @Test
    fun hapusAsksWithTheWebsSentenceThenThePaperLoadsAgain() =
        runTest(dispatcher) {
            val exams = PaperExamsDouble(Result.success(PAGE))
            val editor = EditorDouble()
            val vm = ExamPaperViewModel(handle(), exams, NoSchedules, editor)
            idle()
            val loads = exams.loads
            vm.ask(PaperRemoval.Group(41))
            assertEquals(ExamPaperDialog.Remove(PaperRemoval.Group(41)), vm.state.value.dialog)
            vm.remove()
            idle()
            assertEquals("deleteGroup 801 41", editor.sent.single().first)
            assertNull(vm.state.value.dialog)
            assertEquals(loads + 1, exams.loads)
        }

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text) as JsonObject

    /** A picked picture named [name]; the phone does not know its type, so the name tells it. */
    private class Pictures(
        private val name: String,
    ) : PortalUploads {
        override suspend fun read(
            uri: String,
            maxBytes: Long,
        ): Result<RosterUpload> = Result.success(RosterUpload(ByteArray(4), name, "application/octet-stream"))
    }

    /** The quiz of task 503, with its own paper 900. */
    private class QuizTasks : MitraPlanTasksRepository {
        override suspend fun addTask(
            code: String,
            planId: Long,
            body: TaskBody,
        ): Result<CreatedReply> = Result.failure(IOException())

        override suspend fun updateTask(
            code: String,
            planId: Long,
            taskId: Long,
            body: TaskBody,
        ): Result<ActionReply> = Result.failure(IOException())

        override suspend fun deleteTask(
            code: String,
            planId: Long,
            taskId: Long,
            scope: String?,
        ): Result<ActionReply> = Result.failure(IOException())

        override suspend fun record(
            code: String,
            planId: Long,
            taskId: Long,
            studentId: Long,
            body: RecordBody,
        ): Result<ActionReply> = Result.failure(IOException())

        override suspend fun unrecord(
            code: String,
            planId: Long,
            taskId: Long,
            studentId: Long,
        ): Result<ActionReply> = Result.failure(IOException())

        override suspend fun quiz(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<QuizPage> =
            Result.success(
                QuizPage(
                    assessment = ExamPaperInfo(900, "Kuis Peluang"),
                    task = QuizTask(503, "Kuis Peluang", "2026-12-08"),
                    canManage = true,
                ),
            )

        override suspend fun quizPreview(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<QuizPreviewPage> = Result.failure(IOException())

        override suspend fun quizFollowing(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<ActionReply> = Result.failure(IOException())
    }

    private companion object {
        val PAGE =
            ExamEditorPage(
                organization = MitraRef("SMA Nusantara", "SMANUS"),
                assessment = ExamPaperInfo(801, "UH Peluang"),
                groups = listOf(QuizGroup(41, 1, "Bacaan Dadu", "<p>Sebuah dadu.</p>")),
                questions =
                    listOf(
                        ExamQuestion(
                            id = 1,
                            position = 1,
                            type = ExamItemType.SINGLE,
                            prompt = "<p>Peluang?</p>",
                            content =
                                Json.parseToJsonElement(
                                    """{"options":[{"id":"a","text":"1/2"},{"id":"b","text":"1/3"}]}""",
                                ),
                            answerKey = Json.parseToJsonElement("""{"correct":"a"}"""),
                        ),
                        ExamQuestion(
                            id = 2,
                            position = 2,
                            type = ExamItemType.SHORT,
                            prompt = "<p><span data-type=\"inline-math\" data-latex=\"x^2\"></span></p>",
                            content = Json.parseToJsonElement("""{"answer_type":"number"}"""),
                        ),
                    ),
            )
    }
}
