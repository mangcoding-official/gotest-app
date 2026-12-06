package com.gotest.app.feature.mitra.data

import com.gotest.app.core.session.KeyValueStore
import com.gotest.app.feature.mitra.domain.PortalStartPreferences

/** [PortalStartPreferences] over a [KeyValueStore], with the web's localStorage key per Mitra. */
class PortalStartStore(
    private val store: KeyValueStore,
) : PortalStartPreferences {
    override fun isHidden(code: String): Boolean = store.getString(key(code)) == HIDDEN

    override fun setHidden(
        code: String,
        hidden: Boolean,
    ) {
        if (hidden) store.putString(key(code), HIDDEN) else store.remove(key(code))
    }

    private fun key(code: String) = "gotest:mitra-mulai-disembunyikan:$code"

    private companion object {
        const val HIDDEN = "1"
    }
}
