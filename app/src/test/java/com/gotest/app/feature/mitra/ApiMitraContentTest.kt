package com.gotest.app.feature.mitra

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraDiscoverRepository
import com.gotest.app.feature.mitra.data.ApiMitraPracticeRepository
import com.gotest.app.feature.mitra.data.ApiMitraSessionsRepository
import com.gotest.app.feature.mitra.domain.AddToPlanBody
import com.gotest.app.feature.mitra.domain.DiscoverFilters
import com.gotest.app.feature.mitra.domain.PracticeDraft
import com.gotest.app.feature.mitra.domain.SessionDraft
import com.gotest.app.feature.mitra.domain.SessionState
import com.gotest.app.feature.ruang.domain.ExamContent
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
 * Try Out sekolah, Latihan sekolah, and Temukan Soal (T-058 A4-3) as SessionPortal, PracticePortal, DiscoverPortal,
 * and CommunityCatalog build them, read with the app's Json; and the writes the app sends.
 */
class ApiMitraContentTest {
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

    private fun sessions() = ApiMitraSessionsRepository(retrofit, json)

    private fun practice() = ApiMitraPracticeRepository(retrofit, json)

    private fun discover() = ApiMitraDiscoverRepository(retrofit, json)

    @Test
    fun theTryOutListReadsSessionsPackagesOwnTryOutsAndTheCreateRule() =
        runTest {
            reply(200, SESSIONS)
            val page = sessions().sessions("SMANUS").getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/simulasi", server.takeRequest().url.encodedPath)
            assertFalse(page.canCreate)
            assertTrue(page.planEnded)
            assertTrue(page.bankOpen)
            val row = page.sessions.single()
            assertEquals(SessionState.RUNNING, row.state)
            assertNull(row.packageName)
            assertEquals(12, row.finishedCount)
            assertEquals(listOf(true, false, false), page.packages.map { it.own })
            assertTrue(page.packages.last().community)
            assertEquals(
                "oleh Bimbel Cerdas",
                page.packages
                    .last()
                    .source
                    ?.byline,
            )
            assertNull(page.ownPackages.single().people)
            assertTrue(page.ownPackages.single().frozen)
            assertEquals(listOf(61L), page.students.single().classIds)
            assertEquals("Draf Kimia", page.drafts.single().name)
        }

    @Test
    fun oneTryOutReadsItsSummaryRankingAndSectionAverages() =
        runTest {
            reply(200, SESSION)
            val page = sessions().session("SMANUS", 501).getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/simulasi/501", server.takeRequest().url.encodedPath)
            assertEquals(SessionState.CLOSED, page.session.state)
            assertEquals(650.25, page.summary.averageScore)
            val (first, gone, waiting) = page.participants
            assertEquals(1, first.rank)
            assertEquals(9_000, first.durationUsed)
            assertTrue(gone.disqualified)
            assertNull(gone.rank)
            assertNull(gone.email)
            assertNull(waiting.score)
            assertEquals(100.0, page.sections.first().maxScore)
            assertNull(page.sections.last().averageScore)
            assertTrue(page.students.isEmpty())
        }

