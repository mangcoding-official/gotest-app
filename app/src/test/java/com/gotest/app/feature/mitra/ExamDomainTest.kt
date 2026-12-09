package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.AnswerItem
import com.gotest.app.feature.mitra.domain.AttemptEvent
import com.gotest.app.feature.mitra.domain.AttemptInfo
import com.gotest.app.feature.mitra.domain.AttemptSchedule
import com.gotest.app.feature.mitra.domain.CorrectionDraft
import com.gotest.app.feature.mitra.domain.ExamAttemptPage
import com.gotest.app.feature.mitra.domain.ExamEditorPage
import com.gotest.app.feature.mitra.domain.ExamInstructions
import com.gotest.app.feature.mitra.domain.ExamPaperInfo
import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.ExamScheduleDraft
import com.gotest.app.feature.mitra.domain.ExamScheduleRow
import com.gotest.app.feature.mitra.domain.ExamScheduleState
import com.gotest.app.feature.mitra.domain.ExamTargets
import com.gotest.app.feature.mitra.domain.HistoryEntry
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PortalAppPage
import com.gotest.app.feature.mitra.domain.QuizGroup
import com.gotest.app.feature.mitra.domain.ScheduleWarning
import com.gotest.app.feature.mitra.domain.answerText
import com.gotest.app.feature.mitra.domain.attemptHistory
import com.gotest.app.feature.mitra.domain.keyText
import com.gotest.app.feature.mitra.domain.portalAppPage
import com.gotest.app.feature.mitra.ui.exams.PaperDraft
import com.gotest.app.feature.mitra.ui.exams.swapped
import com.gotest.app.feature.ruang.domain.ExamItemType
import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** The rules behind the Ujian forms and pages (T-058 A4-4a), as the web ScheduleDialogs and describe.ts apply them. */
class ExamDomainTest {
    private fun json(text: String): JsonElement = Json.parseToJsonElement(text)

    @Test
    fun ujianLinksOpenTheAppsScreens() {
        assertEquals(PortalAppPage.Exams, portalAppPage("ujian"))
        assertEquals(PortalAppPage.Exam(801), portalAppPage("ujian/801"))
        assertNull(portalAppPage("ujian/abc"))
        // The Bank Soal has its own screens since T-059.
        assertEquals(PortalAppPage.Bank, portalAppPage("bank-soal"))
        assertEquals(PortalAppPage.BankWrite, portalAppPage("bank-soal/tulis"))
        assertEquals(PortalAppPage.BankQuestion(77), portalAppPage("bank-soal/77"))
        assertNull(portalAppPage("bank-soal/abc"))
    }

    @Test
    fun theKeyAndAnAnswerReadInTheWebsWordsForEveryType() {
        val options = json("""{"options":[{"id":"o1","text":"a"},{"id":"o2","text":"b"},{"id":"o3","text":"c"}]}""")
        assertEquals("B", keyText(ExamItemType.SINGLE, options, json("""{"correct":"o2"}""")))
        assertEquals("A, C", keyText(ExamItemType.MULTIPLE, options, json("""{"correct":["o3","o1"]}""")))
        assertEquals("C", answerText(ExamItemType.SINGLE, options, json("""{"selected":"o3"}""")))
        val trueFalse =
            json("""{"labels":["Benar","Salah"],"statements":[{"id":"s1","text":"x"},{"id":"s2","text":"y"}]}""")
        val trueFalseKey = json("""{"answers":{"s1":0,"s2":1}}""")
        assertEquals("1. Benar; 2. Salah", keyText(ExamItemType.TRUE_FALSE, trueFalse, trueFalseKey))
        assertEquals("1. Salah; 2. -", answerText(ExamItemType.TRUE_FALSE, trueFalse, json("""{"answers":{"s1":1}}""")))
        val matching =
            json(
                """{"left":[{"id":"l1","text":"x"},{"id":"l2","text":"y"}],""" +
                    """"right":[{"id":"r1","text":"p"},{"id":"r2","text":"q"}]}""",
            )
        val pairs = json("""{"pairs":{"l1":"r2","l2":"r1"}}""")
        assertEquals("1 - B; 2 - A", keyText(ExamItemType.MATCHING, matching, pairs))
        val short = json("""{"answer_type":"text"}""")
        val accepted = json("""{"accepted":["36","tiga puluh enam"]}""")
        assertEquals("36 / tiga puluh enam", keyText(ExamItemType.SHORT, short, accepted))
        assertEquals("36", answerText(ExamItemType.SHORT, short, json("""{"text":" 36 "}""")))
        // No answer, and a key PHP sent as [].
        assertEquals("", answerText(ExamItemType.SINGLE, options, null))
        assertEquals("", answerText(ExamItemType.SINGLE, options, JsonNull))
        assertEquals("", keyText(ExamItemType.SHORT, json("[]"), json("[]")))
    }

