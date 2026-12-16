package com.gotest.app.feature.mitra.data

import com.gotest.app.core.session.KeyValueStore
import com.gotest.app.feature.mitra.domain.DiscoverExamMemory

/** [DiscoverExamMemory] over a [KeyValueStore]. */
class DiscoverExamPrefs(
    private val store: KeyValueStore,
) : DiscoverExamMemory {
    override fun exam(code: String): Long? = store.getString(key(code))?.toLongOrNull()

    override fun remember(
        code: String,
        examId: Long?,
    ) {
        if (examId == null) store.remove(key(code)) else store.putString(key(code), examId.toString())
    }

    private fun key(code: String) = "gotest:temukan-soal-ujian:$code"
}
