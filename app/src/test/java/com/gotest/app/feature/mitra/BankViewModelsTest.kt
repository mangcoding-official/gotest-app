package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AiCharge
import com.gotest.app.feature.mitra.domain.AiCredit
import com.gotest.app.feature.mitra.domain.AiCreditModel
import com.gotest.app.feature.mitra.domain.AiDraft
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiOptions
import com.gotest.app.feature.mitra.domain.AiPage
import com.gotest.app.feature.mitra.domain.AiPool
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.BankEditorPage
import com.gotest.app.feature.mitra.domain.BankPage
import com.gotest.app.feature.mitra.domain.BankQuestionMeta
import com.gotest.app.feature.mitra.domain.BankRow
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.DraftPackageRef
import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.ExamSources
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.Paged
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.PublishReply
import com.gotest.app.feature.mitra.domain.ReturnTo
import com.gotest.app.feature.mitra.domain.RichField
import com.gotest.app.feature.mitra.ui.bank.AfterSave
import com.gotest.app.feature.mitra.ui.bank.AiViewModel
import com.gotest.app.feature.mitra.ui.bank.BankDialog
import com.gotest.app.feature.mitra.ui.bank.BankQuestionDialog
import com.gotest.app.feature.mitra.ui.bank.BankQuestionViewModel
import com.gotest.app.feature.mitra.ui.bank.BankViewModel
import com.gotest.app.feature.mitra.ui.build.BuilderViewModel
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.ruang.domain.ExamAnswer
import com.gotest.app.feature.ruang.domain.ExamItemType
import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Bank Soal, Buat dengan AI, and Susun paket (T-059): load, a write then the page again, 422 under the fields, 403 of
 * the plan or `ai_unavailable`, and the read-only bank after the plan ended.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BankViewModelsTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun idle() = dispatcher.scheduler.advanceUntilIdle()

    private fun handle(vararg args: Pair<String, Any?>) = SavedStateHandle(mapOf("code" to CODE, *args))

    private fun bankVm(
        bank: BankDouble,
        packages: PackagesDouble = PackagesDouble(),
    ) = BankViewModel(handle(), bank, LibraryDouble(), packages)

    @Test
    fun theListLoadsAndSearchesWithTheFiltersOnAndAClosedBankShowsTheServersSentence() =
        runTest(dispatcher) {
            val bank = BankDouble(page = Result.success(PAGE))
            val vm = bankVm(bank)
            idle()
            assertEquals(1, bank.loads)
            assertEquals(
                26,
                vm.state.value.page
                    ?.activeTotal,
            )

            vm.search(" planet ")
            idle()
            assertEquals(mapOf("q" to "planet"), bank.queries.last())

            val closed =
                bankVm(BankDouble(page = Result.failure(ApiError(404, "Halaman tidak ditemukan.", "not_found"))))
            idle()
            assertEquals("Halaman tidak ditemukan.", closed.state.value.unavailable)
        }

    @Test
    fun arsipkanAsksThenSendsAndLoadsAgainWithTheWebsSentence() =
        runTest(dispatcher) {
            val bank = BankDouble(page = Result.success(PAGE))
            bank.archive = Result.success(ActionReply(null))
            val vm = bankVm(bank)
            idle()
            vm.open(BankDialog.Archive(listOf(11)))
            vm.confirmArchive()
            idle()
            assertNull(vm.state.value.dialog)
            assertEquals(2, bank.loads)
            assertEquals(PortalEffect.Message("Soal diarsipkan."), vm.effects.first())
        }

    @Test
    fun aLongPressChoosesSeveralThenPindahTopikSendsThemAndAPengajarsSkipIsSaid() =
        runTest(dispatcher) {
            val bank = BankDouble(page = Result.success(PAGE))
            bank.bulk =
                Result.success(ActionReply("1 soal dipindah topiknya. 1 soal milik pengajar lain tidak diubah."))
            val vm = bankVm(bank)
            idle()
            vm.startSelecting(11)
            vm.toggle(12)
            assertEquals(setOf(11L, 12L), vm.list.value.selected)
            vm.move(5)
            idle()
            val body = bank.bulks.single()
            assertEquals("[11,12]", body["ids"].toString())
            assertEquals(JsonPrimitive(5), body["partnerTopicId"])
            assertFalse(vm.list.value.selecting)
            assertEquals(
                PortalEffect.Message("1 soal dipindah topiknya. 1 soal milik pengajar lain tidak diubah."),
                vm.effects.first(),
            )
        }

    @Test
    fun readOnlyAfterThePlanEndedChoosesNothing() =
        runTest(dispatcher) {
            val vm = bankVm(BankDouble(page = Result.success(PAGE.copy(readOnly = true))))
            idle()
            vm.startSelecting(11)
            assertFalse(vm.list.value.selecting)
        }

    @Test
    fun masukkanKePaketKeepsTheServersSentenceUnderTheSheetWhenRefused() =
        runTest(dispatcher) {
            val packages = PackagesDouble()
            packages.add = Result.failure(refused("section", "Pilih bagian Try Out."))
            val vm = bankVm(BankDouble(page = Result.success(PAGE)), packages)
            idle()
            vm.open(BankDialog.Place(listOf(11), packageId = 32, section = 1))
            vm.place()
            idle()
            assertEquals("Pilih bagian Try Out.", vm.state.value.error("section"))
            assertEquals(1, packages.added.single().section)
            assertTrue(vm.state.value.dialog is BankDialog.Place)
        }

    @Test
    fun tulisSoalSavesWithTopicAndPackageAndKeepsTheErrorsUnderTheirFields() =
        runTest(dispatcher) {
            val bank = BankDouble(editorPage = Result.success(NEW.copy(returnTo = ReturnTo(31, 0, "Latihan Pilihan"))))
            bank.create = Result.failure(refused("content.options.0.text", "Isi pilihan A."))
            val vm = BankQuestionViewModel(handle("packageId" to 31L), bank, LibraryDouble(), NoFiles)
            idle()
            assertTrue(vm.isNew)
            assertTrue(vm.writable)
            val draft = vm.editor.value.draft!!
            assertTrue(draft.bank)
            vm.edit(draft.copy(prompt = RichField.of("<p>Ibu kota?</p>")!!))
            vm.editExtras { it.copy(topicId = 5) }
            vm.submit()
            idle()
            assertEquals("Isi pilihan A.", vm.state.value.error("content.options.0.text"))
            val sent = bank.created.single()
            assertEquals("31", sent["paket"].toString())
            assertEquals("5", sent["partnerTopicId"].toString())

            bank.create = Result.success(CreatedReply("Soal tersimpan dan masuk Latihan Pilihan.", 77))
            vm.submit()
            idle()
            assertEquals(PortalEffect.Message("Soal tersimpan dan masuk Latihan Pilihan."), vm.effects.first())
            assertEquals(PortalEffect.Closed, vm.effects.first())
        }

    @Test
    fun aPlanThatEndedWhileWritingShowsItsSentenceAboveTheButtons() =
        runTest(dispatcher) {
            val bank = BankDouble(editorPage = Result.success(NEW))
            val plan = "Paket berakhir. Minta pengelola memperpanjang paket."
            bank.create = Result.failure(refused("plan", plan))
            val vm = BankQuestionViewModel(handle(), bank, LibraryDouble(), NoFiles)
            idle()
            vm.submit(AfterSave.Again)
            idle()
            assertEquals(plan, vm.state.value.error("plan"))
            assertFalse(vm.state.value.busy)
        }

    @Test
    fun aWorkedQuestionIsReadOnlyAndPerbaikiKunciAsksBeforeItSaves() =
        runTest(dispatcher) {
            val worked =
                NEW.copy(
                    question = QUESTION,
                    meta = BankQuestionMeta(canEdit = true, frozen = true, canFixKey = true),
                )
            val bank = BankDouble(editorPage = Result.success(worked))
            bank.keyFix = Result.success(ActionReply("Kunci diperbarui. Nilai 3 pengerjaan sudah dihitung ulang."))
            val vm = BankQuestionViewModel(handle("questionId" to 11L), bank, LibraryDouble(), NoFiles)
            idle()
            assertFalse(vm.writable)
            vm.fix(true)
            val key = vm.extras.value.fixing!!
            vm.askKey()
            assertNull(vm.state.value.dialog)
            vm.editKey(key.copy(answer = ExamAnswer.Single("a")))
            vm.askKey()
            assertEquals(BankQuestionDialog.SaveKey, vm.state.value.dialog)
            vm.confirm()
            idle()
            assertNull(vm.extras.value.fixing)
            assertEquals(
                PortalEffect.Message("Kunci diperbarui. Nilai 3 pengerjaan sudah dihitung ulang."),
                vm.effects.first(),
            )
        }

    private fun aiVm(
        ai: AiDouble,
        library: LibraryDouble = LibraryDouble(),
        vararg args: Pair<String, Any?>,
    ) = AiViewModel(handle(*args), ai, library, BankDouble(), EditorDouble(), NoFiles)

    @Test
    fun aiUnavailableShowsTheServersSentenceAndAPaperWithoutAiSaysSo() =
        runTest(dispatcher) {
            val message =
                "Pembuatan soal dengan AI belum tersedia untuk akun Anda. " +
                    "Anda tetap bisa menulis soal sendiri di Bank Soal."
            val vm = aiVm(AiDouble(page = Result.failure(ApiError(403, message, "ai_unavailable"))))
            idle()
            assertEquals(message, vm.state.value.unavailable)

            val feature = ApiError(403, "Paket Mitra ini tidak termasuk Buat dengan AI.", "feature_not_in_plan")
            val closed = aiVm(AiDouble(page = Result.failure(feature)))
            idle()
            assertEquals("Paket Mitra ini tidak termasuk Buat dengan AI.", closed.state.value.unavailable)

            val paper = aiVm(AiDouble(), LibraryDouble(Result.success(ExamSources())), "paperId" to 801L)
            idle()
            assertEquals(AiTarget.Paper(801), paper.target)
            assertTrue(
                paper.state.value.unavailable!!
                    .startsWith("Pembuatan soal dengan AI belum tersedia"),
            )
        }

    @Test
    fun buatSoalRunsOneGroupPerRequestThenSavesADraftToTheBankWithItsTopic() =
        runTest(dispatcher) {
            val ai = AiDouble(page = Result.success(AI_PAGE))
            ai.start = Result.success(GENERATION.copy(status = "running", remaining = 1, produced = 1))
            ai.proceed = Result.success(GENERATION)
            ai.save = Result.success(CreatedReply("Soal AI disimpan ke Bank Soal.", 90))
            val vm = aiVm(ai)
            idle()
            vm.settings { it.copy(form = it.form.copy(topic = "Tata surya", count = "2"), topicId = 5) }
            vm.generate()
            idle()
            assertEquals(JsonPrimitive(true), ai.starts.single()["step"])
            assertEquals(JsonPrimitive("kredit"), ai.starts.single()["source"])
            assertEquals(1, ai.proceeds.size)
            val shown = vm.work.value.generation!!
            assertEquals(2, shown.items.size)
            assertEquals(
                11_950L,
                vm.settings.value.pools
                    .single()
                    .balance,
            )

            vm.saveAsIs(shown.items.first())
            idle()
            val (item, body) = ai.saves.single()
            assertTrue(item.toBank)
            assertEquals(JsonPrimitive(5), body["partnerTopicId"])
            assertEquals(
                1,
                vm.work.value.generation!!
                    .items.size,
            )
        }

    @Test
    fun aRefusalOfTheDailyLimitOffersFewerQuestions() =
        runTest(dispatcher) {
            val ai = AiDouble(page = Result.success(AI_PAGE))
            val details = buildJsonObject { put("remaining", 3) }
            ai.start = Result.failure(ApiError(422, "Sisa jatah hari ini 3 soal.", "validation", details = details))
            val vm = aiVm(ai)
            idle()
            vm.settings { it.copy(form = it.form.copy(topic = "Pecahan")) }
            vm.generate()
            idle()
            assertEquals("Sisa jatah hari ini 3 soal.", vm.work.value.error)
            assertEquals(3, vm.work.value.allowed)
            assertNull(vm.work.value.generation)
        }

    private fun builderVm(
        packages: PackagesDouble,
        vararg args: Pair<String, Any?>,
    ) = BuilderViewModel(handle(*args), packages, BankDouble())

    @Test
    fun lanjutSavesTheNewDraftOnceThenUpdatesItAndTerbitkanOpensTheLatihan() =
        runTest(dispatcher) {
            val packages = PackagesDouble(page = Result.success(BUILDER))
            packages.create = Result.failure(refused("name", "Nama latihan wajib diisi."))
            val vm = builderVm(packages, "questions" to "11")
            idle()
            assertEquals(
                listOf(11L),
                vm.builder.value.draft!!
                    .questionIds,
            )
            vm.edit { it.copy(name = " ") }
            vm.goTo(BuilderViewModel.STEP_QUESTIONS)
            idle()
            assertEquals("Nama latihan wajib diisi.", vm.state.value.error("name"))
            assertEquals(BuilderViewModel.STEP_BASICS, vm.builder.value.step)

            packages.create = Result.success(CreatedReply(null, 31))
            vm.edit { it.copy(name = "Latihan Pilihan") }
            vm.goTo(BuilderViewModel.STEP_QUESTIONS)
            idle()
            assertEquals(BuilderViewModel.STEP_QUESTIONS, vm.builder.value.step)
            assertEquals(
                31L,
                vm.builder.value.draft!!
                    .id,
            )

            packages.update = Result.success(CreatedReply(null, 31))
            packages.publish = Result.failure(refused("class_ids", "Pilih minimal satu kelas Anda."))
            vm.edit { it.copy(classIds = listOf(4)) }
            vm.publish()
            idle()
            assertEquals("Pilih minimal satu kelas Anda.", vm.state.value.error("class_ids"))
            assertEquals(listOf(4L), packages.publishes.single()!!.classIds)

            packages.publish = Result.success(PublishReply("Latihan diterbitkan.", 31, BuilderPage.MODE_PRACTICE))
            vm.publish()
            idle()
            assertEquals(31L, vm.published.value?.id)
            assertEquals(3, packages.bodies.count { it.name == "Latihan Pilihan" })
        }

    @Test
    fun aTryOutIsPublishedWithoutClassesForScheduling() =
        runTest(dispatcher) {
            val page = BUILDER.copy(mode = BuilderPage.MODE_TRYOUT, preselected = emptyList())
            val packages = PackagesDouble(page = Result.success(page))
            packages.create = Result.success(CreatedReply(null, 32))
            packages.publish = Result.success(PublishReply(null, 32, BuilderPage.MODE_TRYOUT))
            val vm = builderVm(packages, "tryout" to true)
            idle()
            vm.edit { it.copy(name = "TO 1") }
            vm.publish()
            idle()
            assertNull(packages.publishes.single())
            assertEquals(BuilderPage.MODE_TRYOUT, vm.published.value?.mode)
            assertEquals(
                listOf("Bagian 1"),
                packages.bodies
                    .single()
                    .sections
                    .map { it.title },
            )
        }

    private companion object {
        const val CODE = "SMANUS"
        val ORG = MitraRef("SMA Nusantara", CODE)
        val PAGE =
            BankPage(
                organization = ORG,
                questions =
                    Paged(
                        listOf(BankRow(11, "<p>Ibu kota?</p>", "single_choice", canEdit = true), BankRow(12)),
                        1,
                        1,
                        2,
                    ),
                activeTotal = 26,
                drafts = listOf(DraftPackageRef(32, "TO 1", "tryout", listOf("Bagian 1", "Bagian 2"))),
            )
        val NEW = BankEditorPage(ORG)
        val QUESTION =
            ExamQuestion(
                id = 11,
                type = ExamItemType.SINGLE,
                prompt = "<p>Ibu kota?</p>",
                content =
                    buildJsonObject {
                        putJsonArray("options") {
                            add(
                                buildJsonObject {
                                    put("id", "a")
                                    put("text", "Jakarta")
                                },
                            )
                            add(
                                buildJsonObject {
                                    put("id", "b")
                                    put("text", "Bandung")
                                },
                            )
                        }
                    },
                answerKey = buildJsonObject { put("correct", "b") },
            )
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
        val DRAFT =
            AiDraft(
                id = 3,
                passed = true,
                data =
                    buildJsonObject {
                        put("type", "single_choice")
                        put("prompt", "Planet nomor 3?")
                        putJsonObject("answerKey") { put("correct", "a") }
                    },
            )
        val GENERATION =
            AiGeneration(
                id = 9,
                status = AiGeneration.STATUS_DONE,
                requested = 2,
                produced = 2,
                credit = AiCharge(100, 11_950, "mitra"),
                items = listOf(DRAFT, DRAFT.copy(id = 4)),
            )
        val BUILDER =
            BuilderPage(
                organization = ORG,
                preselected = listOf(PickRow(11, "<p>Ibu kota?</p>", "single_choice")),
                max = 100,
                classes = listOf(NamedOption(4, "XI IPA")),
            )
    }
}
