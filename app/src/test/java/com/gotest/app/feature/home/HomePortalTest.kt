package com.gotest.app.feature.home

import com.gotest.app.feature.home.domain.homePortalCode
import com.gotest.app.feature.ruang.domain.MitraMembership
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where Masuk and Daftar land (DEC-196): the newest Mitra portal of a pengelola or pengajar, else Beranda. */
class HomePortalTest {
    private fun member(
        code: String,
        role: String,
        type: String? = "sekolah",
        former: Boolean = false,
    ) = MitraMembership(code = code, name = code, type = type, role = role, former = former)

    @Test
    fun theNewestStaffMitraOfAnyTypeOpens() {
        val memberships =
            listOf(
                member("KEL", MitraMembership.ROLE_MANAGER, type = MitraMembership.TYPE_FAMILY),
                member("BIMBEL", MitraMembership.ROLE_TEACHER, type = "bimbel"),
                member("SMANUS", MitraMembership.ROLE_STUDENT),
            )

        // The server lists by joined_at, oldest first: the last staff membership wins over a newer student one.
        assertEquals("BIMBEL", homePortalCode(memberships))
        assertEquals("KEL", homePortalCode(memberships.take(1)))
        assertEquals("GURU", homePortalCode(listOf(member("GURU", MitraMembership.ROLE_MANAGER, type = "guru"))))
    }

    @Test
    fun aFormerStaffMembershipIsSkipped() {
        val memberships =
            listOf(
                member("LAMA", MitraMembership.ROLE_MANAGER),
                member("PINDAH", MitraMembership.ROLE_TEACHER, former = true),
            )

        assertEquals("LAMA", homePortalCode(memberships))
        assertNull(homePortalCode(memberships.drop(1)))
    }

    @Test
    fun aStudentOnlyOrAnAccountWithoutMitraStaysOnBeranda() {
        assertNull(homePortalCode(listOf(member("SMANUS", MitraMembership.ROLE_STUDENT))))
        assertNull(homePortalCode(emptyList()))
    }
}
