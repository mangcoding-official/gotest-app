package com.gotest.app.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.domain.repository.AuthRepository
import com.gotest.app.core.network.ConnectivityMonitor
import com.gotest.app.core.network.SessionSignals
import com.gotest.app.core.network.UpdateRequired
import com.gotest.app.core.session.SignUpDraftStore
import com.gotest.app.core.session.SignUpJoin
import com.gotest.app.feature.ruang.domain.JoinedMitra
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.RuangRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the app shell needs from the session: where to start, and the server's session-wide answers (T-018). */
@HiltViewModel
class AppShellViewModel
    @Inject
    constructor(
        auth: AuthRepository,
        private val signals: SessionSignals,
        private val drafts: SignUpDraftStore,
        private val join: SignUpJoin,
        connectivity: ConnectivityMonitor,
        private val ruang: RuangRepository,
    ) : ViewModel() {
        /** Whether the phone has a network: the offline strip and the error views' own retry. */
        val isOnline: StateFlow<Boolean> = connectivity.isOnline

        val isSignedIn: StateFlow<Boolean> = auth.isSignedIn

        /** Read once: a signed-in user opens on Beranda, anyone else on Onboarding. */
        val startSignedIn: Boolean = auth.isSignedIn.value

        val expired: StateFlow<Boolean> = signals.expired
        val updateRequired: StateFlow<UpdateRequired?> = signals.updateRequired
        val awaitingConsent: StateFlow<Boolean> = signals.awaitingConsent
        val awaitingEmailVerification: StateFlow<Boolean> = signals.awaitingEmailVerification

        private val _familyHome = MutableStateFlow<String?>(null)

        /**
         * A parent whose only Mitra is the keluarga they manage opens the app on its Beranda keluarga instead of the
         * student Dashboard (T-061 P-18). Read only when the app starts with a saved session: after Masuk or Daftar,
         * Beranda opens the newest portal of any pengelola or pengajar instead (DEC-196, SignInPortalLanding).
         * Kembali leads to the Dashboard as before.
         */
        val familyHome: StateFlow<String?> = _familyHome.asStateFlow()

        private suspend fun findFamilyHome() {
            val mitra =
                ruang
                    .memberships()
                    .getOrNull()
                    ?.filterNot { it.former }
                    .orEmpty()
            _familyHome.value =
                mitra
                    .singleOrNull()
                    ?.takeIf { it.type == MitraMembership.TYPE_FAMILY && it.role == MitraMembership.ROLE_MANAGER }
                    ?.code
        }

        fun consumeFamilyHome() {
            _familyHome.value = null
        }

        /** The Mitra a sign-up from its link joined, opened once Beranda shows (A2a-1). */
        val joined: StateFlow<JoinedMitra?> = join.joined

        init {
            // A saved session at start checks once whether this is a parent's account.
            if (startSignedIn) viewModelScope.launch { findFamilyHome() }
            // The parent's Beranda and waiting for a parent belong to one account: they end with its session.
            viewModelScope.launch {
                auth.isSignedIn.collect { signedIn ->
                    if (!signedIn) {
                        _familyHome.value = null
                        signals.clearAwaitingConsent()
                        signals.clearAwaitingEmailVerification()
                        join.clear()
                    }
                }
            }
        }

        fun consumeExpired() = signals.consumeExpired()

        /**
         * A class code or invitation opened before signing in goes along with Daftar as `mitra_link` (T-026
         * required 4, Aturan 2.18), as the web keeps it in the session; after signing in the link still opens.
         */
        fun keepMitraLink(link: AppLink) {
            link.mitraLink?.let { drafts.mitraLink = it }
        }

        /** The held link went along with the sign-up, which already joined its Mitra: it is not opened again. */
        fun usedBySignUp(link: AppLink): Boolean = link.mitraLink?.let(join::takeUsedLink) ?: false

        fun consumeJoined() = join.consumeJoined()
    }
