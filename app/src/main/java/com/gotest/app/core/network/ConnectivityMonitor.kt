package com.gotest.app.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether the phone has a network that can reach the internet (Wi-Fi or mobile data on, not airplane
 * mode). It does not wait for Android's own internet check (`VALIDATED`), which some networks never
 * pass although the API answers; a network that is on but too slow still shows the screens' own errors.
 */
@Singleton
class ConnectivityMonitor
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val manager = context.getSystemService(ConnectivityManager::class.java)

        /** The phone's default network: Android moves it between Wi-Fi and data without losing the old one. */
        private var current: Network? = null
        private val _isOnline = MutableStateFlow(manager?.let(::hasInternet) ?: true)
        val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

        init {
            manager?.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onCapabilitiesChanged(
                        network: Network,
                        capabilities: NetworkCapabilities,
                    ) {
                        update(network, capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
                    }

                    override fun onLost(network: Network) = update(network, false)
                },
            )
        }

        private fun update(
            network: Network,
            usable: Boolean,
        ) {
            synchronized(this) {
                if (usable) {
                    current = network
                    _isOnline.value = true
                } else if (current == null || network == current) {
                    current = null
                    _isOnline.value = false
                }
            }
        }

        private fun hasInternet(manager: ConnectivityManager): Boolean =
            manager
                .getNetworkCapabilities(manager.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
