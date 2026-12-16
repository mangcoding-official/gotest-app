package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.AddToPlanBody
import com.gotest.app.feature.mitra.domain.AddToPlanReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.DiscoverCard
import com.gotest.app.feature.mitra.domain.DiscoverFilters
import com.gotest.app.feature.mitra.domain.DiscoverOptions
import com.gotest.app.feature.mitra.domain.DiscoverPage
import com.gotest.app.feature.mitra.domain.DiscoverPreview
import com.gotest.app.feature.mitra.domain.GotestFallback
import com.gotest.app.feature.mitra.domain.MitraDiscoverRepository
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.OfficialTopic
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlanStudentOption
import com.gotest.app.feature.mitra.domain.PlanTargets
import com.gotest.app.feature.mitra.domain.PlansPage
import com.gotest.app.feature.mitra.domain.QuickGoal
import com.gotest.app.feature.mitra.domain.SourceLabel
import com.gotest.app.feature.mitra.domain.StudyPlanRow
import com.gotest.app.feature.mitra.domain.TopicOptions
import com.gotest.app.feature.mitra.ui.discover.DiscoverDialog
import com.gotest.app.feature.mitra.ui.discover.DiscoverViewModel
import com.gotest.app.feature.mitra.ui.plans.PlansDialog
import com.gotest.app.feature.mitra.ui.plans.PlansViewModel
import com.gotest.app.feature.mitra.ui.plans.QuickPlanState
import com.gotest.app.feature.mitra.ui.plans.QuickPlanViewModel
import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** "Mulai cepat" and Temukan Soal of a keluarga (T-071 D6, D7): one plan however often it is tried. */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyPlanViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    private val plans = QuickPlansDouble(Result.success(PAGE), Result.success(DETAIL))
    private val tasks = QuickTasksDouble()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun idle() = dispatcher.scheduler.advanceUntilIdle()

    private fun handle(vararg args: Pair<String, Any?>) =
        SavedStateHandle(mapOf("code" to CODE, "family" to true, *args))

    private fun quickVm(handle: SavedStateHandle = handle()) =
        QuickPlanViewModel(handle, plans, tasks, NoProgress(), noChildren())

    private fun QuickPlanViewModel.openOn(goal: QuickGoal) {
        open()
        idle()
        edit(state.value.draft.copy(goal = goal))
    }

    @Test
    fun theRouteOpensMulaiCepatOnceWithItsOnlyChild() =
        runTest(dispatcher) {
            val handle = handle("create" to true, "studentId" to 0L)
            val vm = quickVm(handle)
            idle()
            assertTrue(vm.state.value.open)
            assertEquals(
                "Raka",
                vm.state.value.child
                    ?.name,
            )

            assertFalse(quickVm(handle).state.value.open)
            assertFalse(quickVm(handle("create" to true, "family" to false)).state.value.open)
        }

    @Test
    fun aPlanWithAnExamGetsAPracticePerStudyDay() =
        runTest(dispatcher) {
            val vm = quickVm()
            vm.openOn(QuickGoal.Exam(TKA))
            vm.submit()
            idle()

            assertEquals("Persiapan TKA SD", plans.created.single().title)
            assertEquals(3, tasks.sent.size)
            val result = checkNotNull(vm.state.value.result)
            assertEquals(44L, result.planId)
            assertFalse(result.incomplete)
            assertEquals(3, result.added.size)
            assertFalse(vm.state.value.open)
        }

    @Test
    fun withoutAnExamThePlanIsMadeEmpty() =
        runTest(dispatcher) {
            val vm = quickVm()
            vm.openOn(QuickGoal.Routine)
            vm.submit()
            idle()
            assertNull(plans.created.single().categoryId)
            assertTrue(tasks.sent.isEmpty())
            assertNull(
                vm.state.value.result
                    ?.examName,
            )
        }

    @Test
    fun tryingAgainSendsOnlyTheMissingPracticesToTheSamePlan() =
        runTest(dispatcher) {
            val vm = quickVm()
            vm.openOn(QuickGoal.Exam(TKA))
            tasks.answer = { body ->
                if (body.workOn == tasks.sent.first().workOn) {
                    Result.failure(refused("topic_id", "Belum ada soal Gotest untuk topik ini."))
                } else {
                    Result.success(CreatedReply(null, 601))
                }
            }
            vm.submit()
            idle()
            val missing = checkNotNull(vm.state.value.result).missing
            assertEquals(1, missing.size)
            assertEquals(3, tasks.sent.size)

            tasks.answer = { Result.success(CreatedReply(null, 602)) }
            vm.retry()
            idle()
            assertEquals(missing.single(), tasks.sent.last())
            assertEquals(4, tasks.sent.size)
            assertEquals(1, plans.created.size)
            assertEquals(
                false,
                vm.state.value.result
                    ?.incomplete,
            )
        }

    @Test
    fun tooManyRequestsStopsAndAPlanThatCannotBeReadIsFilledLater() =
        runTest(dispatcher) {
            val vm = quickVm()
            vm.openOn(QuickGoal.Exam(TKA))
            plans.detail = Result.failure(IOException())
            vm.submit()
            idle()
            assertEquals(
                false,
                vm.state.value.result
                    ?.topicsRead,
            )

            plans.detail = Result.success(DETAIL)
            tasks.answer = { Result.failure(ApiError(429, "Terlalu banyak permintaan.", "too_many_requests")) }
            vm.retry()
            idle()
            assertEquals(1, tasks.sent.size)
            assertEquals(
                3,
                vm.state.value.result
                    ?.missing
                    ?.size,
            )
            assertEquals(1, plans.created.size)
        }

    @Test
    fun aPlanWhoseAnswerGotLostIsFoundNotMadeTwice() =
        runTest(dispatcher) {
            val vm = quickVm()
            vm.openOn(QuickGoal.Exam(TKA))
            plans.create = Result.failure(IOException())
            vm.submit()
            idle()
            assertTrue(vm.state.value.offline)
            assertTrue(vm.state.value.open)

            val made = plans.created.single()
            val row =
                ROW.copy(
                    id = 45,
                    title = made.title,
                    startsOn = made.startsOn,
                    targets = PlanTargets(students = listOf(NamedOption(RAKA, "Raka"))),
                )
            plans.list = Result.success(PAGE.copy(plans = listOf(row)))
            vm.submit()
            idle()
            assertEquals(1, plans.created.size)
            assertEquals(
                45L,
                vm.state.value.result
                    ?.planId,
            )
        }

    @Test
    fun aRefusedPlanKeepsTheSheetWithItsSentence() =
        runTest(dispatcher) {
            val vm = quickVm()
            vm.openOn(QuickGoal.School)
            plans.create = Result.failure(refused("exam_date", "Rencana paling panjang 53 minggu."))
            vm.submit()
            idle()
            assertEquals("Rencana paling panjang 53 minggu.", vm.state.value.errors["exam_date"])

            plans.create = Result.failure(refused("title", "Paket tidak berjalan."))
            vm.submit()
            idle()
            assertEquals("Paket tidak berjalan.", vm.state.value.errors[QuickPlanState.FORM_ERROR])
            assertNull(vm.state.value.result)
        }

    @Test
    fun aturSendiriHasTheOnlyChildTicked() =
        runTest(dispatcher) {
            val vm = PlansViewModel(handle(), plans)
            idle()
            vm.openCreate()
            assertEquals(setOf(RAKA), (vm.state.value.dialog as PlansDialog.Create).draft.studentIds)
        }

    @Test
    fun temukanSoalStartsOnTheLastExamAndForgetsOneThatIsGone() =
        runTest(dispatcher) {
            val repo = CatalogDouble()
            val memory = ExamMemoryDouble(TKA.id)
            val vm = DiscoverViewModel(handle(), repo, memory, noChildren())
            idle()
            assertEquals(TKA.id, repo.queries.single().ujian)

            vm.apply(vm.filters.value.copy(ujian = null))
            idle()
            assertNull(memory.saved)

            memory.saved = 99
            val stale = DiscoverViewModel(handle(), repo, memory, noChildren())
            idle()
            assertNull(memory.saved)
            assertNull(stale.filters.value.ujian)
            assertNull(repo.queries.last().ujian)
        }

    @Test
    fun aPackageOpensOnItsOwnPageAndTakesThePlanJustMade() =
        runTest(dispatcher) {
            val handle = handle()
            val vm = DiscoverViewModel(handle, CatalogDouble(), ExamMemoryDouble(), noChildren())
            idle()
            vm.openPackage(CARD)
            idle()
            assertNotNull(vm.opened.value?.preview)
            vm.openAddOpened()
            assertNull(vm.state.value.dialog)

            vm.planMade(44, "Persiapan TKA SD")
            vm.openAddOpened()
            assertEquals(44L, (vm.state.value.dialog as DiscoverDialog.Add).planId)

            // Android closed the app: the package is still the one opened.
            val again = DiscoverViewModel(handle, CatalogDouble(), ExamMemoryDouble(), noChildren())
            assertEquals(CARD, again.opened.value?.card)
        }

    private class CatalogDouble : MitraDiscoverRepository {
        val queries = mutableListOf<DiscoverFilters>()

        override suspend fun discover(
            code: String,
            filters: DiscoverFilters,
        ): Result<DiscoverPage> {
            queries += filters
            return Result.success(
                DiscoverPage(
                    organization = ORG,
                    packages = listOf(CARD),
                    options = DiscoverOptions(categories = listOf(TKA)),
                    canCreatePlan = true,
                ),
            )
        }

        override suspend fun preview(
            code: String,
            packageId: Long,
        ) = Result.success(DiscoverPreview(packageId))

        override suspend fun addToPlan(
            code: String,
            packageId: Long,
            body: AddToPlanBody,
        ): Result<AddToPlanReply> = Result.failure(IOException())
    }

    private companion object {
        const val CODE = "PRATAMA"
        const val RAKA = 1201L
        val ORG = MitraRef("Keluarga Pratama", CODE)
        val TKA = NamedOption(5, "TKA SD")
        val CARD = DiscoverCard(831, "Latihan Pecahan", null, "practice", "TKA SD", SourceLabel("Tim Ahli Gotest"))
        val PAGE =
            PlansPage(
                organization = ORG,
                canCreate = true,
                students = listOf(PlanStudentOption(RAKA, "Raka")),
                categories = listOf(TKA),
            )
        val ROW =
            StudyPlanRow(
                id = 44,
                title = "Persiapan TKA SD",
                examDate = "2027-01-15",
                startsOn = "2026-12-16",
                weekCount = 5,
                state = StudyPlanRow.STATE_RUNNING,
                canManage = true,
                categoryId = 5,
            )
        val DETAIL =
            PlanDetailPage(
                organization = ORG,
                plan = ROW,
                topicOptions =
                    TopicOptions(
                        listOf(
                            OfficialTopic(1, "Pecahan", "Matematika"),
                            OfficialTopic(3, "Teks cerita", "Bahasa Indonesia"),
                        ),
                    ),
                gotestFallback = GotestFallback(questionCounts = mapOf("1" to 40, "3" to 25)),
                canManage = true,
                canCreate = true,
            )
    }
}
