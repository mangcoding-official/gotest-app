package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ChildLoginReply
import com.gotest.app.feature.mitra.domain.ClassPage
import com.gotest.app.feature.mitra.domain.ClassesPage
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.InvitationReply
import com.gotest.app.feature.mitra.domain.JoinCodeReply
import com.gotest.app.feature.mitra.domain.PremiumReply
import com.gotest.app.feature.mitra.domain.RosterPreviewReply
import com.gotest.app.feature.mitra.domain.RosterResultReply
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.domain.TeachersPage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Streaming

/** Siswa/Anak, invitations, event codes, Premium siswa, and Unggah Daftar (API H2, paket-plan 6b.10). */
interface MitraStudentsApi {
    @GET("api/v1/mitra/{code}/siswa")
    suspend fun students(
        @Path("code") code: String,
    ): StudentsPage

    @POST("api/v1/mitra/{code}/siswa/undang")
    suspend fun invite(
        @Path("code") code: String,
        @Body body: InviteBody,
    ): InvitationReply

    @DELETE("api/v1/mitra/{code}/siswa/{member}")
    suspend fun remove(
        @Path("code") code: String,
        @Path("member") member: Long,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/undangan/{invitation}")
    suspend fun revokeInvitation(
        @Path("code") code: String,
        @Path("invitation") invitation: Long,
    ): ActionReply

    @POST("api/v1/mitra/{code}/undangan/{invitation}/tautan")
    suspend fun refreshInvitation(
        @Path("code") code: String,
        @Path("invitation") invitation: Long,
    ): InvitationReply

    @POST("api/v1/mitra/{code}/kode")
    suspend fun createJoinCode(
        @Path("code") code: String,
        @Body body: JoinCodeBody,
    ): JoinCodeReply

    @POST("api/v1/mitra/{code}/kode/{joinCode}/tutup")
    suspend fun closeJoinCode(
        @Path("code") code: String,
        @Path("joinCode") joinCode: Long,
    ): ActionReply

    @POST("api/v1/mitra/{code}/siswa/premium")
    suspend fun givePremium(
        @Path("code") code: String,
        @Body body: PremiumBody,
    ): PremiumReply

    @DELETE("api/v1/mitra/{code}/siswa/{member}/premium")
    suspend fun releasePremium(
        @Path("code") code: String,
        @Path("member") member: Long,
    ): PremiumReply

    @Multipart
    @POST("api/v1/mitra/{code}/siswa/unggah")
    suspend fun previewRoster(
        @Path("code") code: String,
        @Part parts: List<MultipartBody.Part>,
    ): RosterPreviewReply

    @POST("api/v1/mitra/{code}/siswa/unggah/{token}")
    suspend fun confirmRoster(
        @Path("code") code: String,
        @Path("token") token: String,
    ): RosterResultReply

    @Streaming
    @GET("api/v1/mitra/{code}/siswa/unggah/{token}/tautan")
    suspend fun rosterLinks(
        @Path("code") code: String,
        @Path("token") token: String,
    ): Response<ResponseBody>

    @Streaming
    @GET("api/v1/mitra/{code}/siswa/unggah/{token}/akun-anak")
    suspend fun rosterLogins(
        @Path("code") code: String,
        @Path("token") token: String,
    ): Response<ResponseBody>
}

/** Akun anak (API H2, K-F5c). */
interface MitraChildrenApi {
    @POST("api/v1/mitra/{code}/anak")
    suspend fun add(
        @Path("code") code: String,
        @Body body: ChildBody,
    ): ChildLoginReply

    @PUT("api/v1/mitra/{code}/anak/{member}")
    suspend fun update(
        @Path("code") code: String,
        @Path("member") member: Long,
        @Body body: ChildBody,
    ): ActionReply

    @POST("api/v1/mitra/{code}/anak/{member}/pin")
    suspend fun resetPin(
        @Path("code") code: String,
        @Path("member") member: Long,
    ): ChildLoginReply

    @POST("api/v1/mitra/{code}/kode-keluarga")
    suspend fun newFamilyCode(
        @Path("code") code: String,
    ): ActionReply