    @Test
    fun aNewScheduleOpensAtTheNextFiveMinutesInWibAndThePengajarPicks() {
        // 07:31:20 WIB.
        val now = Instant.parse("2026-12-10T00:31:20Z")
        val draft = ExamScheduleDraft.new(801, "UH", now, teacher = false)
        assertEquals("2026-12-10 07:35", draft.opensAt)
        assertEquals("60", draft.duration)
        assertEquals("2026-12-10 08:35", draft.closesAt)
        assertTrue(draft.everyone)
        assertFalse(ExamScheduleDraft.new(801, "UH", now, teacher = true).everyone)

        // The closing time follows opening plus duration until it is changed by hand.
        val longer = draft.withDuration("90").withOpensAt("2026-12-11 08:00")
        assertEquals("2026-12-11 09:30", longer.closesAt)
        val touched = longer.withClosesAt("2026-12-11 12:00").withDuration("30")
        assertEquals("2026-12-11 12:00", touched.closesAt)
        assertEquals("", draft.withDuration("a").duration)
        assertNull(draft.withDuration("").body().durationMinutes)

        // Semua siswa sends no targets, even if some were picked before.
        val picked = draft.copy(classIds = setOf(61), studentIds = setOf(1101))
        assertEquals(emptyList<Long>(), picked.body().classIds)
        assertEquals(listOf(61L), picked.copy(everyone = false).body().classIds)
    }

    @Test
    fun ubahJadwalKeepsTheStoredTimesAndLocksThemOnceStarted() {
        val row =
            ExamScheduleRow(
                id = 8101,
                opensAt = "2026-12-10T00:30:00+00:00",
                closesAt = "2026-12-10T03:30:00+00:00",
                opensAtInput = "2026-12-10T07:30",
                closesAtInput = "2026-12-10T10:30",
                hasAttempts = true,
                durationMinutes = 60,
                state = ExamScheduleState.RUNNING,
                targets = ExamTargets(false, listOf(NamedOption(61, "XI IPA 1"))),
            )
        val draft = ExamScheduleDraft.edit(801, "UH", row)
        assertEquals("2026-12-10 07:30", draft.opensAt)
        assertTrue(draft.closeTouched)
        assertTrue(draft.timesLocked)
        assertFalse(draft.everyone)
        assertEquals(setOf(61L), draft.classIds)
        assertNull(draft.warning(Instant.parse("2026-12-10T05:00:00Z")))
        val fresh = ExamScheduleDraft.edit(801, "UH", row.copy(hasAttempts = false, closesAtInput = "2026-12-10T08:30"))
        assertFalse(fresh.closeTouched)
        assertFalse(fresh.timesLocked)
    }

    @Test
    fun theTimesWarnAsTheServerWouldTakeThem() {
        val now = Instant.parse("2026-12-10T01:00:00Z") // 08:00 WIB
        val draft = ExamScheduleDraft(801, "UH", "2026-12-10 09:00", "60", "2026-12-10 10:00")
        assertNull(draft.warning(now))
        assertEquals(ScheduleWarning.Short(30, 60), draft.withClosesAt("2026-12-10 09:30").warning(now))
        val passed = draft.copy(opensAt = "2026-12-10 06:00", closesAt = "2026-12-10 07:00")
        assertEquals(ScheduleWarning.ClosePassed, passed.warning(now))
        val opened = draft.copy(opensAt = "2026-12-10 07:50", closesAt = "2026-12-10 10:00")
        assertEquals(ScheduleWarning.Opened, opened.warning(now))
        assertEquals(
            ScheduleWarning.OpenedShort(20, 60),
            draft.copy(opensAt = "2026-12-10 07:30", closesAt = "2026-12-10 08:20").warning(now),
        )
    }

