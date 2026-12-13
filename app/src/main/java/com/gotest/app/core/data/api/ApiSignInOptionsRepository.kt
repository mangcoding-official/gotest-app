package com.gotest.app.core.data.api

import com.gotest.app.feature.auth.domain.SignInOptions
import com.gotest.app.feature.auth.domain.SignInOptionsRepository
import javax.inject.Inject

/**
 * The sign-in options from `GET /referensi`, read once per app run ([ApiReferenceSource]); a failed read is
 * tried again the next time a sign-in screen opens.
 */
class ApiSignInOptionsRepository
    @Inject
    constructor(
        private val source: ApiReferenceSource,
    ) : SignInOptionsRepository {
        override suspend fun options(): SignInOptions = source.reference()?.toOptions() ?: SignInOptions()
    }

internal fun Reference.toOptions(): SignInOptions =
    SignInOptions(
        phone = phoneSignIn,
        // True once the server has the app's Google client IDs (`GOOGLE_ANDROID_*`); the app has the server's.
        google = googleSignIn,
        emailCode = emailCode,
        passwordResetWhatsApp = passwordResetWhatsApp,
    )
