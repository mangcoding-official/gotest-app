package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.days
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ChildForm
import com.gotest.app.feature.mitra.domain.ChildLogin
import com.gotest.app.feature.mitra.domain.ChildLoginReply
import com.gotest.app.feature.mitra.domain.MitraChildrenRepository
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.PortalStudent
import com.gotest.app.feature.mitra.domain.StudentsPage
import javax.inject.Inject
import javax.inject.Singleton

/** Debug child accounts (debug builds only) of Keluarga Pratama, over [FakeMitraPeopleStore]. */
@Singleton
class FakeMitraChildrenRepository
    @Inject
    constructor(
        private val store: FakeMitraPeopleStore,
    ) : MitraChildrenRepository {
        override suspend fun addChild(
            code: String,
            form: ChildForm,
        ): Result<ChildLoginReply> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            if (!page.canAddChild) return refused("child", NO_CHILDREN)
            if (form.name.isBlank()) return refused("name", "Tulis nama panggilan anak.")
            if (form.educationLevel.isBlank()) return refused("education_level", "Pilih jenjang anak.")
            val id = store.nextId()
            val child =
                PortalStudent(
                    id = id,
                    userId = id + FakeMitraPeopleStore.STUDENT_USER_OFFSET,
                    name = form.name.trim(),
                    joinedAt = days(0),
                    canOpenProgress = true,
                    managed = true,
                    educationLevel = form.educationLevel,
                    examTarget = form.examTarget.ifBlank { null },
                    examDate = form.examDate.ifBlank { null },
                )
            val familyCode = page.familyCode ?: "PRT482"
            store.students[code] = page.copy(students = listOf(child) + page.students, familyCode = familyCode)
            return Result.success(ChildLoginReply(childLogin = login(page, child.name.orEmpty(), familyCode)))
        }

        override suspend fun updateChild(
            code: String,
            memberId: Long,
            form: ChildForm,
        ): Result<ActionReply> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            if (form.name.isBlank()) return refused("name", "Tulis nama panggilan anak.")
            val students =
                page.students.map {
                    if (it.id != memberId) {
                        it
                    } else {
                        it.copy(
                            name = form.name.trim(),
                            educationLevel = form.educationLevel,
                            examTarget = form.examTarget.ifBlank { null },
                            examDate = form.examDate.ifBlank { null },
                        )
                    }
                }
            store.students[code] = page.copy(students = students)
            return Result.success(ActionReply())
        }

        override suspend fun resetPin(
            code: String,
            memberId: Long,
        ): Result<ChildLoginReply> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            val child = page.students.firstOrNull { it.id == memberId && it.managed } ?: return notFound()
            return Result.success(
                ChildLoginReply(childLogin = login(page, child.name.orEmpty(), page.familyCode.orEmpty())),
            )
        }

        override suspend fun newFamilyCode(code: String): Result<ActionReply> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            val familyCode = "KL" + (store.nextId() % CODE_RANGE)
            store.students[code] = page.copy(familyCode = familyCode)
            return Result.success(ActionReply("Kode keluarga baru: $familyCode. Kode yang lama tidak berlaku lagi."))
        }

        override suspend fun downloadChild(
            code: String,
            memberId: Long,
        ): Result<PortalFile> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            val name =
                page.students.firstOrNull { it.id == memberId }?.name
                    ?: page.removedChildren.firstOrNull { it.memberId == memberId }?.name
                    ?: return notFound()
            val data = """{"profil":{"nama":"$name"},"hasil":[]}"""
            return Result.success(PortalFile(data.toByteArray(), "data-anak-${name.lowercase()}.json", MIME_JSON))
        }

        override suspend fun deleteChild(
            code: String,
            memberId: Long,
            confirmation: String,
        ): Result<ActionReply> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            val active = page.students.firstOrNull { it.id == memberId }
            val name =
                active?.name ?: page.removedChildren.firstOrNull { it.memberId == memberId }?.name ?: return notFound()
            if (!confirmation.trim().equals(name.trim(), ignoreCase = true)) {
                return refused("confirmation", "Ketik nama anak persis untuk menghapus datanya.")
            }
            store.students[code] =
                page.copy(
                    students = page.students.filterNot { it.id == memberId },
                    removedChildren = page.removedChildren.filterNot { it.memberId == memberId },
                )
            return Result.success(
                ActionReply(
                    if (active !=
                        null
                    ) {
                        "Data anak dihapus dan kursinya kembali."
                    } else {
                        "Data anak dihapus."
                    },
                ),
            )
        }

        private fun login(
            page: StudentsPage,
            name: String,
            familyCode: String,
        ) = ChildLogin(
            name,
            familyCode,
            (store.nextId() % PIN_RANGE).toString().padStart(PIN_LENGTH, '0'),
            page.childLoginUrl,
        )

        private companion object {
            const val NO_CHILDREN =
                "Akun anak hanya untuk Mitra jenis Keluarga atau Guru. Undang siswa lewat email atau nomor WhatsApp."
            const val CODE_RANGE = 10_000
            const val PIN_RANGE = 1_000_000
            const val PIN_LENGTH = 6
        }
    }