    @Test
    fun plainInstructionsTravelAsParagraphsAndFormattedOnesStayOnTheWeb() {
        assertEquals("", ExamInstructions.plain(null))
        assertEquals("Kerjakan sendiri.\nA & B", ExamInstructions.plain("<p>Kerjakan sendiri.</p><p>A &amp; B</p>"))
        assertNull(ExamInstructions.plain("<p><strong>Penting</strong></p>"))
        assertEquals("<p>Kerjakan.</p><p>1 &lt; 2</p>", ExamInstructions.html("Kerjakan.\n\n1 < 2 "))
        assertNull(ExamInstructions.html("  \n "))
        assertEquals("<p>Baca dulu.</p>", PaperDraft(" UH ", "Baca dulu.").body().instructions)
    }

    @Test
    fun instructionsDecodeEveryKnownReferenceAndKeepUnknownOnesAsTheyAre() {
        val typed = "<p>Ayo&#8217; &hellip; A &lt; B &#039;x&#x27;</p>"
        assertEquals("Ayo’ … A < B 'x'", ExamInstructions.plain(typed))
        assertEquals("a b", ExamInstructions.plain("<p>a&nbsp;b</p>"))
        // An unknown reference is never shown raw and saved again escaped: the instructions stay as they are.
        assertNull(ExamInstructions.plain("<p>&zwnj;tanda</p>"))
        assertNull(ExamInstructions.plain("<p>&#xD800;</p>"))
        assertEquals("<p>Ayo’ &amp; kerjakan</p>", ExamInstructions.html("Ayo’ & kerjakan"))
    }

    @Test
    fun thePaperKeepsAPassagesQuestionsTogetherAndSwapsWithinTheList() {
        val page =
            ExamEditorPage(
                organization = MitraRef("SMA Nusantara", "SMANUS"),
                assessment = ExamPaperInfo(801, "UH"),
                groups = listOf(QuizGroup(41, 1), QuizGroup(42, 2)),
                questions =
                    listOf(
                        ExamQuestion(3, 41, 3, ExamItemType.SINGLE),
                        ExamQuestion(1, null, 1, ExamItemType.SINGLE),
                        ExamQuestion(2, 41, 2, ExamItemType.SHORT),
                    ),
            )
        val entries = page.entries()
        assertEquals(listOf(null, 41L, 42L), entries.map { it.group?.id })
        assertEquals(listOf(2L, 3L), entries[1].questions.map { it.id })
        assertEquals(listOf(41L, null, 42L), entries.swapped(0, 1).map { it.group?.id })
        assertEquals(entries, entries.swapped(0, -1))
    }

    @Test
    fun riwayatListsEveryEventOldestFirstWithoutTheTeachersSubmitTwice() {
        val page =
            ExamAttemptPage(
                organization = MitraRef("SMA Nusantara", "SMANUS"),
                schedule = AttemptSchedule(8101, 801, "UH", ExamScheduleState.CLOSED),
                attempt =
                    AttemptInfo(
                        id = 9001,
                        name = "Alya",
                        status = "submitted",
                        submitReason = "time_up",
                        startedAt = "2026-12-10T00:35:00+00:00",
                        submittedAt = "2026-12-10T01:35:00+00:00",
                    ),
                events =
                    listOf(
                        AttemptEvent(AttemptEvent.DEVICE_SWITCH, "2026-12-10T00:50:00+00:00"),
                        AttemptEvent(AttemptEvent.VIOLATION, "2026-12-10T00:40:00+00:00", 12_000),
                        AttemptEvent(AttemptEvent.VIOLATION, null),
                    ),
            )
        val rows = attemptHistory(page)
        assertEquals(
            listOf(
                HistoryEntry.Started::class,
                HistoryEntry.Violation::class,
                HistoryEntry.DeviceSwitch::class,
                HistoryEntry.Submitted::class,
            ),
            rows.map { it::class },
        )
        assertEquals(12_000L, (rows[1] as HistoryEntry.Violation).awayMs)
        val teacher = page.copy(attempt = page.attempt.copy(submitReason = "teacher"))
        assertFalse(attemptHistory(teacher).any { it is HistoryEntry.Submitted })
    }

    @Test
    fun ubahKoreksiStartsFromTheCorrectionWithADecimalComma() {
        val item =
            AnswerItem(
                id = 55,
                number = 3,
                type = ExamItemType.SINGLE,
                points = 2.0,
                autoPoints = 2.0,
                manualPoints = 1.5,
                note = "Cukup",
            )
        val draft = CorrectionDraft.of(item)
        assertEquals("1,5", draft.points)
        assertEquals("Cukup", draft.note)
        assertEquals("2", CorrectionDraft.of(item.copy(manualPoints = 2.0)).points)
        assertEquals("", CorrectionDraft.of(item.copy(manualPoints = null)).points)
    }
}
