package com.gotest.app.feature.appupdate.data

import com.gotest.app.core.data.api.ApiLatestApp
import com.gotest.app.core.data.api.ApiReferenceSource
import com.gotest.app.feature.appupdate.domain.LatestApp
import com.gotest.app.feature.appupdate.domain.LatestAppRepository
import javax.inject.Inject

/** `aplikasi_terbaru` from the `/referensi` the app already reads once per run. */
class ApiLatestAppRepository
    @Inject
    constructor(
        private val source: ApiReferenceSource,
    ) : LatestAppRepository {
        override suspend fun latest(): LatestApp? = source.reference()?.latestApp?.toLatestApp()
    }

/** Null without a version code or a link, since there is nothing to compare or open. */
internal fun ApiLatestApp.toLatestApp(): LatestApp? {
    val code = versionCode
    val url = link?.trim().orEmpty()
    if (code == null || url.isEmpty()) return null
    return LatestApp(
        versionCode = code,
        versionName = versionName?.takeIf { it.isNotBlank() } ?: code.toString(),
        notes = notes?.trim()?.takeIf { it.isNotEmpty() },
        link = url,
    )
}
