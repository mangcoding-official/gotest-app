package com.gotest.app.feature.home.domain

import com.gotest.app.feature.ruang.domain.MitraMembership

/**
 * The Mitra portal that opens over Beranda after Masuk or Daftar (DEC-196): the newest Mitra of any type (keluarga,
 * guru, sekolah, bimbel) this account manages or teaches at. The server lists [memberships] by `joined_at`, oldest
 * first, so the newest is the last. Null for a student only or an account without a Mitra, who stays on Beranda.
 */
fun homePortalCode(memberships: List<MitraMembership>): String? =
    memberships.lastOrNull { it.opensPortal && !it.former }?.code
