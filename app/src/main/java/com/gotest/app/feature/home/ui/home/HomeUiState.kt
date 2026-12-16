package com.gotest.app.feature.home.ui.home

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.gotest.app.R
import com.gotest.app.core.model.PackageType
import com.gotest.app.core.model.Subscription
import com.gotest.app.feature.home.domain.DashboardAttempt
import com.gotest.app.feature.home.domain.DashboardPage
import com.gotest.app.feature.home.domain.DashboardStats
import com.gotest.app.feature.home.domain.SchoolSpace
import com.gotest.app.feature.mitra.domain.GateProgress
import com.gotest.app.feature.practice.domain.PracticePackage
import com.gotest.app.feature.tryout.domain.TryoutPackage
import java.time.LocalDate

/** Greeting row: avatar, first name and the bell's unread dot. */
@Immutable
data class HomeProfileSummary(
    val firstName: String,
    /** Coil model for the avatar. */
    val avatarUrl: String?,
    val hasUnreadNotifications: Boolean,
    /** Pemberitahuan not read yet, said by the bell. */
    val unreadNotices: Int = 0,
    /** The line under the greeting while the account's access is active (B1); null hides it. */
    val access: HomeAccessLine? = null,
    /** A child account: its Beranda never offers a Mitra sign-up another person left on this phone (T-071 K21). */
    val isChild: Boolean = false,
)

/** "Premium Masa Coba · aktif sampai 11 Mar 2027": the plan's name as the server writes it, and its end. */
@Immutable
data class HomeAccessLine(
    val planName: String,
    val activeUntil: LocalDate,
)

/** B1: the line shows only while `/akun` says the access is active and names its plan. */
internal fun homeAccessLine(subscription: Subscription): HomeAccessLine? =
    HomeAccessLine(subscription.planName, subscription.activeUntil)
        .takeIf { subscription.isPremium && subscription.planName.isNotBlank() }

/** A "Paket Untukmu" card: the catalog's row of its mode, whose start sheet it opens (web SuggestedPackages). */
sealed interface HomePackage {
    val id: Long
    val name: String
    val description: String?
    val categoryName: String?
    val premium: Boolean
    val finishedCount: Int
    val lastScore: Double?
    val lastScoreLabel: String?
    val lastFinishedAt: String?

    /** Web `actionLabel`: Lanjutkan, Khusus Premium, Kerjakan Lagi, Lihat Detail, Latihan Lagi, Lihat Pembahasan. */
    @get:StringRes val actionLabel: Int

    data class Practice(
        val item: PracticePackage,
    ) : HomePackage {
        override val id get() = item.id
        override val name get() = item.name
        override val description get() = item.description
        override val categoryName get() = item.categoryName
        override val premium get() = item.premium
        override val finishedCount get() = item.finishedCount
        override val lastScore get() = item.lastScore
        override val lastScoreLabel get() = item.lastScoreLabel
        override val lastFinishedAt get() = item.lastFinishedAt
        override val actionLabel: Int
            get() =
                when {
                    item.continueAttemptId != null -> R.string.home_package_continue_practice

                    opensPriceList(
                        item.premiumLocked,
                        item.finishedCount,
                        item.allowRetry,
                    ) -> R.string.practice_premium_only

                    item.finishedCount > 0 && item.allowRetry -> R.string.home_package_retry_practice

                    item.finishedCount > 0 -> R.string.home_package_review

                    else -> R.string.home_package_start_practice
                }
    }

    data class Tryout(
        val item: TryoutPackage,
    ) : HomePackage {
        override val id get() = item.id
        override val name get() = item.name
        override val description get() = item.description
        override val categoryName get() = item.categoryName
        override val premium get() = item.premium
        override val finishedCount get() = item.finishedCount
        override val lastScore get() = item.lastScore
        override val lastScoreLabel: String? get() = null
        override val lastFinishedAt get() = item.lastFinishedAt
        override val actionLabel: Int
            get() =
                when {
                    item.continueAttemptId != null -> R.string.home_package_continue_tryout

                    opensPriceList(
                        item.premiumLocked,
                        item.finishedCount,
                        item.allowRetry,
                    ) -> R.string.practice_premium_only

                    item.finishedCount > 0 && item.allowRetry -> R.string.home_package_retry_tryout

                    item.finishedCount > 0 -> R.string.home_package_detail

                    else -> R.string.home_package_start_tryout
                }
    }
}

