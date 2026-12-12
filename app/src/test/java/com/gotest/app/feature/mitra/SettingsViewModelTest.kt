package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.aikey.AiKeyDouble
import com.gotest.app.feature.aikey.domain.AiKeyCard
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ActivityEntries
import com.gotest.app.feature.mitra.domain.ActivityEntry
import com.gotest.app.feature.mitra.domain.ActivityPage
import com.gotest.app.feature.mitra.domain.GuidePage
import com.gotest.app.feature.mitra.domain.MitraSettingsRepository
import com.gotest.app.feature.mitra.domain.PartnerRegistry
import com.gotest.app.feature.mitra.domain.RegistryReply
import com.gotest.app.feature.mitra.domain.SettingsPage
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.settings.ActivityViewModel
import com.gotest.app.feature.mitra.ui.settings.SettingsDialog
import com.gotest.app.feature.mitra.ui.settings.SettingsViewModel
import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** Pengaturan and Catatan Aktivitas (T-058 A4-2b): Ajukan paket, NPSN/NIB, and showing more activity. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun handle() =
        SavedStateHandle(mapOf(SettingsViewModel.ARG_CODE to CODE, SettingsViewModel.ARG_FAMILY to false))

    @Test
    fun aPlanRequestShowsItWasSentAndLoadsThePageAgain() =
        runTest(dispatcher) {
            val repo = SettingsDouble()
            val vm = SettingsViewModel(handle(), repo, AiKeyDouble())
            dispatcher.scheduler.advanceUntilIdle()
            vm.open(SettingsDialog.RequestPlan)

            vm.requestPlan(12, "  Mulai Januari ")
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf(12L to "Mulai Januari"), repo.requests)
            assertEquals(SettingsDialog.RequestSent, vm.state.value.dialog)
            assertEquals(2, repo.settingsLoads)
        }

    @Test
    fun aSecondRequestIsRefusedOnThePlanFieldAndTheSheetStaysOpen() =
        runTest(dispatcher) {
            val message = "Pengajuan masih diproses."
            val refusal = ApiError(422, message, "validation", mapOf("plan_id" to listOf(message)))
            val repo = SettingsDouble(requestRefusal = refusal)
            val vm = SettingsViewModel(handle(), repo, AiKeyDouble())
            dispatcher.scheduler.advanceUntilIdle()
            vm.open(SettingsDialog.RequestPlan)

            vm.requestPlan(12, "")
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(SettingsDialog.RequestPlan, vm.state.value.dialog)
            assertEquals("Pengajuan masih diproses.", vm.state.value.error("plan_id"))
        }

    @Test
    fun kunciAiShowsOnlyWhenTheMitraCardIsAvailable() =
        runTest(dispatcher) {
            val open = SettingsViewModel(handle(), SettingsDouble(), AiKeyDouble())
            val closed =
                SettingsViewModel(
                    handle(),
                    SettingsDouble(),
                    AiKeyDouble(card = Result.success(AiKeyCard(available = false))),
                )
            val refusal = ApiError(403, "Paket belum termasuk AI.", "feature_not_in_plan")
            val refused = SettingsViewModel(handle(), SettingsDouble(), AiKeyDouble(card = Result.failure(refusal)))
            dispatcher.scheduler.advanceUntilIdle()
            assertTrue(open.aiKeysOpen.value)
            assertFalse(closed.aiKeysOpen.value)
            assertFalse(refused.aiKeysOpen.value)
        }

    @Test
    fun aSavedRegistrySaysSoUntilItIsEditedAgain() =
        runTest(dispatcher) {
            val repo = SettingsDouble()
            val vm = SettingsViewModel(handle(), repo, AiKeyDouble())
            dispatcher.scheduler.advanceUntilIdle()

            vm.saveRegistry("12345678")
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf("npsn" to "12345678"), repo.registries)
            assertTrue(vm.registrySaved.value)

            vm.registryEdited()
            assertFalse(vm.registrySaved.value)
        }

    @Test
    fun moreActivityGoesUnderTheRowsShownOnce() =
        runTest(dispatcher) {
            val repo = SettingsDouble()
            val vm = ActivityViewModel(SavedStateHandle(mapOf(ActivityViewModel.ARG_CODE to CODE)), repo)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(
                listOf(3L, 2L),
                vm.state.value.page
                    ?.entries
                    ?.data
                    ?.map { it.id },
            )

            vm.loadMore()
            dispatcher.scheduler.advanceUntilIdle()
            // Row 2 moved to the next page meanwhile; it shows once.
            assertEquals(
                listOf(3L, 2L, 1L),
                vm.state.value.page
                    ?.entries
                    ?.data
                    ?.map { it.id },
            )
            assertFalse(checkNotNull(vm.state.value.page).entries.hasMore)
            assertFalse(vm.loadingMore.value)

            vm.loadMore()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf(1, 2), repo.activityPages)
        }

    @Test
    fun moreActivityOfflineSaysSoAndKeepsTheRows() =
        runTest(dispatcher) {
            val repo = SettingsDouble(offlineAfterFirstPage = true)
            val vm = ActivityViewModel(SavedStateHandle(mapOf(ActivityViewModel.ARG_CODE to CODE)), repo)
            dispatcher.scheduler.advanceUntilIdle()

            vm.loadMore()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(PortalEffect.Failed, vm.effects.first())
            assertEquals(
                2,
                vm.state.value.page
                    ?.entries
                    ?.data
                    ?.size,
            )
        }

    private class SettingsDouble(
        private val requestRefusal: ApiError? = null,
        private val offlineAfterFirstPage: Boolean = false,
    ) : MitraSettingsRepository {
        var settingsLoads = 0
        val requests = mutableListOf<Pair<Long, String>>()
        val registries = mutableListOf<Pair<String, String>>()
        val activityPages = mutableListOf<Int>()

        override suspend fun settings(code: String): Result<SettingsPage> {
            settingsLoads++
            return Result.success(
                SettingsPage(MitraRef("SMA Nusantara", CODE), registry = PartnerRegistry("npsn", "NPSN", 8, true)),
            )
        }

        override suspend fun updateRegistry(
            code: String,
            field: String,
            value: String,
        ): Result<RegistryReply> {
            registries += field to value
            return Result.success(RegistryReply())
        }

        override suspend fun requestPlan(
            code: String,
            planId: Long,
            note: String,
        ): Result<ActionReply> {
            requests += planId to note
            return requestRefusal?.let { Result.failure(it) } ?: Result.success(ActionReply())
        }

        override suspend fun activity(
            code: String,
            page: Int,
        ): Result<ActivityPage> {
            activityPages += page
            if (page > 1 && offlineAfterFirstPage) return Result.failure(IOException("offline"))
            val rows = if (page == 1) listOf(row(3), row(2)) else listOf(row(2), row(1))
            return Result.success(ActivityPage(MitraRef("SMA Nusantara", CODE), ActivityEntries(rows, page, 2, 3)))
        }

        override suspend fun guide(code: String): Result<GuidePage> =
            Result.success(GuidePage(MitraRef("SMA Nusantara", CODE)))

        private fun row(id: Long) =
            ActivityEntry(id, "2026-12-01T09:00:00+07:00", "Ardy", "pengelola", "created", "ExamSession")
    }

    private companion object {
        const val CODE = "SMANUS"
    }
}
