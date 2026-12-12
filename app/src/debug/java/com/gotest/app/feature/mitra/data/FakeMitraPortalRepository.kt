package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.CommunityNews
import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.MitraPortalRepository
import com.gotest.app.feature.mitra.domain.PortalSeats
import com.gotest.app.feature.mitra.domain.PortalSubscription
import com.gotest.app.feature.mitra.domain.PortalTeachers
import com.gotest.app.feature.mitra.domain.UpcomingSession
import com.gotest.app.feature.ruang.domain.MitraRef
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug data for the portal Beranda (debug builds only). The account is pengelola of SMA Nusantara (`SMANUS`, seats
 * nearly full, two steps left) and pengajar of Bimbel Prestasi (`BIMPRES`, no class yet); both are in
 * FakeRuangRepository's Mitra list, with Keluarga Pratama (`KELPRA`) for the keluarga's words and child accounts.
 * Any other code answers 404 like the server.
 */
@Singleton
class FakeMitraPortalRepository
    @Inject
    constructor() : MitraPortalRepository {
        override suspend fun dashboard(code: String): Result<MitraPortalPage> {
            simulateLatency()
            return when (code) {
                MANAGER_CODE -> Result.success(managerPage())
                TEACHER_CODE -> Result.success(teacherPage())
                FAMILY_CODE -> Result.success(familyPage())
                else -> Result.failure(ApiError(NOT_FOUND, "Halaman tidak ditemukan.", "not_found"))
            }
        }

        private fun managerPage() =
            MitraPortalPage(
                organization = MitraRef(name = "SMA Nusantara", code = MANAGER_CODE),
                role = "pengelola",
                communityNews =
                    listOf(
                        CommunityNews(
                            id = 41,
                            name = "Latihan Trigonometri Dasar",
                            mode = "practice",
                            packageId = 812,
                            approved = true,
                        ),
                        CommunityNews(
                            id = 42,
                            name = "Try Out Kimia Kelas 11",
                            mode = "tryout",
                            approved = false,
                            reason = "Dua soal belum punya pembahasan",
                        ),
                    ),
                seats =
                    PortalSeats(
                        limit = 100,
                        entryLimit = 110,
                        planSeats = 100,
                        active = 88,
                        pending = 4,
                        state = PortalSeats.STATE_NEAR,
                        message = "Kuota siswa hampir penuh: 92 dari 100.",
                        used = 88,
                    ),
                teachers = PortalTeachers(used = 3, pending = 1, limit = 5),
                subscription = PortalSubscription(planName = "Paket Sekolah 100", endsAt = days(200)),
                planActive = true,
                classesCount = 4,
                studentsCount = 88,
                activeStudents = 61,
                upcomingSessions =
                    listOf(
                        UpcomingSession(501, "Try Out UTBK Gelombang 2", state = "running", startsAt = days(-1)),
                        UpcomingSession(502, "Try Out TKA Matematika", state = "scheduled", startsAt = days(3)),
                    ),
                bankQuestionsCount = 0,
                publishedPracticeCount = 0,
            )

        private fun teacherPage() =
            MitraPortalPage(
                organization = MitraRef(name = "Bimbel Prestasi", code = TEACHER_CODE),
                role = "pengajar",
                seats = PortalSeats(limit = 50, entryLimit = 55, planSeats = 50, active = 20, pending = 0),
                planActive = true,
                classesCount = 0,
                studentsCount = 0,
                activeStudents = 0,
                bankQuestionsCount = 6,
                publishedPracticeCount = 0,
            )

        private fun familyPage() =
            MitraPortalPage(
                organization = MitraRef(name = "Keluarga Pratama", code = FAMILY_CODE),
                role = "pengelola",
                seats = PortalSeats(limit = 5, entryLimit = 5, planSeats = 5, active = 4, pending = 0, used = 4),
                teachers = PortalTeachers(used = 0, pending = 0, limit = 1),
                subscription = PortalSubscription(planName = "Paket Keluarga", endsAt = days(300)),
                planActive = true,
                studentsCount = 4,
                activeStudents = 3,
                publishedPracticeCount = 1,
                children = fakeFamilyChildren(),
            )

        private fun days(count: Long): String = Instant.now().plus(count, ChronoUnit.DAYS).toString()

        companion object {
            const val MANAGER_CODE = "SMANUS"
            const val TEACHER_CODE = "BIMPRES"
            const val FAMILY_CODE = "KELPRA"
            private const val NOT_FOUND = 404
        }
    }
