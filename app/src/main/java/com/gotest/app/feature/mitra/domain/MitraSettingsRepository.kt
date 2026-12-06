package com.gotest.app.feature.mitra.domain

/**
 * Pengaturan, Catatan Aktivitas, and Panduan of the portal (API H1; Pengaturan and Aktivitas are the pengelola's,
 * Panduan the pengelola's and pengajar's). A failure is an [com.gotest.app.core.network.ApiError] (404 `not_found`,
 * 422 with the web's sentence on its field, 429 after 10 requests a minute), or an IOException offline.
 */
interface MitraSettingsRepository {
    suspend fun settings(code: String): Result<SettingsPage>

    /** [field] is the registry's own (`npsn` or `nib`); an empty [value] clears an optional NIB. */
    suspend fun updateRegistry(
        code: String,
        field: String,
        value: String,
    ): Result<RegistryReply>

    /** Ajukan paket: a request to the Gotest team, not a purchase. */
    suspend fun requestPlan(
        code: String,
        planId: Long,
        note: String,
    ): Result<ActionReply>

    suspend fun activity(
        code: String,
        page: Int,
    ): Result<ActivityPage>

    suspend fun guide(code: String): Result<GuidePage>
}
