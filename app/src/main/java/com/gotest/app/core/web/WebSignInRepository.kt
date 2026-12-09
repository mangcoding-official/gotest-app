package com.gotest.app.core.web

/** Opens a gotest.id page already signed in, with the app's session (R-2, `POST /api/v1/web-masuk`). */
interface WebSignInRepository {
    /**
     * A one-time address that signs the browser in and lands on [path]; it lasts a minute and carries a secret,
     * so it is opened at once and never kept or logged.
     */
    suspend fun signInUrl(path: String): Result<String>
}
