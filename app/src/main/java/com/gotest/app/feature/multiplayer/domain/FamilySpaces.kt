package com.gotest.app.feature.multiplayer.domain

/**
 * Whether the Mitra of a Main Bareng space is a keluarga (T-071 D10). The hub page does not send the kind of Mitra, so
 * it comes from the account's Mitra list; false when that list cannot be read.
 */
fun interface FamilySpaces {
    suspend fun isFamily(space: String): Boolean
}
