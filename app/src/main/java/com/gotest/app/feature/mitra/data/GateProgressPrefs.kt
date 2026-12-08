package com.gotest.app.feature.mitra.data

import com.gotest.app.core.session.KeyValueStore
import com.gotest.app.feature.mitra.domain.GateProgress
import com.gotest.app.feature.mitra.domain.GateProgressStore

/** [GateProgressStore] over a [KeyValueStore]: one value, `type|guest|label`. */
class GateProgressPrefs(
    private val store: KeyValueStore,
) : GateProgressStore {
    override fun saved(): GateProgress? {
        val parts = store.getString(KEY)?.split(SEPARATOR, limit = PARTS).orEmpty()
        val type = parts.firstOrNull().orEmpty()
        return type.takeIf { it.isNotEmpty() }?.let {
            GateProgress(type = it, label = parts.getOrNull(2).orEmpty(), guest = parts.getOrNull(1) == GUEST)
        }
    }

    override fun save(progress: GateProgress) {
        val guest = if (progress.guest) GUEST else ""
        store.putString(KEY, listOf(progress.type, guest, progress.label).joinToString(SEPARATOR))
    }

    override fun clear() = store.remove(KEY)

    private companion object {
        const val KEY = "gotest:gerbang-mitra"
        const val SEPARATOR = "|"
        const val GUEST = "1"
        const val PARTS = 3
    }
}
