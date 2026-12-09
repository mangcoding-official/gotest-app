package com.gotest.app.core.web

import com.gotest.app.BuildConfig

/** A gotest.id path joined with the server's address; an https address stays as it is. */
fun webAddress(href: String): String = if (isWebPath(href)) BuildConfig.API_BASE_URL.trimEnd('/') + href else href

/** A path on gotest.id such as `/mitra/{kode}/bank-soal`, not a full address or `//host`. */
fun isWebPath(href: String): Boolean = href.startsWith("/") && !href.startsWith("//")
