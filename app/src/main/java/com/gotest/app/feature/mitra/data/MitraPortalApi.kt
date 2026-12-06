package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.MitraPortalPage
import retrofit2.http.GET
import retrofit2.http.Path

/** Portal Mitra H1 (API-CONTRACTS "API Android portal Mitra H1–H3"); the address is the web's plus `/api/v1`. */
interface MitraPortalApi {
    @GET("api/v1/mitra/{code}")
    suspend fun dashboard(
        @Path("code") code: String,
    ): MitraPortalPage
}
