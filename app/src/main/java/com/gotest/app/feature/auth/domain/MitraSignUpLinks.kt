package com.gotest.app.feature.auth.domain

/**
 * Where "Daftar sebagai orang tua" and "Untuk sekolah, bimbel, atau guru" open on Masuk and Daftar. A Mitra
 * signs up on the web (DEC-174); each is a gotest.id path or the server's full address, opened with
 * `webAddress`.
 */
data class MitraSignUpLinks(
    val parent: String = PARENT_PATH,
    val institution: String = INSTITUTION_PATH,
) {
    companion object {
        const val PARENT_PATH = "/daftar-mitra?jenis=keluarga"
        const val INSTITUTION_PATH = "/daftar-mitra"
    }
}

/** The server's addresses (`tautan_orang_tua`, `tautan_lembaga`) when it sends them, else the web paths. */
fun SignInOptions.mitraSignUpLinks(): MitraSignUpLinks =
    MitraSignUpLinks(
        parent = parentSignUpLink?.takeIf { it.isNotBlank() } ?: MitraSignUpLinks.PARENT_PATH,
        institution = institutionSignUpLink?.takeIf { it.isNotBlank() } ?: MitraSignUpLinks.INSTITUTION_PATH,
    )
