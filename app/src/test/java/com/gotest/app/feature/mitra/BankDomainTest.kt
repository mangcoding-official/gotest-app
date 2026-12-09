package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.AiCheckers
import com.gotest.app.feature.mitra.domain.AiCredit
import com.gotest.app.feature.mitra.domain.AiCreditModel
import com.gotest.app.feature.mitra.domain.AiForm
import com.gotest.app.feature.mitra.domain.AiKey
import com.gotest.app.feature.mitra.domain.AiOptions
import com.gotest.app.feature.mitra.domain.AiPool
import com.gotest.app.feature.mitra.domain.AiSource
import com.gotest.app.feature.mitra.domain.BULK_ARCHIVE
import com.gotest.app.feature.mitra.domain.BULK_TOPIC
import com.gotest.app.feature.mitra.domain.BankFilters
import com.gotest.app.feature.mitra.domain.BuilderDraft
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.Draw
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.PracticeTimer
import com.gotest.app.feature.mitra.domain.SectionDraft
import com.gotest.app.feature.mitra.domain.bulkBody
import com.gotest.app.feature.mitra.domain.keepPassagesTogether
import com.gotest.app.feature.mitra.domain.passageUnits
import com.gotest.app.feature.mitra.domain.plainText
import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules of the Bank Soal, the builder, and Buat dengan AI as the web pages apply them (T-059). */
class BankDomainTest {
    private fun row(
        id: Long,
        passage: Long? = null,
    ) = PickRow(id = id, passage = passage?.let { PassageChoice(it) })

    @Test
    fun theFilterQueryLeavesEmptyValuesOutAndTanpaTopikWins() {
        assertEquals(emptyMap<String, String>(), BankFilters().query())
        val filters =
            BankFilters(
                q = "planet",
                kategori = 1,
                mapel = 2,
                topik = 3,
                tanpaTopik = true,
                status = BankFilters.ARCHIVED,
            )
        assertEquals(
            mapOf("q" to "planet", "tanpaTopik" to "1", "status" to "diarsipkan", "page" to "3"),
            filters.query(3),
        )
        assertEquals(2, filters.count)
        assertEquals(2, BankFilters(kategori = 1, saya = true).count)
    }

    @Test
    fun bulkBodiesAreTheWebsAndPindahTopikMayTakeTheTopicAway() {
        val move = bulkBody(listOf(1, 2), BULK_TOPIC, null)
        assertEquals("[1,2]", move["ids"].toString())
        assertEquals(JsonNull, move["partnerTopicId"])
        val archive = bulkBody(listOf(1), BULK_ARCHIVE)
        assertEquals(JsonPrimitive("arsip"), archive["action"])
        assertFalse(archive.containsKey("partnerTopicId"))
    }

    @Test
    fun aPassageStaysTogetherAndMovesAsOneBlock() {
        val rows = listOf(row(1, passage = 9), row(2), row(3, passage = 9), row(4))
        val kept = keepPassagesTogether(rows)
        assertEquals(listOf(1L, 3L, 2L, 4L), kept.map { it.id })
        assertEquals(
            listOf(listOf(1L, 3L), listOf(2L), listOf(4L)),
            passageUnits(kept).map { unit ->
                unit.map { it.id }
            },
        )

        val moved = SectionDraft(questions = kept).move(0, 1)
        assertEquals(listOf(2L, 1L, 3L, 4L), moved.questions.map { it.id })
        assertEquals(listOf(2L, 4L), moved.without(setOf(1, 3)).questions.map { it.id })
    }

    @Test
    fun aNewLatihanStartsWithTheChosenQuestionsAndSendsOnlyItsTimer() {
        val page = BuilderPage(MitraRef("SMA", "SMANUS"), preselected = listOf(row(1, 9), row(2), row(3, 9)))
        val draft = BuilderDraft.of(page).copy(name = "Latihan", timerMode = PracticeTimer.PER_QUESTION)
        assertEquals(listOf(1L, 3L, 2L), draft.questionIds)

        val body = draft.body()
        assertEquals("practice", body.mode)
        assertNull(body.durationMinutes)
        assertEquals(90, body.perQuestionSeconds)
        assertNull(body.categoryId)
        assertNull(body.sections.single().title)
        assertEquals(listOf(1L, 3L, 2L), body.sections.single().questions)
    }

    @Test
    fun aTryOutKeepsItsSectionsAndACategoryOnlyWithADraw() {
        val page = BuilderPage(MitraRef("SMA", "SMANUS"), mode = BuilderPage.MODE_TRYOUT)
        val draft =
            BuilderDraft
                .of(page)
                .addSection()
                .copy(categoryId = 4)
                .section(1) { it.copy(draws = listOf(Draw(subjectId = 7, questionCount = 5))) }
        val body = draft.body()
        assertEquals(listOf("Bagian 1", "Bagian 2"), body.sections.map { it.title })
        assertEquals(listOf(30, 30), body.sections.map { it.durationMinutes })
        assertEquals(4L, body.categoryId)
        assertEquals(5, draft.total)
        assertEquals(60, draft.minutes)
        assertEquals(1, draft.removeSection(0).sections.size)

        // Questions already in the package are not added again.
        val added = draft.addQuestions(0, listOf(row(1))).addQuestions(1, listOf(row(1), row(2)))
        assertEquals(listOf(1L, 2L), added.questionIds)
    }

    @Test
    fun theAiFormSendsTheKeyOrTheCreditAndNeverAPrice() {
        val both =
            AiOptions(
                checkers = AiCheckers(default = null),
                keys = listOf(AiKey(41, "Google", "google")),
                credit =
                    AiCredit(
                        available = true,
                        models = listOf(AiCreditModel("google", "flash", perQuestion = 50)),
                        pools = listOf(AiPool("mitra", "Kredit Mitra", 120)),
                    ),
                models = buildJsonObject { putJsonArray("google") { add(buildJsonObject { put("model", "flash") }) } },
                maxPerRequest = 10,
            )
        val form = AiForm.start(both, remainingSlots = 50, remembered = AiSource.Credit).copy(topic = " Pecahan ")
        assertEquals(AiSource.Credit, form.sourceFor(both))
        assertEquals("10", form.count)
        val credit = form.body(both)
        assertEquals(JsonPrimitive("kredit"), credit["source"])
        assertEquals(JsonPrimitive("google"), credit["provider"])
        assertEquals(JsonPrimitive("Pecahan"), credit["topic"])
        assertFalse(credit.containsKey("credential_id"))
        // 10 soal × 0,05 kredit = 0,5 kredit, more than the 0,12 left.
        assertEquals(500L, form.estimate(both))
        assertTrue(form.short(both, both.credit.pools))
        assertFalse(form.ready(both, both.credit.pools))

        val key = form.copy(source = AiSource.Key).body(both, count = 3)
        assertEquals(JsonPrimitive(41), key["credential_id"])
        assertEquals(JsonPrimitive("flash"), key["model"])
        assertEquals(JsonPrimitive(3), key["count"])
        assertEquals(JsonNull, key["model_pemeriksa"])
    }

    @Test
    fun aRowShowsItsTextWithoutTags() {
        assertEquals("Ibu kota & ibu negara?", plainText("<p>Ibu kota &amp; ibu negara?</p>"))
        assertEquals("a b", plainText("a<br>b"))
        assertEquals("", plainText(null))
    }
}
