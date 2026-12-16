package com.gotest.app.feature.mitra.ui.bank

import com.gotest.app.feature.mitra.domain.AiDraft
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiSaveWay
import com.gotest.app.feature.mitra.domain.saveWay

/**
 * "Jadikan Latihan" of a keluarga (T-071 D5): the ticked drafts go to the Bank Soal, then Tinjau opens with them and
 * with the ones saved before. [saveAll] and [saveOne] keep the new ids in [basket] and show their own error; after a
 * failure the next tap goes on with what is left.
 */
class AiPractice(
    val basket: PracticeBasket,
    private val generation: () -> AiGeneration?,
    private val busyWhile: (suspend () -> Unit) -> Unit,
    private val saveAll: suspend (onlyPassed: Boolean) -> Result<Unit>,
    private val saveOne: suspend (AiDraft) -> Result<Unit>,
) {
    fun make(ids: Set<Long>) {
        val now = generation()
        val picked = now?.items.orEmpty().filter { it.id in ids }
        if (now == null || picked.isEmpty()) {
            basket.openReview()
            return
        }
        busyWhile {
            val saved =
                when (now.saveWay(ids)) {
                    AiSaveWay.All -> saveAll(false)
                    AiSaveWay.Passed -> saveAll(true)
                    AiSaveWay.Each -> oneByOne(picked)
                }
            if (saved.isSuccess) basket.openReview()
        }
    }

    private suspend fun oneByOne(drafts: List<AiDraft>): Result<Unit> {
        var last = Result.success(Unit)
        val waiting = drafts.iterator()
        while (last.isSuccess && waiting.hasNext()) last = saveOne(waiting.next())
        return last
    }
}
