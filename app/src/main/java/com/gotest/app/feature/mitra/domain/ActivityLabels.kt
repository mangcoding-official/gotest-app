package com.gotest.app.feature.mitra.domain

/**
 * What a Catatan Aktivitas row says (web Mitra/Activity `describe`): a wording for the action on that kind of thing
 * when there is one, else the action and the thing ("Membuat Try Out"), else the action's raw name like the web.
 * [student] and [teacher] are the Mitra's words in lower case ("anak", "orang tua dan tutor" for a keluarga).
 */
object ActivityLabels {
    fun describe(
        entry: ActivityEntry,
        student: String,
        teacher: String,
    ): String {
        special(student, teacher)["${entry.action}:${entry.subjectType}"]?.let { return it }
        val action = ACTIONS[entry.action] ?: entry.action
        val type = entry.subjectType?.let { TYPES[it] ?: "" }.orEmpty()
        return "$action $type".trim()
    }

    /** The role as the portal names it: Pengelola, or the Mitra's words for a teacher and a student. */
    fun roleLabel(
        role: String,
        studentCap: String,
        teacherCap: String,
    ): String =
        when (role) {
            "pengelola" -> "Pengelola"
            "pengajar" -> teacherCap
            else -> studentCap
        }

    private val ACTIONS =
        mapOf(
            "created" to "Membuat",
            "updated" to "Mengubah",
            "archived" to "Mengarsipkan",
            "cancelled" to "Membatalkan",
            "closed" to "Mengakhiri",
            "invited" to "Mengundang",
            "removed" to "Mengeluarkan",
            "joined" to "Bergabung",
            "child_added" to "Menambah akun anak",
            "child_updated" to "Mengubah data anak",
            "child_pin_reset" to "Mengatur ulang PIN anak",
            "child_deleted" to "Menghapus data anak",
            "family_code_regenerated" to "Membuat kode keluarga baru",
            "deleted" to "Menghapus",
        )

    private val TYPES =
        mapOf(
            "ExamSession" to "Try Out",
            "ExamPackage" to "latihan",
            "Assessment" to "Ujian",
            "AssessmentSchedule" to "jadwal Ujian",
            "AssessmentAttempt" to "pengerjaan Ujian",
            "AssessmentQuestion" to "soal Ujian",
            "StudyPlan" to "rencana belajar",
            "StudyTask" to "tugas rencana belajar",
            "OrganizationClass" to "kelas",
            "OrganizationJoinCode" to "kode event",
            "OrganizationInvitation" to "",
            "OrganizationMember" to "",
            "Organization" to "",
        )

    private fun special(
        student: String,
        teacher: String,
    ): Map<String, String> =
        mapOf(
            "created:Organization" to "Mendaftarkan Mitra",
            "community_shared:ExamPackage" to "Mengirim paket untuk diperiksa Komunitas",
            "community_withdrawn:ExamPackage" to "Menarik paket dari Komunitas",
            "community_approved:ExamPackage" to "Meloloskan paket ke Komunitas",
            "community_rejected:ExamPackage" to "Menolak paket Komunitas",
            "created:OrganizationMember" to "Membuat akun $teacher",
            "joined:OrganizationMember" to "Bergabung ke Mitra",
            "joined:OrganizationClass" to "Bergabung ke kelas lewat kode",
            "class_code_enabled:OrganizationClass" to "Menyalakan kode kelas",
            "class_code_regenerated:OrganizationClass" to "Membuat kode kelas baru",
            "class_code_disabled:OrganizationClass" to "Mematikan kode kelas",
            "left:OrganizationMember" to "Keluar karena akunnya dihapus",
            "updated:OrganizationClass" to "Mengubah anggota kelas",
            "revoked:OrganizationInvitation" to "Membatalkan undangan",
            "updated:AssessmentAttempt" to "Mengoreksi poin jawaban Ujian",
            "updated:AssessmentQuestion" to "Memperbaiki kunci soal Ujian",
            "results_released:AssessmentSchedule" to "Menampilkan nilai Ujian ke $student",
            "copied:StudyPlan" to "Menyalin rencana belajar ke $student lain",
            "unarchived:StudyPlan" to "Membuka arsip rencana belajar",
            "primary_plan_changed:OrganizationMember" to "Mengganti rencana utama $student",
            "key_fixed:StudyTask" to "Memperbaiki kunci kuis",
            "record_saved:StudyTask" to "Mencatat nilai tugas luar $student",
            "record_deleted:StudyTask" to "Menghapus catatan tugas luar $student",
        )
}
