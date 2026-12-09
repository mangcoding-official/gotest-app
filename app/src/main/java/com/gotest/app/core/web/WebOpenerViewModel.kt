package com.gotest.app.core.web

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Opens gotest.id pages without signing in again (R-2). A path asks the server for a one-time sign-in address;
 * any refusal (422, 401, 403, 429) or a dropped connection opens the plain address instead, where the web asks
 * to sign in. While one request runs, more taps are ignored, so a page never opens twice.
 */
@HiltViewModel
class WebOpenerViewModel
    @Inject
    constructor(
        private val repository: WebSignInRepository,
    ) : ViewModel() {
        private val pending = Channel<String>(Channel.BUFFERED)

        /** Each address to open, delivered once: the sign-in address is a secret and is never kept as state. */
        val opens: Flow<String> = pending.receiveAsFlow()

        private val _busy = MutableStateFlow(false)

        /** True while the server is asked for a sign-in address. */
        val busy: StateFlow<Boolean> = _busy.asStateFlow()

        fun open(href: String) {
            if (!isWebPath(href)) {
                pending.trySend(href)
                return
            }
            if (!_busy.compareAndSet(expect = false, update = true)) return
            viewModelScope.launch {
                try {
                    pending.send(repository.signInUrl(href).getOrElse { webAddress(href) })
                } finally {
                    _busy.value = false
                }
            }
        }
    }
