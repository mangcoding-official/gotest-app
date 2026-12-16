package com.gotest.app.feature.mitra.ui.bank

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.FamilyChildren
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The children "Untuk siapa" of Buat dengan AI names; asked only for the Bank Soal of a keluarga. Stays empty when they
 * cannot be read: the page then says "Semua anak", which is who gets the Latihan anyway.
 */
@HiltViewModel
class FamilyChildrenViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        family: FamilyChildren,
    ) : ViewModel() {
        private val mutable = MutableStateFlow<List<FamilyChild>>(emptyList())
        val children: StateFlow<List<FamilyChild>> = mutable.asStateFlow()

        init {
            val code: String = checkNotNull(savedStateHandle[AiViewModel.ARG_CODE])
            val inFamily: Boolean = savedStateHandle[AiViewModel.ARG_FAMILY] ?: false
            val paper: Long = savedStateHandle[AiViewModel.ARG_PAPER] ?: 0L
            if (inFamily && paper == 0L) {
                viewModelScope.launch { family.of(code).onSuccess { mutable.value = it } }
            }
        }
    }