    @Test
    fun schedulingSendsTheWibTimesAndAccountIdsAndRefusalsKeepEveryReason() =
        runTest {
            reply(201, """{"message":null,"id":777}""")
            val draft =
                SessionDraft("Try Out Kelas XII", 911, "2026-12-10 08:00", "2026-12-10 12:00", setOf(1101, 1102))
            val created = sessions().createSession("SMANUS", draft.body()).getOrThrow()

            assertEquals(777, created.id)
            assertNull(created.message)
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            val body = request.body?.utf8().orEmpty()
            assertTrue(body.contains(""""package_id":911"""))
            assertTrue(body.contains(""""start_time":"2026-12-10 08:00""""))
            assertTrue(body.contains(""""participants":[1101,1102]"""))

            reply(
                422,
                """{"message":"Section A kurang soal. (and 1 more error)","code":"validation",
                "errors":{"session":["Section A kurang soal.","Section B kurang soal."]}}""",
            )
            val error = sessions().createSession("SMANUS", draft.body()).exceptionOrNull() as ApiError
            assertEquals(listOf("Section A kurang soal.", "Section B kurang soal."), error.fieldErrors["session"])
        }

    @Test
    fun participantsCancelAndTheCsvGoWhereTheWebSendsThem() =
        runTest {
            reply(200, """{"message":null}""")
            sessions().updateParticipants("SMANUS", 502, emptyList()).getOrThrow()
            val put = server.takeRequest()
            assertEquals("PUT", put.method)
            assertEquals("/api/v1/mitra/SMANUS/simulasi/502/peserta", put.url.encodedPath)
            // An empty choice is still sent, so the server answers with its sentence.
            assertEquals("""{"participants":[]}""", put.body?.utf8())

            reply(200, """{"message":null}""")
            sessions().cancelSession("SMANUS", 502).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/simulasi/502/batal", server.takeRequest().url.encodedPath)

            reply(
                200,
                "Nama,Skor\nAlya,712.5\n",
                Headers.headersOf(
                    "Content-Type",
                    "text/csv; charset=UTF-8",
                    "Content-Disposition",
                    "attachment; filename=\"hasil-tryout-utbk.csv\"",
                ),
            )
            val file = sessions().exportSession("SMANUS", 502).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/simulasi/502/unduh", server.takeRequest().url.encodedPath)
            assertEquals("hasil-tryout-utbk.csv", file.fileName)
            assertEquals("text/csv", file.mime)
        }

    @Test
    fun theLatihanListReadsRowsTaxonomyAndBuatSalinan() =
        runTest {
            reply(200, PRACTICE)
            val page = practice().practice("SMANUS", copyFrom = 701).getOrThrow()

            val request = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/latihan", request.url.encodedPath)
            assertEquals("701", request.url.queryParameter("salin"))
            assertTrue(page.canCreate)
            val (topics, built) = page.packages
            assertEquals(listOf("XI IPA 1"), topics.targets)
            assertTrue(topics.stockShort)
            assertTrue(built.built)
            assertEquals(312, built.people)
            assertNull(built.categoryName)
            val subject =
                page.categories
                    .single()
                    .subjects
                    .single()
            assertEquals(30, subject.levels["hard"])
            assertEquals(40, subject.topics.single().levels["medium"])
            val copy = checkNotNull(page.copyFrom)
            assertEquals("Salinan Latihan PU", copy.name)
            assertEquals(30, copy.durationMinutes)
            assertEquals("Penalaran Deduktif", copy.rules.single().topicName)

            // Without ?salin= the answer keeps its shape: no copyFrom at all.
            reply(200, PRACTICE.replace(""""copyFrom":""", """"copyFromGone":"""))
            assertNull(practice().practice("SMANUS").getOrThrow().copyFrom)
            assertNull(server.takeRequest().url.queryParameter("salin"))
        }

    @Test
    fun oneLatihanReadsItsRulesBuiltQuestionsAndResults() =
        runTest {
            reply(200, PRACTICE_SHOW)
            val page = practice().practicePackage("SMANUS", 812).getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/latihan/812", server.takeRequest().url.encodedPath)
            assertTrue(page.canCreate)
            val detail = page.practice
            assertEquals(3, detail.questionTotal)
            assertTrue(detail.editable)
            assertTrue(checkNotNull(detail.built).frozen)
            assertEquals(
                "single_choice",
                detail.built
                    ?.questions
                    ?.first()
                    ?.type,
            )
            assertTrue(detail.stats != null)
            assertEquals(72.5, page.summary.averageScore)
            assertNull(page.students.single().bestScore)
        }

    @Test
    fun buatLatihanSendsEveryRequiredFieldEvenEmptyOrTrue() =
        runTest {
            reply(201, """{"message":null,"id":901}""")
            val draft = PracticeDraft(name = "Latihan PU", categoryId = 3)
            assertEquals(901, practice().createPractice("SMANUS", draft.body()).getOrThrow().id)

            val body =
                server
                    .takeRequest()
                    .body
                    ?.utf8()
                    .orEmpty()
            // `present` and `required` on the server: an empty class list and a true retry are still sent.
            assertTrue(body.contains(""""class_ids":[]"""))
            assertTrue(body.contains(""""allow_retry":true"""))
            assertTrue(body.contains(""""timer_mode":"none""""))
            assertTrue(body.contains(""""question_count":10"""))
            assertFalse(body.contains("duration_minutes"))

            reply(200, """{"message":null}""")
            practice().updateTargets("SMANUS", 812, emptyList()).getOrThrow()
            val put = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/latihan/812/kelas", put.url.encodedPath)
            assertEquals("""{"class_ids":[]}""", put.body?.utf8())

            reply(200, """{"message":null}""")
            practice().archivePractice("SMANUS", 812).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/latihan/812/arsip", server.takeRequest().url.encodedPath)
        }

    @Test
    fun temukanSoalSendsTheWebQueryAndReadsCardsPlansAndOptions() =
        runTest {
            reply(200, DISCOVER)
            val filters = DiscoverFilters(q = "aljabar", ujian = 3, jenis = "latihan", urut = "terbaru", halaman = 2)
            val page = discover().discover("SMANUS", filters).getOrThrow()

            val url = server.takeRequest().url
            assertEquals("/api/v1/mitra/SMANUS/temukan-soal", url.encodedPath)
            assertEquals("aljabar", url.queryParameter("q"))
            assertEquals("3", url.queryParameter("ujian"))
            assertEquals("latihan", url.queryParameter("jenis"))
            assertEquals("terbaru", url.queryParameter("urut"))
            assertEquals("2", url.queryParameter("halaman"))
            assertNull(url.queryParameter("sumber"))
            assertEquals(14, page.total)
            assertTrue(page.hasMore)
            assertEquals(3L, page.filters.ujian)
            val (gotest, community) = page.packages
            assertFalse(gotest.tryout)
            assertTrue(community.tryout)
            assertTrue(community.source.ai)
            assertNull(community.mainTopic)
            assertEquals(listOf("Persiapan UTBK"), page.plans.map { it.title })
            assertFalse(page.plus)
            assertEquals(
                "Aljabar",
                page.options.topics
                    .single()
                    .name,
            )
        }

    @Test
    fun aPlanlessMemberGetsAnEmptyPlanList() =
        runTest {
            reply(
                200,
                DISCOVER.replace(
                    """"plans":[{"id":31,"title":"Persiapan UTBK","examDate":"2027-04-20"}]""",
                    """"plans":[]""",
                ),
            )
            val page = discover().discover("SMANUS", DiscoverFilters()).getOrThrow()
            assertTrue(page.plans.isEmpty())
            assertNull(server.takeRequest().url.query)
        }

    @Test
    fun thePreviewReadsQuestionsInTheUjianShapeAndTheRules() =
        runTest {
            reply(200, PREVIEW)
            val preview = discover().preview("SMANUS", 831).getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/temukan-soal/831/pratinjau", server.takeRequest().url.encodedPath)
            val (choice, short) = preview.questions
            val content = ExamContent.of(choice.type, choice.contentObject) as ExamContent.Choice
            assertEquals(listOf("a", "b"), content.options.map { it.id })
            assertEquals("Bacaan 1", choice.passage?.title)
            assertTrue((ExamContent.of(short.type, short.contentObject) as ExamContent.ShortAnswer).numeric)
            assertEquals("Umum", preview.rules.single().subject)
        }

    @Test
    fun tambahKeRencanaBelajarSendsThePlanAndDatesAndReadsThePlan() =
        runTest {
            reply(201, """{"message":"Tugas ditambahkan.","id":5001,"plan_id":31}""")
            val reply =
                discover()
                    .addToPlan("SMANUS", 831, AddToPlanBody(31, null, "2026-12-08", null))
                    .getOrThrow()

            assertEquals(31, reply.planId)
            assertEquals("Tugas ditambahkan.", reply.message)
            val request = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/temukan-soal/831/rencana", request.url.encodedPath)
            assertEquals("""{"plan_id":31,"work_on":"2026-12-08"}""", request.body?.utf8())
        }

    private companion object {
        val SESSIONS =
            """
            {"organization":{"name":"SMA Nusantara","code":"SMANUS"},
             "sessions":[{"id":501,"title":"Try Out UTBK","packageName":null,"state":"running",
               "startsAt":"2026-12-08T01:00:00+00:00","endsAt":"2026-12-09T01:00:00+00:00",
               "participantsCount":30,"finishedCount":12}],
             "packages":[{"id":951,"name":"Try Out Fisika","durationMinutes":60,"own":true},
               {"id":911,"name":"Try Out UTBK","durationMinutes":195,"own":false,
                "source":{"label":"Tim Ahli Gotest","byline":null,"ai":false}},
               {"id":913,"name":"Try Out Biologi","durationMinutes":90,"own":false,
                "source":{"label":"Komunitas","byline":"oleh Bimbel Cerdas","ai":true}}],
             "bankOpen":true,
             "drafts":[{"id":952,"name":"Draf Kimia","questionCount":12,"updatedAt":null}],
             "ownPackages":[{"id":951,"name":"Try Out Fisika","questionCount":30,"sections":2,"durationMinutes":60,
               "frozen":true,"canManage":true,"community":null,"people":null,"hasStats":false}],
             "students":[{"id":1101,"name":"Alya","email":"alya@mail.com","classIds":[61]}],
             "classes":[{"id":61,"name":"XI IPA 1"}],
             "canCreate":false,"planEnded":true}
            """.trimIndent()

        val SESSION =
            """
            {"organization":{"name":"SMA Nusantara","code":"SMANUS"},
             "session":{"id":501,"title":"Try Out UTBK","packageName":"Try Out UTBK-SNBT","state":"closed",
               "startsAt":"2026-11-20T01:00:00+00:00","endsAt":"2026-11-21T01:00:00+00:00","canManage":true},
             "summary":{"participants":3,"notStarted":1,"running":0,"finished":2,"averageScore":650.25,"highestScore":712.5},
             "participants":[
               {"userId":1101,"name":"Alya","email":"alya@mail.com","registeredAt":"2026-11-19 10:00:00",
                "status":"finished","attemptId":9,"startedAt":"2026-11-20 08:00:00","submittedAt":"2026-11-20 10:30:00",
                "autoSubmitted":false,"score":712.5,"correct":120,"wrong":3,"empty":1,"durationUsed":9000,
                "disqualified":false,"rank":1},
               {"userId":1102,"name":"Bagas","email":null,"registeredAt":null,"status":"finished","attemptId":10,
                "startedAt":null,"submittedAt":null,"autoSubmitted":true,"score":588,"correct":98,"wrong":20,"empty":6,
                "durationUsed":10200,"disqualified":true,"rank":null},
               {"userId":1103,"name":"Citra","email":"citra@mail.com","registeredAt":null,"status":"not_started",
                "attemptId":null,"startedAt":null,"submittedAt":null,"autoSubmitted":null,"score":null,"correct":null,
                "wrong":null,"empty":null,"durationUsed":null,"disqualified":false,"rank":null}],
             "sections":[{"name":"Penalaran Umum","averageCorrect":18.4,"total":30,"averageScore":612.0,"maxScore":100},
               {"name":"Literasi","averageCorrect":20,"total":30,"averageScore":null,"maxScore":null}],
             "students":[],"classes":[],"refreshedAt":"2026-12-07T10:00:00+00:00"}
            """.trimIndent()

        val PRACTICE =
            """
            {"organization":{"name":"SMA Nusantara","code":"SMANUS"},
             "packages":[{"id":701,"name":"Latihan PU","categoryName":"UTBK-SNBT","questionCount":15,"built":false,
               "targets":["XI IPA 1"],"targetsArchived":false,"archived":false,"stockShort":true,"finishedCount":14,
               "people":null},
              {"id":812,"name":"Latihan Trigonometri","categoryName":null,"questionCount":2,"built":true,"targets":[],
               "targetsArchived":false,"archived":false,"stockShort":false,"finishedCount":0,"people":312}],
             "categories":[{"id":3,"name":"UTBK-SNBT","subjects":[{"id":11,"name":"Penalaran Umum","available":140,
               "levels":{"easy":50,"medium":60,"hard":30},
               "topics":[{"id":101,"name":"Penalaran Deduktif","available":80,"levels":{"easy":30,"medium":40,"hard":10}}]}]}],
             "classes":[{"id":61,"name":"XI IPA 1"}],
             "bankOpen":true,"drafts":[],
             "copyFrom":{"id":701,"name":"Salinan Latihan PU","description":null,"category_id":3,"timer_mode":"package",
               "duration_minutes":30,"per_question_seconds":null,"allow_retry":true,
               "rules":[{"subject_id":11,"topic_id":101,"difficulty_level":"medium","question_count":10,
                 "subject_name":"Penalaran Umum","topic_name":"Penalaran Deduktif"}],"class_ids":[61]},
             "canCreate":true,"planEnded":false}
            """.trimIndent()

        val PRACTICE_SHOW =
            """
            {"organization":{"name":"SMA Nusantara","code":"SMANUS"},
             "package":{"id":812,"name":"Latihan Trigonometri","description":null,"categoryName":null,"timerMode":"none",
               "durationSeconds":null,"perQuestionDurationSeconds":null,"allowRetry":true,"archived":false,
               "canManage":true,"targetIds":[],"targets":[],"targetsArchived":false,"stockShort":false,
               "rules":[{"subject":"Penalaran Umum","topic":null,"difficultyLevel":null,"questionCount":1}],
               "built":{"questions":[{"id":1,"prompt":"<p>sin 30</p>","type":"single_choice","topic":null,
                 "editor":{"id":1}},{"id":2,"prompt":"<p>cos</p>","type":"matching"}],"frozen":true,"canCopy":true,
                 "community":{"state":"passed"}},
               "stats":{"people":312,"rows":[]}},
             "summary":{"students":1,"attempts":2,"averageScore":72.5},
             "students":[{"userId":1101,"name":"Alya","email":"","attempts":2,"lastScore":72.5,"bestScore":null,
               "lastSubmittedAt":"2026-12-06T08:00:00+00:00"}],
             "classes":[],"canCreate":true}
            """.trimIndent()

        val DISCOVER =
            """
            {"organization":{"name":"SMA Nusantara","code":"SMANUS"},
             "packages":[{"id":831,"name":"Latihan Aljabar","description":"Pemanasan","mode":"practice",
               "categoryName":"UTBK-SNBT","source":{"label":"Tim Ahli Gotest","byline":null,"ai":false},"premium":false,
               "questionCount":20,"mainTopic":"Aljabar","users":1240,"newestAt":"2026-11-01T00:00:00+00:00"},
              {"id":835,"name":"Try Out Biologi","description":null,"mode":"tryout","categoryName":null,
               "source":{"label":"Komunitas","byline":null,"ai":true},"premium":true,"questionCount":40,
               "mainTopic":null,"users":64,"newestAt":null}],
             "total":14,"hasMore":true,
             "filters":{"q":"aljabar","ujian":3,"topik":null,"jenis":"latihan","sumber":"","urut":"terbaru","halaman":2},
             "options":{"categories":[{"id":3,"name":"UTBK-SNBT"}],"topics":[{"id":103,"name":"Aljabar"}]},
             "plans":[{"id":31,"title":"Persiapan UTBK","examDate":"2027-04-20"}],
             "canCreatePlan":true,"plus":false,"isManager":true}
            """.trimIndent()

        val PREVIEW =
            """
            {"id":831,
             "questions":[{"id":1,"number":1,"type":"single_choice","prompt":"<p>2x + 3 = 11</p>","mediaUrl":null,
               "content":{"options":[{"id":"a","text":"4","media_path":null,"media_url":null},
                 {"id":"b","text":"6","media_path":null,"media_url":null}]},
               "passage":{"title":"Bacaan 1","text":"<p>Teks</p>","mediaUrl":"/storage/bacaan.png"}},
              {"id":2,"number":2,"type":"short_answer","prompt":"<p>Berapa?</p>","mediaUrl":null,
               "content":{"answer_type":"number"},"passage":null}],
             "rules":[{"subject":"Umum","topic":null,"questionCount":5}]}
            """.trimIndent()
    }
}
