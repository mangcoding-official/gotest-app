package com.gotest.app.feature.mitra

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraAiRepository
import com.gotest.app.feature.mitra.data.ApiMitraBankLibraryRepository
import com.gotest.app.feature.mitra.data.ApiMitraBankRepository
import com.gotest.app.feature.mitra.data.ApiMitraPackagesRepository
import com.gotest.app.feature.mitra.domain.AddQuestionsBody
import com.gotest.app.feature.mitra.domain.AiItemRef
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.BankFilters
import com.gotest.app.feature.mitra.domain.CommunityBody
import com.gotest.app.feature.mitra.domain.PublishBody
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.domain.RichField
import com.gotest.app.feature.mitra.domain.bankQuestionBody
import com.gotest.app.feature.mitra.domain.creditText
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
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
 * Bank Soal Mitra, Buat dengan AI, and Susun paket (T-059) as BankPortal, MitraAiDrafts, MitraPackages,
 * CommunitySharing, and CreatorStats build them (shapes from ApiPortalBankTest), read with the app's Json, and the
 * writes the app sends.
 */
class ApiMitraBankTest {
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
            .headers(Headers.headersOf("Content-Type", "application/json"))
            .body(body)
            .build(),
    )

    private fun bank() = ApiMitraBankRepository(retrofit, json)

    private fun library() = ApiMitraBankLibraryRepository(retrofit, json)

    private fun ai() = ApiMitraAiRepository(retrofit, json)

    private fun packages() = ApiMitraPackagesRepository(retrofit, json)

    private fun sent(): Pair<String, JsonObject?> {
        val request = server.takeRequest()
        val text = request.body?.utf8().orEmpty()
        val path = request.url.encodedPath + (request.url.encodedQuery?.let { "?$it" } ?: "")
        return path to text.takeIf { it.isNotEmpty() }?.let { Json.parseToJsonElement(it).jsonObject }
    }

    @Test
    fun theListReadsRowsFiltersTopicsAndDraftsAndSendsTheWebQuery() =
        runTest {
            reply(200, LIST)
            val filters = BankFilters(q = "Ibu", topik = 5, tipe = "single_choice", saya = true)
            val page = bank().bank("SMANUS", filters.query(2)).getOrThrow()

            val (path, _) = sent()
            assertEquals("/api/v1/mitra/SMANUS/bank-soal?q=Ibu&topik=5&tipe=single_choice&saya=1&page=2", path)
            val row = page.questions.data.single()
            assertEquals("Tata Surya", row.topicName)
            assertEquals(2, row.packages)
            assertTrue(page.questions.hasMore)
            assertEquals(26, page.activeTotal)
            assertEquals("IPA › Fisika › Tata Surya", page.topics.single().label)
            assertEquals(listOf("Bagian 1", "Bagian 2"), page.drafts.last().sections)
            assertFalse(page.readOnly)
        }

    @Test
    fun theEditorReadsTheQuestionInTheUjianShapeWithItsMetaAndPassage() =
        runTest {
            reply(200, EDITOR)
            val page = bank().editor("SMANUS", 11).getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/bank-soal/11", sent().first)
            val question = page.question!!
            assertEquals("single_choice", question.type)
            assertEquals(1.0, question.points, 0.0)
            assertEquals("<p>Jakarta.</p>", question.explanation)
            val meta = page.meta!!
            assertTrue(meta.frozen)
            assertTrue(meta.canFixKey)
            assertFalse(meta.deletable)
            assertEquals("Bacaan Tata Surya", meta.passage?.name)
            assertNull(page.returnTo)
            // The form opens on it, as a bank question.
            val draft = QuestionDraft.of(question, false)!!.copy(bank = true)
            assertEquals(listOf("b"), draft.correct)
        }

    @Test
    fun tulisSoalFromTheBuilderNamesTheDraftAndTheSaveSendsTopicPassageAndPackage() =
        runTest {
            reply(
                200,
                """{"organization":{"name":"SMA",
"code":"SMANUS"},
"question":null,
"meta":null,
"topics":[],
"readOnly":false,
"returnTo":{"packageId":31,
"section":0,
"name":"Latihan Pilihan"}}""",
            )
            val page = bank().editor("SMANUS", null, packageId = 31, section = 0).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/bank-soal/tulis?paket=31&bagian=0", sent().first)
            assertEquals("Latihan Pilihan", page.returnTo?.name)

            reply(
                201,
                """{"message":"Soal tersimpan dan masuk Latihan Pilihan.",
"id":77}""",
            )
            val draft = QuestionDraft(bank = true, prompt = RichField.of("<p>Ibu kota?</p>")!!, correct = listOf("a"))
            val created = bank().create("SMANUS", bankQuestionBody(draft, 5, 9, page.returnTo)).getOrThrow()
            val (path, body) = sent()
            assertEquals("/api/v1/mitra/SMANUS/bank-soal", path)
            assertEquals(77, created.id)
            assertEquals("5", body!!["partnerTopicId"].toString())
            assertEquals("9", body["stimulusId"].toString())
            assertEquals("31", body["paket"].toString())
            assertEquals("0", body["bagian"].toString())
            assertEquals("\"\"", body["explanation"].toString())
            assertEquals("\"a\"", body["answerKey"]!!.jsonObject["correct"].toString())
        }

    @Test
    fun aRefusalOfThePlanKeepsItsFieldAndClosedBankIsNotFound() =
        runTest {
            reply(
                422,
                """{"message":"Paket berakhir.",
"errors":{"plan":["Paket berakhir. Minta pengelola memperpanjang paket."]}}""",
            )
            val error = bank().archive("SMANUS", 11, archived = true).exceptionOrNull() as ApiError
            assertEquals("/api/v1/mitra/SMANUS/bank-soal/11/arsip", sent().first)
            assertEquals("Paket berakhir. Minta pengelola memperpanjang paket.", error.fieldError("plan"))

            reply(200, """{"message":null}""")
            bank().archive("SMANUS", 11, archived = false).getOrThrow()
            assertEquals("DELETE", server.takeRequest().method)
        }

    @Test
    fun theTopicsTreePassagesPickerAndSourcesReadTheWebProps() =
        runTest {
            reply(200, TOPICS)
            val topics = library().topics("SMANUS").getOrThrow()
            sent()
            assertEquals(
                3,
                topics.tree
                    .single()
                    .subjects
                    .single()
                    .topics
                    .single()
                    .questions,
            )
            assertTrue(topics.canManage)
            assertEquals("UTBK SNBT", topics.gotestCategories.single().name)

            reply(
                201,
                """{"message":null,
"id":6,
"topic":{"id":6,
"label":"IPA › Fisika › Gerak",
"category":"IPA",
"subject":"Fisika",
"topic":"Gerak",
"categoryId":1,
"subjectId":2}}""",
            )
            val made = library().createTopic("SMANUS", "IPA", "Fisika", "Gerak").getOrThrow()
            val (_, body) = sent()
            assertEquals("\"Gerak\"", body!!["topic"].toString())
            assertEquals(6L, made.topic?.id)

            reply(200, PICK)
            val pick = bank().pick("SMANUS", mapOf("ids" to "11,12")).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/bank-soal/pilih?ids=11%2C12", sent().first)
            assertEquals(listOf(11L, 12L), pick.data.first().passageQuestionIds)
            assertEquals(
                "single_choice",
                pick.data
                    .first()
                    .editor
                    ?.type,
            )

            reply(
                200,
                """{"ai":null,
"bank":{"pickUrl":"x",
"copyUrl":"y",
"saveUrl":"z",
"alsoDefault":true,
"topics":[]}}""",
            )
            val sources = library().sources("SMANUS", 801).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/ujian/801/sumber-soal", sent().first)
            assertNull(sources.ai)
            assertTrue(sources.bank!!.alsoDefault)

            reply(200, """{"message":"1 soal disalin ke naskah."}""")
            bank().copyToExam("SMANUS", 801, listOf(11, 12)).getOrThrow()
            val (copyPath, copyBody) = sent()
            assertEquals("/api/v1/mitra/SMANUS/ujian/801/ambil-bank", copyPath)
            assertEquals("[11,12]", copyBody!!["questionIds"].toString())
        }

    @Test
    fun aiOptionsReadEmptyPhpArraysAndCreditInCreditsOnly() =
        runTest {
            reply(200, AI_PAGE)
            val page = ai().bankPage("SMANUS").getOrThrow()
            sent()
            val options = page.ai
            assertEquals("Gemini Uji", options.modelsOf("google").single().label)
            assertNull(options.checkers.own.defaultFor("google"))
            assertEquals(listOf("mixed" to "Campur", "single_choice" to "Pilihan ganda"), options.typeChoices())
            assertEquals(
                50L,
                options.credit.models
                    .single()
                    .perQuestion,
            )
            assertEquals(
                "12",
                creditText(
                    options.credit.pools
                        .single()
                        .balance,
                ),
            )
            assertEquals("0,05", creditText(50))
            assertFalse(AI_PAGE.contains("Rp"))

            reply(
                403,
                """{"message":"Pembuatan soal dengan AI belum tersedia untuk akun Anda.",
"code":"ai_unavailable"}""",
            )
            val refused = ai().bankPage("SMANUS").exceptionOrNull() as ApiError
            sent()
            assertEquals("ai_unavailable", refused.code)
        }

    @Test
    fun aGenerationReadsItsDraftsAndTheSavesGoToTheirTargets() =
        runTest {
            reply(200, GENERATION)
            val generation = ai().start("SMANUS", AiTarget.Paper(801), JsonObject(emptyMap())).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/ujian/801/ai", sent().first)
            assertEquals(3, generation.items.size)
            assertTrue(generation.canContinue)
            val draft = generation.items.first()
            assertEquals("perlu_dicek", draft.label)
            assertEquals("single_choice", draft.asQuestion().type)
            assertEquals(1.0, draft.asQuestion().points, 0.0)

            reply(201, """{"message":"Soal AI disimpan ke Bank Soal.","id":90}""")
            ai().save("SMANUS", AiTarget.Paper(801), AiItemRef(9, 3, toBank = true), draft.data).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/ujian/801/ai/9/butir/3/simpan-bank", sent().first)

            reply(201, """{"message":"Soal AI disimpan ke Bank Soal.","id":91}""")
            ai().save("SMANUS", AiTarget.Bank, AiItemRef(9, 4), draft.data).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/bank-soal/ai/9/butir/4/simpan", sent().first)

            reply(200, """{"message":"2 soal disimpan.","questionIds":[92,93]}""")
            val many = ai().saveMany("SMANUS", AiTarget.Bank, 9, JsonObject(emptyMap())).getOrThrow()
            assertEquals(listOf(92L, 93L), many.questionIds)
            assertEquals("/api/v1/mitra/SMANUS/bank-soal/ai/9/simpan-banyak", sent().first)

            reply(200, """{"message":null}""")
            ai().discard("SMANUS", AiTarget.Bank, AiItemRef(9, 5)).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/bank-soal/ai/9/butir/5/buang", sent().first)
        }

    @Test
    fun theBuilderReadsPackageSectionsDrawsAndGotestStock() =
        runTest {
            reply(200, BUILDER)
            val page = packages().edit("SMANUS", 31, atQuestions = true).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/paket/31/susun?langkah=soal", sent().first)
            assertEquals(2, page.startStep)
            val pack = page.pack!!
            assertEquals("Latihan Pilihan", pack.name)
            assertEquals(
                11L,
                pack.sections
                    .single()
                    .questions
                    .single()
                    .id,
            )
            assertEquals(
                5,
                pack.sections
                    .single()
                    .draws
                    .single()
                    .questionCount,
            )
            assertEquals(
                12,
                page.gotest
                    .single()
                    .subjects
                    .single()
                    .levels["easy"],
            )
            assertEquals("XI IPA", page.classes.single().name)

            reply(200, BUILDER.replace("\"package\":{", "\"package\":null,\"x\":{"))
            packages().builder("SMANUS", tryout = true, questionIds = listOf(1, 2)).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/paket/susun?jenis=tryout&soal=1%2C2", sent().first)
        }

    @Test
    fun publishSendsClassesForALatihanAndNothingForATryOut() =
        runTest {
            reply(200, """{"message":"Latihan diterbitkan.","id":31,"mode":"practice"}""")
            val practice = packages().publish("SMANUS", 31, PublishBody(listOf(4))).getOrThrow()
            val (_, body) = sent()
            assertEquals("[4]", body!!["class_ids"].toString())
            assertEquals("practice", practice.mode)

            reply(200, """{"message":null,"id":32,"mode":"tryout"}""")
            val tryout = packages().publish("SMANUS", 32, null).getOrThrow()
            val (_, empty) = sent()
            assertEquals(JsonObject(emptyMap()), empty)
            assertNull(tryout.message)

            reply(200, """{"message":"2 soal dimasukkan ke Latihan Pilihan 2."}""")
            packages().addQuestions("SMANUS", 31, AddQuestionsBody(listOf(1, 2), 0)).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/paket/31/soal", sent().first)
        }

    @Test
    fun komunitasAndStatistikReadTheWebJson() =
        runTest {
            reply(200, CHECK)
            val check = packages().communityCheck("SMANUS", 31).getOrThrow()
            sent()
            assertEquals(1, check.missing.size)
            assertEquals("1", check.defaults.categoryId?.toString())
            assertEquals("UTBK SNBT", check.categories.single().label)

            reply(200, """{"message":"Paket dikirim untuk diperiksa tim konten."}""")
            packages().share("SMANUS", 31, CommunityBody(1, "Latihan", true, true)).getOrThrow()
            val (_, body) = sent()
            assertEquals("true", body!!["declaration"].toString())
            assertEquals("1", body["category_id"].toString())

            reply(200, STATS)
            val stats = packages().stats("SMANUS", 32).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/paket/32/statistik", sent().first)
            assertEquals(312, stats.community.people)
            assertNull(stats.own.average)
            assertTrue(stats.questions.single().needsReview)
        }

    private companion object {
        const val ORG = """"organization":{"name":"SMA Bank","code":"SMANUS"}"""
        const val TOPIC = """{"id":5,
"label":"IPA › Fisika › Tata Surya",
"category":"IPA",
"subject":"Fisika",
"topic":"Tata Surya",
"categoryId":1,
"subjectId":2}"""
        const val EDITOR_SHAPE =
            """{"id":11,
"groupId":null,
"position":0,
"type":"single_choice",
"prompt":"<p>Ibu kota Indonesia?</p>",
"mediaPath":null,
"mediaUrl":null,""" +
                """"content":{"options":[
{"id":"a",
"text":"Bandung",
"media_path":null,
"media_url":null},{"id":"b",
"text":"Jakarta",
"media_path":null,
"media_url":null}]},""" +
                """"answerKey":{"correct":"b"},
"points":1,
"scoringMode":null,
"fixedOptionOrder":false,
"explanation":"<p>Jakarta.</p>"}"""
        const val PASSAGE =
            """{"id":9,
"title":"Bacaan Tata Surya",
"excerpt":"Tata surya…",
"passage":"<p>Tata surya…</p>",
"mediaPath":null,
"mediaUrl":null,
"source":"mitra",
"questions":2,
"creatorName":"Bu Rina",
"archived":false}"""
        const val LIST =
            """{$ORG,
"questions":{"data":[
{"id":11,
"prompt":"<p>Ibu kota Indonesia?</p>",
"type":"single_choice",
"topic":"IPA › Fisika › Tata Surya",
"topicName":"Tata Surya",
"creatorName":"Bu Rina",
"packages":2,
"updatedAt":"2026-12-01T10:00:00+07:00",
"archived":false,
"canEdit":true,
"mine":true,
"ai":false}],
"currentPage":1,
"lastPage":2,
"total":26},""" +
                """"filters":{"q":"",
"kategori":null,
"mapel":null,
"topik":null,
"tanpaTopik":false,
"tipe":"",
"saya":false,
"status":"aktif"},
"activeTotal":26,
"archivedView":false,
"topics":[$TOPIC],""" +
                """"isManager":true,
"readOnly":false,
"hasExams":true,
"aiAvailable":true,
"drafts":[
{"id":31,
"name":"Latihan Pilihan",
"mode":"practice",
"sections":[]},{"id":32,
"name":"TO 1",
"mode":"tryout",
"sections":["Bagian 1",
"Bagian 2"]}]}"""
        const val EDITOR =
            """{$ORG,
"question":$EDITOR_SHAPE,
"meta":{"topicId":5,
"passage":$PASSAGE,
"creatorName":"Bu Rina",
"canEdit":true,
"frozen":true,
"shared":false,
"canFixKey":true,
"archived":false,
"deletable":false},
"topics":[$TOPIC],
"readOnly":false}"""
        const val TOPICS =
            """{$ORG,
"tree":[
{"id":1,
"name":"IPA",
"questions":3,
"subjects":[
{"id":2,
"name":"Fisika",
"questions":3,
"topics":[
{"id":5,
"name":"Tata Surya",
"questions":3}]}]}],
"topics":[$TOPIC],
"canManage":true,
"gotestCategories":[
{"id":1,
"name":"UTBK SNBT"}],
"readOnly":false}"""
        const val PICK =
            """{"data":[
{"id":11,
"prompt":"<p>Ibu kota?</p>",
"type":"single_choice",
"topic":null,
"topicName":null,
"creatorName":"Bu Rina",
"archived":false,
"ai":false,
"hasExplanation":true,
"passage":$PASSAGE,
"passageQuestionIds":[11,12],
"editor":$EDITOR_SHAPE}],
"currentPage":1,
"lastPage":1,
"total":1}"""
        const val AI_PAGE =
            """{$ORG,
"ai":{"checkers":{"own":{"available":false,
"defaults":[]},
"gotest":{"available":false,
"label":null},
"default":null},
"keys":[
{"id":41,
"label":"Google ••••abcd (kunci pribadi)",
"provider":"google"}],""" +
                """"credit":{"available":true,
"models":[
{"provider":"google",
"model":"gemini-uji",
"label":null,
"choiceLabel":"Hemat",
"perQuestion":50}],
"pools":[
{"type":"mitra",
"label":"Kredit Mitra",
"balance":12000,
"url":null}],
"checker":{"available":false,
"default":false,
"label":null}},""" +
                """"models":{"google":[
{"model":"gemini-uji",
"label":"Gemini Uji",
"choiceLabel":null}]},
"types":{"mixed":"Campur",
"single_choice":"Pilihan ganda"},
"difficulties":{"mixed":"Campur",
"easy":"Mudah"},""" +
                """"maxPerRequest":20,
"settingsUrl":null,
"generateUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai",
"withExplanation":true,
"mixHint":"Campur",
"remainingToday":40,
"checkerAvailable":false},
"topics":[$TOPIC],
"remainingSlots":20}"""
        const val ITEM =
            """{"id":3,
"label":"perlu_dicek",
"labelText":"Perlu dicek",
"labelNote":"Kunci perlu diperiksa.",
"aiChecked":false,
"passed":false,
"cognitiveLevel":null,
"versions":0,
"rubric":[],
"rubricSummary":null,
"reasons":[],""" +
                """"data":{"type":"single_choice",
"prompt":"Planet nomor 3?",
"content":{"options":[
{"id":"a",
"text":"Bumi"},{"id":"b",
"text":"Mars"}]},
"answerKey":{"correct":"a"},
"explanation":"Bumi."},
"saveUrl":"s",
"bankSaveUrl":"b",
"discardUrl":"d"}"""
        const val GENERATION =
            """{"id":9,
"status":"running",
"progress":"3 dari 6 soal jadi.",
"requested":6,
"produced":3,
"batchSize":3,
"checking":false,
"remaining":3,
"message":null,
"permanent":false,
"retryAt":null,
"credentialId":41,
"credit":null,""" +
                """"reviseUrl":"r",
"saveManyUrl":"m",
"continueUrl":"c",
"items":[$ITEM,$ITEM,$ITEM]}"""
        const val BUILDER =
            """{$ORG,
"mode":"practice",
"package":{"id":31,
"status":"draft",
"name":"Latihan Pilihan",
"description":null,
"timer_mode":"none",
"duration_minutes":null,
"per_question_seconds":null,
"allow_retry":true,
"category_id":1,""" +
                """"sections":[
{"title":null,
"duration_minutes":null,
"questions":[
{"id":11,
"prompt":"<p>Ibu kota?</p>",
"type":"single_choice",
"topic":null,
"topicName":null,
"creatorName":null,
"archived":false,
"ai":false,
"hasExplanation":false,
"passage":null,
"passageQuestionIds":[],
"editor":$EDITOR_SHAPE}],""" +
                """"draws":[
{"subject_id":7,
"topic_id":null,
"difficulty_level":"easy",
"question_count":5}]}]},
"preselected":[],
"frozen":false,
"max":100,""" +
                """"gotest":[
{"id":1,
"name":"UTBK SNBT",
"subjects":[
{"id":7,
"name":"Penalaran",
"available":40,
"levels":{"easy":12,
"medium":20,
"hard":8},
"topics":[]}]}],
"freeOnly":false,
"topics":[],
"classes":[
{"id":4,
"name":"XI IPA"}],
"targetClassIds":[],
"startStep":2}"""
        const val CHECK =
            """{"questionCount":2,
"gotestCount":5,
"missing":[
{"id":12,
"prompt":"Ibu kota Jawa Barat?"}],
"categories":[
{"value":"1",
"label":"UTBK SNBT"}],
"defaults":{"categoryId":1,
"description":"",
"showPartnerName":true}}"""
        const val STATS =
            """{"community":{"people":312,
"attempts":400,
"average":71.5},
"own":{"people":0,
"attempts":0,
"average":null},
"questions":[
{"questionId":11,
"prompt":"Ibu kota?",
"answered":40,
"correctRate":20.5,
"emptyRate":5,
"needsReview":true}]}"""
    }
}
