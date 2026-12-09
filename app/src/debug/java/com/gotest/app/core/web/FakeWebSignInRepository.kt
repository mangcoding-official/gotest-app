package com.gotest.app.core.web

import com.gotest.app.core.data.fake.simulateLatency
import javax.inject.Inject
import javax.inject.Singleton

/** Debug builds have no web session to hand over: the "sign-in" address is the plain gotest.id address. */
@Singleton
class FakeWebSignInRepository
    @Inject
    constructor() : WebSignInRepository {
        override suspend fun signInUrl(path: String): Result<String> {
            simulateLatency()
            return Result.success(webAddress(path))
        }
    }
