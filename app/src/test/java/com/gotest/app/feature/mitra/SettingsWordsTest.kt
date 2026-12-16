package com.gotest.app.feature.mitra

import com.gotest.app.R
import com.gotest.app.feature.mitra.ui.settings.familyFeature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Isi paket of a keluarga (T-071 D11). */
class SettingsWordsTest {
    @Test
    fun theSchoolNamesOfThePlanBecomeFamilyWordsAndOthersStay() {
        assertEquals(R.string.settings_family_feature_practice, familyFeature("Latihan sekolah"))
        assertEquals(R.string.settings_family_feature_tryout, familyFeature("Try Out sekolah"))
        assertEquals(R.string.settings_family_feature_progress, familyFeature("Dashboard nilai"))
        assertNull(familyFeature("Rencana Belajar"))
    }
}
