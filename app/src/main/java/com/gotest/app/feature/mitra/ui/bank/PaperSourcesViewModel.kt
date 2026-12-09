package com.gotest.app.feature.mitra.ui.bank

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.domain.ExamSources
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * "Ambil dari Bank Soal" and "Buat dengan AI" of an Ujian paper or quiz (T-059): `GET ujian/{a}/sumber-soal` says which
 * of the two this member may use; nothing is shown until it answers, or when it fails.
 */
@HiltViewModel
class PaperSourcesViewModel
    @Inject
    constructor(
        private val library: MitraBankLibraryRepository,
    ) : ViewModel() {
        private val mutable = MutableStateFlow<ExamSources?>(null)
        val sources: StateFlow<ExamSources?> = mutable.asStateFlow()
        private var loaded: Pair<String, Long>? = null

        /** Reads the sources of [paperId] once. */
        fun load(
            code: String,
            paperId: Long,
        ) {
            if (paperId <= 0 || loaded == code to paperId) return
            loaded = code to paperId
            viewModelScope.launch { library.sources(code, paperId).onSuccess { mutable.value = it } }
        }
    }
