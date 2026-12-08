package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/*
 * Pengajar and Kelas of the portal (API H3, T-058 A4-2a): the web's Mitra/Teachers (TeacherPortal::page) and
 * Mitra/Classes/Index and Show (ClassPortal::index, show) props, camelCase like the web.
 */

@Serializable
data class TeachersPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("inviteByPhone") val inviteByPhone: Boolean = false,
    /** Teachers against the plan's teacher limit; a null limit means no limit. */
    @SerialName("teachers") val teachers: PortalTeachers = PortalTeachers(),
    @SerialName("members") val members: List<PortalTeacher> = emptyList(),
    @SerialName("invitations") val invitations: List<PortalInvitation> = emptyList(),
    /**
     * `planActive` of the portal's Beranda (the Pengajar page does not send it); true when it could not be read, so
     * the server's refusal still speaks (review T-15).
     */
    @Transient val planActive: Boolean = true,
) {
    val full: Boolean
        get() = teachers.limit?.let { teachers.used + teachers.pending >= it } == true
}

@Serializable
data class PortalTeacher(
    /** The membership id: Keluarkan goes by it. */
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String? = null,
    @SerialName("email") val email: String? = null,
    @SerialName("joinedAt") val joinedAt: String? = null,
    @SerialName("classesCount") val classesCount: Int = 0,
)

@Serializable
data class ClassesPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("canManage") val canManage: Boolean = false,
    @SerialName("classes") val classes: List<ClassRow> = emptyList(),
)

@Serializable
data class ClassRow(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("gradeLevel") val gradeLevel: String? = null,
    @SerialName("academicYear") val academicYear: String? = null,
    @SerialName("studentsCount") val studentsCount: Int = 0,
    @SerialName("teachers") val teachers: List<String> = emptyList(),
)

@Serializable
data class ClassPage(
    @SerialName("organization") val organization: MitraRef,
    /** The pengelola picks the members; a pengajar of the class reads it. */
    @SerialName("canManage") val canManage: Boolean = false,
    @SerialName("organizationClass") val organizationClass: ClassDetail,
    /** Null in a keluarga, which has no class codes (DEC-147). */
    @SerialName("classCode") val classCode: ClassCode? = null,
    /** The whole Mitra for the pengelola; the class's own for a pengajar. */
    @SerialName("students") val students: List<ClassPerson> = emptyList(),
    @SerialName("teachers") val teachers: List<ClassPerson> = emptyList(),
)

@Serializable
data class ClassDetail(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("gradeLevel") val gradeLevel: String? = null,
    @SerialName("academicYear") val academicYear: String? = null,
    /** Account ids, the same ids `PUT anggota` takes. */
    @SerialName("studentIds") val studentIds: List<Long> = emptyList(),
    @SerialName("teacherIds") val teacherIds: List<Long> = emptyList(),
)

/** The fixed class code (T-008): `code` and `url` are null while it is off; only the pengelola changes it. */
@Serializable
data class ClassCode(
    @SerialName("code") val code: String? = null,
    @SerialName("url") val url: String? = null,
    @SerialName("updatedAt") val updatedAt: String? = null,
    @SerialName("canManage") val canManage: Boolean = false,
)

/** A student or teacher of the Mitra; [id] is the account id. */
@Serializable
data class ClassPerson(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String = "",
    @SerialName("email") val email: String = "",
    @SerialName("premium") val premium: Boolean = false,
)

/** Buat Kelas and Ubah Kelas. */
data class ClassForm(
    val name: String = "",
    val gradeLevel: String = "",
    val academicYear: String = "",
)

/** Buat akun pengajar: the pengelola types the password and hands it over; the server never sends it back. */
data class TeacherAccountForm(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val passwordConfirmation: String = "",
)

/** Tambah anak and Ubah: the same four fields. */
data class ChildForm(
    val name: String = "",
    /** The API code (`sd`, `smp`, `sma`, `kuliah`, `umum`), or empty before one is picked. */
    val educationLevel: String = "",
    val examTarget: String = "",
    /** `Y-m-d`, or empty. */
    val examDate: String = "",
)

/** Buat Kode Event; [expiresOn] is the WIB date `Y-m-d`. */
data class JoinCodeForm(
    val label: String = "",
    val seatQuota: String = "",
    val expiresOn: String = "",
)
