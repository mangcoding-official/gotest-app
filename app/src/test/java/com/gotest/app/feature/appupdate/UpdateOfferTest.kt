package com.gotest.app.feature.appupdate

import com.gotest.app.feature.appupdate.domain.LatestApp
import com.gotest.app.feature.appupdate.domain.UpdateSnooze
import com.gotest.app.feature.appupdate.domain.shouldOfferUpdate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** DEC-198: when the "Versi baru Gotest sudah ada" box shows. */
class UpdateOfferTest {
    private val today = LocalDate.of(2026, 12, 13)

    private fun latest(
        versionCode: Int,
        link: String = "https://gotest.id/unduh/gotest.apk",
    ) = LatestApp(versionCode = versionCode, versionName = "1.0.$versionCode", notes = null, link = link)

    @Test
    fun `only a build newer than the installed one shows`() {
        assertTrue(shouldOfferUpdate(latest(41), installedVersionCode = 40, snooze = null, today = today))
        assertFalse(shouldOfferUpdate(latest(40), installedVersionCode = 40, snooze = null, today = today))
        assertFalse(shouldOfferUpdate(latest(39), installedVersionCode = 40, snooze = null, today = today))
    }

    @Test
    fun `nothing shows without a build or without a link`() {
        assertFalse(shouldOfferUpdate(null, installedVersionCode = 40, snooze = null, today = today))
        assertFalse(shouldOfferUpdate(latest(41, link = " "), installedVersionCode = 40, snooze = null, today = today))
    }

    @Test
    fun `Nanti hides the same build for the rest of the day`() {
        val snooze = UpdateSnooze(versionCode = 41, day = today)

        assertFalse(shouldOfferUpdate(latest(41), installedVersionCode = 40, snooze = snooze, today = today))
    }

    @Test
    fun `the box comes back the next day`() {
        val snooze = UpdateSnooze(versionCode = 41, day = today)

        val tomorrow = today.plusDays(1)
        assertTrue(shouldOfferUpdate(latest(41), installedVersionCode = 40, snooze = snooze, today = tomorrow))
    }

    @Test
    fun `a build newer than the one put off shows at once`() {
        val snooze = UpdateSnooze(versionCode = 41, day = today)

        assertTrue(shouldOfferUpdate(latest(42), installedVersionCode = 40, snooze = snooze, today = today))
    }

    @Test
    fun `a clock set back before the day put off keeps the box hidden`() {
        val snooze = UpdateSnooze(versionCode = 41, day = today)

        val yesterday = today.minusDays(1)
        assertFalse(shouldOfferUpdate(latest(41), installedVersionCode = 40, snooze = snooze, today = yesterday))
    }
}
