package com.gotest.app.feature.home.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavBackStackEntry
import com.gotest.app.feature.home.domain.homePortalCode
import com.gotest.app.feature.ruang.domain.RuangRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Finds the Mitra portal a pengelola or pengajar lands on after signing in (DEC-196). */
@HiltViewModel
class SignInPortalViewModel
    @Inject
    constructor(
        private val ruang: RuangRepository,
    ) : ViewModel() {
        /** The portal to open over Beranda; null for a student only, without a Mitra, or when `GET akun` fails. */
        suspend fun portalCode(): String? = ruang.memberships().getOrNull()?.let(::homePortalCode)

        companion object {
            /** Set on Beranda's entry by Masuk and Daftar; read once, so opening the app again stays on Beranda. */
            const val KEY_PENDING = "sign_in_portal_pending"
        }
    }

/**
 * Right after Masuk or Daftar, opens the newest Mitra portal of a pengelola or pengajar over Beranda, so Kembali
 * returns to Beranda (DEC-196). Leaving Beranda before the answer, or a failed request, keeps Beranda.
 */
@Composable
fun SignInPortalLanding(
    entry: NavBackStackEntry,
    onOpenPortal: (String) -> Unit,
    viewModel: SignInPortalViewModel = hiltViewModel(),
) {
    val currentOnOpenPortal by rememberUpdatedState(onOpenPortal)
    LaunchedEffect(entry) {
        if (entry.savedStateHandle.remove<Boolean>(SignInPortalViewModel.KEY_PENDING) != true) return@LaunchedEffect
        viewModel.portalCode()?.let(currentOnOpenPortal)
    }
}
