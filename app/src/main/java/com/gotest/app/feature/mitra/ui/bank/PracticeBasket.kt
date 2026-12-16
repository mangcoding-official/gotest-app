package com.gotest.app.feature.mitra.ui.bank

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The Bank Soal questions saved from one screen of a keluarga (written, or made with AI) that together become a Latihan
 * (T-071 D4). Kept in the screen's saved state, so they are not lost with the process; [review] opens Tinjau with them.
 */
class PracticeBasket(
    private val handle: SavedStateHandle,
) {
    private val saved = MutableStateFlow(handle.get<LongArray>(KEY)?.toList().orEmpty())
    val ids: StateFlow<List<Long>> = saved.asStateFlow()
    private val reviews = Channel<List<Long>>(Channel.BUFFERED)
    val review: Flow<List<Long>> = reviews.receiveAsFlow()

    fun add(questions: List<Long>) = keep((saved.value + questions).distinct())

    fun clear() = keep(emptyList())

    /** Tinjau with every question so far; nothing without one. */
    fun openReview() {
        if (saved.value.isNotEmpty()) reviews.trySend(saved.value)
    }

    private fun keep(questions: List<Long>) {
        saved.value = questions
        handle[KEY] = questions.toLongArray()
    }

    private companion object {
        const val KEY = "practice_questions"
    }
}
