package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.days
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.InvitationLink
import com.gotest.app.feature.mitra.domain.InvitationReply
import com.gotest.app.feature.mitra.domain.JoinCode
import com.gotest.app.feature.mitra.domain.JoinCodeForm
import com.gotest.app.feature.mitra.domain.JoinCodeLink
import com.gotest.app.feature.mitra.domain.JoinCodeReply
import com.gotest.app.feature.mitra.domain.MitraStudentsRepository
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.PortalInvitation
import com.gotest.app.feature.mitra.domain.PremiumReply
import com.gotest.app.feature.mitra.domain.PremiumSeats
import com.gotest.app.feature.mitra.domain.RosterPreview
import com.gotest.app.feature.mitra.domain.RosterPreviewReply
import com.gotest.app.feature.mitra.domain.RosterResult
import com.gotest.app.feature.mitra.domain.RosterResultReply
import com.gotest.app.feature.mitra.domain.RosterRow
import com.gotest.app.feature.mitra.domain.RosterUpload
import com.gotest.app.feature.mitra.domain.StudentSeatPanel
import com.gotest.app.feature.mitra.domain.StudentsPage
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Siswa/Anak (debug builds only), over [FakeMitraPeopleStore]. An invitation to an address without `@` or
 * digits is refused like the server; Unggah Daftar answers a fixed preview whatever the file holds.
 */
