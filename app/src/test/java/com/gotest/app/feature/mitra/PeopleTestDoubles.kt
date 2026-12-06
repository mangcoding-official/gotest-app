package com.gotest.app.feature.mitra

import android.net.Uri
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.PortalDownloads
import com.gotest.app.feature.mitra.data.PortalUploads
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ChildForm
import com.gotest.app.feature.mitra.domain.ChildLoginReply
import com.gotest.app.feature.mitra.domain.ClassForm
import com.gotest.app.feature.mitra.domain.ClassPage
import com.gotest.app.feature.mitra.domain.ClassesPage
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.InvitationReply
import com.gotest.app.feature.mitra.domain.JoinCodeForm
import com.gotest.app.feature.mitra.domain.JoinCodeReply
import com.gotest.app.feature.mitra.domain.MitraChildrenRepository
import com.gotest.app.feature.mitra.domain.MitraClassesRepository
import com.gotest.app.feature.mitra.domain.MitraStudentsRepository
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.PremiumReply
import com.gotest.app.feature.mitra.domain.RosterPreviewReply
import com.gotest.app.feature.mitra.domain.RosterResultReply
import com.gotest.app.feature.mitra.domain.RosterUpload
import com.gotest.app.feature.mitra.domain.StudentsPage
import java.io.IOException

/** Doubles of the people repositories for the view model tests: a reply per call, offline otherwise. */
private fun <T> offline(): Result<T> = Result.failure(IOException())

fun refused(
    field: String,
    message: String,
): ApiError = ApiError(422, message, "validation", mapOf(field to listOf(message)))

class StudentsDouble(
    var page: Result<StudentsPage>,
) : MitraStudentsRepository {
    var loads = 0
    var invite: Result<InvitationReply> = offline()
    var remove: Result<ActionReply> = offline()
    var preview: Result<RosterPreviewReply> = offline()
    var logins: Result<PortalFile> = offline()
    var loginCalls = 0

    override suspend fun students(code: String): Result<StudentsPage> {
        loads++
        return page
    }

    override suspend fun inviteStudent(
        code: String,
        name: String,
        contact: String,
    ) = invite

    override suspend fun removeStudent(
        code: String,
        memberId: Long,
    ) = remove

    override suspend fun revokeInvitation(
        code: String,
        invitationId: Long,
    ): Result<ActionReply> = offline()

    override suspend fun refreshInvitation(
        code: String,
        invitationId: Long,
    ): Result<InvitationReply> = offline()

    override suspend fun createJoinCode(
        code: String,
        form: JoinCodeForm,
    ): Result<JoinCodeReply> = offline()

    override suspend fun closeJoinCode(
        code: String,
        joinCodeId: Long,
    ): Result<ActionReply> = offline()

    override suspend fun givePremium(
        code: String,
        memberIds: List<Long>,
    ): Result<PremiumReply> = offline()

    override suspend fun releasePremium(
        code: String,
        memberId: Long,
    ): Result<PremiumReply> = offline()

    override suspend fun previewRoster(
        code: String,
        upload: RosterUpload,
        educationLevel: String?,
    ) = preview

    override suspend fun confirmRoster(
        code: String,
        token: String,
    ): Result<RosterResultReply> = offline()

    override suspend fun rosterLinks(
        code: String,
        token: String,
    ): Result<PortalFile> = offline()

    override suspend fun rosterLogins(
        code: String,
        token: String,
    ): Result<PortalFile> {
        loginCalls++
        return logins
    }
}

class ChildrenDouble : MitraChildrenRepository {
    var add: Result<ChildLoginReply> = offline()

    override suspend fun addChild(
        code: String,
        form: ChildForm,
    ) = add

    override suspend fun updateChild(
        code: String,
        memberId: Long,
        form: ChildForm,
    ): Result<ActionReply> = offline()

    override suspend fun resetPin(
        code: String,
        memberId: Long,
    ): Result<ChildLoginReply> = offline()

    override suspend fun newFamilyCode(code: String): Result<ActionReply> = offline()

    override suspend fun downloadChild(
        code: String,
        memberId: Long,
    ): Result<PortalFile> = offline()

    override suspend fun deleteChild(
        code: String,
        memberId: Long,
        confirmation: String,
    ): Result<ActionReply> = offline()
}

class ClassesDouble(
    var detail: Result<ClassPage>,
) : MitraClassesRepository {
    var list: Result<ClassesPage> = offline()
    var create: Result<CreatedReply> = offline()
    var detailLoads = 0
    var synced: Pair<List<Long>, List<Long>>? = null

    override suspend fun classes(code: String) = list

    override suspend fun classPage(
        code: String,
        classId: Long,
    ): Result<ClassPage> {
        detailLoads++
        return detail
    }

    override suspend fun createClass(
        code: String,
        form: ClassForm,
    ) = create

    override suspend fun updateClass(
        code: String,
        classId: Long,
        form: ClassForm,
    ): Result<ActionReply> = offline()

    override suspend fun syncMembers(
        code: String,
        classId: Long,
        studentIds: List<Long>,
        teacherIds: List<Long>,
    ): Result<ActionReply> {
        synced = studentIds to teacherIds
        return Result.success(ActionReply())
    }

    override suspend fun archiveClass(
        code: String,
        classId: Long,
    ): Result<ActionReply> = offline()

    override suspend fun enableClassCode(
        code: String,
        classId: Long,
    ): Result<ActionReply> = offline()

    override suspend fun disableClassCode(
        code: String,
        classId: Long,
    ): Result<ActionReply> = offline()
}

/** Downloads and uploads are not tried in unit tests (no Android storage). */
object NoFiles : PortalDownloads, PortalUploads {
    override suspend fun save(file: PortalFile): Result<Uri> = offline()

    override suspend fun shareable(file: PortalFile): Result<Uri> = offline()

    override suspend fun read(
        uri: String,
        maxBytes: Long,
    ): Result<RosterUpload> = Result.success(RosterUpload(ByteArray(1), "daftar.csv", "text/csv"))
}
