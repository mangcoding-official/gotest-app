package com.gotest.app.core.web

import com.gotest.app.core.network.apiCall
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiWebSignInRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : WebSignInRepository {
        private val api = retrofit.create(WebSignInApi::class.java)

        override suspend fun signInUrl(path: String): Result<String> =
            apiCall(json) { api.signIn(WebSignInBody(path)).url }
    }
