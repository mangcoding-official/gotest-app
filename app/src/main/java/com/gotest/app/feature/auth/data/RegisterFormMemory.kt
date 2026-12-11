package com.gotest.app.feature.auth.data

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Name and email typed on Daftar, kept in memory for this run only, so Kembali and opening Daftar again does not
 * empty the form (T-061 P-05). Keyed by the gate kind ("" for the student Daftar). The password is never kept.
 */
@Singleton
class RegisterFormMemory
    @Inject
    constructor() {
        private val forms = mutableMapOf<String, Pair<String, String>>()

        fun name(kind: String): String = synchronized(forms) { forms[kind]?.first.orEmpty() }

        fun email(kind: String): String = synchronized(forms) { forms[kind]?.second.orEmpty() }

        fun keep(
            kind: String,
            name: String,
            email: String,
        ) = synchronized(forms) { forms[kind] = name to email }

        fun forget(kind: String) = synchronized(forms) { forms.remove(kind) }
    }
