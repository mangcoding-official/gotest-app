package com.gotest.app.core.web

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

/** R-2: a web sign-in for the account of the app's token. */
interface WebSignInApi {
    @POST("api/v1/web-masuk")
    suspend fun signIn(
        @Body body: WebSignInBody,
    ): WebSignInReply
}

/** [destination] is the gotest.id path to land on: `/mitra/{kode}/...` or a student page. */
@Serializable
data class WebSignInBody(
    @SerialName("tujuan") val destination: String,
)

@Serializable
data class WebSignInReply(
    @SerialName("url") val url: String,
    @SerialName("berlaku_detik") val validSeconds: Int = 0,
)
