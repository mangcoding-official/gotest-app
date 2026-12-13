package com.gotest.app.feature.appupdate.domain

import java.time.LocalDate

/** The newest Android build the server offers (`aplikasi_terbaru` of `/referensi`, DEC-198). */
data class LatestApp(
    val versionCode: Int,
    val versionName: String,
    val notes: String?,
    val link: String,
)

interface LatestAppRepository {
    /** The newest build, or null when the server names none or cannot be reached. */
    suspend fun latest(): LatestApp?
}

/** "Nanti" on the new-version box: [versionCode] was put off on [day]. */
data class UpdateSnooze(
    val versionCode: Int,
    val day: LocalDate,
)

interface UpdateSnoozeStore {
    suspend fun snoozed(): UpdateSnooze?

    suspend fun snooze(snooze: UpdateSnooze)
}

/**
 * Whether the new-version box shows: the server offers a build newer than [installedVersionCode], and it was
 * not put off today. A build newer than the one put off shows at once.
 */
fun shouldOfferUpdate(
    latest: LatestApp?,
    installedVersionCode: Int,
    snooze: UpdateSnooze?,
    today: LocalDate,
): Boolean {
    if (latest == null || latest.link.isBlank() || latest.versionCode <= installedVersionCode) return false
    val putOff = snooze != null && latest.versionCode <= snooze.versionCode && !today.isAfter(snooze.day)
    return !putOff
}