    @Streaming
    @GET("api/v1/mitra/{code}/anak/{member}/unduh")
    suspend fun download(
        @Path("code") code: String,
        @Path("member") member: Long,
    ): Response<ResponseBody>

    @HTTP(method = "DELETE", path = "api/v1/mitra/{code}/anak/{member}", hasBody = true)
    suspend fun delete(
        @Path("code") code: String,
        @Path("member") member: Long,
        @Body body: ConfirmationBody,
    ): ActionReply
}

/** Pengajar and Kelas (API H3). */
interface MitraStaffApi {
    @GET("api/v1/mitra/{code}/pengajar")
    suspend fun teachers(
        @Path("code") code: String,
    ): TeachersPage

    @POST("api/v1/mitra/{code}/pengajar/undang")
    suspend fun inviteTeacher(
        @Path("code") code: String,
        @Body body: InviteBody,
    ): InvitationReply

    @POST("api/v1/mitra/{code}/pengajar/akun")
    suspend fun createTeacher(
        @Path("code") code: String,
        @Body body: TeacherAccountBody,
    ): CreatedReply

    @DELETE("api/v1/mitra/{code}/pengajar/{member}")
    suspend fun removeTeacher(
        @Path("code") code: String,
        @Path("member") member: Long,
    ): ActionReply

    @GET("api/v1/mitra/{code}/kelas")
    suspend fun classes(
        @Path("code") code: String,
    ): ClassesPage

    @GET("api/v1/mitra/{code}/kelas/{id}")
    suspend fun classPage(
        @Path("code") code: String,
        @Path("id") id: Long,
    ): ClassPage

    @POST("api/v1/mitra/{code}/kelas")
    suspend fun createClass(
        @Path("code") code: String,
        @Body body: ClassBody,
    ): CreatedReply

    @PUT("api/v1/mitra/{code}/kelas/{id}")
    suspend fun updateClass(
        @Path("code") code: String,
        @Path("id") id: Long,
        @Body body: ClassBody,
    ): ActionReply

    @PUT("api/v1/mitra/{code}/kelas/{id}/anggota")
    suspend fun syncMembers(
        @Path("code") code: String,
        @Path("id") id: Long,
        @Body body: MembersBody,
    ): ActionReply

    @POST("api/v1/mitra/{code}/kelas/{id}/arsip")
    suspend fun archiveClass(
        @Path("code") code: String,
        @Path("id") id: Long,
    ): ActionReply

    @POST("api/v1/mitra/{code}/kelas/{id}/kode")
    suspend fun enableCode(
        @Path("code") code: String,
        @Path("id") id: Long,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/kelas/{id}/kode")
    suspend fun disableCode(
        @Path("code") code: String,
        @Path("id") id: Long,
    ): ActionReply
}

/** `email` takes an email or, when the server allows it, a WhatsApp number (DEC-125). */
@Serializable
data class InviteBody(
    @SerialName("email") val email: String,
    @SerialName("name") val name: String? = null,
)

@Serializable
data class JoinCodeBody(
    @SerialName("label") val label: String,
    @SerialName("seat_quota") val seatQuota: Int? = null,
    @SerialName("expires_on") val expiresOn: String,
)

@Serializable
data class PremiumBody(
    @SerialName("members") val members: List<Long>,
)

@Serializable
data class ChildBody(
    @SerialName("name") val name: String,
    @SerialName("education_level") val educationLevel: String,
    @SerialName("exam_target") val examTarget: String? = null,
    @SerialName("exam_date") val examDate: String? = null,
)

@Serializable
data class ConfirmationBody(
    @SerialName("confirmation") val confirmation: String,
)

@Serializable
data class TeacherAccountBody(
    @SerialName("name") val name: String,
    @SerialName("email") val email: String,
    @SerialName("password") val password: String,
    @SerialName("password_confirmation") val passwordConfirmation: String,
)

@Serializable
data class ClassBody(
    @SerialName("name") val name: String,
    @SerialName("grade_level") val gradeLevel: String? = null,
    @SerialName("academic_year") val academicYear: String? = null,
)

/** Both lists are required, even empty (`present`). */
@Serializable
data class MembersBody(
    @SerialName("students") val students: List<Long>,
    @SerialName("teachers") val teachers: List<Long>,
)
