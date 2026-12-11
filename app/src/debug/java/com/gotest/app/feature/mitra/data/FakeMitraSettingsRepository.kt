package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.days
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ActivityEntries
import com.gotest.app.feature.mitra.domain.ActivityEntry
import com.gotest.app.feature.mitra.domain.ActivityPage
import com.gotest.app.feature.mitra.domain.GuidePage
import com.gotest.app.feature.mitra.domain.GuidePlan
import com.gotest.app.feature.mitra.domain.MitraSettingsRepository
import com.gotest.app.feature.mitra.domain.PartnerRegistry
import com.gotest.app.feature.mitra.domain.PlanFeatureNames
import com.gotest.app.feature.mitra.domain.PlanHistory
import com.gotest.app.feature.mitra.domain.PlanOption
import com.gotest.app.feature.mitra.domain.PlanRequest
import com.gotest.app.feature.mitra.domain.PortalManager
import com.gotest.app.feature.mitra.domain.PortalTeachers
import com.gotest.app.feature.mitra.domain.PremiumSeats
import com.gotest.app.feature.mitra.domain.RegistryReply
import com.gotest.app.feature.mitra.domain.SettingsPage
import com.gotest.app.feature.mitra.domain.SettingsSeatPanel
import com.gotest.app.feature.mitra.domain.SettingsSubscription
import com.gotest.app.feature.mitra.domain.StudentSeats
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Pengaturan, Catatan Aktivitas, and Panduan (debug builds only): SMA Nusantara with a running plan and 120
 * activity rows, Keluarga Pratama on Gratis Keluarga, and Bimbel Prestasi, where this account is a pengajar (Panduan
 * only, like the server).
 */
