package com.gotest.app.feature.mitra.domain

/**
 * The Mitra portal for a pengelola or pengajar (API H1, T-058). A failure is an
 * [com.gotest.app.core.network.ApiError] (404 `not_found` when the account is no longer staff there or the Mitra is
 * closed), or an IOException offline. Debug builds may bind a fake (src/debug); release builds always bind the API.
 */
interface MitraPortalRepository {
    suspend fun dashboard(code: String): Result<MitraPortalPage>
}

/** "Sembunyikan" of "Mulai dari sini", remembered on this phone per Mitra (web localStorage, spesifikasi 4.1). */
interface PortalStartPreferences {
    fun isHidden(code: String): Boolean

    fun setHidden(
        code: String,
        hidden: Boolean,
    )
}
