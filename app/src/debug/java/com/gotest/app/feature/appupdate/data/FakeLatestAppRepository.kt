package com.gotest.app.feature.appupdate.data

import com.gotest.app.BuildConfig
import com.gotest.app.feature.appupdate.domain.LatestApp
import com.gotest.app.feature.appupdate.domain.LatestAppRepository
import javax.inject.Inject

/** Debug without the API: a build one newer than this one, so the new-version box can be checked. */
class FakeLatestAppRepository
    @Inject
    constructor() : LatestAppRepository {
        override suspend fun latest(): LatestApp {
            val next = BuildConfig.VERSION_CODE + 1
            return LatestApp(
                versionCode = next,
                versionName = "1.0.$next",
                notes = "Riwayat latihan kini bisa disaring per subtes.",
                link = "https://gotest.id/",
            )
        }
    }
