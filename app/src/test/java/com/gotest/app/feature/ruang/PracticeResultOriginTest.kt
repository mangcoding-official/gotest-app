package com.gotest.app.feature.ruang

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.practice.ScriptedPracticeRepository
import com.gotest.app.feature.practice.ui.result.PracticeResultViewModel
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.MitraProgress
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import com.gotest.app.feature.ruang.domain.RuangPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** T-071 D12: only a Latihan given by the child's keluarga ends with "Lihat Pembahasan" in place of "Paket lain". */
@OptIn(ExperimentalCoroutinesApi::class)
class PracticeResultOriginTest {
    private val ruang = ScriptedRuangRepository()

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.fromFamily(type: String): Boolean? {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        ruang.members = Result.success(listOf(MitraMembership(CODE, "Mitra", type, "siswa")))
        val vm =
            PracticeResultViewModel(
                SavedStateHandle(mapOf(PracticeResultViewModel.ARG_ATTEMPT to ATTEMPT)),
                ScriptedPracticeRepository(),
                ruang,
            )
        advanceUntilIdle()
        return vm.uiState.value.fromFamily
    }

    private fun spaceWith(attemptId: Long) =
        Result.success(
            RuangPage(
                MitraRef("Mitra", CODE),
                progress = MitraProgress(attempts = listOf(ProgressAttempt(attemptId, "latihan", "Latihan"))),
            ),
        )

    @Test
    fun aLatihanOfTheKeluargaIsRecognised() =
        runTest {
            ruang.pages[CODE] = spaceWith(ATTEMPT)
            assertEquals(true, fromFamily("keluarga"))
        }

    @Test
    fun aGotestPackageAndAnUnreadSpaceKeepPaketLain() =
        runTest {
            ruang.pages[CODE] = spaceWith(attemptId = 1)
            assertEquals(false, fromFamily("keluarga"))
            ruang.pages.clear()
            assertEquals(false, fromFamily("keluarga"))
        }

    @Test
    fun anotherKindOfMitraIsLeftAsItWas() =
        runTest {
            ruang.pages[CODE] = spaceWith(ATTEMPT)
            assertEquals(false, fromFamily("sekolah"))
        }

    private companion object {
        const val CODE = "M1"
        const val ATTEMPT = 903L
    }
}