@Singleton
class FakeMitraSettingsRepository
    @Inject
    constructor(
        private val store: FakeMitraPeopleStore,
    ) : MitraSettingsRepository {
        private var npsn: String? = null
        private val requested = mutableSetOf<String>()

        override suspend fun settings(code: String): Result<SettingsPage> {
            simulateLatency()
            return when (code) {
                FakeMitraPortalRepository.MANAGER_CODE -> Result.success(school())
                FakeMitraPortalRepository.FAMILY_CODE -> Result.success(family())
                else -> notFound()
            }
        }

        override suspend fun updateRegistry(
            code: String,
            field: String,
            value: String,
        ): Result<RegistryReply> {
            simulateLatency()
            if (code != FakeMitraPortalRepository.MANAGER_CODE) return notFound()
            if (value.length != NPSN_DIGITS) return refused(field, "NPSN terdiri dari 8 angka.")
            npsn = value
            return Result.success(RegistryReply(registry = registry()))
        }

        override suspend fun requestPlan(
            code: String,
            planId: Long,
            note: String,
        ): Result<ActionReply> {
            simulateLatency()
            if (code in requested) {
                return refused(
                    "plan_id",
                    "Pengajuan paket ${store.organization(code).name} masih diproses tim Gotest. Tunggu kabar dari " +
                        "tim, atau balas lewat halaman Bantuan.",
                )
            }
            requested += code
            return Result.success(ActionReply())
        }

        override suspend fun activity(
            code: String,
            page: Int,
        ): Result<ActivityPage> {
            simulateLatency()
            if (code != FakeMitraPortalRepository.MANAGER_CODE) return notFound()
            val rows = (ACTIVITY_ROWS downTo 1).map(::entry)
            val last = (rows.size + PER_PAGE - 1) / PER_PAGE
            val data = rows.drop((page - 1) * PER_PAGE).take(PER_PAGE)
            return Result.success(ActivityPage(store.organization(code), ActivityEntries(data, page, last, rows.size)))
        }

        override suspend fun guide(code: String): Result<GuidePage> {
            simulateLatency()
            val organization = store.organization(code)
            return Result.success(
                when (code) {
                    FakeMitraPortalRepository.MANAGER_CODE -> {
                        GuidePage(
                            organization.copy(type = "sekolah"),
                            plan = GuidePlan("Sekolah 100", 100, 5, days(120)),
                            seats = StudentSeats(used = 5, pending = 2, limit = 100),
                        )
                    }

                    FakeMitraPortalRepository.FAMILY_CODE -> {
                        GuidePage(
                            organization.copy(type = "keluarga"),
                            plan = GuidePlan("Gratis Keluarga", 3, 1, days(365)),
                        )
                    }

                    else -> {
                        GuidePage(
                            organization.copy(type = "bimbel"),
                            role = "pengajar",
                            seats = StudentSeats(used = 12, limit = 50),
                        )
                    }
                },
            )
        }

        private fun school() =
            SettingsPage(
                organization = store.organization(FakeMitraPortalRepository.MANAGER_CODE),
                typeLabel = "Sekolah",
                registry = registry(),
                subscription = SettingsSubscription("Sekolah 100", 100, 5, days(-245), days(120)),
                planRequest =
                    PlanRequest(
                        options =
                            listOf(
                                PlanOption(11, "Sekolah 100", 100, 5, 12),
                                PlanOption(12, "Sekolah 500", 500, 20, 12, premiumMembers = true),
                                PlanOption(13, "Sekolah Unlimited", null, null, 12, premiumMembers = true),
                            ),
                        pending = FakeMitraPortalRepository.MANAGER_CODE in requested,
                    ),
                features =
                    PlanFeatureNames(
                        included = listOf("Latihan Mitra", "Try Out Mitra", "Rencana Belajar", "Ujian"),
                        excluded = listOf("Buat soal dengan AI"),
                    ),
                seats = StudentSeats(used = 5, pending = 2, limit = 100),
                seatPanel = SettingsSeatPanel(extraSeats = 10, premium = PremiumSeats(seats = 3, used = 1)),
                teachers = PortalTeachers(used = 3, pending = 1, limit = 5),
                history =
                    listOf(
                        PlanHistory(2, "Sekolah 100", days(-245), days(120), current = true),
                        PlanHistory(1, "Masa coba Mitra", days(-275), days(-245)),
                    ),
                managers = listOf(PortalManager(1, "Ardy Pratama", "ardy@smanus.sch.id")),
            )

        private fun family() =
            SettingsPage(
                organization = store.organization(FakeMitraPortalRepository.FAMILY_CODE),
                typeLabel = "Keluarga",
                subscription = SettingsSubscription("Gratis Keluarga", 3, 1, days(-30), days(365), noEndDate = true),
                planRequest = PlanRequest(options = listOf(PlanOption(21, "Keluarga Premium", 5, 2, 12, true))),
                seats = StudentSeats(used = 2, limit = 3),
                teachers = PortalTeachers(limit = 1),
                history = listOf(PlanHistory(5, "Gratis Keluarga", days(-30), days(365), current = true)),
                managers = listOf(PortalManager(4, "Ibu Pratama", "ibu.pratama@mail.com")),
            )

        private fun registry() = PartnerRegistry("npsn", "NPSN", NPSN_DIGITS, required = true, value = npsn)

        private fun entry(id: Int): ActivityEntry {
            val kinds =
                listOf(
                    Triple("created", "ExamSession", "Try Out Akhir Semester"),
                    Triple("invited", "OrganizationInvitation", "fajar@mail.com"),
                    Triple("updated", "OrganizationClass", "XI IPA 1"),
                    Triple("primary_plan_changed", "OrganizationMember", "Budi Santoso"),
                )
            val (action, type, label) = kinds[id % kinds.size]
            return ActivityEntry(
                id = id.toLong(),
                at = days(-(ACTIVITY_ROWS - id).toLong() / 2),
                actor = if (id % 3 == 0) "Ibu Ratna Dewi" else "Ardy Pratama",
                role = if (id % 3 == 0) "pengajar" else "pengelola",
                action = action,
                subjectType = type,
                subjectLabel = label,
            )
        }

        private companion object {
            const val NPSN_DIGITS = 8
            const val ACTIVITY_ROWS = 120
            const val PER_PAGE = 50
        }
    }
