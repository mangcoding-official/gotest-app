package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.MitraPortalRepository
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiMitraPortalRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraPortalRepository {
        private val api = retrofit.create(MitraPortalApi::class.java)

        override suspend fun dashboard(code: String): Result<MitraPortalPage> = apiCall(json) { api.dashboard(code) }
    }
