package com.gotest.app.feature.mitra

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraExamSchedulesRepository
import com.gotest.app.feature.mitra.data.ApiMitraExamsRepository
import com.gotest.app.feature.mitra.domain.AttemptAction
import com.gotest.app.feature.mitra.domain.CorrectionDraft
import com.gotest.app.feature.mitra.domain.ExamAttemptStatus
import com.gotest.app.feature.mitra.domain.ExamPaperBody
import com.gotest.app.feature.mitra.domain.ExamScheduleBody
import com.gotest.app.feature.mitra.domain.ExamScheduleState
import com.gotest.app.feature.mitra.domain.ReorderBody
import com.gotest.app.feature.mitra.domain.ScheduleAction
import com.gotest.app.feature.mitra.domain.ScheduleRef
import com.gotest.app.feature.mitra.domain.asObject
import com.gotest.app.feature.mitra.domain.keyText
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

/**
 * Ujian of the portal (T-058 A4-4a) as ExamPortal, ExamSchedulePortal, AssessmentEditorPage, and AssessmentRecap build
 * it, read with the app's Json (an empty PHP array arrives as `[]`), and the writes the app sends.
 */
class ApiMitraExamsTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()
    private lateinit var retrofit: Retrofit

    @Before
    fun setUp() {
        server.start()
        retrofit =
            NetworkModule
                .provideRetrofit(OkHttpClient(), json)
                .newBuilder()
                .baseUrl(server.url("/"))
                .build()
    }

    @After
    fun tearDown() = server.close()

    private fun reply(
        code: Int,
        body: String,
        headers: Headers = Headers.headersOf("Content-Type", "application/json"),
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .headers(headers)
            .body(body)
            .build(),
    )

    private fun exams() = ApiMitraExamsRepository(retrofit, json)

    private fun schedules() = ApiMitraExamSchedulesRepository(retrofit, json)

    private fun body() =
        server
            .takeRequest()
            .body
            ?.utf8()
            .orEmpty()

    @Test
    fun theListReadsPapersSchedulesTargetsAndTheCreateRule() =
        runTest {
            reply(200, LIST)
            val page = exams().exams("SMANUS").getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/ujian", server.takeRequest().url.encodedPath)
            assertFalse(page.canCreate)
            val (worked, empty) = page.assessments
            assertTrue(worked.locked)
            assertEquals(12.5, worked.totalPoints, 0.0)
            assertNull(empty.createdBy)
            val schedule = worked.schedules.single()
            assertEquals(ExamScheduleState.RUNNING, schedule.state)
            assertEquals("2026-12-10T07:30", schedule.opensAtInput)
            assertFalse(schedule.targets.all)
            assertEquals(
                "XI IPA 1",
                schedule.targets.classes
                    .single()
                    .name,
            )
            assertEquals(30, schedule.participantCount)
            assertFalse(schedule.canManage)
            // A deleted account has no address: the server sends "".
            assertEquals("", page.students.last().email)
            assertEquals(listOf(61L), page.students.first().classIds)
        }

    @Test
    fun thePaperReadsQuestionsKeysEmptyArraysTheRefusalAndScheduling() =
        runTest {
            reply(200, EDITOR)
            val page = exams().paper("SMANUS", 801, scheduling = true).getOrThrow()

            val request = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/ujian/801", request.url.encodedPath)
            assertEquals("1", request.url.queryParameter("jadwal"))
            assertTrue(page.locked)
            assertEquals(REFUSAL, page.scheduleRefusal)
            val (choice, short) = page.questions
            assertEquals("B", keyText(choice.type, choice.content, choice.answerKey))
            // An empty key or content comes as [] from PHP.
            assertEquals(emptyMap<String, Any>(), short.answerKey.asObject())
            assertEquals("", keyText(short.type, short.content, short.answerKey))
            assertEquals("partial", choice.scoringMode)
            assertEquals(listOf(41L), page.entries().mapNotNull { it.group?.id })
            assertEquals(1, page.scheduling?.students?.size)

            reply(200, EDITOR.substringBefore(SCHEDULING) + "}")
            val plain = exams().paper("SMANUS", 801).getOrThrow()
            assertNull(server.takeRequest().url.queryParameter("jadwal"))
            assertNull(plain.scheduling)
        }

    @Test
    fun paperWritesSendTheWebsFieldsAndAnswerWithTheNewId() =
        runTest {
            reply(201, """{"message":null,"id":901}""")
            val created = exams().createPaper("SMANUS", ExamPaperBody("Ulangan Bab 4", null)).getOrThrow()
            assertEquals(901, created.id)
            assertEquals("""{"title":"Ulangan Bab 4"}""", body())

            reply(200, """{"message":null}""")
            exams().updatePaper("SMANUS", 801, ExamPaperBody("UH", "<p>Kerjakan.</p>")).getOrThrow()
            val put = server.takeRequest()
            assertEquals("PUT", put.method)
            assertEquals("""{"title":"UH","instructions":"<p>Kerjakan.</p>"}""", put.body?.utf8())

            reply(201, """{"message":null,"id":902}""")
            assertEquals(902, exams().copyPaper("SMANUS", 801).getOrThrow().id)
            assertEquals("/api/v1/mitra/SMANUS/ujian/801/salin", server.takeRequest().url.encodedPath)

            reply(200, """{"message":null}""")
            exams().reorder("SMANUS", 802, ReorderBody(listOf(3, 1, 2), listOf(41))).getOrThrow()
            assertEquals("""{"questionIds":[3,1,2],"groupIds":[41]}""", body())

            reply(200, """{"message":null}""")
            exams().deletePaper("SMANUS", 802).getOrThrow()
            assertEquals("DELETE", server.takeRequest().method)

            reply(422, """{"message":"Isi judul Ujian.","code":"validation","errors":{"title":["Isi judul Ujian."]}}""")
            val error = exams().createPaper("SMANUS", ExamPaperBody("", null)).exceptionOrNull() as ApiError
            assertEquals(listOf("Isi judul Ujian."), error.fieldErrors["title"])
        }

    @Test
    fun pratinjauReadsTheWorkPagesShapeWithoutAKey() =
        runTest {
            reply(200, PREVIEW)
            val page = exams().preview("SMANUS", 801).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/ujian/801/pratinjau", server.takeRequest().url.encodedPath)
            assertEquals("UH Peluang", page.assessment.title)
            assertEquals("group", page.blocks.single().kind)
            assertEquals(2, page.items.size)
        }

    @Test
    fun schedulesSendWibTimesTargetsAndTheirActionsGoWhereTheWebSendsThem() =
        runTest {
            val target = ScheduleRef(801, 8101)
            reply(201, """{"message":null,"id":8103}""")
            val body = ExamScheduleBody("2026-12-10 07:30", 60, "2026-12-10 08:30", emptyList(), listOf(1101), true)
            assertEquals(8103, schedules().createSchedule("SMANUS", 801, body).getOrThrow().id)
            assertEquals(
                """{"opensAt":"2026-12-10 07:30","durationMinutes":60,"closesAt":"2026-12-10 08:30",""" +
                    """"classIds":[],"studentIds":[1101],"showAnswerKey":true}""",
                body(),
            )

            reply(200, """{"message":null}""")
            schedules().updateSchedule("SMANUS", target, body.copy(durationMinutes = null)).getOrThrow()
            // An empty duration is left out, so the server answers "Isi durasi.".
            assertFalse(body().contains("durationMinutes"))

            val paths =
                ScheduleAction.entries.map { action ->
                    reply(200, """{"message":null}""")
                    schedules().scheduleAction("SMANUS", target, action).getOrThrow()
                    server.takeRequest().let { "${it.method} ${it.url.encodedPath}" }
                }
            val base = "/api/v1/mitra/SMANUS/ujian/801/jadwal/8101"
            assertEquals(
                listOf("DELETE $base", "POST $base/buka-sekarang", "POST $base/tutup", "POST $base/tampilkan-nilai"),
                paths,
            )

            reply(200, """{"message":null}""")
            schedules().extend("SMANUS", target, "2026-12-10 09:00").getOrThrow()
            val extend = server.takeRequest()
            assertEquals("$base/perpanjang", extend.url.encodedPath)
            assertEquals("""{"closesAt":"2026-12-10 09:00"}""", extend.body?.utf8())
        }

    @Test
    fun theRekapReadsSummaryStudentsBreakdownsAndManage() =
        runTest {
            reply(200, RECAP)
            val page = schedules().recap("SMANUS", ScheduleRef(801, 8101)).getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/ujian/801/jadwal/8101", server.takeRequest().url.encodedPath)
            assertTrue(page.provisional)
            assertTrue(page.live)
            assertEquals("2026-12-10T09:30", page.manage.closesAtInput)
            assertEquals(78.5, page.summary.average)
            assertNull(page.summary.lowest)
            val (done, waiting) = page.students
            assertEquals(9001L, done.attemptId)
            assertEquals("teacher", done.submitReason)
            assertNull(waiting.attemptId)
            assertNull(waiting.className)
            assertEquals(ExamAttemptStatus.NOT_STARTED, waiting.status)
            val (choice, short) = page.questions
            assertEquals(
                2,
                choice.distribution
                    .asObject()["options"]
                    .asObject()
                    .size,
            )
            // A short answer's distribution is [] from PHP.
            assertTrue(short.distribution.asObject().isEmpty())
            assertTrue(short.topAnswers.single().accepted)
            assertNull(short.percentCorrect)
        }

    @Test
    fun aStudentsAnswersReadEveryTypeAnEmptyAnswerAndTheEvents() =
        runTest {
            reply(200, ATTEMPT)
            val page = schedules().attempt("SMANUS", ScheduleRef(801, 8101), 9001).getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/ujian/801/jadwal/8101/siswa/9001", server.takeRequest().url.encodedPath)
            assertTrue(page.submitted)
            assertEquals(15.0, page.attempt.maxPoints)
            val (first, second) = page.items
            assertEquals(1.5, first.finalPoints)
            assertEquals("Jawaban ditulis benar.", first.note)
            assertNull(second.answer)
            assertNull(second.finalPoints)
            assertEquals("group", page.passageBefore(first.id)?.kind)
            assertNull(page.passageBefore(second.id))
            assertEquals(listOf("violation", "forced_submit"), page.events.map { it.kind })
            assertNull(page.events.last().awayMs)
        }

    @Test
    fun correctionsSendNullToClearAndTheStudentActionsAndCsvGoWhereTheWebSendsThem() =
        runTest {
            val target = ScheduleRef(801, 8101)
            reply(200, """{"message":null}""")
            val draft = CorrectionDraft(55, 1, 2.0, points = "1,5", note = " Cukup ")
            schedules().correct("SMANUS", target, 9001, 55, draft.body()).getOrThrow()
            val put = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/ujian/801/jadwal/8101/siswa/9001/butir/55", put.url.encodedPath)
            assertEquals("""{"points":"1.5","note":"Cukup"}""", put.body?.utf8())

            reply(200, """{"message":null}""")
            schedules().correct("SMANUS", target, 9001, 55, CorrectionDraft.CLEAR).getOrThrow()
            // The server needs the key present with null (`present`).
            assertEquals("""{"points":null}""", body())

            reply(200, """{"message":null}""")
            schedules().attemptAction("SMANUS", target, 9002, AttemptAction.Reopen).getOrThrow()
            assertEquals(
                "/api/v1/mitra/SMANUS/ujian/801/jadwal/8101/siswa/9002/buka-kembali",
                server.takeRequest().url.encodedPath,
            )

            reply(
                422,
                """{"message":"Rekap bisa diunduh setelah jadwal ditutup.","code":"validation",
                "errors":{"schedule":["Rekap bisa diunduh setelah jadwal ditutup."]}}""",
            )
            val refused = schedules().exportRecap("SMANUS", target).exceptionOrNull() as ApiError
            assertEquals("Rekap bisa diunduh setelah jadwal ditutup.", refused.message)

            reply(
                200,
                "Nama,Kelas\nAlya,XI IPA 1\n",
                Headers.headersOf(
                    "Content-Type",
                    "text/csv; charset=UTF-8",
                    "Content-Disposition",
                    "attachment; filename=rekap-uh-peluang.csv",
                ),
            )
            server.takeRequest()
            val file = schedules().exportRecap("SMANUS", target).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/ujian/801/jadwal/8101/unduh", server.takeRequest().url.encodedPath)
            assertEquals("rekap-uh-peluang.csv", file.fileName)
            assertEquals("text/csv", file.mime)
        }

    private companion object {
        const val REFUSAL = "Paket SMA Nusantara sudah berakhir, sehingga Ujian baru tidak bisa dibuat."
        const val SCHEDULING =
            ""","scheduling":{"classes":[],"students":[{"id":1101,"name":"Alya","email":"",""" +
                """"classIds":[]}]}"""
        const val ORG = """"organization":{"name":"SMA Nusantara","code":"SMANUS"}"""

        val LIST =
            """{$ORG,"assessments":[
            {"id":801,"title":"UH Peluang","questionCount":5,"totalPoints":12.5,"locked":true,"createdBy":"Ibu Ratna",
             "schedules":[{"id":8101,"opensAt":"2026-12-10T00:30:00+00:00","closesAt":"2026-12-10T02:30:00+00:00",
              "opensAtInput":"2026-12-10T07:30","closesAtInput":"2026-12-10T09:30","canManage":false,
              "hasAttempts":true,"durationMinutes":60,"state":"running",
              "targets":{"all":false,"classes":[{"id":61,"name":"XI IPA 1"}],"students":[]},
              "showAnswerKey":false,"submittedCount":12,"participantCount":30,"resultsReleased":false}]},
            {"id":802,"title":"Kuis","questionCount":0,"totalPoints":0,"locked":false,"createdBy":null,"schedules":[]}],
            "canCreate":false,"classes":[{"id":61,"name":"XI IPA 1"}],
            "students":[{"id":1101,"name":"Alya","email":"alya@contoh.id","classIds":[61]},
             {"id":1102,"name":"Pengguna Gotest","email":"","classIds":[]}]}"""

        val EDITOR =
            """{$ORG,"assessment":{"id":801,"title":"UH Peluang","instructions":null,"copiedFromId":null},
            "groups":[{"id":41,"position":1,"title":"Bacaan","passage":"<p>Dadu</p>","mediaPath":null,"mediaUrl":null}],
            "questions":[{"id":1,"groupId":41,"position":1,"type":"single_choice","prompt":"<p>Peluang?</p>",
              "mediaPath":null,"mediaUrl":null,"content":{"options":[{"id":"o1","text":"1/6","media_path":null,
              "media_url":null},{"id":"o2","text":"1/2","media_path":null,"media_url":null}]},
              "answerKey":{"correct":"o2"},"points":2,"scoringMode":"partial","fixedOptionOrder":false},
             {"id":2,"groupId":null,"position":2,"type":"short_answer","prompt":"<p>Isi</p>","mediaPath":null,
              "mediaUrl":null,"content":[],"answerKey":[],"points":1,"scoringMode":null,"fixedOptionOrder":false}],
            "locked":true,"scheduleRefusal":"$REFUSAL"$SCHEDULING}"""

        val PREVIEW =
            """{$ORG,"assessment":{"id":801,"title":"UH Peluang","instructions":"<p>Kerjakan.</p>"},
            "attempt":{"id":null,"preview":true,"status":"preview","deadlineAt":null,
             "serverNow":"2026-12-07T01:00:00+00:00",
             "violations":0,"violationLimit":3,"deviceToken":null,"lastClientSeq":0},
            "blocks":[{"kind":"group","groupId":41,"title":"Bacaan","passage":"<p>Dadu</p>","mediaUrl":null,
             "itemIds":[2,1]}],
            "items":[{"id":2,"number":1,"type":"true_false","prompt":"<p>B/S</p>","mediaUrl":null,
              "content":{"labels":["Benar","Salah"],"statements":[{"id":"s1","text":"Ya"}]}},
             {"id":1,"number":2,"type":"short_answer","prompt":"<p>Isi</p>","mediaUrl":null,
              "content":{"answer_type":"number"}}],
            "answers":{}}"""

        val RECAP =
            """{$ORG,"schedule":{"id":8101,"assessmentId":801,"title":"UH Peluang",
             "opensAt":"2026-12-10T00:30:00+00:00","closesAt":"2026-12-10T02:30:00+00:00","durationMinutes":60,
             "state":"running","showAnswerKey":true,"resultsReleasedAt":null},
            "summary":{"participants":2,"notStarted":1,"inProgress":0,"submitted":1,"average":78.5,"highest":78.5,
             "lowest":null},
            "students":[{"attemptId":9001,"userId":1101,"name":"Alya","className":"XI IPA 1","status":"submitted",
              "submitReason":"teacher","grade":78.5,"violations":1,"deviceSwitches":0,
              "startedAt":"2026-12-10T00:35:00+00:00","submittedAt":"2026-12-10T01:10:00+00:00","lastActivityAt":null},
             {"attemptId":null,"userId":1102,"name":"Bima","className":null,"status":"not_started","submitReason":null,
              "grade":null,"violations":0,"deviceSwitches":0,"startedAt":null,"submittedAt":null,
              "lastActivityAt":null}],
            "questions":[{"id":1,"number":1,"type":"single_choice","points":2,"correct":1,"partial":0,"wrong":0,
              "empty":0,"percentCorrect":100,"distribution":{"options":{"o1":0,"o2":1}},"topAnswers":[],
              "answerKey":{"correct":"o2"},"content":{"options":[{"id":"o1","text":"1/6","media_url":null},
              {"id":"o2","text":"1/2","media_url":null}]}},
             {"id":2,"number":2,"type":"short_answer","points":1,"correct":0,"partial":0,"wrong":0,"empty":0,
              "percentCorrect":null,"distribution":[],"topAnswers":[{"text":"36","count":1,"accepted":true}],
              "answerKey":{"accepted":["36"]},"content":{"answer_type":"number"}}],
            "canRelease":false,"provisional":true,
            "manage":{"canManage":true,"closesAtInput":"2026-12-10T09:30"}}"""

        val ATTEMPT =
            """{$ORG,"schedule":{"id":8101,"assessmentId":801,"title":"UH Peluang","state":"closed"},
            "blocks":[{"kind":"group","groupId":41,"title":"Bacaan","passage":"<p>Dadu</p>","mediaUrl":null,
             "itemIds":[55]},
             {"kind":"single","itemIds":[56]}],
            "attempt":{"id":9001,"name":"Alya","status":"submitted","submitReason":"teacher","grade":78.5,
             "scorePoints":11.5,"maxPoints":15,"startedAt":"2026-12-10T00:35:00+00:00",
             "submittedAt":"2026-12-10T01:10:00+00:00"},
            "items":[{"id":55,"questionId":1,"number":1,"type":"single_choice","prompt":"<p>Peluang?</p>",
              "mediaUrl":null,"content":{"options":[{"id":"o2","text":"1/2","media_url":null},
              {"id":"o1","text":"1/6","media_url":null}]},"answerKey":{"correct":"o2"},"points":2,
              "scoringMode":null,"answer":{"selected":"o2"},"autoPoints":2,"manualPoints":1.5,
              "note":"Jawaban ditulis benar.","result":"correct"},
             {"id":56,"questionId":2,"number":2,"type":"short_answer","prompt":"<p>Isi</p>","mediaUrl":null,
              "content":{"answer_type":"number"},"answerKey":{"accepted":["36"]},"points":1,"scoringMode":null,
              "answer":null,"autoPoints":null,"manualPoints":null,"note":null,"result":null}],
            "events":[{"kind":"violation","occurredAt":"2026-12-10T00:50:00+00:00","awayMs":12000,"actor":null},
             {"kind":"forced_submit","occurredAt":"2026-12-10T01:10:00+00:00","awayMs":null,"actor":"Ibu Ratna"}]}"""
    }
}
