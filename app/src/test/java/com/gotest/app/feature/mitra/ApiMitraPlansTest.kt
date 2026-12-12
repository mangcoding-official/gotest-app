package com.gotest.app.feature.mitra

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraPlanTasksRepository
import com.gotest.app.feature.mitra.data.ApiMitraPlansRepository
import com.gotest.app.feature.mitra.domain.CopyBody
import com.gotest.app.feature.mitra.domain.PlanBody
import com.gotest.app.feature.mitra.domain.RecordDraft
import com.gotest.app.feature.mitra.domain.RecordMode
import com.gotest.app.feature.mitra.domain.TaskDraft
import com.gotest.app.feature.mitra.domain.TopicChoice
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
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
 * Rencana Belajar of the portal (T-058 A4-5) as StudyPlanPageData and AssessmentEditorPage build it (API T-038), read
 * with the app's Json; and the writes the app sends.
 */
class ApiMitraPlansTest {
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

    private fun plans() = ApiMitraPlansRepository(retrofit, json)

    private fun tasks() = ApiMitraPlanTasksRepository(retrofit, json)

    @Test
    fun thePlanListReadsTheRowsAndWhatBuatRencanaOffers() =
        runTest {
            reply(200, INDEX)
            val page = plans().plans("SMANUS").getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/rencana", server.takeRequest().url.encodedPath)
            assertTrue(page.canCreate)
            val row = page.plans.first()
            assertEquals("Persiapan PTS", row.title)
            assertEquals(2, row.currentWeek)
            assertEquals(60, row.completionAverage)
            assertEquals(listOf("XI IPA 1"), row.targets.classes.map { it.name })
            assertTrue(page.plans.last().archived)
            assertNull(page.plans.last().completionAverage)
            assertEquals("2027-01-10", page.students.first().examDate)
            assertEquals(listOf("TKA SMA", "UTBK-SNBT"), page.categories.map { it.name })
        }

    @Test
    fun thePlanReadsItsWeeksTasksChildrenSuggestionsAndFallback() =
        runTest {
            reply(200, SHOW)
            val page = plans().plan("SMANUS", 31).getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/rencana/31", server.takeRequest().url.encodedPath)
            assertEquals(5L, page.plan.categoryId)
            assertEquals(4, page.plan.daysPerWeek)
            assertFalse(page.plan.countManualScores)
            assertTrue(page.canAdd)
            val week = page.weeks.first()
            assertTrue(week.isCurrent)
            val quiz = week.tasks.first()
            assertEquals("family_quiz", quiz.type)
            assertEquals(3, quiz.quiz?.questionCount)
            assertTrue(quiz.repeat)
            val external = week.tasks[1]
            assertEquals("Bangun datar", external.topicName)
            val child = external.children.single()
            assertEquals("8 dari 10", child.scoreLabel)
            assertEquals("staff", child.recordedBy)
            assertTrue(child.canRecord)
            val practice = page.weeks[1].tasks.single()
            assertTrue(practice.pack?.picked == true)
            assertEquals("Komunitas", practice.pack?.source?.label)
            assertEquals(listOf("Trigonometri"), page.topicOptions.official.map { it.name })
            assertEquals(240, page.gotestFallback.questionCounts["12"])
            assertEquals(
                "Buat kuis sendiri",
                page.gotestFallback.choices
                    .first()
                    .label,
            )
            val suggestion = page.gotestSuggestions.single()
            assertEquals(10, suggestion.task.targetQuestions)
            assertEquals("2026-12-13", suggestion.task.dueOn)
            assertTrue(page.recipients.first().isPrimary)
            assertTrue(page.mitraPractices.single().own)
        }

    @Test
    fun aPlanWithoutCategoryReadsAnEmptyQuestionCountObject() =
        runTest {
            reply(200, SHOW.replace(""""questionCounts":{"12":240,"7":0}""", """"questionCounts":{}"""))
            val page = plans().plan("SMANUS", 31).getOrThrow()

            assertTrue(page.gotestFallback.questionCounts.isEmpty())
        }

