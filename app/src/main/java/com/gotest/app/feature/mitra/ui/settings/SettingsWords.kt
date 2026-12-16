package com.gotest.app.feature.mitra.ui.settings

import androidx.annotation.StringRes
import com.gotest.app.R
import com.gotest.app.feature.mitra.ui.PortalWords

/** The text of a keluarga, or the one of every other Mitra (T-071 D11). */
@StringRes
internal fun PortalWords.pick(
    @StringRes family: Int,
    @StringRes other: Int,
): Int = if (this.family) family else other

/**
 * Isi paket as a keluarga says it. The server sends the names of `OrganizationPlan::FEATURES`, three of them worded
 * for a school; null keeps the server's name.
 */
@StringRes
internal fun familyFeature(name: String): Int? =
    when (name) {
        "Latihan sekolah" -> R.string.settings_family_feature_practice
        "Try Out sekolah" -> R.string.settings_family_feature_tryout
        "Dashboard nilai" -> R.string.settings_family_feature_progress
        else -> null
    }
