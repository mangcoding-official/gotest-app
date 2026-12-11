package com.gotest.app.feature.home

import com.gotest.app.core.model.PlanTier
import com.gotest.app.core.model.Subscription
import com.gotest.app.feature.home.domain.ContinueAttempt
import com.gotest.app.feature.home.domain.DashboardPage
import com.gotest.app.feature.home.ui.home.HomeAccessLine
import com.gotest.app.feature.home.ui.home.HomeProfileSummary
import com.gotest.app.feature.home.ui.home.HomeUiState
import com.gotest.app.feature.home.ui.home.homeAccessLine
import com.gotest.app.feature.practice.domain.PracticePackage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** T-065 B1 and B2: the access line under the greeting and the "Mulai dari sini" package on Beranda. */
class HomeStartAndAccessTest {
    private val profile = HomeProfileSummary("", null, false)

    private fun ready(page: DashboardPage) = HomeUiState.Ready(profile = profile, page = page)

    @Test
    fun theStartPackageIsTheFirstLatihanNotStartedAndOpenToTheAccount() {
        val page =
            DashboardPage(
                practicePackages =
                    listOf(
                        PracticePackage(1, "Selesai", finishedCount = 1),
                        PracticePackage(2, "Terkunci", premiumLocked = true),
                        PracticePackage(3, "Berjalan", continueAttemptId = 7),
                        PracticePackage(4, "Baru"),
                        PracticePackage(5, "Baru juga"),
                    ),
            )

        assertEquals(4L, ready(page).startPackage?.id)
    }

    @Test
    fun noStartPackageWhileSomethingIsInProgressOrNoneFits() {
        val fresh = listOf(PracticePackage(1, "Baru"))
        val running = ContinueAttempt(9, packageName = "X")
        val inProgress = DashboardPage(practicePackages = fresh, continueAttempt = running)
        val allDone = DashboardPage(practicePackages = listOf(PracticePackage(1, "Selesai", finishedCount = 2)))

        assertNull(ready(inProgress).startPackage)
        assertNull(ready(allDone).startPackage)
        assertNull(ready(DashboardPage()).startPackage)
    }

    @Test
    fun theAccessLineShowsOnlyForAnActiveAccessWithAPlanName() {
        val until = LocalDate.of(2027, 3, 11)

        fun subscription(
            tier: PlanTier,
            name: String,
        ) = Subscription(tier, name, activatedOn = null, activeUntil = until, paymentMethod = null)

        assertEquals(
            HomeAccessLine("Premium Masa Coba", until),
            homeAccessLine(subscription(PlanTier.Premium, "Premium Masa Coba")),
        )
        assertNull(homeAccessLine(subscription(PlanTier.FreeTrial, "Gratis")))
        assertNull(homeAccessLine(subscription(PlanTier.Premium, " ")))
    }
}