/** Web `opensPriceList`: a new start of a Premium package by a Gratis account (DEC-127 butir 8). */
private fun opensPriceList(
    locked: Boolean,
    finished: Int,
    allowRetry: Boolean,
): Boolean = locked && !(finished > 0 && !allowRetry)

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data object Error : HomeUiState

    /** Beranda from `GET /dashboard` (T-026 A2c-1), with the mode chosen in each of its two tab rows. */
    @Immutable
    data class Ready(
        val profile: HomeProfileSummary,
        val page: DashboardPage,
        val packageType: PackageType = PackageType.Practice,
        val activityType: PackageType = PackageType.Practice,
        /** A reload the user started by pulling Beranda down. */
        val isRefreshing: Boolean = false,
        /** Codes of the Mitra without Try Out sekolah (a keluarga): their card does not mention Try Out (T-12). */
        val noSessionSpaces: Set<String> = emptySet(),
        /** A child's "Latihan dari keluarga" (T-061 L10); null when the account is in no keluarga as a child. */
        val familyPractice: FamilyPracticeLoad? = null,
        /** A Mitra gate left half-way on this phone, offered again after signing in. */
        val pendingGate: GateProgress? = null,
    ) : HomeUiState {
        /** The first four of the chosen mode, as the web shows. */
        val packages: List<HomePackage>
            get() =
                if (packageType == PackageType.Tryout) {
                    page.tryoutPackages.map(HomePackage::Tryout)
                } else {
                    page.practicePackages.map(HomePackage::Practice)
                }.take(MAX_PACKAGES)

        /** The Mitra cards: a keluarga on "Latihan dari keluarga" has its way in there, in every state (T-071 K22). */
        val spaceCards: List<SchoolSpace>
            get() {
                val families = familyPractice?.spaces.orEmpty().map { it.code }
                return page.schoolSpaces.filterNot { it.isStudent && it.code in families }
            }

        /**
         * A child account's numbers come from its keluarga (T-071 K24); null keeps the Gotest numbers: another kind of
         * account, or the ruang keluarga could not be read.
         */
        val familyStats: DashboardStats?
            get() =
                (familyPractice as? FamilyPracticeLoad.Loaded)
                    ?.takeIf { profile.isChild }
                    ?.spaces
                    ?.singleOrNull()
                    ?.stats

        /**
         * "Mulai dari sini" (B2): with nothing in progress, the first of the dashboard's Latihan packages not started
         * yet and open to this account (its button would say "Mulai Latihan"). Null keeps the old card.
         */
        val startPackage: PracticePackage?
            get() =
                if (page.continueAttempt != null) {
                    null
                } else {
                    page.practicePackages.take(MAX_PACKAGES).firstOrNull { it.isFreshStart }
                }

        /** The three latest attempts of the chosen mode. */
        val activity: List<DashboardAttempt>
            get() =
                page.recentAttempts.filter { it.isTryout == (activityType == PackageType.Tryout) }.take(
                    MAX_ACTIVITY,
                )
    }
}

private val PracticePackage.isFreshStart: Boolean
    get() = finishedCount == 0 && !premiumLocked && continueAttemptId == null

private const val MAX_PACKAGES = 4
private const val MAX_ACTIVITY = 3

sealed interface HomeUiEvent {
    data class SelectRecommendedType(
        val type: PackageType,
    ) : HomeUiEvent

    data class SelectActivityType(
        val type: PackageType,
    ) : HomeUiEvent

    data object Retry : HomeUiEvent

    /** Back on Beranda: what changed meanwhile (a finished Latihan, a new task) shows. */
    data object Refresh : HomeUiEvent

    /** Pulled down: reload with the pull indicator, keeping the page shown. */
    data object PullRefresh : HomeUiEvent

    /** Coba Lagi on "Latihan dari keluarga". */
    data object RetryFamilyPractice : HomeUiEvent

    /** Batal on "Pendaftaran Mitra belum selesai". */
    data object DismissMitraGate : HomeUiEvent
}
