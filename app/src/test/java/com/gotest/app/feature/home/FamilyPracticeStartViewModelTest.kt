package com.gotest.app.feature.home

import com.gotest.app.feature.home.ui.home.FamilyPracticeStartViewModel
import com.gotest.app.feature.home.ui.home.FamilyStartEffect
import com.gotest.app.feature.practice.ScriptedPracticeRepository
import com.gotest.app.feature.practice.domain.PracticeAttempt
import com.gotest.app.feature.ruang.domain.RuangPractice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** T-071 D12: Kerjakan on Beranda starts the Latihan; a refusal opens the ruang keluarga. */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyPracticeStartViewModelTest {
    private val practice = ScriptedPracticeRepository()

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun aStartOpensTheAttemptARefusalOpensTheRuangAndOfflineStays() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val vm = FamilyPracticeStartViewModel(practice)

            practice.startReply = Result.success(PracticeAttempt(77, "started", "2026-12-16T03:00:00Z"))
            vm.start("KEL", RuangPractice(id = 5, name = "Latihan Matematika"))
            assertEquals(FamilyStartEffect.Open(77, "Latihan Matematika"), vm.effects.first())

            practice.startReply = Result.failure(IllegalStateException("refused"))
            vm.start("KEL", RuangPractice(id = 5, name = "Latihan Matematika"))
            assertEquals(FamilyStartEffect.Refused("KEL"), vm.effects.first())

            practice.startReply = ScriptedPracticeRepository.offline()
            vm.start("KEL", RuangPractice(id = 5, name = "Latihan Matematika"))
            assertEquals(FamilyStartEffect.Offline, vm.effects.first())
        }
}
