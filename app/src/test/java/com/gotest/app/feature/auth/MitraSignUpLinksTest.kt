package com.gotest.app.feature.auth

import com.gotest.app.BuildConfig
import com.gotest.app.feature.auth.domain.SignInOptions
import com.gotest.app.feature.auth.domain.mitraSignUpLinks
import com.gotest.app.feature.home.navigation.webAddress
import org.junit.Assert.assertEquals
import org.junit.Test

/** "Daftar sebagai orang tua" and "Untuk sekolah, bimbel, atau guru" on Masuk and Daftar open the web (DEC-174). */
class MitraSignUpLinksTest {
    private val base = BuildConfig.API_BASE_URL.trimEnd('/')

    @Test
    fun withoutTheServerAddressesBothOpenTheWebPathsOnTheAppsServer() {
        val links = SignInOptions().mitraSignUpLinks()

        assertEquals("$base/daftar-mitra?jenis=keluarga", webAddress(links.parent))
        assertEquals("$base/daftar-mitra", webAddress(links.institution))
    }

    @Test
    fun blankServerAddressesFallBackToTheWebPaths() {
        val links = SignInOptions(parentSignUpLink = " ", institutionSignUpLink = "").mitraSignUpLinks()

        assertEquals("$base/daftar-mitra?jenis=keluarga", webAddress(links.parent))
        assertEquals("$base/daftar-mitra", webAddress(links.institution))
    }

    @Test
    fun theServerAddressesWinWhenSent() {
        val links =
            SignInOptions(
                parentSignUpLink = "https://staging.gotest.id/daftar-mitra?jenis=keluarga",
                institutionSignUpLink = "/daftar-mitra?dari=aplikasi",
            ).mitraSignUpLinks()

        assertEquals("https://staging.gotest.id/daftar-mitra?jenis=keluarga", webAddress(links.parent))
        assertEquals("$base/daftar-mitra?dari=aplikasi", webAddress(links.institution))
    }
}
