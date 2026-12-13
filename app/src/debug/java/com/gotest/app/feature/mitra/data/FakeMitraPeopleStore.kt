package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.ChildReplacements
import com.gotest.app.feature.mitra.domain.ChildStats
import com.gotest.app.feature.mitra.domain.ClassDetail
import com.gotest.app.feature.mitra.domain.ClassPerson
import com.gotest.app.feature.mitra.domain.JoinCode
import com.gotest.app.feature.mitra.domain.PortalInvitation
import com.gotest.app.feature.mitra.domain.PortalStudent
import com.gotest.app.feature.mitra.domain.PortalTeacher
import com.gotest.app.feature.mitra.domain.PortalTeachers
import com.gotest.app.feature.mitra.domain.PremiumSeats
import com.gotest.app.feature.mitra.domain.RemovedChild
import com.gotest.app.feature.mitra.domain.StudentSeatPanel
import com.gotest.app.feature.mitra.domain.StudentSeats
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.domain.TeachersPage
import com.gotest.app.feature.ruang.domain.MitraRef
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug data of the portal's people pages (debug builds only), shared by the fake repositories so a change on one
 * page shows on the others. SMA Nusantara (`SMANUS`, sekolah, pengelola), Keluarga Pratama (`KELPRA`, keluarga,
 * pengelola), and Bimbel Prestasi (`BIMPRES`, pengajar without a class) as in FakeRuangRepository.
 */
