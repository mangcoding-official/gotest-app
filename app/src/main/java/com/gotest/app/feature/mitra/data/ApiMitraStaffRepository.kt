package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ClassForm
import com.gotest.app.feature.mitra.domain.ClassPage
import com.gotest.app.feature.mitra.domain.ClassesPage
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.InvitationReply
import com.gotest.app.feature.mitra.domain.MitraClassesRepository
import com.gotest.app.feature.mitra.domain.MitraTeachersRepository
import com.gotest.app.feature.mitra.domain.TeacherAccountForm
import com.gotest.app.feature.mitra.domain.TeachersPage
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** Pengajar and Kelas of the portal (API H3) over one Retrofit interface. */
@Singleton
class ApiMitraStaffRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraTeachersRepository,
        MitraClassesRepository {
        private val api = retrofit.create(MitraStaffApi::class.java)

        override suspend fun teachers(code: String): Result<TeachersPage> = apiCall(json) { api.teachers(code) }

        override suspend fun inviteTeacher(
            code: String,
            name: String,
            contact: String,
        ): Result<InvitationReply> = apiCall(json) { api.inviteTeacher(code, inviteBody(name, contact)) }

        override suspend fun createTeacher(
            code: String,
            form: TeacherAccountForm,
        ): Result<CreatedReply> =
            apiCall(json) {
                val body =
                    TeacherAccountBody(form.name.trim(), form.email.trim(), form.password, form.passwordConfirmation)
                api.createTeacher(code, body)
            }

        override suspend fun removeTeacher(
            code: String,
            memberId: Long,
        ): Result<ActionReply> = apiCall(json) { api.removeTeacher(code, memberId) }

        override suspend fun classes(code: String): Result<ClassesPage> = apiCall(json) { api.classes(code) }

        override suspend fun classPage(
            code: String,
            classId: Long,
        ): Result<ClassPage> = apiCall(json) { api.classPage(code, classId) }

        override suspend fun createClass(
            code: String,
            form: ClassForm,
        ): Result<CreatedReply> = apiCall(json) { api.createClass(code, form.body()) }

        override suspend fun updateClass(
            code: String,
            classId: Long,
            form: ClassForm,
        ): Result<ActionReply> = apiCall(json) { api.updateClass(code, classId, form.body()) }

        override suspend fun syncMembers(
            code: String,
            classId: Long,
            studentIds: List<Long>,
            teacherIds: List<Long>,
        ): Result<ActionReply> = apiCall(json) { api.syncMembers(code, classId, MembersBody(studentIds, teacherIds)) }

        override suspend fun archiveClass(
            code: String,
            classId: Long,
        ): Result<ActionReply> = apiCall(json) { api.archiveClass(code, classId) }

        override suspend fun enableClassCode(
            code: String,
            classId: Long,
        ): Result<ActionReply> = apiCall(json) { api.enableCode(code, classId) }

        override suspend fun disableClassCode(
            code: String,
            classId: Long,
        ): Result<ActionReply> = apiCall(json) { api.disableCode(code, classId) }

        /**
         * An emptied Tingkat or Tahun ajaran goes as "" like the web's form (the server turns it into null): the app's
         * Json leaves out a null, and the server changes only the fields it is sent.
         */
        private fun ClassForm.body() =
            ClassBody(
                name = name.trim(),
                gradeLevel = gradeLevel.trim(),
                academicYear = academicYear.trim(),
            )
    }
