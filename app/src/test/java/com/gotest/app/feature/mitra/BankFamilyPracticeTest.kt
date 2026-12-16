package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.AiCredit
import com.gotest.app.feature.mitra.domain.AiCreditModel
import com.gotest.app.feature.mitra.domain.AiDraft
import com.gotest.app.feature.mitra.domain.AiForm
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiKey
import com.gotest.app.feature.mitra.domain.AiOptions
import com.gotest.app.feature.mitra.domain.AiPage
import com.gotest.app.feature.mitra.domain.AiPool
import com.gotest.app.feature.mitra.domain.AiSaveWay
import com.gotest.app.feature.mitra.domain.AiSavedReply
import com.gotest.app.feature.mitra.domain.BankEditorPage
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.FamilyChildren
import com.gotest.app.feature.mitra.domain.Paged
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.PublishReply
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.domain.RichField
import com.gotest.app.feature.mitra.domain.blank
import com.gotest.app.feature.mitra.domain.saveWay
import com.gotest.app.feature.mitra.domain.ticked
import com.gotest.app.feature.mitra.ui.bank.AfterSave
import com.gotest.app.feature.mitra.ui.bank.AiViewModel
import com.gotest.app.feature.mitra.ui.bank.BankQuestionViewModel
import com.gotest.app.feature.mitra.ui.bank.PracticeReviewViewModel
import com.gotest.app.feature.mitra.ui.bank.reviewDraft
import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/**
 * Own questions as a Latihan of a keluarga (T-071 D4, D5): the questions written or made with AI in one sitting open
 * Tinjau together, and giving goes on with the same draft after a failure.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BankFamilyPracticeTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun idle() = dispatcher.scheduler.advanceUntilIdle()

    private fun handle(vararg args: Pair<String, Any?>) =
        SavedStateHandle(mapOf("code" to CODE, "family" to true, *args))

    @Test
    fun selesaiSavesTheQuestionBeingWrittenAndOpensTinjauWithAllOfThisSitting() =
        runTest(dispatcher) {
            val bank = BankDouble(editorPage = Result.success(BankEditorPage(ORG)))
            val vm = BankQuestionViewModel(handle(), bank, LibraryDouble(), NoFiles)
            idle()
            val empty = vm.editor.value.draft!!
            vm.edit(empty.copy(prompt = RichField.of("<p>Satu</p>")!!))
            bank.create = Result.success(CreatedReply(null, 41))
            vm.submit(AfterSave.Again)
            idle()
            assertTrue(
                vm.editor.value.draft!!
                    .blank,
            )

            vm.edit(empty.copy(prompt = RichField.of("<p>Dua</p>")!!))
            bank.create = Result.failure(refused("answerKey", "Pilih jawaban benar."))
            vm.submit(AfterSave.Review)
            idle()
            assertEquals("Pilih jawaban benar.", vm.state.value.error("answerKey"))
            assertEquals(listOf(41L), vm.written.ids.value)

            bank.create = Result.success(CreatedReply(null, 42))
            vm.submit(AfterSave.Review)
            idle()
            assertEquals(listOf(41L, 42L), vm.written.review.first())

            // Back from Tinjau with an empty form: nothing is saved again.
            vm.submit(AfterSave.Review)
            idle()
            assertEquals(listOf(41L, 42L), vm.written.review.first())
            assertEquals(3, bank.created.size)
        }

    private fun reviewVm(
        bank: BankDouble,
        packages: PackagesDouble,
    ) = PracticeReviewViewModel(
        handle("questions" to "42,41"),
        bank,
        packages,
        FamilyChildren(StudentsDouble(Result.failure(IOException()))),
    )

    @Test
    fun berikanMakesOneDraftAndCobaLagiGoesOnWithIt() =
        runTest(dispatcher) {
            val bank = BankDouble()
            bank.pickRows = Result.success(Paged(listOf(PickRow(42), PickRow(41))))
            val packages = PackagesDouble()
            packages.create = Result.success(CreatedReply(null, 31))
            packages.update = Result.success(CreatedReply(null, 31))
            packages.publish = Result.failure(ApiError(500, "Server error", "server_error"))
            val vm = reviewVm(bank, packages)
            idle()
            assertEquals(mapOf("ids" to "42,41"), bank.picks.single())
            assertTrue(
                vm.review.value.draft!!
                    .name
                    .startsWith("Latihan "),
            )

            vm.edit { it.section(0) { part -> part.move(0, 1) } }
            vm.give()
            idle()
            assertTrue(vm.review.value.failed)
            assertFalse(vm.review.value.sent)

            packages.create = Result.failure(IOException())
            packages.publish = Result.success(PublishReply("Latihan diterbitkan.", 31))
            vm.give()
            idle()
            assertTrue(vm.review.value.sent)
            assertFalse(vm.review.value.failed)
            assertEquals(2, packages.bodies.size)
            val sent = packages.bodies.last().sections
            assertEquals(listOf(listOf(41L, 42L)), sent.map { it.questions })
            assertEquals(listOf(emptyList<Long>(), emptyList()), packages.publishes.map { it!!.classIds })
        }

    @Test
    fun aRefusedNameStaysUnderItsFieldAndWithoutQuestionsNothingIsSent() =
        runTest(dispatcher) {
            val bank = BankDouble()
            bank.pickRows = Result.success(Paged(listOf(PickRow(42))))
            val packages = PackagesDouble()
            packages.create = Result.failure(refused("name", "Nama wajib diisi."))
            val vm = reviewVm(bank, packages)
            idle()
            vm.give()
            idle()
            assertEquals("Nama wajib diisi.", vm.state.value.error("name"))
            assertEquals("Nama wajib diisi.", vm.review.value.reason)

            vm.edit { it.section(0) { part -> part.without(setOf(42L)) } }
            vm.give()
            idle()
            assertEquals(1, packages.bodies.size)
        }

    private fun aiVm(
        ai: AiDouble,
        generation: AiGeneration,
    ): AiViewModel {
        ai.statuses += Result.success(generation)
        val vm =
            AiViewModel(handle("generation" to 9L), ai, LibraryDouble(), BankDouble(), EditorDouble(), NoFiles)
        idle()
        return vm
    }

    @Test
    fun jadikanLatihanSavesEveryDraftAtOnceWhenAllAreTicked() =
        runTest(dispatcher) {
            val ai = AiDouble(page = Result.success(AI_PAGE))
            ai.saveMany = Result.success(AiSavedReply("2 soal disimpan.", listOf(51, 52)))
            val vm = aiVm(ai, GENERATION.copy(items = DRAFTS.take(2)))
            vm.practice.make(setOf(1, 2))
            idle()
            assertEquals(JsonPrimitive(false), ai.bulkSaves.single()["only_passed"])
            assertEquals(
                listOf(51L, 52L),
                vm.practice.basket.review
                    .first(),
            )
        }

    @Test
    fun jadikanLatihanSavesSomeOneByOneAndGoesOnAfterAFailure() =
        runTest(dispatcher) {
            val ai = AiDouble(page = Result.success(AI_PAGE))
            val vm = aiVm(ai, GENERATION)
            ai.save = Result.failure(ApiError(500, "", "server_error"))
            vm.practice.make(setOf(2, 3))
            idle()
            assertEquals(1, ai.saves.size)
            assertTrue(vm.work.value.error != null)

            ai.save = Result.success(CreatedReply(null, 61))
            vm.practice.make(setOf(2, 3))
            idle()
            assertNull(vm.work.value.error)
            assertEquals(
                listOf(61L),
                vm.practice.basket.review
                    .first(),
            )
            assertEquals(
                listOf(1L),
                vm.work.value.generation!!
                    .items
                    .map { it.id },
            )
            assertTrue(ai.bulkSaves.isEmpty())
        }

    @Test
    fun theTicksFollowTheCheckAndDecideHowTheDraftsAreSaved() {
        assertEquals(listOf(1L, 2L), GENERATION.ticked(emptySet()).map { it.id })
        assertEquals(listOf(2L, 3L), GENERATION.ticked(setOf(1, 3)).map { it.id })
        assertEquals(listOf(1L), GENERATION.copy(checking = true).ticked(emptySet()).map { it.id })
        assertEquals(AiSaveWay.All, GENERATION.saveWay(setOf(3, 2, 1)))
        assertEquals(AiSaveWay.Passed, GENERATION.saveWay(setOf(1)))
        assertEquals(AiSaveWay.Each, GENERATION.saveWay(setOf(1, 2)))
    }

    @Test
    fun theCreditIsOutOnlyWithoutAKeyAndBelowOneQuestion() {
        val options = AI_PAGE.ai
        val form = AiForm.start(options, 10, null)
        assertTrue(form.outOfCredit(options, listOf(AiPool("mitra", "Kredit", 49))))
        assertFalse(form.outOfCredit(options, listOf(AiPool("mitra", "Kredit", 0), AiPool("akun", "Kreditmu", 50))))
        val withKey = options.copy(keys = listOf(AiKey(1, "Google", "google")))
        assertFalse(form.outOfCredit(withKey, listOf(AiPool("mitra", "Kredit", 0))))
        assertEquals(listOf(5, 10, 12), AiForm.countChoices(max = 12, current = 12))
        assertEquals(listOf(3), AiForm.countChoices(max = 3, current = 3))
    }

    @Test
    fun aNewFormIsBlankAndTheLatihanIsNamedAfterTheDay() {
        assertTrue(QuestionDraft(bank = true).blank)
        assertFalse(QuestionDraft(accepted = listOf("7")).blank)
        val draft = reviewDraft(listOf(PickRow(1)), LocalDate.of(2026, 10, 21))
        assertEquals("Latihan 21 Okt", draft.name)
        assertNull(draft.body().categoryId)
        assertEquals(1, draft.body().sections.size)
    }

    private companion object {
        const val CODE = "RAKA"
        val ORG = MitraRef("Keluarga Raka", CODE)
        val AI_PAGE =
            AiPage(
                ORG,
                AiOptions(
                    credit =
                        AiCredit(
                            available = true,
                            models = listOf(AiCreditModel("google", "flash", perQuestion = 50)),
                            pools = listOf(AiPool("mitra", "Kredit Mitra", 12_000)),
                        ),
                    maxPerRequest = 10,
                ),
                remainingSlots = 10,
            )
        val DRAFTS =
            listOf(
                AiDraft(id = 1, label = AiDraft.LABEL_SAFE, passed = true),
                AiDraft(id = 2, label = AiDraft.LABEL_CHECK),
                AiDraft(id = 3, label = AiDraft.LABEL_WRONG),
            )
        val GENERATION =
            AiGeneration(id = 9, status = AiGeneration.STATUS_DONE, requested = 3, produced = 3, items = DRAFTS)
    }
}
