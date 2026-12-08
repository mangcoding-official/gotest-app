package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.GateCreated
import com.gotest.app.feature.mitra.domain.GateDetails
import com.gotest.app.feature.mitra.domain.GateOptions
import com.gotest.app.feature.mitra.domain.GateRegistration
import com.gotest.app.feature.mitra.domain.MitraGateRepository
import com.gotest.app.feature.mitra.domain.TeamContactForm
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiMitraGateRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraGateRepository {
        private val api = retrofit.create(MitraGateApi::class.java)

        override suspend fun options(): Result<GateOptions> = apiCall(json) { api.options() }

        override suspend fun details(type: String): Result<GateDetails> = apiCall(json) { api.details(type) }

        override suspend fun register(form: GateRegistration): Result<GateCreated> =
            apiCall(json) { api.register(form.body()) }

        override suspend fun contactTeam(form: TeamContactForm): Result<String> =
            apiCall(json) { api.contactTeam(form.body()).message }
    }