@Singleton
class FakeMitraPeopleStore
    @Inject
    constructor() {
        val students: MutableMap<String, StudentsPage> =
            mutableMapOf(
                FakeMitraPortalRepository.MANAGER_CODE to schoolStudents(),
                FakeMitraPortalRepository.FAMILY_CODE to familyStudents(),
            )
        val teachers: MutableMap<String, TeachersPage> =
            mutableMapOf(FakeMitraPortalRepository.MANAGER_CODE to schoolTeachers())

        /** Classes per Mitra code; Keluarga has none, Bimbel Prestasi none for this pengajar. */
        val classes: MutableMap<String, MutableList<ClassDetail>> =
            mutableMapOf(
                FakeMitraPortalRepository.MANAGER_CODE to schoolClasses().toMutableList(),
                FakeMitraPortalRepository.TEACHER_CODE to mutableListOf(),
                FakeMitraPortalRepository.FAMILY_CODE to mutableListOf(),
            )

        /** Class codes per class id; a class without one has its code off. */
        val classCodes: MutableMap<Long, String> = mutableMapOf(CLASS_A to "XIPA1K")

        private var lastId = 9_000L

        fun nextId(): Long = ++lastId

        /** The Mitra's students as class pickers list them (account ids). */
        fun people(code: String): List<ClassPerson> =
            students[code]?.students.orEmpty().map {
                ClassPerson(it.userId, it.name.orEmpty(), it.email.orEmpty(), it.premium)
            }

        fun teacherPeople(code: String): List<ClassPerson> =
            teachers[code]?.members.orEmpty().map {
                ClassPerson(it.id + TEACHER_USER_OFFSET, it.name.orEmpty(), it.email.orEmpty())
            }

        fun organization(code: String): MitraRef =
            when (code) {
                FakeMitraPortalRepository.MANAGER_CODE -> MitraRef("SMA Nusantara", code)
                FakeMitraPortalRepository.FAMILY_CODE -> MitraRef("Keluarga Pratama", code)
                else -> MitraRef("Bimbel Prestasi", code)
            }

        private fun schoolStudents() =
            StudentsPage(
                organization = organization(FakeMitraPortalRepository.MANAGER_CODE),
                canManageStudents = true,
                inviteByPhone = true,
                seats = StudentSeats(used = 5, pending = 2, limit = 100, entryLimit = 110),
                seatPanel = StudentSeatPanel(PremiumSeats(seats = 3, used = 1)),
                rosterClasses = true,
                students =
                    listOf(
                        student(101, "Alya Rahmawati", "alya@mail.com", premium = true),
                        student(102, "Bagas Saputra", "bagas@mail.com"),
                        student(103, "Citra Lestari", "0812 3456 7890"),
                        student(104, "Dimas Pratama", "dimas@mail.com"),
                        student(105, "Eka Wulandari", "eka@mail.com"),
                    ),
                joinCodes =
                    listOf(
                        JoinCode(
                            31,
                            "Try Out Bersama OSIS",
                            "OSIS26",
                            "https://gotest.id/gabung/OSIS26",
                            40,
                            12,
                            days(9),
                            true,
                        ),
                        JoinCode(
                            30,
                            "Pekan Literasi",
                            "LITR26",
                            "https://gotest.id/gabung/LITR26",
                            null,
                            25,
                            days(-20),
                        ),
                    ),
                invitations =
                    listOf(
                        PortalInvitation(71, "Fajar Nugroho", "fajar@mail.com", days(5)),
                        PortalInvitation(
                            72,
                            null,
                            "0813 1111 2222",
                            days(6),
                            delivery = PortalInvitation.DELIVERY_FAILED,
                        ),
                    ),
            )

        private fun familyStudents() =
            StudentsPage(
                organization = organization(FakeMitraPortalRepository.FAMILY_CODE),
                canManageStudents = true,
                seats = StudentSeats(used = 4, pending = 0, limit = 5, entryLimit = 5),
                canAddChild = true,
                familyCode = "PRT482",
                childLoginUrl = "https://gotest.id/masuk-anak",
                replacements = ChildReplacements(used = 1, limit = 2),
                removedChildren = listOf(RemovedChild(209, "Rafi", days(-40), canDownload = true, canDelete = true)),
                students =
                    listOf(
                        student(201, "Budi", null, managed = true, level = "smp", target = "TKA SMP 2027"),
                        student(202, "Sari", null, managed = true, level = "sd"),
                        student(203, "Rani", null, managed = true, level = "sma"),
                        student(204, "Tono", null, managed = true, level = "sd"),
                    ).map { it.copy(stats = familyStats(it.userId)) },
            )

        /** The kabar of the Anak page, the same numbers as the Beranda cards (fakeFamilyChildren). */
        private fun familyStats(userId: Long): ChildStats? =
            fakeFamilyChildren().firstOrNull { it.userId == userId }?.let { child ->
                ChildStats(child.activeDays7 ?: 0, child.lastAttempt, child.weakestSubject, child.strongestSubject)
            }

        private fun schoolTeachers() =
            TeachersPage(
                organization = organization(FakeMitraPortalRepository.MANAGER_CODE),
                inviteByPhone = true,
                teachers = PortalTeachers(used = 3, pending = 1, limit = 5),
                members =
                    listOf(
                        PortalTeacher(51, "Ibu Ratna Dewi", "ratna@smanus.sch.id", days(-120), classesCount = 2),
                        PortalTeacher(52, "Pak Hendra Wijaya", "hendra@smanus.sch.id", days(-90), classesCount = 1),
                        PortalTeacher(53, "Ibu Maya Sari", "maya@smanus.sch.id", days(-10)),
                    ),
                invitations = listOf(PortalInvitation(81, "Pak Yusuf", "yusuf@smanus.sch.id", days(3))),
            )

        private fun schoolClasses() =
            listOf(
                ClassDetail(CLASS_A, "XI IPA 1", "XI", "2026/2027", listOf(1101, 1102, 1103), listOf(1051, 1052)),
                ClassDetail(CLASS_B, "XI IPS 2", "XI", "2026/2027", listOf(1104), listOf(1051)),
                ClassDetail(CLASS_C, "XII IPA 1", "XII", "2026/2027", emptyList(), emptyList()),
            )

        @Suppress("LongParameterList")
        private fun student(
            id: Long,
            name: String,
            contact: String?,
            premium: Boolean = false,
            managed: Boolean = false,
            level: String? = null,
            target: String? = null,
        ) = PortalStudent(
            id = id,
            userId = id + STUDENT_USER_OFFSET,
            name = name,
            email = contact,
            joinedAt = days(-id % 30),
            canOpenProgress = true,
            managed = managed,
            educationLevel = level,
            examTarget = target,
            premium = premium,
        )

        companion object {
            const val CLASS_A = 61L
            const val CLASS_B = 62L
            const val CLASS_C = 63L

            /** A student's account id is its membership id plus this; a teacher's likewise. */
            const val STUDENT_USER_OFFSET = 1_000L
            const val TEACHER_USER_OFFSET = 1_000L
            private const val NOT_FOUND = 404
            private const val UNPROCESSABLE = 422

            fun days(count: Long): String = Instant.now().plus(count, ChronoUnit.DAYS).toString()

            fun <T> notFound(): Result<T> = Result.failure(ApiError(NOT_FOUND, "Halaman tidak ditemukan.", "not_found"))

            fun <T> refused(
                field: String,
                message: String,
            ): Result<T> =
                Result.failure(ApiError(UNPROCESSABLE, message, "validation", mapOf(field to listOf(message))))
        }
    }
