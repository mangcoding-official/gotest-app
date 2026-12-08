package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.GateCreated
import com.gotest.app.feature.mitra.domain.GateDetails
import com.gotest.app.feature.mitra.domain.GateOptions
import com.gotest.app.feature.mitra.domain.GateRegistration
import com.gotest.app.feature.mitra.domain.TeamContactForm
import com.gotest.app.feature.mitra.domain.TeamContactReply
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/** Gerbang Mitra (API 8 Desember 2026); the token is added by the client while signed in. */
interface MitraGateApi {
    @GET("api/v1/daftar-mitra/pilihan")
    suspend fun options(): GateOptions

    @GET("api/v1/mitra/daftar")
    suspend fun details(
        @Query("jenis") type: String,
    ): GateDetails

    @POST("api/v1/mitra/daftar")
    suspend fun register(
        @Body body: GateRegistrationBody,
    ): GateCreated

    @POST("api/v1/hubungi-tim")
    suspend fun contactTeam(
        @Body body: TeamContactBody,
    ): TeamContactReply
}

/** A null field is left out (`explicitNulls = false`), so the server reads it as not sent. */
@Serializable
data class GateRegistrationBody(
    @SerialName("type") val type: String,
    @SerialName("name") val name: String? = null,
    @SerialName("npsn") val npsn: String? = null,
    @SerialName("nib") val nib: String? = null,
    @SerialName("plan_id") val planId: Long? = null,
)

/** [website] is the web form's bot trap: always sent, always empty. */
@Serializable
data class TeamContactBody(
    @SerialName("organization_name") val organizationName: String,
    @SerialName("type") val type: String,
    @SerialName("registry") val registry: String? = null,
    @SerialName("contact_name") val contactName: String,
    @SerialName("whatsapp") val whatsapp: String,
    @SerialName("email") val email: String? = null,
    @SerialName("student_estimate") val studentEstimate: Long? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("website") val website: String,
)

internal fun GateRegistration.body(): GateRegistrationBody {
    val number = registryValue.filter(Char::isDigit).ifEmpty { null }
    return GateRegistrationBody(
        type = type,
        name = name.trim().ifEmpty { null },
        npsn = number.takeIf { registry?.field == NPSN },
        nib = number.takeIf { registry?.field == NIB },
        planId = planId,
    )
}

internal fun TeamContactForm.body(): TeamContactBody =
    TeamContactBody(
        organizationName = organizationName.trim(),
        type = type,
        registry = registry.filter(Char::isDigit).ifEmpty { null },
        contactName = contactName.trim(),
        whatsapp = whatsapp.trim(),
        email = email.trim().ifEmpty { null },
        studentEstimate = studentEstimate.filter(Char::isDigit).toLongOrNull(),
        message = message.trim().ifEmpty { null },
        website = "",
    )

private const val NPSN = "npsn"
private const val NIB = "nib"
