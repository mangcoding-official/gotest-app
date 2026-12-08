package com.gotest.app.feature.mitra.ui.gate

import androidx.lifecycle.ViewModel
import com.gotest.app.feature.mitra.domain.GateProgress
import com.gotest.app.feature.mitra.domain.GateProgressStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Keeps the gate step of Masuk and Daftar with the ribbon, and forgets it on Batal. */
@HiltViewModel
class GateProgressViewModel
    @Inject
    constructor(
        private val store: GateProgressStore,
    ) : ViewModel() {
        fun save(progress: GateProgress) = store.save(progress)

        fun clear() = store.clear()
    }
