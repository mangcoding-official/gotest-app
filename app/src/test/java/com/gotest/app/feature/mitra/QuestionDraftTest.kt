package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.GroupDraft
import com.gotest.app.feature.mitra.domain.KeyDraft
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.domain.QuizGroup
import com.gotest.app.feature.mitra.domain.RichField
import com.gotest.app.feature.mitra.domain.RichSupport
import com.gotest.app.feature.mitra.domain.addLeft
import com.gotest.app.feature.mitra.domain.addOption
import com.gotest.app.feature.mitra.domain.addStatement
import com.gotest.app.feature.mitra.domain.removeOption
import com.gotest.app.feature.mitra.domain.removeRow
import com.gotest.app.feature.mitra.domain.removeStatement
import com.gotest.app.feature.mitra.domain.setPair
import com.gotest.app.feature.mitra.domain.toggleCorrect
import com.gotest.app.feature.mitra.domain.withField
import com.gotest.app.feature.ruang.domain.ExamAnswer
import com.gotest.app.feature.ruang.domain.ExamItemType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bodies the question, passage, and key forms send, against AssessmentQuestionData's checks. */
class QuestionDraftTest {
    private fun json(text: String): JsonObject = Json.parseToJsonElement(text) as JsonObject

    private fun field(html: String): RichField = checkNotNull(RichField.of(html))

    @Test
    fun aNewChoiceQuestionSendsTheWebsPayload() {
        var draft = QuestionDraft.new(groupId = 41, quiz = false)
        draft = draft.withField("prompt", field("<p>Ibu kota?</p>")).withField("options.a", field("<p>Jakarta</p>"))
        draft = draft.withField("options.b", field("Bandung")).toggleCorrect("b").toggleCorrect("a")
        draft = draft.copy(points = "1,5")
        val expected =
            """{"groupId":41,"type":"single_choice","prompt":"<p>Ibu kota?</p>","mediaPath":null,"points":1.5,""" +
                """"scoringMode":null,"fixedOptionOrder":false,"content":{"options":[""" +
                """{"id":"a","text":"<p>Jakarta</p>","media_path":null},""" +
                """{"id":"b","text":"Bandung","media_path":null},""" +
                """{"id":"c","text":"","media_path":null},{"id":"d","text":"","media_path":null}]},""" +
                """"answerKey":{"correct":"a"}}"""
        assertEquals(json(expected), draft.body())
        // No choice yet: the key is null, the server's "Pilih satu jawaban benar.".
        assertEquals(json("""{"correct":null}"""), QuestionDraft.new(null, false).body()["answerKey"])
    }

    @Test
    fun everyTypeSendsItsContentAndAKeyOfItsRowsOnly() {
        val base = QuestionDraft.new(null, quiz = true).withField("prompt", field("<p>Soal</p>"))
        val multiple = base.copy(type = ExamItemType.MULTIPLE, scoringMode = QuestionDraft.SCORING_PARTIAL)
        val chosen =
            multiple
                .toggleCorrect("a")
                .toggleCorrect("c")
                .addOption()
                .removeOption("c")
        assertEquals(listOf("a", "b", "d", "e"), chosen.options.map { it.id })
        assertEquals(json("""{"correct":["a"]}"""), chosen.body()["answerKey"])
        assertEquals(json("""{"x":"partial"}""")["x"], chosen.body()["scoringMode"])
        assertEquals(json("""{"x":""}""")["x"], chosen.body()["explanation"])

        val trueFalse = base.copy(type = ExamItemType.TRUE_FALSE, tfAnswers = mapOf("s1" to 0, "s2" to 1))
        val statements = trueFalse.addStatement().removeStatement("s2")
        assertEquals(listOf("s1", "s3"), statements.statements.map { it.id })
        assertEquals(json("""{"answers":{"s1":0}}"""), statements.body()["answerKey"])
        assertEquals(
            json("""{"labels":["Benar","Salah"],"statements":[{"id":"s1","text":""},{"id":"s3","text":""}]}"""),
            statements.body()["content"],
        )

        val matching =
            base
                .copy(type = ExamItemType.MATCHING)
                .setPair("l1", "r2")
                .setPair("l2", "r1")
                .addLeft()
        assertEquals(listOf("r1", "r2", "r3"), matching.right.map { it.id })
        val fewer = matching.removeRow(leftSide = false, id = "r3").removeRow(leftSide = true, id = "l3")
        assertEquals(json("""{"pairs":{"l1":"r2","l2":"r1"}}"""), fewer.removeRow(false, "r3").body()["answerKey"])
        assertEquals(
            json("""{"pairs":{"l2":"r1"}}"""),
            fewer.removeRow(false, "r3").setPair("l1", null).body()["answerKey"],
        )

        val short = base.copy(type = ExamItemType.SHORT, answerType = "number", accepted = listOf(" 36 ", "36,0"))
        assertEquals(json("""{"answer_type":"number"}"""), short.body()["content"])
        assertEquals(json("""{"accepted":["36","36,0"]}"""), short.body()["answerKey"])
        assertEquals(json("""{"x":false}""")["x"], short.copy(fixedOptionOrder = true).body()["fixedOptionOrder"])
    }

