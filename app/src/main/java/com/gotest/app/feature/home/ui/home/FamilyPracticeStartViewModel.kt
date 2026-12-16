package com.gotest.app.feature.home.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.practice.domain.PracticeRepository
import com.gotest.app.feature.ruang.domain.RuangPractice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

sealed interface FamilyStartEffect {
    data class Open(
        val attemptId: Long,
        val name: String,
    ) : FamilyStartEffect

    /** The ruang keluarga opens instead: its card says why when the child tries there. */
    data class Refused(
        val code: String,
    ) : FamilyStartEffect

    /** No answer from the server: the child stays on Beranda and may try again. */
    data object Offline : FamilyStartEffect
}

/** Starts a Latihan from the keluarga straight from Beranda (T-071 D12); a second tap meanwhile does nothing. */
@HiltViewModel
class FamilyPracticeStartViewModel
    @Inject
    constructor(
        private val practice: PracticeRepository,
    ) : ViewModel() {
        private val _effects = Channel<FamilyStartEffect>(Channel.BUFFERED)
        val effects: Flow<FamilyStartEffect> = _effects.receiveAsFlow()

        private var request: Job? = null

        fun start(
            code: String,
            item: RuangPractice,
        ) {
            if (request?.isActive == true) return
            request =
                viewModelScope.launch {
                    val effect =
                        practice.startInRuang(code, item.id).fold(
                            onSuccess = { FamilyStartEffect.Open(it.id, item.name) },
                            onFailure = {
                                if (it is IOException) {
                                    FamilyStartEffect.Offline
                                } else {
                                    FamilyStartEffect
                                        .Refused(
                                            code,
                                        )
                                }
                            },
                        )
                    _effects.send(effect)
                }
        }
    }
