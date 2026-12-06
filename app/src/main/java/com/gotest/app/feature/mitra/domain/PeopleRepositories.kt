package com.gotest.app.feature.mitra.domain

/*
 * The people pages of the portal (API H2, H3, T-058 A4-2a). A failure is an ApiError (422 `validation` with
 * `errors`, 403 `forbidden`, 404 `not_found`) or an IOException offline. Debug builds may bind fakes (src/debug);
 * release builds always bind the API.
 */

/** Siswa/Anak: the page, invitations, Keluarkan, event codes, Premium siswa already held, and Unggah Daftar. */
interface MitraStudentsRepository {
    suspend fun students(code: String): Result<StudentsPage>

    suspend fun inviteStudent(
        code: String,
        name: String,
        contact: String,
    ): Result<InvitationReply>

    suspend fun removeStudent(
        code: String,
        memberId: Long,
    ): Result<ActionReply>

    /** A student or teacher invitation. */
    suspend fun revokeInvitation(
        code: String,
        invitationId: Long,
    ): Result<ActionReply>

    suspend fun refreshInvitation(
        code: String,
        invitationId: Long,
    ): Result<InvitationReply>

    suspend fun createJoinCode(
        code: String,
        form: JoinCodeForm,
    ): Result<JoinCodeReply>

    suspend fun closeJoinCode(
        code: String,
        joinCodeId: Long,
    ): Result<ActionReply>

    suspend fun givePremium(
        code: String,
        memberIds: List<Long>,
    ): Result<PremiumReply>

    suspend fun releasePremium(
        code: String,
        memberId: Long,
    ): Result<PremiumReply>

    suspend fun previewRoster(
        code: String,
        upload: RosterUpload,
        educationLevel: String?,
    ): Result<RosterPreviewReply>

    suspend fun confirmRoster(
        code: String,
        token: String,
    ): Result<RosterResultReply>

    /** The CSV of invitation links, again within 30 minutes. */
    suspend fun rosterLinks(
        code: String,
        token: String,
    ): Result<PortalFile>

    /** The children's PINs (.xlsx), once. */
    suspend fun rosterLogins(
        code: String,
        token: String,
    ): Result<PortalFile>
}

/** Akun anak (F5): the pengelola, and a pengajar of a keluarga (K-F5c). */
interface MitraChildrenRepository {
    suspend fun addChild(
        code: String,
        form: ChildForm,
    ): Result<ChildLoginReply>

    suspend fun updateChild(
        code: String,
        memberId: Long,
        form: ChildForm,
    ): Result<ActionReply>

    suspend fun resetPin(
        code: String,
        memberId: Long,
    ): Result<ChildLoginReply>

    suspend fun newFamilyCode(code: String): Result<ActionReply>

    /** The JSON file of the child's data (F5b). */
    suspend fun downloadChild(
        code: String,
        memberId: Long,
    ): Result<PortalFile>

    /** [confirmation] is the child's name, typed. */
    suspend fun deleteChild(
        code: String,
        memberId: Long,
        confirmation: String,
    ): Result<ActionReply>
}

/** Pengajar, the pengelola's only. Its invitations are revoked and renewed through [MitraStudentsRepository]. */
interface MitraTeachersRepository {
    suspend fun teachers(code: String): Result<TeachersPage>

    suspend fun inviteTeacher(
        code: String,
        name: String,
        contact: String,
    ): Result<InvitationReply>

    suspend fun createTeacher(
        code: String,
        form: TeacherAccountForm,
    ): Result<CreatedReply>

    suspend fun removeTeacher(
        code: String,
        memberId: Long,
    ): Result<ActionReply>
}

/** Kelas: read by the pengelola and the class's pengajar, changed by the pengelola. */
interface MitraClassesRepository {
    suspend fun classes(code: String): Result<ClassesPage>

    suspend fun classPage(
        code: String,
        classId: Long,
    ): Result<ClassPage>

    suspend fun createClass(
        code: String,
        form: ClassForm,
    ): Result<CreatedReply>

    suspend fun updateClass(
        code: String,
        classId: Long,
        form: ClassForm,
    ): Result<ActionReply>

    /** Account ids of the students and teachers the class has from now on. */
    suspend fun syncMembers(
        code: String,
        classId: Long,
        studentIds: List<Long>,
        teacherIds: List<Long>,
    ): Result<ActionReply>

    suspend fun archiveClass(
        code: String,
        classId: Long,
    ): Result<ActionReply>

    /** Turns the class code on, or makes a new one. */
    suspend fun enableClassCode(
        code: String,
        classId: Long,
    ): Result<ActionReply>

    suspend fun disableClassCode(
        code: String,
        classId: Long,
    ): Result<ActionReply>
}
