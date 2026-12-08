package com.gotest.app.feature.mitra.domain

/**
 * A Mitra gate left half-way on this phone: the kind, its label for the step ribbon, and whether the person came in as
 * a guest (the Akun step counts). Kept until the Mitra is made or the person presses Batal, so closing the app or an
 * email check that did not go through does not lose the step; after signing in, Beranda offers to go on.
 */
data class GateProgress(
    val type: String,
    val label: String = "",
    val guest: Boolean = false,
)

/** Where [GateProgress] is kept on this phone. */
interface GateProgressStore {
    fun saved(): GateProgress?

    fun save(progress: GateProgress)

    fun clear()
}