    @Test
    fun planWritesSendTheWebsFields() =
        runTest {
            reply(201, """{"message":"Rencana dibuat. Tambahkan tugas di minggu mana pun.","id":44}""")
            val body = PlanBody("PTS", null, 5, "2026-12-07", "2027-01-15", 5, true, listOf(1101L), emptyList())
            val created = plans().createPlan("SMANUS", body).getOrThrow()
            val post = server.takeRequest()
            assertEquals("POST", post.method)
            assertEquals(
                """{"title":"PTS","category_id":5,"starts_on":"2026-12-07","exam_date":"2027-01-15",""" +
                    """"days_per_week":5,"count_manual_scores":true,"student_ids":[1101],"class_ids":[]}""",
                post.body?.utf8(),
            )
            assertEquals(44L, created.id)

            // An empty exam date is left out, so the server takes 30 days after the start (DEC-195).
            reply(200, """{"message":"Rencana disimpan."}""")
            plans().updatePlan("SMANUS", 44, body.copy(examDate = null)).getOrThrow()
            assertEquals(
                """{"title":"PTS","category_id":5,"starts_on":"2026-12-07",""" +
                    """"days_per_week":5,"count_manual_scores":true,"student_ids":[1101],"class_ids":[]}""",
                server.takeRequest().body?.utf8(),
            )

            reply(201, """{"message":"Rencana disalin.","id":45}""")
            plans().copyPlan("SMANUS", 31, CopyBody(listOf(1102L))).getOrThrow()
            val copy = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/rencana/31/salin", copy.url.encodedPath)
            assertEquals("""{"student_ids":[1102]}""", copy.body?.utf8())

            reply(200, """{"message":"Arsip rencana dibuka."}""")
            plans().unarchivePlan("SMANUS", 31).getOrThrow()
            val unarchive = server.takeRequest()
            assertEquals("DELETE", unarchive.method)
            assertEquals("/api/v1/mitra/SMANUS/rencana/31/arsip", unarchive.url.encodedPath)
        }

    @Test
    fun taskWritesSendTheFormAndTheScopeOfAWeeklyTask() =
        runTest {
            reply(201, """{"message":"Tugas ditambahkan.","id":601}""")
            val draft =
                TaskDraft(
                    type = "external",
                    title = "LKS Bab 3",
                    topic = TopicChoice.Typed,
                    topicText = "Bangun datar",
                    targetQuestions = "20",
                    minScore = "82,5",
                    workOn = "2026-12-08",
                )
            tasks().addTask("SMANUS", 31, draft.body(null)).getOrThrow()
            assertEquals(
                """{"type":"external","title":"LKS Bab 3","topic_text":"Bangun datar","target_questions":20,""" +
                    """"min_score":82.5,"work_on":"2026-12-08","repeat_weekly":false}""",
                server.takeRequest().body?.utf8(),
            )

            reply(200, """{"message":"2 tugas dihapus dari rencana."}""")
            tasks().deleteTask("SMANUS", 31, 601, "following").getOrThrow()
            val delete = server.takeRequest()
            assertEquals("DELETE", delete.method)
            assertEquals("/api/v1/mitra/SMANUS/rencana/31/tugas/601", delete.url.encodedPath)
            assertEquals("following", delete.url.queryParameter("scope"))

            reply(200, """{"message":"Catatan tugas disimpan."}""")
            val record = RecordDraft(mode = RecordMode.Count, score = "90", correct = "8", total = "10", note = "Rapi")
            tasks().record("SMANUS", 31, 601, 1101, record.body()).getOrThrow()
            val put = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/rencana/31/tugas/601/catatan/1101", put.url.encodedPath)
            assertEquals("""{"correct":"8","total":"10","note":"Rapi"}""", put.body?.utf8())
        }

    @Test
    fun theQuizReadsItsQuestionsInTheEditorsOrderAndThePreviewItsItems() =
        runTest {
            reply(200, QUIZ)
            val quiz = tasks().quiz("SMANUS", 31, 503).getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/rencana/31/tugas/503/kuis", server.takeRequest().url.encodedPath)
            assertTrue(quiz.canSendFollowing)
            assertEquals(2, quiz.task.followingCount)
            val entries = quiz.entries()
            // The passage's questions sit together at its first question; numbering follows.
            assertEquals(listOf(null, 9L), entries.map { it.group?.id })
            assertEquals(listOf(listOf(11L), listOf(12L, 13L)), entries.map { entry -> entry.questions.map { it.id } })
            assertEquals("Pembahasan singkat", quiz.questions.first { it.id == 11L }.explanation)

            reply(200, PREVIEW)
            val preview = tasks().quizPreview("SMANUS", 31, 503).getOrThrow()
            assertEquals("Kuis Peluang", preview.assessment.title)
            assertEquals("single", preview.blocks.single().kind)
            assertEquals("single_choice", preview.items.single().type)
        }

