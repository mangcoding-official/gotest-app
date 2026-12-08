package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.GateCreated
import com.gotest.app.feature.mitra.domain.GateDetails
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GateOptions
import com.gotest.app.feature.mitra.domain.GateOrganization
import com.gotest.app.feature.mitra.domain.GatePlan
import com.gotest.app.feature.mitra.domain.GateRegistration
import com.gotest.app.feature.mitra.domain.GateRegistry
import com.gotest.app.feature.mitra.domain.MitraGateRepository
import com.gotest.app.feature.mitra.domain.TeamContactForm
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Mitra gate of debug builds: a keluarga registers on its own with one plan and opens the fake Keluarga
 * Pratama portal; sekolah, bimbel, and guru go through the team.
 */
@Singleton
class FakeMitraGateRepository
    @Inject
    constructor() : MitraGateRepository {
        override suspend fun options(): Result<GateOptions> {
            simulateLatency()
            return Result.success(
                GateOptions(
                    kinds =
                        listOf(
                            GateKind(GateKind.FAMILY, "Keluarga", GateKind.MODE_SELF),
                            GateKind("guru", "Guru les / Tutor", GateKind.MODE_TEAM, GateRegistry("nib", "NIB", 13)),
                            GateKind("sekolah", "Sekolah", GateKind.MODE_TEAM, GateRegistry("npsn", "NPSN", 8, true)),
                            GateKind("bimbel", "Bimbel", GateKind.MODE_TEAM, GateRegistry("nib", "NIB", 13, true)),
                        ),
                    teamWhatsapp = "6281234567890",
                ),
            )
        }

        override suspend fun details(type: String): Result<GateDetails> {
            simulateLatency()
            if (type != GateKind.FAMILY) {
                return Result.failure(ApiError(UNPROCESSABLE, "Pendaftaran Mitra lewat tim Gotest.", "lewat_tim"))
            }
            return Result.success(
                GateDetails(
                    type = type,
                    typeLabel = "Mitra Keluarga",
                    defaultName = "Keluarga Rina",
                    plans = listOf(GatePlan(id = 1, name = "Keluarga", adults = 2, children = 5)),
                    trialDays = 90,
                ),
            )
        }

        override suspend fun register(form: GateRegistration): Result<GateCreated> {
            simulateLatency()
            if (form.name.isBlank()) return refused("name", "Tulis nama Mitra-mu.")
            return Result.success(
                GateCreated(
                    organization = GateOrganization(FakeMitraPortalRepository.FAMILY_CODE, form.name.trim(), form.type),
                    next = GateCreated.NEXT_CHILDREN,
                    trialEndsAt = "2027-03-08T10:00:00+07:00",
                ),
            )
        }

        override suspend fun contactTeam(form: TeamContactForm): Result<String> {
            simulateLatency()
            if (form.organizationName.isBlank()) return refused("organization_name", "Isi nama lembaga.")
            return Result.success("Terima kasih. Tim Gotest akan menghubungi Anda lewat WhatsApp.")
        }

        private companion object {
            const val UNPROCESSABLE = 422
        }
    }
