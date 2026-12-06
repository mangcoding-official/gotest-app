package com.gotest.app.feature.mitra.ui.settings

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.GuidePage
import com.gotest.app.feature.mitra.domain.MitraSettingsRepository
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.RuangRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

/** Panduan has nothing to open over it. */
enum class GuideDialog

/** The guide page with this Mitra in `GET /akun`, whose Isi paket and Ujian pick the sections like the web menu. */
data class GuideData(
    val page: GuidePage,
    val member: MitraMembership,
)

/** Panduan portal (web Mitra/Guide, DEC-101, T-058 A4-2b), for the pengelola and the pengajar. */
@HiltViewModel
class GuideViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: MitraSettingsRepository,
        private val memberships: RuangRepository,
    ) : PortalPageViewModel<GuideData, GuideDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false
        val neverHadPlan: Boolean = savedStateHandle[ARG_NEVER_HAD_PLAN] ?: false

        /** The section Beranda's "Mulai dari sini" points at (`bank-soal`, `menyusun-latihan`), scrolled to once. */
        val anchor: String? = savedStateHandle[ARG_ANCHOR]

        init {
            start()
        }

        /**
         * Both or nothing: without the account's Mitra list the sections cannot follow the plan, so the page shows the
         * error with Coba lagi rather than sections the menu does not have.
         */
        override suspend fun fetch(): Result<GuideData> =
            coroutineScope {
                val members = async { memberships.memberships() }
                repository.guide(code).mapCatching { page ->
                    val member = members.await().getOrThrow().firstOrNull { it.code == code }
                    GuideData(page, member ?: MitraMembership(code, page.organization.name, role = page.role))
                }
            }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_ANCHOR = "anchor"
            const val ARG_NEVER_HAD_PLAN = "neverHadPlan"
        }
    }
