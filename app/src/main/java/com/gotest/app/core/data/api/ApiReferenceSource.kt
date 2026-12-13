package com.gotest.app.core.data.api

import com.gotest.app.core.network.apiCall
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * `GET /referensi`, read once per app run and shared by everything that needs it: the sign-in options and the
 * new-version box (DEC-198). A failed read is not kept, so the next caller tries again.
 */
@Singleton
class ApiReferenceSource
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) {
        private val api = retrofit.create(AuthApi::class.java)
        private val lock = Mutex()
        private var cached: Reference? = null

        /** The server's reference data, or null while it cannot be reached. */
        suspend fun reference(): Reference? =
            lock.withLock {
                cached ?: apiCall(json) { api.reference() }
                    .onSuccess { cached = it }
                    .getOrNull()
            }
    }
