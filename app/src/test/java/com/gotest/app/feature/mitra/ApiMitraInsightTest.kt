package com.gotest.app.feature.mitra

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraInsightRepository
import com.gotest.app.feature.mitra.domain.ProgressStudent
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

/**
 * Perkembangan and Progres of the portal (T-058 A4-2b) as StudentPortal::progress and StudyProgressPageData build
 * them, read with the app's Json; and the writes the app sends.
 */
class ApiMitraInsightTest {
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
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .body(body)
            .build(),
    )

    private fun repository() = ApiMitraInsightRepository(retrofit, json)

    @Test
    fun studentProgressReadsThePlansTheChosenProgressAndTheSuggestion() =
        runTest {
            reply(200, STUDENT_PROGRESS)
            val page = repository().studentProgress("SMANUS", 1102, 32).getOrThrow()

            val request = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/perkembangan/1102", request.url.encodedPath)
            assertEquals("32", request.url.queryParameter("rencana"))
            assertEquals("Budi Santoso", page.student.name)
            assertEquals(listOf("XI IPA 1"), page.student.classes)
            assertEquals(2, page.progress.attempts.size)
            assertEquals(32L, page.chosenPlan?.id)
            assertTrue(page.canMakePrimary)
            val suggestion = checkNotNull(page.planProgress?.suggestion)
            assertEquals("t:12", suggestion.topicKey)
            assertTrue(suggestion.addsPractice)
            assertEquals("slipping", page.planProgress?.week?.status)
        }

    @Test
    fun theMainPlanGoesWithoutRencanaAndAFormerChildCannotGetANewMainPlan() =
        runTest {
            reply(200, FORMER_PROGRESS)
            val page = repository().studentProgress("SMANUS", 1104, null).getOrThrow()

            assertNull(server.takeRequest().url.queryParameter("rencana"))
            assertTrue(page.student.former)
            assertEquals("", page.student.email)
            assertNull(page.planProgress)
            assertNull(page.chosenPlan)
            assertFalse(page.canMakePrimary)
        }

    @Test
    fun aChildWithoutEmailIsRead() {
        // A child account and a phone-number account have no email: the page still opens (T-058 review).
        val student =
            json.decodeFromString<ProgressStudent>(
                """{"id":1105,"name":"Adik","email":null,"former":false,"classes":[]}""",
            )
        assertNull(student.email)
    }

    @Test
    fun progressListReadsRowsAndClassSummaries() =
        runTest {
            reply(200, PROGRESS_LIST)
            val page = repository().progressList("SMANUS").getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/progres", server.takeRequest().url.encodedPath)
            val first = page.students.first()
            assertEquals(31L, first.primaryPlan?.id)
            assertEquals(60, first.completionPercent)
            assertEquals(listOf("red" to 1, "green" to 2), first.topicCounts.shown())
            val former = page.students.last()
            assertTrue(former.former)
            assertNull(former.primaryPlan)
            assertNull(page.classSummaries.last().averageCompletion)
        }

    @Test
    fun primaryPlanAndSuggestionSendTheWebsFields() =
        runTest {
            reply(200, """{"message":"Rencana utama siswa disimpan."}""")
            val saved = repository().setPrimaryPlan("SMANUS", 1102, 32).getOrThrow()
            val put = server.takeRequest()
            assertEquals("PUT", put.method)
            assertEquals("/api/v1/mitra/SMANUS/perkembangan/1102/rencana-utama", put.url.encodedPath)
            assertEquals("""{"plan_id":32}""", put.body?.utf8())
            assertEquals("Rencana utama siswa disimpan.", saved.message)

            reply(
                200,
                """{"message":null,"studyTaskForm":{"planId":32,"title":"Latihan Puisi","subject_text":null,""" +
                    """"topic_id":null,"topic_text":"Puisi","min_score":70,"work_on":"2026-12-14",""" +
                    """"due_on":"2026-12-20","message":"Belum ada soal Gotest untuk topik ini.",""" +
                    """"choices":[{"type":"family_quiz","label":"Buat kuis sendiri"}]}}""",
            )
            val form = repository().suggest("SMANUS", 1102, "x:Puisi", 32).getOrThrow()
            val post = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/perkembangan/1102/saran", post.url.encodedPath)
            assertEquals("""{"topic_key":"x:Puisi","plan_id":32}""", post.body?.utf8())
            assertNull(form.message)
            val filled = checkNotNull(form.studyTaskForm)
            assertEquals(32L, filled.planId)
            assertEquals("Puisi", filled.topicText)
            assertEquals("2026-12-14", filled.workOn)
            assertEquals("family_quiz", filled.choices.single().type)
        }

    @Test
    fun aTopicFromAnotherPlanIsRefusedOnItsField() =
        runTest {
            reply(422, TOPIC_REFUSED)
            val error = repository().suggest("SMANUS", 1102, "t:1", 32).exceptionOrNull() as ApiError

            assertEquals(422, error.status)
            assertEquals("Topik ini tidak ada di rencana.", error.fieldErrors["topic_key"]?.first())
        }

    private companion object {
        const val TOPIC_REFUSED = """
{"message":"Topik ini tidak ada di rencana.","code":"validation",
 "errors":{"topic_key":["Topik ini tidak ada di rencana."]}}
"""

        const val STUDENT_PROGRESS = """
{"organization":{"name":"SMA Nusantara","code":"SMANUS"},
 "student":{"id":1102,"name":"Budi Santoso","email":"budi@mail.com","former":false,"classes":["XI IPA 1"]},
 "progress":{"attempts":[
   {"id":1,"kind":"simulasi","title":"Try Out 1","submittedAt":"2026-11-20T08:00:00+07:00","correct":60,"total":100,"percent":60,"score":612.4},
   {"id":2,"kind":"latihan","title":"Latihan Fungsi","submittedAt":"2026-11-28T08:00:00+07:00","correct":14,"total":20,"percent":70,"score":70}],
   "subjects":[{"name":"Penalaran Matematika","correct":40,"total":60,"percent":67}]},
 "plans":[{"id":31,"title":"Persiapan PTS","isPrimary":true},{"id":32,"title":"Kejar UTBK","isPrimary":false}],
 "planProgress":{
   "plan":{"id":32,"title":"Kejar UTBK","startsOn":"2026-11-02","examDate":"2027-04-20","state":"running"},
   "completion":{"done":6,"counted":10,"percent":60},
   "week":{"number":5,"startsOn":"2026-11-30","endsOn":"2026-12-06","done":1,"counted":3,"status":"slipping"},
   "averageScore":71.5,"streakDays":4,
   "topics":[{"key":"t:12","name":"Trigonometri","color":"red","average":52,"questionCount":20,"taskCount":2}],
   "history":[{"taskId":901,"title":"LKS Bab 3","type":"external","sourceLabel":"Dicatat manual","topicName":null,
     "workOn":"2026-12-01","dueOn":"2026-12-06","score":null,"scoreLabel":"8 dari 10","status":"done",
     "belowTarget":false,"completedAt":"2026-12-02T10:00:00+07:00","recordedBy":"staff","deleted":false}],
   "suggestion":{"topicKey":"t:12","topicName":"Trigonometri","text":"Tambah latihan Trigonometri minggu depan.",
     "action":"gotest","workOn":"2026-12-07","dueOn":"2026-12-13"}}}
"""

        const val FORMER_PROGRESS = """
{"organization":{"name":"SMA Nusantara","code":"SMANUS"},
 "student":{"id":1104,"name":"Akun terhapus","email":"","former":true,"classes":[]},
 "progress":{"attempts":[],"subjects":[]},"plans":[],"planProgress":null}
"""

        const val PROGRESS_LIST = """
{"organization":{"name":"SMA Nusantara","code":"SMANUS"},
 "students":[
   {"userId":1102,"name":"Budi","classes":["XI IPA 1"],"primaryPlan":{"id":31,"title":"Persiapan PTS"},
    "completionPercent":60,"weekStatus":"slipping","streakDays":4,
    "topicCounts":{"red":1,"yellow":0,"green":2,"gray":0},"former":false},
   {"userId":1109,"name":"Rina","classes":[],"primaryPlan":null,"completionPercent":null,"weekStatus":null,
    "streakDays":0,"topicCounts":{"red":0,"yellow":0,"green":0,"gray":0},"former":true}],
 "classSummaries":[{"id":61,"name":"XI IPA 1","studentCount":3,"averageCompletion":60},
   {"id":63,"name":"XII IPA 1","studentCount":0,"averageCompletion":null}]}
"""
    }
}
