package com.gotest.app.feature.multiplayer

import com.gotest.app.feature.multiplayer.domain.GameChoice
import com.gotest.app.feature.multiplayer.domain.OptionCategory
import com.gotest.app.feature.multiplayer.domain.OptionSubject
import com.gotest.app.feature.multiplayer.ui.hub.CreateGameDraft
import org.junit.Assert.assertEquals
import org.junit.Test

/** "Buat permainan" picks a category and subtest that have questions until the student chooses (T-065 B9). */
class CreateGameDraftTest {
    @Test
    fun withoutAChoiceTheFirstSubtestWithQuestionsIsUsed() {
        val draft = CreateGameDraft()
        assertEquals(3L, draft.category(OPTIONS)?.id)
        assertEquals(31L, draft.subject(OPTIONS)?.id)
        assertEquals(31L, draft.settings(OPTIONS)?.subjectId)
    }

    @Test
    fun withoutAnyQuestionsTheFirstOneStaysAndNothingCanBeSent() {
        val empty = listOf(OptionCategory(1, "TKA", listOf(OptionSubject(11, "Matematika", 0))))
        assertEquals(11L, CreateGameDraft().subject(empty)?.id)
        assertEquals(null, CreateGameDraft().settings(empty))
    }

    @Test
    fun pickingACategorySkipsItsEmptySubtests() {
        val draft = CreateGameDraft().pickCategory(3, OPTIONS)
        assertEquals(31L, draft.subjectId)
    }

    @Test
    fun theLastChoiceIsUsedOnlyWhileNothingWasChosen() {
        val remembered = CreateGameDraft().withLastChoice(GameChoice(3, 32))
        assertEquals(32L, remembered.subject(OPTIONS)?.id)
        val chosen = CreateGameDraft().pickCategory(3, OPTIONS).withLastChoice(GameChoice(3, 32))
        assertEquals(31L, chosen.subject(OPTIONS)?.id)
    }

    @Test
    fun aLastChoiceThatIsGoneFallsBackToQuestions() {
        val gone = CreateGameDraft().withLastChoice(GameChoice(9, 99))
        assertEquals(3L, gone.category(OPTIONS)?.id)
        assertEquals(31L, gone.subject(OPTIONS)?.id)
        val subjectGone = CreateGameDraft().withLastChoice(GameChoice(3, 99))
        assertEquals(31L, subjectGone.subject(OPTIONS)?.id)
    }

    private companion object {
        val OPTIONS =
            listOf(
                OptionCategory(1, "TKA", listOf(OptionSubject(11, "Matematika", 0))),
                OptionCategory(
                    3,
                    "UTBK-SNBT",
                    listOf(
                        OptionSubject(30, "Pengetahuan Umum", 0),
                        OptionSubject(31, "Penalaran Umum", 30),
                        OptionSubject(32, "Literasi", 20),
                    ),
                ),
            )
    }
}
