package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.days
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ClassCode
import com.gotest.app.feature.mitra.domain.ClassDetail
import com.gotest.app.feature.mitra.domain.ClassForm
import com.gotest.app.feature.mitra.domain.ClassPage
import com.gotest.app.feature.mitra.domain.ClassRow
import com.gotest.app.feature.mitra.domain.ClassesPage
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.InvitationLink
import com.gotest.app.feature.mitra.domain.InvitationReply
import com.gotest.app.feature.mitra.domain.MitraClassesRepository
import com.gotest.app.feature.mitra.domain.MitraTeachersRepository
import com.gotest.app.feature.mitra.domain.PortalInvitation
import com.gotest.app.feature.mitra.domain.PortalTeacher
import com.gotest.app.feature.mitra.domain.TeacherAccountForm
import com.gotest.app.feature.mitra.domain.TeachersPage
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Pengajar and Kelas (debug builds only), over [FakeMitraPeopleStore]: SMA Nusantara for the pengelola, and
 * Bimbel Prestasi where this pengajar has no class.
 */
@Singleton
class FakeMitraStaffRepository
    @Inject
    constructor(
        private val store: FakeMitraPeopleStore,
    ) : MitraTeachersRepository,
        MitraClassesRepository {
        override suspend fun teachers(code: String): Result<TeachersPage> {
            simulateLatency()
            return store.teachers[code]?.let { Result.success(it) } ?: notFound()
        }

        override suspend fun inviteTeacher(
            code: String,
            name: String,
            contact: String,
        ): Result<InvitationReply> {
            simulateLatency()
            val page = store.teachers[code] ?: return notFound()
            if (page.full) return refused("email", "Batas pengajar paket sudah tercapai.")
            val invitation =
                PortalInvitation(store.nextId(), name.ifBlank { null }, contact.trim(), days(INVITATION_DAYS))
            store.teachers[code] =
                page.copy(
                    invitations = listOf(invitation) + page.invitations,
                    teachers = page.teachers.copy(pending = page.teachers.pending + 1),
                )
            val link =
                InvitationLink(contact.trim(), "https://gotest.id/undangan/${invitation.id}", INVITATION_DAYS.toInt())
            return Result.success(InvitationReply(invitationLink = link))
        }

        override suspend fun createTeacher(
            code: String,
            form: TeacherAccountForm,
        ): Result<CreatedReply> {
            simulateLatency()
            val page = store.teachers[code] ?: return notFound()
            if (form.password != form.passwordConfirmation) {
                return refused("password", "Konfirmasi kata sandi tidak cocok.")
            }
            val teacher = PortalTeacher(store.nextId(), form.name, form.email, days(0))
            store.teachers[code] =
                page.copy(
                    members = listOf(teacher) + page.members,
                    teachers = page.teachers.copy(used = page.teachers.used + 1),
                )
            return Result.success(CreatedReply(id = teacher.id))
        }

        override suspend fun removeTeacher(
            code: String,
            memberId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val page = store.teachers[code] ?: return notFound()
            store.teachers[code] =
                page.copy(
                    members = page.members.filterNot { it.id == memberId },
                    teachers = page.teachers.copy(used = (page.teachers.used - 1).coerceAtLeast(0)),
                )
            return Result.success(ActionReply())
        }

        override suspend fun classes(code: String): Result<ClassesPage> {
            simulateLatency()
            val classes = store.classes[code] ?: return notFound()
            val teachers = store.teacherPeople(code)
            val rows =
                classes.sortedBy { it.name }.map { item ->
                    val names = teachers.filter { it.id in item.teacherIds }.map { it.name }
                    ClassRow(item.id, item.name, item.gradeLevel, item.academicYear, item.studentIds.size, names)
                }
            return Result.success(ClassesPage(store.organization(code), manages(code), rows))
        }

        override suspend fun classPage(
            code: String,
            classId: Long,
        ): Result<ClassPage> {
            simulateLatency()
            val item = store.classes[code]?.firstOrNull { it.id == classId } ?: return notFound()
            val manager = manages(code)
            val classCode = store.classCodes[classId]
            val people = store.people(code)
            val teachers = store.teacherPeople(code)
            return Result.success(
                ClassPage(
                    organization = store.organization(code),
                    canManage = manager,
                    organizationClass = item,
                    classCode = classCodeOf(code, classCode, manager),
                    students = if (manager) people else people.filter { it.id in item.studentIds },
                    teachers = if (manager) teachers else teachers.filter { it.id in item.teacherIds },
                ),
            )
        }

        override suspend fun createClass(
            code: String,
            form: ClassForm,
        ): Result<CreatedReply> {
            simulateLatency()
            val classes = store.classes[code] ?: return notFound()
            refusal(classes, form, null)?.let { return refused("name", it) }
            val item =
                ClassDetail(
                    store.nextId(),
                    form.name.trim(),
                    form.gradeLevel.ifBlank { null },
                    form.academicYear.ifBlank { null },
                )
            classes += item
            return Result.success(CreatedReply(id = item.id))
        }

        override suspend fun updateClass(
            code: String,
            classId: Long,
            form: ClassForm,
        ): Result<ActionReply> {
            simulateLatency()
            val classes = store.classes[code] ?: return notFound()
            refusal(classes, form, classId)?.let { return refused("name", it) }
            return replace(code, classId) {
                it.copy(
                    name = form.name.trim(),
                    gradeLevel =
                        form.gradeLevel.ifBlank {
                            null
                        },
                    academicYear = form.academicYear.ifBlank { null },
                )
            }
        }

        override suspend fun syncMembers(
            code: String,
            classId: Long,
            studentIds: List<Long>,
            teacherIds: List<Long>,
        ): Result<ActionReply> {
            simulateLatency()
            return replace(code, classId) { it.copy(studentIds = studentIds, teacherIds = teacherIds) }
        }

        override suspend fun archiveClass(
            code: String,
            classId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val removed = store.classes[code]?.removeAll { it.id == classId } == true
            return if (removed) Result.success(ActionReply()) else notFound()
        }

        override suspend fun enableClassCode(
            code: String,
            classId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            store.classCodes[classId] = "K" + (store.nextId() % CODE_RANGE)
            return Result.success(ActionReply())
        }

        override suspend fun disableClassCode(
            code: String,
            classId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            store.classCodes.remove(classId)
            return Result.success(ActionReply())
        }

        private fun manages(code: String) = code != FakeMitraPortalRepository.TEACHER_CODE

        /** A keluarga has no class codes (DEC-147). */
        private fun classCodeOf(
            code: String,
            value: String?,
            manager: Boolean,
        ): ClassCode? =
            if (code == FakeMitraPortalRepository.FAMILY_CODE) {
                null
            } else {
                ClassCode(value, value?.let { "https://gotest.id/gabung/$it" }, days(-3), manager)
            }

        private fun refusal(
            classes: List<ClassDetail>,
            form: ClassForm,
            ignore: Long?,
        ): String? =
            when {
                form.name.isBlank() -> "Isi nama kelas."

                classes.any {
                    it.id != ignore && it.name.equals(form.name.trim(), ignoreCase = true)
                } -> "Nama kelas ini sudah dipakai."

                else -> null
            }

        private fun replace(
            code: String,
            classId: Long,
            update: (ClassDetail) -> ClassDetail,
        ): Result<ActionReply> {
            val classes = store.classes[code] ?: return notFound()
            val index = classes.indexOfFirst { it.id == classId }
            if (index < 0) return notFound()
            classes[index] = update(classes[index])
            return Result.success(ActionReply())
        }

        private companion object {
            const val INVITATION_DAYS = 7L
            const val CODE_RANGE = 100_000
        }
    }