@Singleton
class FakeMitraStudentsRepository
    @Inject
    constructor(
        private val store: FakeMitraPeopleStore,
    ) : MitraStudentsRepository {
        private var pinsTaken = false

        override suspend fun students(code: String): Result<StudentsPage> {
            simulateLatency()
            return store.students[code]?.let { Result.success(it) } ?: notFound()
        }

        override suspend fun inviteStudent(
            code: String,
            name: String,
            contact: String,
        ): Result<InvitationReply> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            if (!contact.contains('@') && contact.none(Char::isDigit)) {
                return refused("email", "Tulis email atau nomor WhatsApp, misalnya 0812 3456 7890.")
            }
            val invitation =
                PortalInvitation(store.nextId(), name.ifBlank { null }, contact.trim(), days(INVITATION_DAYS))
            store.students[code] = page.copy(invitations = listOf(invitation) + page.invitations)
            return Result.success(InvitationReply(invitationLink = link(contact.trim(), refreshed = false)))
        }

        override suspend fun removeStudent(
            code: String,
            memberId: Long,
        ): Result<ActionReply> =
            change(code) { page -> page.copy(students = page.students.filterNot { it.id == memberId }) }

        override suspend fun revokeInvitation(
            code: String,
            invitationId: Long,
        ): Result<ActionReply> {
            val teachers = store.teachers[code]
            if (teachers != null && teachers.invitations.any { it.id == invitationId }) {
                store.teachers[code] =
                    teachers.copy(invitations = teachers.invitations.filterNot { it.id == invitationId })
                return Result.success(ActionReply())
            }
            return change(
                code,
            ) { page -> page.copy(invitations = page.invitations.filterNot { it.id == invitationId }) }
        }

        override suspend fun refreshInvitation(
            code: String,
            invitationId: Long,
        ): Result<InvitationReply> {
            simulateLatency()
            val all = store.students[code]?.invitations.orEmpty() + store.teachers[code]?.invitations.orEmpty()
            val invitation = all.firstOrNull { it.id == invitationId } ?: return notFound()
            return Result.success(InvitationReply(invitationLink = link(invitation.email, refreshed = true)))
        }

        override suspend fun createJoinCode(
            code: String,
            form: JoinCodeForm,
        ): Result<JoinCodeReply> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            if (form.label.isBlank()) return refused("label", "Isi nama event.")
            val value = "EV" + store.nextId()
            val url = "https://gotest.id/gabung/$value"
            val joinCode =
                JoinCode(store.nextId(), form.label, value, url, form.seatQuota.toIntOrNull(), 0, days(7), true)
            store.students[code] = page.copy(joinCodes = listOf(joinCode) + page.joinCodes)
            return Result.success(JoinCodeReply(joinCodeLink = JoinCodeLink(form.label, url, value)))
        }

        override suspend fun closeJoinCode(
            code: String,
            joinCodeId: Long,
        ): Result<ActionReply> =
            change(code) { page ->
                page.copy(joinCodes = page.joinCodes.map { if (it.id == joinCodeId) it.copy(open = false) else it })
            }

        override suspend fun givePremium(
            code: String,
            memberIds: List<Long>,
        ): Result<PremiumReply> = premium(code, memberIds, held = true, "Premium diberikan ke ${memberIds.size} siswa.")

        override suspend fun releasePremium(
            code: String,
            memberId: Long,
        ): Result<PremiumReply> {
            val name =
                store.students[code]
                    ?.students
                    ?.firstOrNull { it.id == memberId }
                    ?.name ?: "siswa"
            return premium(code, listOf(memberId), held = false, "Premium $name dilepas.")
        }

        override suspend fun previewRoster(
            code: String,
            upload: RosterUpload,
            educationLevel: String?,
        ): Result<RosterPreviewReply> {
            simulateLatency()
            if (store.students[code] == null) return notFound()
            val rows =
                listOf(
                    RosterRow(2, "Gilang Permana", "gilang@mail.com", "XI IPA 1", RosterRow.OK),
                    RosterRow(3, "Hana Putri", "hana@mail.com", "XI IPA 1", RosterRow.OK),
                    RosterRow(4, "Bagas Saputra", "bagas@mail.com", "XI IPS 2", RosterRow.MEMBER_TO_CLASS),
                    RosterRow(5, "Indra", "indra@", null, "invalid"),
                    RosterRow(6, "Joko", "joko@mail.com", "X 9", "class_missing"),
                )
            pinsTaken = false
            return Result.success(
                RosterPreviewReply(rosterPreview = RosterPreview("token-${store.nextId()}", rows, 93)),
            )
        }

        override suspend fun confirmRoster(
            code: String,
            token: String,
        ): Result<RosterResultReply> {
            simulateLatency()
            val result =
                RosterResult(
                    created = 2,
                    toClass = 1,
                    skippedReasons = emptyList(),
                    downloadUrl = "/api/v1/mitra/$code/siswa/unggah/$token/tautan",
                )
            return Result.success(RosterResultReply(rosterResult = result))
        }

        override suspend fun rosterLinks(
            code: String,
            token: String,
        ): Result<PortalFile> {
            simulateLatency()
            val csv =
                "Nama,Email,Kelas,Tautan undangan\n" +
                    "Gilang Permana,gilang@mail.com,XI IPA 1,https://gotest.id/undangan/x\n"
            return Result.success(PortalFile(csv.toByteArray(), "tautan-undangan-$code.csv", MIME_CSV))
        }

        override suspend fun rosterLogins(
            code: String,
            token: String,
        ): Result<PortalFile> {
            simulateLatency()
            if (pinsTaken) return notFound()
            pinsTaken = true
            return Result.success(PortalFile(ByteArray(0), "pin-akun-anak.xlsx", MIME_XLSX))
        }

        private suspend fun change(
            code: String,
            update: (StudentsPage) -> StudentsPage,
        ): Result<ActionReply> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            store.students[code] = update(page)
            return Result.success(ActionReply())
        }

        private suspend fun premium(
            code: String,
            memberIds: List<Long>,
            held: Boolean,
            message: String,
        ): Result<PremiumReply> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            val students = page.students.map { if (it.id in memberIds) it.copy(premium = held) else it }
            val seats = PremiumSeats(page.premium?.seats ?: 0, students.count { it.premium })
            store.students[code] = page.copy(students = students, seatPanel = StudentSeatPanel(seats))
            return Result.success(PremiumReply(message, seats))
        }

        private fun link(
            contact: String,
            refreshed: Boolean,
        ) = InvitationLink(
            email = contact,
            url = "https://gotest.id/undangan/${store.nextId()}",
            expiresDays = INVITATION_DAYS.toInt(),
            whatsapp = !contact.contains('@'),
            refreshed = refreshed,
        )

        private companion object {
            const val INVITATION_DAYS = 7L
        }
    }
