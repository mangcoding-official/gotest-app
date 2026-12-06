package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ChildForm
import com.gotest.app.feature.mitra.domain.ChildLoginReply
import com.gotest.app.feature.mitra.domain.InvitationReply
import com.gotest.app.feature.mitra.domain.JoinCodeForm
import com.gotest.app.feature.mitra.domain.JoinCodeReply
import com.gotest.app.feature.mitra.domain.MitraChildrenRepository
import com.gotest.app.feature.mitra.domain.MitraStudentsRepository
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.PremiumReply
import com.gotest.app.feature.mitra.domain.RosterPreviewReply
import com.gotest.app.feature.mitra.domain.RosterResultReply
import com.gotest.app.feature.mitra.domain.RosterUpload
import com.gotest.app.feature.mitra.domain.StudentsPage
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiMitraStudentsRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraStudentsRepository {
        private val api = retrofit.create(MitraStudentsApi::class.java)

        override suspend fun students(code: String): Result<StudentsPage> = apiCall(json) { api.students(code) }

        override suspend fun inviteStudent(
            code: String,
            name: String,
            contact: String,
        ): Result<InvitationReply> = apiCall(json) { api.invite(code, inviteBody(name, contact)) }

        override suspend fun removeStudent(
            code: String,
            memberId: Long,
        ): Result<ActionReply> = apiCall(json) { api.remove(code, memberId) }

        override suspend fun revokeInvitation(
            code: String,
            invitationId: Long,
        ): Result<ActionReply> = apiCall(json) { api.revokeInvitation(code, invitationId) }

        override suspend fun refreshInvitation(
            code: String,
            invitationId: Long,
        ): Result<InvitationReply> = apiCall(json) { api.refreshInvitation(code, invitationId) }

        override suspend fun createJoinCode(
            code: String,
            form: JoinCodeForm,
        ): Result<JoinCodeReply> =
            apiCall(json) {
                val body = JoinCodeBody(form.label.trim(), form.seatQuota.trim().toIntOrNull(), form.expiresOn)
                api.createJoinCode(code, body)
            }

        override suspend fun closeJoinCode(
            code: String,
            joinCodeId: Long,
        ): Result<ActionReply> = apiCall(json) { api.closeJoinCode(code, joinCodeId) }

        override suspend fun givePremium(
            code: String,
            memberIds: List<Long>,
        ): Result<PremiumReply> = apiCall(json) { api.givePremium(code, PremiumBody(memberIds)) }

        override suspend fun releasePremium(
            code: String,
            memberId: Long,
        ): Result<PremiumReply> = apiCall(json) { api.releasePremium(code, memberId) }

        override suspend fun previewRoster(
            code: String,
            upload: RosterUpload,
            educationLevel: String?,
        ): Result<RosterPreviewReply> =
            apiCall(json) {
                val file = upload.bytes.toRequestBody(upload.mime.toMediaType())
                val parts =
                    listOfNotNull(
                        MultipartBody.Part.createFormData("file", upload.fileName, file),
                        educationLevel?.let { MultipartBody.Part.createFormData("education_level", it) },
                    )
                api.previewRoster(code, parts)
            }

        override suspend fun confirmRoster(
            code: String,
            token: String,
        ): Result<RosterResultReply> = apiCall(json) { api.confirmRoster(code, token) }

        override suspend fun rosterLinks(
            code: String,
            token: String,
        ): Result<PortalFile> =
            apiCall(json) { portalFile(api.rosterLinks(code, token), "tautan-undangan.csv", MIME_CSV) }

        override suspend fun rosterLogins(
            code: String,
            token: String,
        ): Result<PortalFile> =
            apiCall(json) { portalFile(api.rosterLogins(code, token), "pin-akun-anak.xlsx", MIME_XLSX) }
    }

@Singleton
class ApiMitraChildrenRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraChildrenRepository {
        private val api = retrofit.create(MitraChildrenApi::class.java)

        override suspend fun addChild(
            code: String,
            form: ChildForm,
        ): Result<ChildLoginReply> = apiCall(json) { api.add(code, form.body()) }

        override suspend fun updateChild(
            code: String,
            memberId: Long,
            form: ChildForm,
        ): Result<ActionReply> = apiCall(json) { api.update(code, memberId, form.body()) }

        override suspend fun resetPin(
            code: String,
            memberId: Long,
        ): Result<ChildLoginReply> = apiCall(json) { api.resetPin(code, memberId) }

        override suspend fun newFamilyCode(code: String): Result<ActionReply> =
            apiCall(json) { api.newFamilyCode(code) }

        override suspend fun downloadChild(
            code: String,
            memberId: Long,
        ): Result<PortalFile> = apiCall(json) { portalFile(api.download(code, memberId), "data-anak.json", MIME_JSON) }

        override suspend fun deleteChild(
            code: String,
            memberId: Long,
            confirmation: String,
        ): Result<ActionReply> = apiCall(json) { api.delete(code, memberId, ConfirmationBody(confirmation)) }

        private fun ChildForm.body() =
            ChildBody(
                name = name.trim(),
                educationLevel = educationLevel,
                examTarget = examTarget.trim().ifEmpty { null },
                examDate = examDate.ifEmpty { null },
            )
    }

/** An invitation to [contact], an email or a WhatsApp number; an empty name is left out. */
internal fun inviteBody(
    name: String,
    contact: String,
) = InviteBody(email = contact.trim(), name = name.trim().ifEmpty { null })

/**
 * A file answer: its bytes, the name from `Content-Disposition` (or [fallbackName]), and its type. A refused request
 * is thrown as the HttpException [apiCall] reads, so a 404 (the PIN file already taken) has the server's message.
 */
internal fun portalFile(
    response: Response<ResponseBody>,
    fallbackName: String,
    fallbackMime: String,
): PortalFile {
    val body = response.body()
    if (!response.isSuccessful || body == null) throw HttpException(response)
    val name = fileNameOf(response.headers()["Content-Disposition"]) ?: fallbackName
    val mime = body.contentType()?.let { "${it.type}/${it.subtype}" } ?: fallbackMime
    return PortalFile(body.use { it.bytes() }, name, mime)
}

/** `attachment; filename="data-anak-budi-2026-12-06.json"` (or unquoted) → the name; null without one. */
internal fun fileNameOf(disposition: String?): String? =
    disposition
        ?.split(';')
        ?.map { it.trim() }
        ?.firstOrNull { it.startsWith("filename=", ignoreCase = true) }
        ?.substringAfter('=')
        ?.trim('"', ' ')
        ?.substringAfterLast('/')
        ?.takeIf { it.isNotBlank() }

const val MIME_CSV = "text/csv"
const val MIME_JSON = "application/json"
const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