    @Test
    fun ubahSoalKeepsEveryUntouchedFieldAsTheServerSentIt() {
        val question =
            ExamQuestion(
                id = 7,
                type = ExamItemType.MULTIPLE,
                prompt = "<b>Pilih</b> yang benar",
                content =
                    json(
                        """{"options":[{"id":"a","text":"<i>satu</i>","media_path":"ujian/1/a.png",""" +
                            """"media_url":"/storage/ujian/1/a.png"},{"id":"b","text":"dua","media_path":null}]}""",
                    ),
                answerKey = json("""{"correct":["a","b"]}"""),
                points = 2.5,
                scoringMode = "partial",
                mediaPath = "ujian/1/q.png",
            )
        val draft = checkNotNull(QuestionDraft.of(question, quiz = false))
        assertEquals("2,5", draft.points)
        val body = draft.body()
        assertEquals(json("""{"x":"<b>Pilih</b> yang benar"}""")["x"], body["prompt"])
        assertEquals(json("""{"x":"ujian/1/q.png"}""")["x"], body["mediaPath"])
        assertEquals(
            json(
                """{"options":[{"id":"a","text":"<i>satu</i>","media_path":"ujian/1/a.png"},""" +
                    """{"id":"b","text":"dua","media_path":null}]}""",
            ),
            body["content"],
        )
        assertEquals(json("""{"correct":["a","b"]}"""), body["answerKey"])
        assertFalse("explanation" in body)
    }

    @Test
    fun aQuestionOrPassageWithAFormulaOrTableIsNotOpenedOnThePhone() {
        val math = "<span data-type='inline-math' data-latex='x^2'></span>"
        val inOption =
            ExamQuestion(
                id = 1,
                type = ExamItemType.SINGLE,
                prompt = "<p>Hitung</p>",
                content = json("""{"options":[{"id":"a","text":"<p>$math</p>"},{"id":"b","text":"2"}]}"""),
            )
        assertEquals(RichSupport.Formula, QuestionDraft.support(inOption))
        assertNull(QuestionDraft.of(inOption, quiz = false))
        val table = inOption.copy(content = null, prompt = "<table><tbody><tr><td>1</td></tr></tbody></table>")
        assertEquals(RichSupport.Other, QuestionDraft.support(table))
        val explained = inOption.copy(content = null, explanation = "<p>$math</p>")
        assertNull(QuestionDraft.of(explained, quiz = true))

        assertNull(GroupDraft.of(QuizGroup(41, passage = "<p>$math</p>")))
        val group = checkNotNull(GroupDraft.of(QuizGroup(41, 1, "Teks 1", "<p>Bacaan</p>", "/storage/g.png", "g.png")))
        assertEquals(json("""{"title":"Teks 1","passage":"<p>Bacaan</p>","mediaPath":"g.png"}"""), group.body())
    }

    @Test
    fun perbaikiKunciSendsANewKeyOnlyWhenItChanged() {
        val single =
            ExamQuestion(
                id = 3,
                type = ExamItemType.SINGLE,
                content = json("""{"options":[{"id":"a","text":"1"},{"id":"b","text":"2"}]}"""),
                answerKey = json("""{"correct":"a"}"""),
            )
        val key = KeyDraft.of(single, number = 3)
        assertFalse(key.changed)
        val fixed = key.copy(answer = ExamAnswer.Single("b"), note = "salah ketik")
        assertTrue(fixed.changed)
        assertEquals(json("""{"answerKey":{"correct":"b"},"note":"salah ketik"}"""), fixed.body())

        val multiple = single.copy(type = ExamItemType.MULTIPLE, answerKey = json("""{"correct":["a","b"]}"""))
        assertFalse(KeyDraft.of(multiple, 1).copy(answer = ExamAnswer.Multiple(listOf("b", "a"))).changed)

        val short = single.copy(type = ExamItemType.SHORT, content = json("""{"answer_type":"text"}"""))
        val accepted = KeyDraft.of(short.copy(answerKey = json("""{"accepted":["Jakarta"]}""")), 5)
        assertEquals(listOf("Jakarta"), accepted.accepted)
        assertEquals(
            json("""{"accepted":["Jakarta","DKI"]}"""),
            accepted.copy(accepted = listOf("Jakarta", " DKI ")).key(),
        )
    }
}
