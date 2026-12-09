package com.gotest.app.core.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.gotest.app.core.ui.ObserveAsEvents

/**
 * The shared way to open a gotest.id page that needs the account (R-2): call it with a path such as
 * `/mitra/{kode}/bank-soal`; a full address opens as it is. The page opens in the browser, signed in when the
 * server allows it.
 */
@Composable
fun rememberWebOpener(viewModel: WebOpenerViewModel = hiltViewModel()): (href: String) -> Unit {
    val uriHandler = LocalUriHandler.current
    ObserveAsEvents(viewModel.opens) { url -> runCatching { uriHandler.openUri(url) } }
    return remember(viewModel) { viewModel::open }
}