    @Test
    fun aPlanOutsideTheMitrasPlanIsRefusedWithItsCode() =
        runTest {
            reply(
                403,
                """{"message":"Tidak termasuk paketmu.","code":"feature_not_in_plan","feature":"study_plans",""" +
                    """"feature_label":"Rencana Belajar"}""",
            )
            val error = plans().plans("SMANUS").exceptionOrNull() as ApiError

            assertEquals(403, error.status)
            assertEquals("feature_not_in_plan", error.code)
            assertEquals("Tidak termasuk paketmu.", error.message)
        }

    private companion object {
        const val ORG = """"organization":{"name":"SMA Nusantara","code":"SMANUS"}"""

        const val ROW =
            """"id":31,"title":"Persiapan PTS","examTarget":"PTS","examDate":"2027-01-15","startsOn":"2026-11-30",""" +
                """"weekCount":7,"currentWeek":2,"state":"running",""" +
                """"targets":{"students":[{"id":1101,"name":"Budi"}],"classes":[{"id":61,"name":"XI IPA 1"}]},""" +
                """"createdBy":"Ibu Sari","canManage":true,"completionAverage":60"""

        const val CHOICES =
            """"students":[{"userId":1101,"name":"Budi","examTarget":"PTS","examDate":"2027-01-10"}],""" +
                """"classes":[{"id":61,"name":"XI IPA 1"}],"categories":[{"id":2,"name":"TKA SMA"},""" +
                """{"id":5,"name":"UTBK-SNBT"}]"""

        const val INDEX =
            """{$ORG,"plans":[{$ROW},{"id":30,"title":"Lama","examTarget":null,"examDate":"2026-10-01",""" +
                """"startsOn":"2026-09-01","weekCount":5,"currentWeek":null,"state":"archived",""" +
                """"targets":{"students":[],"classes":[]},"createdBy":null,"canManage":true,""" +
                """"completionAverage":null}],"canCreate":true,$CHOICES,"templates":[]}"""

        const val CHILD =
            """{"userId":1101,"name":"Budi","status":"done","belowTarget":false,"score":80,""" +
                """"scoreLabel":"8 dari 10",""" +
                """"recordedBy":"staff","note":null,"receives":true,"canRecord":true}"""

        const val TASK_QUIZ =
            """{"id":503,"seriesKey":"01J","type":"family_quiz","title":"Kuis Peluang","subjectText":null,""" +
                """"topic":{"id":7,"name":"Peluang"},"topicText":null,"targetQuestions":null,"minScore":70,""" +
                """"workOn":"2026-12-08","dueOn":"2026-12-13","repeat":true,"quiz":{"assessmentId":701,""" +
                """"questionCount":3,"locked":false},"package":null,"hasResults":false,"doneCount":0,""" +
                """"assigneeCount":1,"children":[]}"""

        const val TASK_EXTERNAL =
            """{"id":502,"seriesKey":null,"type":"external","title":"LKS Bab 3","subjectText":"Matematika",""" +
                """"topic":null,"topicText":"Bangun datar","targetQuestions":10,"minScore":70.5,""" +
                """"workOn":"2026-12-09","dueOn":"2026-12-13","repeat":false,"quiz":null,"package":null,""" +
                """"hasResults":true,"doneCount":1,"assigneeCount":1,"children":[$CHILD]}"""

        const val TASK_PRACTICE =
            """{"id":504,"seriesKey":null,"type":"gotest_practice","title":"Latihan Peluang","subjectText":null,""" +
                """"topic":null,"topicText":null,"targetQuestions":20,"minScore":70,"workOn":"2026-12-15",""" +
                """"dueOn":"2026-12-20","repeat":false,"quiz":null,"package":{"id":88,"questionCount":20,""" +
                """"picked":true,"own":false,"name":"Paket Peluang","source":{"label":"Komunitas",""" +
                """"byline":"oleh SMA 1","ai":false},"planLocked":false},"hasResults":false,"doneCount":0,""" +
                """"assigneeCount":1,"children":[]}"""

        const val SHOW =
            """{$ORG,"plan":{$ROW,"countManualScores":false,"categoryId":5,"daysPerWeek":4},""" +
                """"weeks":[{"number":1,"startsOn":"2026-12-07","endsOn":"2026-12-13","isCurrent":true,""" +
                """"tasks":[$TASK_QUIZ,$TASK_EXTERNAL]},{"number":2,"startsOn":"2026-12-14",""" +
                """"endsOn":"2026-12-20","isCurrent":false,"tasks":[$TASK_PRACTICE]}],""" +
                """"topicOptions":{"official":[{"id":12,"name":"Trigonometri","subjectName":"Matematika"}],""" +
                """"typed":["Bangun datar"]},"gotestSuggestions":[{"topicId":12,"topicName":"Trigonometri",""" +
                """"text":"Tambahkan Latihan Gotest ke minggu ini?","task":{"type":"gotest_practice",""" +
                """"title":"Latihan Trigonometri","subject_text":null,"topic_id":12,"target_questions":10,""" +
                """"min_score":70,"work_on":"2026-12-07","due_on":"2026-12-13"}}],"gotestFallback":{""" +
                """"message":"Belum ada soal Gotest untuk topik ini.","choices":[{"type":"family_quiz",""" +
                """"label":"Buat kuis sendiri"},{"type":"external","label":"Catat tugas dari buku"}],""" +
                """"questionCounts":{"12":240,"7":0}},"canManage":true,"canCreate":true,"mitraPractices":[""" +
                """{"id":801,"name":"Latihan Bab 2","questionCount":15,"source":{"label":"","byline":null,""" +
                """"ai":false},"own":true}],"recipients":[{"userId":1101,"name":"Budi","isPrimary":true}],""" +
                """$CHOICES,"pickedPackage":null,"canUpgrade":true}"""

        const val QUIZ =
            """{$ORG,"assessment":{"id":701,"title":"Kuis Peluang","instructions":null,"copiedFromId":null},""" +
                """"groups":[{"id":9,"position":2,"title":"Bacaan","passage":"<p>Teks</p>","mediaPath":null,""" +
                """"mediaUrl":null}],"questions":[{"id":12,"groupId":9,"position":2,"type":"true_false",""" +
                """"prompt":"<p>B</p>","content":{},"answerKey":{},"points":1,"scoringMode":"all",""" +
                """"fixedOptionOrder":false,"explanation":null},{"id":11,"groupId":null,"position":1,""" +
                """"type":"single_choice","prompt":"<p>A</p>","content":{"options":[]},"answerKey":{},""" +
                """"points":2.5,"explanation":"Pembahasan singkat"},{"id":13,"groupId":9,"position":3,""" +
                """"type":"short_answer","prompt":null,"content":{},"answerKey":{},"points":1,"explanation":null}],""" +
                """"locked":false,"mode":"quiz","maxQuestions":50,""" +
                """"backUrl":"https://gotest.id/mitra/SMANUS/rencana/31",""" +
                """"task":{"id":503,"title":"Kuis Peluang","workOn":"2026-12-08","repeat":true,"followingCount":2},""" +
                """"canManage":true,"previewUrl":"x","followingUrl":"y"}"""

        const val PREVIEW =
            """{$ORG,"assessment":{"id":701,"title":"Kuis Peluang","instructions":null},"attempt":{"id":null,""" +
                """"preview":true,"status":"preview","deadlineAt":null,"serverNow":"2026-12-07T10:00:00+07:00",""" +
                """"violations":0,"violationLimit":0,"deviceToken":null,"lastClientSeq":0},""" +
                """"blocks":[{"kind":"single",""" +
                """"itemIds":[11]}],"items":[{"id":11,"number":1,"type":"single_choice","prompt":"<p>A</p>",""" +
                """"mediaUrl":null,"content":{"options":[{"id":"a","text":"1/2","media_url":null}]}}],""" +
                """"answers":{},"mode":"quiz","backUrl":"z"}"""
    }
}
